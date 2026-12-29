package app.orfeu.tuner

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** O que o detector achou numa janela: frequência (-1 sem nota), clareza (0 a 1) e nível (RMS depois do filtro). */
data class Estimativa(val freq: Double, val clareza: Float, val nivel: Float)

/** Faixa de frequências procurada e corte do passa-alta para um instrumento. */
data class Faixa(val minHz: Double, val maxHz: Double, val corteHz: Double)

/**
 * Faixa para o instrumento, de todas as afinações dele: de 4 semitons abaixo da corda mais grave até uma oitava
 * acima da mais aguda (procurar mais alto só traz erro de oitava). O passa-alta corta a 85% da corda mais grave,
 * no máximo 200 Hz: violão ~70 Hz (Mi 82 Hz), viola ~83 Hz (Sol 98 Hz no Rio Abaixo), cavaquinho 200 Hz (Ré 294 Hz).
 */
fun faixaDe(inst: Instrumento, la: Int = 440): Faixa {
    val notas = inst.afinacoes.flatMap { af -> af.cordas.flatMap { it.alvos } }
    val grave = frequencia(notas.min(), la)
    val agudo = frequencia(notas.max(), la)
    return Faixa(grave * 2.0.pow(-4 / 12.0), agudo * 2.0, minOf(grave * 0.85, 200.0))
}

/**
 * Acompanha as leituras do detector ao longo do tempo (puro: o tempo vem de fora, os testes andam janela a janela).
 * - Ataque: quando o nível dobra de uma janela para a outra, uma corda foi tocada; os primeiros ~60 ms enganam
 *   o detector e são ignorados ([ATAQUE]).
 * - Nota morrendo: abaixo da metade do nível do toque, uma leitura uma oitava (ou mais) longe da nota que está
 *   soando é o detector errando no fim do som, não a corda mudando; é ignorada ([SEM_NOTA]).
 * - Ruído do ambiente: um piso que desce na hora e sobe devagar (~2 s), só com janelas sem nota; abaixo de
 *   2× o piso não se lê nada. Até 1,5 s depois da última nota aceita, a janela sem nota ainda é a corda
 *   morrendo, não o ambiente: o piso não sobe com ela (antes subia e calava o fim do som em lugar barulhento).
 * - Memória da nota ([notaAtual]): a nota que está soando, para o detector seguir a mesma corda até o fim.
 */
class Acompanhador {
    private var nivelAnterior = 0f
    private var tempoAnterior = Long.MIN_VALUE
    private var ataqueAte = Long.MIN_VALUE
    private var piso = 0f
    private var nivelDoToque = 0f
    private var tocouAgora = false
    private var aceitaEm = Long.MIN_VALUE
    private val recentes = ArrayDeque<Double>()

    /**
     * A nota que está soando (mediana das leituras recentes), ou -1: só depois de umas leituras firmes do mesmo toque,
     * e por até [MEMORIA_MS] depois da última leitura aceita. Um toque novo apaga.
     */
    fun notaAtual(agoraMs: Long): Double {
        if (recentes.size < 3 || tocouAgora || aceitaEm == Long.MIN_VALUE || agoraMs - aceitaEm > MEMORIA_MS) return -1.0
        return recentes.sorted()[recentes.size / 2]
    }

    /** Nível do ruído do ambiente que está valendo agora (para teste e depuração). */
    val pisoDeRuido: Float get() = piso

