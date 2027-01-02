package app.orfeu.tuner

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Corta a voz do app quando a pessoa começa a tocar por cima dela ("barge-in").
 *
 * Recebe todos os blocos do microfone (com a voz saindo ou não) e devolve true no bloco em que um instrumento (ou
 * outro som forte de verdade) começou a soar enquanto a voz fala. Quem usa cala a voz na hora e volta a ouvir.
 *
 * O microfone também ouve a própria voz, que sai pelo alto-falante. Para não se calar por ouvir a si mesma:
 * - Eco aprendido: enquanto a voz fala, guarda o nível que ela produz no microfone, no som todo e na faixa grave
 *   (abaixo de ~300 Hz, onde o alto-falante do celular quase não toca e a corda do violão toca). O eco sobe aos
 *   poucos (um som novo que cresce não vira "eco" na hora) e esquece devagar (metade em 3 s). A fala seguinte começa
 *   com o eco da anterior (a mesma voz, no mesmo volume); a primeira aprende nos primeiros [APRENDER_MS].
 * - Corta por um de três motivos, sempre [RAZAO_PISO] acima do ambiente:
 *   1) grave: a faixa grave [FOLGA_GRAVE] acima da da voz, e o som todo [FOLGA_GRAVE_TODO] acima do eco, por
 *      [SEGUIDOS] blocos; 2) forte: o som todo [FOLGA] acima do eco, por [SEGUIDOS] blocos; 3) nota firme: o mesmo tom
 *      por ~0,25 s, caindo depois do ataque como corda dedilhada (a sílaba da voz sobe e desce o tom e cresce até o
 *      meio), e que não é a nota que já soava antes da voz começar.
 * - O que passou só um bloco era uma sílaba mais forte da própria voz: entra no eco.
 * Sem a voz saindo, só acompanha o ruído do ambiente (o piso), que desce na hora e sobe devagar.
 *
 * Puro (sem Android): os testes passam sinais sintéticos bloco a bloco, igual ao app.
 */
class CorteDaVoz(private val taxa: Int) {
    private val msPorAmostra = 1000.0 / taxa

    // filtros contínuos: tira o DC (~35 Hz) e separa a faixa grave (passa-baixa de 2 polos em ~400 Hz)
    private var dcX = 0.0
    private var dcY = 0.0
    private val grave1 = PassaBaixaContinuo(taxa, CORTE_GRAVE, 0.54)
    private val grave2 = PassaBaixaContinuo(taxa, CORTE_GRAVE, 1.31)

    // som guardado para achar a nota (~43 ms)
    private val janela = run { var t = 2; while (t < taxa * 0.042) t *= 2; t }
    private val anel = FloatArray(janela)
    private val guardado = FloatArray(janela)
    private var pos = 0
    private var cheio = 0
    private val mpm = Mpm(taxa, janela)

    private var piso = 0f
    private var pisoGrave = 0f
    private var temPiso = false

    private var falando = false
    private var vozMs = 0.0
    private var ecoTodo = 0f
    private var ecoGrave = 0f
    private val antesTodo = FloatArray(ANTES)
    private val antesGrave = FloatArray(ANTES)
    private var nAntes = 0
    private val notas = DoubleArray(NOTAS_FIRMES)
    private val ordem = DoubleArray(NOTAS_FIRMES)
    private val niveisNotas = FloatArray(NOTAS_FIRMES)
    private var notaAntes = -1.0

    // o que a última fala ensinou (o eco da mesma voz), e quando ela acabou
    private var relogio = 0.0
    private var fimDaFala = -1e12
    private var falaAprendida = false
    private var ecoGuardado = 0f
    private var ecoGraveGuardado = 0f
    private var nNotas = 0

    // blocos seguidos acima do eco (e os níveis deles, que viram eco se não se confirmarem)
    private var seguidos = 0
    private var guardadoTodo = 0f
    private var guardadoGrave = 0f

    /** Nível (RMS) do último bloco, no som todo e na faixa grave (para teste e depuração). */
    var nivel = 0f
        private set
    var nivelGrave = 0f
        private set

    /** Por que cortou no último bloco ("grave", "forte", "nota firme"), ou vazio (para teste e depuração). */
    var motivo = ""
        private set

    /** Eco que a voz produz no microfone, aprendido nesta fala (para teste e depuração). */
    val eco: Float get() = ecoTodo

