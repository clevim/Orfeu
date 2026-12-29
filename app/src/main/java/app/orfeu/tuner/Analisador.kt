package app.orfeu.tuner

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow

/**
 * Filtro "1 euro" (Casiez, Roussel e Vogel, 2012): passa-baixa cujo corte sobe com a velocidade do sinal.
 * Parado (corda soando), alisa forte e o número não treme; mexendo (tarraxa girando), quase não atrasa.
 * Trabalha em cents absolutos e o tempo vem de fora, em ms.
 */
class UmEuro(private val corteMin: Double = 1.0, private val beta: Double = 0.04, private val corteDerivada: Double = 1.0) {
    private var x = Double.NaN
    private var dx = 0.0
    private var antes = 0L

    fun zerar() { x = Double.NaN; dx = 0.0 }

    fun filtrar(v: Double, agoraMs: Long): Double {
        if (x.isNaN()) { x = v; dx = 0.0; antes = agoraMs; return v }
        val dt = ((agoraMs - antes) / 1000.0).coerceAtLeast(0.005)
        antes = agoraMs
        val aD = alfa(corteDerivada, dt)
        dx = aD * ((v - x) / dt) + (1 - aD) * dx
        val a = alfa(corteMin + beta * abs(dx), dt)
        x = a * v + (1 - a) * x
        return x
    }

    private fun alfa(corte: Double, dt: Double): Double {
        val tau = 1.0 / (2 * PI * corte)
        return 1.0 / (1.0 + tau / dt)
    }
}

/**
 * O que fica entre o [Ouvido] e a tela: recebe as frequências aceitas (ou SEM_NOTA / ATAQUE / NaN) e decide
 * corda, desvio e estado. Puro (o tempo vem de fora), para o teste andar leitura a leitura igual ao app.
 */
class Analisador {
    private val historico = ArrayDeque<Double>()
    private var semNotaDesde = -1L
    private val alisador = UmEuro()
    private var dentroDesde = 0L
    private var noPonto = false
    private var candidata = -1
    private var candidataVezes = 0

    /** Desde quando o estado mostrado é o mesmo (a voz espera um tempo do mesmo lado antes de falar). */
    var estadoDesde = 0L
        private set
    /** Quando apareceu o "tudo afinado" (a festa fica um pouco na tela). */
    var tudoDesde = 0L
        private set

    fun esquecer() {
        historico.clear()
        alisador.zerar()
        semNotaDesde = -1L
        dentroDesde = 0L
        noPonto = false
        candidata = -1
        candidataVezes = 0
    }

    /** Esquece a corda candidata (o modo automático foi ligado ou desligado). */
    fun esquecerCandidata() {
        candidata = -1
        candidataVezes = 0
    }

    /**
     * Uma leitura nova. Devolve a [Leitura] nova, ou null quando a tela não muda.
     * [f]: frequência > 0, [Acompanhador.SEM_NOTA], [Acompanhador.ATAQUE] ou NaN (pausado: alto-falante tocando).
     * [firme]: a leitura veio com clareza normal; as leituras "de trilha" (a corda morrendo no meio do ruído, com
     * clareza mais baixa) movem o ponteiro mas não confirmam o "afinado" sozinhas.
     */
    fun passo(f: Double, agora: Long, atual: Leitura, cordas: List<Corda>, la: Int, auto: Boolean, firme: Boolean = true, nivel: Float = 0f): Leitura? {
        if (f.isNaN()) {
            esquecer()
            return if (atual.soando) atual.copy(soando = false) else null
        }
        // deixa a festa de "tudo afinado" na tela um pouco antes de voltar a medir
        if (atual.estado == Estado.TUDO && agora - tudoDesde < 3500) return null
        if (f == Acompanhador.ATAQUE) {
            // corda acabou de ser tocada: as leituras de antes não valem para a mediana nem para o alisamento
            // (não apaga a tela)
            historico.clear()
            alisador.zerar()
            return null
        }
        if (f <= 0) {
            // uma leitura falha no meio da nota não apaga a tela; só depois de ~0,2 s sem nota
            if (semNotaDesde < 0) semNotaDesde = agora
            if (agora - semNotaDesde < SEM_NOTA_MS) return null
            esquecer()
            val e = if (atual.estado == Estado.AFINADO || atual.estado == Estado.TUDO) atual.estado else Estado.OUVINDO
            if (e != atual.estado || atual.soando) {
                if (e != atual.estado) estadoDesde = agora
                return atual.copy(estado = e, soando = false)
            }
            return null
        }
        semNotaDesde = -1L
        historico.addLast(f)
        while (historico.size > 5) historico.removeFirst()
        // espera algumas leituras: o ataque da corda engana o detector
        if (historico.size < 3) return null
        // mediana (tira a leitura solta) e depois o alisamento (o número para de tremer sem atrasar a tarraxa)
        val mediana = historico.sorted()[historico.size / 2]
        val alisada = 440.0 * 2.0.pow(alisador.filtrar(1200 * log2(mediana / 440.0), agora) / 1200)
        if (atual.livre) return passoLivre(mediana, alisada, agora, atual, la, firme, nivel)
        var medida = alisada
        var av = avaliar(alisada, cordas, la, atual.corda, auto, atual.afinadas)
        if (av.corda != atual.corda) {
            // só troca de corda quando a mesma aparece 3 vezes seguidas
            if (av.corda == candidata) candidataVezes++ else { candidata = av.corda; candidataVezes = 1 }
            if (candidataVezes < 3) return null
            dentroDesde = 0L
            noPonto = false
            // corda nova: o alisamento recomeça nela (não arrasta o valor da corda de antes)
            alisador.zerar()
            alisador.filtrar(1200 * log2(mediana / 440.0), agora)
            av = Avaliacao(av.corda, medir(mediana, cordas[av.corda], la).first)
            medida = mediana
        }
        candidata = -1
        candidataVezes = 0

        val cents = av.cents
        var afinadas = atual.afinadas
        var festa = atual.festa
        val mesmaCorda = av.corda == atual.corda
        val estado = estadoPara(cents, mesmaCorda, atual.estado, agora, firme)
        if (confirmouAgora && av.corda !in afinadas) {
            afinadas = afinadas + av.corda
            festa++
        }
        val acabou = festa != atual.festa && afinadas.size >= cordas.size
        val fim = if (acabou) Estado.TUDO else estado
        if (fim != atual.estado) estadoDesde = agora
        if (acabou) tudoDesde = agora
        // Hz na mesma oitava do alvo (bate com os cents: o detector às vezes lê a oitava de cima de uma corda grave)
        val alvoHz = frequencia(medirAlvo(medida, cordas[av.corda], la).midi, la)
        return atual.copy(
            estado = fim, cents = cents, corda = av.corda, afinadas = afinadas, festa = festa, soando = true,
            hz = alvoHz * 2.0.pow(cents / 1200), alvoHz = alvoHz, nivel = nivel,
        )
    }