    /**
     * Devolve a frequência aceita (> 0), [SEM_NOTA] (nada a ler nesta janela) ou [ATAQUE]
     * (corda acabou de ser tocada, já com nota na janela: quem usa deve esquecer as leituras antigas).
     */
    fun passo(e: Estimativa, agoraMs: Long): Double {
        val passou = if (tempoAnterior == Long.MIN_VALUE) 0L else (agoraMs - tempoAnterior).coerceAtLeast(0L)
        tempoAnterior = agoraMs
        var ataque = false
        if (e.nivel > nivelAnterior * RAZAO_ATAQUE && e.nivel > NIVEL_MINIMO) {
            ataqueAte = agoraMs + ATAQUE_MS
            recentes.clear()
            nivelDoToque = 0f
            tocouAgora = true
            ataque = true
        }
        nivelAnterior = e.nivel
        if (e.freq <= 0) {
            // sem nota nesta janela: um "ataque" só de ruído (porta, batida na mesa) não apaga as leituras de quem usa
            // o piso desce sempre; sobe só longe da última nota (antes disso a janela é a corda morrendo)
            if (e.nivel <= piso || aceitaEm == Long.MIN_VALUE || agoraMs - aceitaEm > CORDA_MORRENDO_MS) subirPiso(e.nivel, passou)
            return SEM_NOTA
        }
        if (agoraMs < ataqueAte) return if (ataque) ATAQUE else SEM_NOTA
        if (e.nivel < NIVEL_MINIMO || e.nivel < piso * RAZAO_PORTA) return SEM_NOTA
        if (e.nivel > nivelDoToque) nivelDoToque = e.nivel
        val atual = if (recentes.isEmpty()) null else recentes.sorted()[recentes.size / 2]
        if (atual != null && !tocouAgora && e.nivel < nivelDoToque * RAZAO_MORRENDO && ehOitava(e.freq, atual)) return SEM_NOTA
        recentes.addLast(e.freq)
        aceitaEm = agoraMs
        while (recentes.size > 5) recentes.removeFirst()
        // depois de umas leituras firmes, o toque "assentou": daí em diante uma oitava fraca é erro do fim do som
        if (recentes.size >= 3) tocouAgora = false
        return e.freq
    }

    /** Esquece tudo (voz ou nota de referência saindo pelo alto-falante, troca de instrumento). Mantém o piso de ruído. */
    fun esquecer() {
        nivelAnterior = 0f
        tempoAnterior = Long.MIN_VALUE
        ataqueAte = Long.MIN_VALUE
        nivelDoToque = 0f
        tocouAgora = false
        aceitaEm = Long.MIN_VALUE
        recentes.clear()
    }

    private fun subirPiso(nivel: Float, passou: Long) {
        piso = if (nivel <= piso) nivel else piso + (nivel - piso) * (passou / SUBIDA_PISO_MS).coerceAtMost(1f)
    }

    private fun ehOitava(f: Double, ref: Double): Boolean {
        val cents = 1200 * log2(f / ref)
        val oitavas = (cents / 1200).roundToInt()
        return oitavas != 0 && abs(cents - oitavas * 1200) < 50
    }

    companion object {
        const val SEM_NOTA = -1.0
        const val ATAQUE = -2.0
        const val ATAQUE_MS = 60L
        /** Abaixo disso (−80 dBFS) não há o que ler. */
        const val NIVEL_MINIMO = 0.0001f
        private const val RAZAO_ATAQUE = 2f
        private const val RAZAO_MORRENDO = 0.5f
        private const val RAZAO_PORTA = 2f
        private const val SUBIDA_PISO_MS = 2000f
        /** Por quanto tempo a memória da nota vale sem leitura nova. */
        const val MEMORIA_MS = 400L
        /** Depois da última nota aceita, quanto tempo a janela sem nota ainda conta como a corda morrendo. */
        const val CORDA_MORRENDO_MS = 1500L
    }
}

/**
 * O caminho inteiro do som do microfone até a frequência, igual no app e nos testes:
 * filtro contínuo (DC e chiado agudo) → janela + meia janela → passa-alta do instrumento, do repouso →
 * MPM (principal) com o YIN de reserva → [Acompanhador]. Com [memoria] (o normal), o MPM sabe qual nota está soando
 * ([Acompanhador.notaAtual]) e segue a mesma corda até o fim do som, sem pular de oitava nem de corda no ruído.
 * Use um por gravação; troque com [configurar] quando mudar o instrumento.
 */
class Ouvido(val taxa: Int, inst: Instrumento, la: Int = 440, private val memoria: Boolean = true) {
    /** Janela lida pelo detector (~85 ms): 4096 amostras a 44,1 e 48 kHz. */
    val janela: Int = run {
        val alvo = (taxa * 0.085).toInt()
        var t = 2
        while (t < alvo) t *= 2
        t
    }
    /** Amostras guardadas: a janela e mais meia, para o passa-alta assentar antes dela. */
    val entrada = janela + janela / 2