    /**
     * Um bloco do microfone (-1..1, as [n] primeiras amostras). [vozSaindo]: a voz do app está falando (ou o eco dela
     * ainda está na sala). Devolve true quando a pessoa começou a tocar por cima da voz: cale a voz agora.
     */
    fun ouvir(bloco: FloatArray, n: Int, vozSaindo: Boolean): Boolean {
        if (n <= 0) return false
        var somaT = 0.0
        var somaG = 0.0
        for (i in 0 until n) {
            val x = bloco[i].toDouble()
            val semDc = x - dcX + 0.995 * dcY
            dcX = x; dcY = semDc
            val gr = grave2.aplicar(grave1.aplicar(semDc))
            somaT += semDc * semDc
            somaG += gr * gr
            guardar(semDc.toFloat())
        }
        val t = sqrt(somaT / n).toFloat()
        val g = sqrt(somaG / n).toFloat()
        nivel = t
        nivelGrave = g
        val ms = n * msPorAmostra
        relogio += ms
        if (!vozSaindo) {
            if (falando) guardarFala()
            falando = false
            seguidos = 0
            acompanharPiso(t, g, ms)
            empurrar(t, g)
            nNotas = 0
            return false
        }
        if (!falando) {
            // a voz começou agora: o eco começa do ambiente, ou do que a fala de antes ensinou (a mesma voz, no
            // mesmo volume, quase sempre chega igual: não precisa aprender de novo a cada frase)
            falando = true
            val lembra = falaAprendida && relogio - fimDaFala <= LEMBRA_MS
            val q = Math.pow(0.5, (relogio - fimDaFala) / ESQUECE_ENTRE_MS).toFloat()
            vozMs = if (lembra) APRENDER_MS else 0.0
            // (uma corda que já soava antes da voz faz parte do eco: não é toque novo)
            ecoTodo = maxOf(piso, media(antesTodo), NIVEL_MINIMO, if (lembra) ecoGuardado * q else 0f)
            ecoGrave = maxOf(pisoGrave, media(antesGrave), NIVEL_MINIMO / 4, if (lembra) ecoGraveGuardado * q else 0f)
            seguidos = 0
            guardadoTodo = 0f
            guardadoGrave = 0f
            nNotas = 0
            // a nota que já soava antes da voz (uma corda ainda tocando): não é toque novo
            notaAntes = if (cheio >= janela) {
                System.arraycopy(anel, pos, guardado, 0, janela - pos)
                System.arraycopy(anel, 0, guardado, janela - pos, pos)
                mpm.detectar(guardado, 0, MIN_HZ, MAX_HZ, minClareza = CLAREZA)
            } else -1.0
        }
        // a nota deste bloco (só enquanto a voz fala: a conta custa)
        val f = if (cheio >= janela) {
            // o anel em ordem (o mais velho primeiro)
            System.arraycopy(anel, pos, guardado, 0, janela - pos)
            System.arraycopy(anel, 0, guardado, janela - pos, pos)
            mpm.detectar(guardado, 0, MIN_HZ, MAX_HZ, minClareza = CLAREZA)
        } else -1.0
        anotarNota(f, t)
        val aprendido = vozMs >= APRENDER_MS
        val acimaDoAmbiente = t > NIVEL_MINIMO && t >= max(piso, NIVEL_MINIMO / 4) * RAZAO_PISO
        val ecoG = max(ecoGrave, NIVEL_MINIMO / 8)
        // 1) bem mais grave do que a voz chega a ser (o alto-falante do celular quase não toca abaixo de ~300 Hz;
        // a corda toca), 2) muito mais forte que a voz no som todo, ou 3) nota firme por ~0,2 s (a voz não segura
        // o mesmo tom tanto tempo; a corda segura por segundos)
        val grave = aprendido && g >= ecoG * FOLGA_GRAVE && t >= ecoTodo * FOLGA_GRAVE_TODO
        val forte = aprendido && t >= ecoTodo * FOLGA
        val nota = f > 0 && notaFirme(f) && t >= ecoTodo * FOLGA_NOTA
        val passou = acimaDoAmbiente && (grave || forte || nota)
        var cortar = false
        if (passou) {
            seguidos++
            guardadoTodo = max(guardadoTodo, t)
            guardadoGrave = max(guardadoGrave, g)
            cortar = nota || seguidos >= SEGUIDOS
        } else {
            if (seguidos > 0) {
                // passou só um instante: era a própria voz (uma sílaba mais forte). Entra no eco.
                ecoTodo = max(ecoTodo, guardadoTodo)
                ecoGrave = max(ecoGrave, guardadoGrave)
            }
            seguidos = 0
            guardadoTodo = 0f
            guardadoGrave = 0f
            // o que a voz produz no microfone: sobe aos poucos (um som novo que cresce não vira "eco" na hora) e
            // esquece devagar
            val queda = Math.pow(0.5, ms / ESQUECE_MS).toFloat()
            ecoTodo = seguir(ecoTodo * queda, t, aprendido)
            ecoGrave = seguir(ecoGrave * queda, g, aprendido)
        }
        if (t >= max(piso, NIVEL_MINIMO / 4) * 2f) vozMs += ms
        motivo = if (!cortar) "" else if (nota) "nota firme" else if (grave) "grave" else "forte"
        empurrar(t, g)
        if (cortar) esquecerFala()
        return cortar
    }