    /** A última chamada de [estadoPara] acabou de confirmar o "afinado" (esperou [ESPERA_MS] no ponto). */
    private var confirmouAgora = false

    /**
     * Grave, agudo, quase ou afinado para um desvio. Afinado só depois de [ESPERA_MS] dentro de ±5 cents com leituras
     * firmes; uma vez afinado, aguenta até ±8 cents na mesma nota (o número não pisca na beirada).
     */
    private fun estadoPara(cents: Double, mesmaNota: Boolean, antes: Estado, agora: Long, firme: Boolean): Estado {
        confirmouAgora = false
        if ((noPonto && mesmaNota && abs(cents) <= 8.0) || (antes == Estado.AFINADO && mesmaNota && abs(cents) <= 5.0)) {
            noPonto = true
            return Estado.AFINADO
        }
        if (abs(cents) <= 5.0) {
            noPonto = false
            if (dentroDesde == 0L && firme) dentroDesde = agora
            if (firme && dentroDesde != 0L && agora - dentroDesde >= ESPERA_MS) {
                noPonto = true
                confirmouAgora = true
                return Estado.AFINADO
            }
            return Estado.QUASE
        }
        noPonto = false
        dentroDesde = 0L
        return if (cents < 0) Estado.GRAVE else Estado.AGUDO
    }

    /**
     * Modo livre: a nota mais perto da escala, em qualquer oitava. Troca de nota só quando a mesma nota nova aparece
     * 3 vezes seguidas, e a nota que está valendo aguenta até ±60 cents (perto do meio do caminho entre duas notas,
     * o nome não fica pulando). Cada nota que firma no ponto conta uma "festa" (vibra e o anel verde sai).
     */
    private fun passoLivre(mediana: Double, alisada: Double, agora: Long, atual: Leitura, la: Int, firme: Boolean, nivel: Float): Leitura? {
        var (midi, cents) = notaMaisPerto(alisada, la)
        val antes = atual.notaLivre
        if (antes >= 0 && midi != antes) {
            val centsAntes = 1200 * log2(alisada / frequencia(antes, la))
            if (abs(centsAntes) <= VANTAGEM_LIVRE) {
                midi = antes
                cents = centsAntes
            } else {
                if (midi == candidata) candidataVezes++ else { candidata = midi; candidataVezes = 1 }
                if (candidataVezes < 3) return null
                dentroDesde = 0L
                noPonto = false
                alisador.zerar()
                alisador.filtrar(1200 * log2(mediana / 440.0), agora)
                val (m2, c2) = notaMaisPerto(mediana, la)
                midi = m2
                cents = c2
            }
        }
        candidata = -1
        candidataVezes = 0
        val estado = estadoPara(cents, midi == antes, atual.estado, agora, firme)
        val festa = if (confirmouAgora) atual.festa + 1 else atual.festa
        if (estado != atual.estado) estadoDesde = agora
        val alvoHz = frequencia(midi, la)
        return atual.copy(
            estado = estado, cents = cents, festa = festa, soando = true, notaLivre = midi,
            hz = alvoHz * 2.0.pow(cents / 1200), alvoHz = alvoHz, nivel = nivel,
        )
    }

    companion object {
        /** Tempo no ponto (±5 cents) até confirmar o "afinado". A tela desenha essa espera no selo do "Quase lá". */
        const val ESPERA_MS = 450L
        /** Sem nota por este tempo, a tela volta a "ouvindo". */
        const val SEM_NOTA_MS = 180L
        /** No modo livre, quantos cents a nota que está valendo aguenta antes de dar lugar à vizinha. */
        const val VANTAGEM_LIVRE = 60.0
    }
}

/**
 * Quanto falta, em três faixas: 0 = "só um pouquinho" (até 12 cents), 1 = "um pouco" (até 30), 2 = "bem" (mais).
 * Para mudar de faixa o desvio precisa passar 2 cents do limite (com o ponteiro parado perto de 12, a frase não pisca).
 */
fun faixaDoDesvio(cents: Double, anterior: Int): Int {
    val d = abs(cents)
    val nova = when {
        d <= 12.0 -> 0
        d <= 30.0 -> 1
        else -> 2
    }
    if (nova == anterior || anterior !in 0..2 || abs(nova - anterior) > 1) return nova
    val limite = if (minOf(nova, anterior) == 0) 12.0 else 30.0
    return if (abs(d - limite) < 2.0) anterior else nova
}