    private val filtro = Filtro(taxa)
    private val guardado = FloatArray(entrada)
    private val trabalho = FloatArray(entrada)
    private val paraYin = FloatArray(janela)
    private var cheio = 0
    private val mpm = Mpm(taxa, janela)
    private var faixa = faixaDe(inst, la)
    private var passaAlta = PassaAlta(taxa, faixa.corteHz)
    private var yin = Detector(taxa, faixa.minHz, faixa.maxHz)
    val acompanhador = Acompanhador()

    /** A última leitura aceita veio com clareza normal (não só "de trilha", perto da nota que já soava). */
    val firme: Boolean get() = ultima.clareza >= Mpm.CLAREZA_MINIMA

    /** Última estimativa crua (antes do acompanhador), para teste e depuração. */
    var ultima: Estimativa = Estimativa(-1.0, 0f, 0f)
        private set

    fun configurar(inst: Instrumento, la: Int = 440) = configurar(faixaDe(inst, la))

    /** Troca a faixa procurada (o modo livre usa [faixaLivre], bem mais larga que a de um instrumento). */
    fun configurar(nova: Faixa) {
        if (nova == faixa) return
        faixa = nova
        passaAlta = PassaAlta(taxa, nova.corteHz)
        yin = Detector(taxa, nova.minHz, nova.maxHz)
        acompanhador.esquecer()
    }

    /** Joga fora o som guardado (era o alto-falante): a próxima leitura só vem com a janela cheia de som novo. */
    fun esvaziar() {
        cheio = 0
        acompanhador.esquecer()
    }

    /**
     * Recebe um bloco do microfone (já em -1..1). Devolve null enquanto a janela não encheu; senão o mesmo que
     * [Acompanhador.passo] (frequência, [Acompanhador.SEM_NOTA] ou [Acompanhador.ATAQUE]).
     */
    fun ouvir(bloco: FloatArray, n: Int, agoraMs: Long): Double? {
        filtro.aplicar(bloco, n)
        if (n >= entrada) {
            System.arraycopy(bloco, n - entrada, guardado, 0, entrada)
        } else {
            System.arraycopy(guardado, n, guardado, 0, entrada - n)
            System.arraycopy(bloco, 0, guardado, entrada - n, n)
        }
        cheio = minOf(entrada, cheio + n)
        if (cheio < entrada) return null
        val e = estimar(guardado, if (memoria) acompanhador.notaAtual(agoraMs) else -1.0)
        ultima = e
        return acompanhador.passo(e, agoraMs)
    }

    /**
     * Estimativa de uma janela (com a meia janela antes) sem passar pelo acompanhador.
     * [esperadoHz]: a nota que está soando, se houver ([Acompanhador.notaAtual]).
     */
    fun estimar(amostras: FloatArray, esperadoHz: Double = -1.0): Estimativa {
        System.arraycopy(amostras, 0, trabalho, 0, entrada)
        var media = 0.0
        for (i in 0 until entrada) media += trabalho[i]
        media /= entrada
        for (i in 0 until entrada) trabalho[i] = (trabalho[i] - media).toFloat()
        passaAlta.aplicarDoRepouso(trabalho, entrada)
        val de = entrada - janela
        var s = 0.0
        for (i in de until entrada) s += trabalho[i] * trabalho[i]
        val nivel = sqrt(s / janela).toFloat()
        if (nivel < Acompanhador.NIVEL_MINIMO) return Estimativa(-1.0, 0f, nivel)
        var f = mpm.detectar(trabalho, de, faixa.minHz, faixa.maxHz, esperadoHz = esperadoHz)
        var clareza = mpm.clareza
        if (f <= 0 && clareza >= CLAREZA_PARA_YIN) {
            // reserva: o YIN às vezes acha a nota quando o MPM ficou logo abaixo da clareza mínima (com o MPM bem
            // abaixo disso é ruído e o YIN também não acha: não gasta a conta, que agora roda ~47 vezes por segundo)
            System.arraycopy(trabalho, de, paraYin, 0, janela)
            val fy = yin.detectar(paraYin)
            if (fy > 0 && fy in faixa.minHz..faixa.maxHz) {
                f = fy
                clareza = 1f - yin.clareza
            }
        }
        return Estimativa(f, clareza, nivel)
    }

    private companion object {
        const val CLAREZA_PARA_YIN = 0.45f
    }
}