    /** Esquece a fala (a voz foi cortada ou acabou). O ambiente e o eco aprendido ficam. */
    fun esquecerFala() {
        if (falando) guardarFala()
        falando = false
        seguidos = 0
        guardadoTodo = 0f
        guardadoGrave = 0f
        nNotas = 0
    }

    private fun guardarFala() {
        if (vozMs >= APRENDER_MS) {
            falaAprendida = true
            ecoGuardado = ecoTodo
            ecoGraveGuardado = ecoGrave
        }
        fimDaFala = relogio
    }

    /** O eco sobe um quarto do caminho por bloco (no começo da fala, quando ainda aprende, sobe inteiro). */
    private fun seguir(eco: Float, nivel: Float, aprendido: Boolean): Float =
        if (nivel <= eco) eco else if (!aprendido) nivel else eco + (nivel - eco) * SUBIDA_ECO

    private fun guardar(v: Float) {
        anel[pos] = v
        pos = (pos + 1) % janela
        if (cheio < janela) cheio++
    }

    private fun acompanharPiso(t: Float, g: Float, ms: Double) {
        if (!temPiso) { piso = t; pisoGrave = g; temPiso = true; return }
        val k = (ms / SOBE_PISO_MS).toFloat().coerceAtMost(1f)
        piso = if (t < piso) t else piso + (t - piso) * k
        pisoGrave = if (g < pisoGrave) g else pisoGrave + (g - pisoGrave) * k
    }

    private fun empurrar(t: Float, g: Float) {
        System.arraycopy(antesTodo, 1, antesTodo, 0, ANTES - 1)
        System.arraycopy(antesGrave, 1, antesGrave, 0, ANTES - 1)
        antesTodo[ANTES - 1] = t
        antesGrave[ANTES - 1] = g
        if (nAntes < ANTES) nAntes++
    }

    private fun media(v: FloatArray): Float {
        val de = ANTES - nAntes
        if (nAntes == 0) return 0f
        var s = 0f
        for (i in de until ANTES) s += v[i]
        return s / nAntes
    }

    /** Guarda a leitura deste bloco (-1 sem nota) nas últimas [NOTAS_FIRMES]. */
    private fun anotarNota(f: Double, nivel: Float) {
        if (nNotas == NOTAS_FIRMES) {
            System.arraycopy(notas, 1, notas, 0, NOTAS_FIRMES - 1)
            System.arraycopy(niveisNotas, 1, niveisNotas, 0, NOTAS_FIRMES - 1)
            notas[NOTAS_FIRMES - 1] = f
            niveisNotas[NOTAS_FIRMES - 1] = nivel
        } else {
            niveisNotas[nNotas] = nivel
            notas[nNotas++] = f
        }
    }

    /**
     * Das últimas [NOTAS_FIRMES] leituras (~0,25 s), quase todas ([NOTAS_PRECISA]) têm nota a menos de [FIRME_CENTS]
     * da mediana delas. A voz sobe e desce o tom dentro da sílaba; uma corda segura o mesmo tom.
     */
    private fun notaFirme(agora: Double): Boolean {
        if (nNotas < NOTAS_FIRMES) return false
        // a corda que já soava antes da voz começar não conta (é a mesma nota de antes)
        if (notaAntes > 0 && abs(1200 * log2(agora / notaAntes)) <= MESMA_NOTA_CENTS) return false
        var k = 0
        for (i in 0 until NOTAS_FIRMES) if (notas[i] > 0) ordem[k++] = notas[i]
        if (k < NOTAS_PRECISA) return false
        java.util.Arrays.sort(ordem, 0, k)
        val med = ordem[k / 2]
        var perto = 0
        for (i in 0 until k) if (abs(1200 * log2(ordem[i] / med)) <= FIRME_CENTS) perto++
        if (perto < NOTAS_PRECISA || abs(1200 * log2(agora / med)) > FIRME_CENTS) return false
        // e o som cai depois do ataque, como corda dedilhada (o mais forte logo no começo, o fim mais fraco); a sílaba
        // da voz cresce até o meio e depois cai
        var maior = 0
        for (i in 0 until NOTAS_FIRMES) if (niveisNotas[i] > niveisNotas[maior]) maior = i
        return maior < NOTAS_FIRMES / 3 && niveisNotas[NOTAS_FIRMES - 1] <= niveisNotas[maior] * 0.85f
    }

    companion object {
        /** Abaixo disso (−54 dBFS) não há o que cortar. */
        const val NIVEL_MINIMO = 0.002f
        /** Quanto acima do eco aprendido o som todo precisa chegar: 3× (+10 dB). */
        const val FOLGA = 3f
        /** Quanto acima do grave aprendido da voz a faixa grave precisa chegar: 2× (+6 dB). */
        const val FOLGA_GRAVE = 2f
        /** Pela faixa grave, o som todo também precisa passar do eco da voz (+1,6 dB). */
        const val FOLGA_GRAVE_TODO = 1.2f
        /** Com nota firme: o som todo pelo menos em 70% do eco da voz (uma corda bem fraca não corta). */
        const val FOLGA_NOTA = 0.7f
        /** Quanto o eco sobe por bloco na direção de um som mais forte, depois de aprendido. */
        const val SUBIDA_ECO = 0.25f
        /** Blocos seguidos (~21 ms cada) acima do eco para cortar (uma sílaba forte passa num só). */
        const val SEGUIDOS = 2
        /** O ataque precisa ficar 4× (+12 dB) acima do ambiente. */
        const val RAZAO_PISO = 4f
        /** Tempo de voz soando até o eco valer (antes disso, só a nota firme corta). */
        const val APRENDER_MS = 450.0
        /** Nota firme: das últimas 12 leituras (~0,25 s), 11 a menos de 8 cents da mediana (e a deste bloco também). */
        const val NOTAS_FIRMES = 12
        const val NOTAS_PRECISA = 11
        /** A nota que já soava antes da voz: a menos disso dela é a mesma. */
        const val MESMA_NOTA_CENTS = 40.0
        const val FIRME_CENTS = 8.0
        const val CLAREZA = 0.8f
        const val MIN_HZ = 70.0
        const val MAX_HZ = 1100.0
        private const val ANTES = 4
        private const val CORTE_GRAVE = 300.0
        private const val ESQUECE_MS = 3000.0
        /** Por quanto tempo o eco da fala de antes vale para a próxima (e a metade dele some a cada 20 s). */
        private const val LEMBRA_MS = 60_000.0
        private const val ESQUECE_ENTRE_MS = 20_000.0
        private const val SOBE_PISO_MS = 2000.0
    }
}

/** Passa-baixa de 2ª ordem contínuo (guarda o estado entre blocos), com o [q] dado (dois em série = 4ª ordem). */
private class PassaBaixaContinuo(taxa: Int, corte: Double, q: Double) {
    private val b0: Double
    private val b1: Double
    private val a1: Double
    private val a2: Double
    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0

    init {
        val w = 2 * Math.PI * corte / taxa
        val alfa = kotlin.math.sin(w) / (2 * q)
        val cw = kotlin.math.cos(w)
        val a0 = 1 + alfa
        b0 = (1 - cw) / 2 / a0
        b1 = (1 - cw) / a0
        a1 = -2 * cw / a0
        a2 = (1 - alfa) / a0
    }

    fun aplicar(x: Double): Double {
        val y = b0 * x + b1 * x1 + b0 * x2 - a1 * y1 - a2 * y2
        x2 = x1; x1 = x; y2 = y1; y1 = y
        return y
    }
}
