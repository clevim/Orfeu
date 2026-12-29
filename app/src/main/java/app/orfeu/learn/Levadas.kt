package app.orfeu.learn

import kotlin.math.roundToInt

/**
 * Um golpe da mão numa fatia do compasso. [simbolo] é o desenho na tela (as setas e o "x" são desenhados de
 * verdade; o símbolo serve de reserva e para os testes), [falado] é o que o leitor de tela diz.
 */
enum class Golpe(val simbolo: String, val falado: String) {
    /** Batida para baixo (das cordas grossas para as finas). */
    BAIXO("↓", "para baixo"),
    /** Batida para cima (das finas para as grossas), mais leve. */
    CIMA("↑", "para cima"),
    /** Batida abafada: a mão desce e a palma encosta nas cordas na hora ("tchá"). */
    ABAFA("x", "abafa"),
    /** Polegar toca a corda do baixo. */
    POLEGAR("P", "polegar"),
    /** Indicador, médio e anelar puxam juntos as três cordas finas (pinça). */
    DEDOS("D", "dedos"),
    /** Nada nessa fatia (a mão passa sem tocar). */
    PAUSA("·", "espera"),
}

/**
 * Uma levada para treinar: [tempos] por compasso, cada tempo partido em [subdiv] fatias iguais,
 * e um [golpes] por fatia. [andamento] é o andamento sugerido para começar (batidas por minuto).
 */
data class Levada(
    val id: String,
    val nome: String,
    /** Uma frase curta, sem termo técnico. */
    val dica: String,
    val tempos: Int,
    val subdiv: Int,
    val golpes: List<Golpe>,
    val andamento: Int,
    /** Instrumento em que a levada é mais comum (só para mostrar): "violao", "viola", "cavaco" ou null (qualquer). */
    val instrumento: String? = null,
) {
    val fatias: Int get() = tempos * subdiv

    /** Fórmula do compasso para mostrar: "2 por 4", "3 por 4". */
    val compasso: String get() = "$tempos tempos"

    /** O desenho em texto ("↓ · ↓ ↑ · ↑ ↓ ↑"): leitor de tela, testes. */
    val desenho: String get() = golpes.joinToString(" ") { it.simbolo }

    /** O desenho em palavras, por tempo: "Tempo 1: para baixo. Tempo 2: para baixo, para cima. ..." */
    val falado: String
        get() = (0 until tempos).joinToString(" ") { t ->
            val partes = golpes.subList(t * subdiv, (t + 1) * subdiv).filter { it != Golpe.PAUSA }.map { it.falado }
            "Tempo ${t + 1}: ${if (partes.isEmpty()) "espera" else partes.joinToString(", ")}."
        }
}

private val B = Golpe.BAIXO
private val C = Golpe.CIMA
private val X = Golpe.ABAFA
private val P = Golpe.POLEGAR
private val D = Golpe.DEDOS
private val o = Golpe.PAUSA

/**
 * Levadas simples, do jeito que se ensina na roda (escritas por nós, sem copiar de método nenhum).
 * Regra da mão que balança: nas levadas batidas a mão desce nas fatias pares e sobe nas ímpares,
 * mesmo quando não toca; por isso "↓" e "x" só caem em fatia par e "↑" só em fatia ímpar.
 */
object Levadas {
    val TODAS = listOf(
        Levada("pop", "Pop (4 tempos)", "Desce, desce-sobe, sobe-desce-sobe.", 4, 2, listOf(B, o, B, C, o, C, B, C), 70),
        Levada("marcha", "Marcha / sertanejo", "Baixo e uma batida: pum-chá.", 2, 2, listOf(P, o, B, o), 80),
        Levada("toada", "Toada / moda de viola", "Polegar no baixo, depois desce e sobe.", 2, 2, listOf(P, o, B, C), 70, "viola"),
        Levada("valsa", "Valsa (3 tempos)", "Baixo, desce, desce: um-dois-três.", 3, 1, listOf(P, B, B), 80),
        Levada("guarania", "Guarânia", "Baixo, desce-sobe, desce-sobe. Devagar.", 3, 2, listOf(P, o, B, C, B, C), 60),
        Levada("baiao", "Baião", "Desce, sobe e desce, no passo do forró.", 2, 4, listOf(B, o, o, C, o, o, B, o), 70),
        Levada("samba", "Samba (cavaquinho)", "Desce-sobe sem parar, abafando no tempo.", 2, 4, listOf(X, C, B, C, X, C, B, C), 60, "cavaco"),
        Levada("bossa", "Bossa simples", "Polegar no baixo e os dedos puxam as cordas finas.", 4, 2, listOf(P, D, o, D, P, o, D, o), 60, "violao"),
    )

    fun porId(id: String?): Levada? = TODAS.firstOrNull { it.id == id }
}

/** Contas do metrônomo. */
object Andamento {
    const val MIN = 40
    const val MAX = 160
    const val PASSO = 5
    const val PADRAO = 70
    /** A voz só conta até este andamento (mais rápido, as palavras se atropelam). */
    const val MAX_VOZ = 100

    fun limitar(bpm: Int): Int = bpm.coerceIn(MIN, MAX)

    /** Um passo para cima (+1) ou para baixo (−1), sempre caindo num múltiplo de [PASSO] e dentro dos limites. */
    fun andar(bpm: Int, sentido: Int): Int {
        val base = limitar(bpm)
        val prox = if (sentido > 0) (base / PASSO + 1) * PASSO else ((base + PASSO - 1) / PASSO - 1) * PASSO
        return limitar(prox)
    }

    /** Milissegundos entre duas batidas (tempos). */
    fun intervaloMs(bpm: Int): Double = 60_000.0 / limitar(bpm)

    /** Milissegundos de uma fatia (com [subdiv] fatias por tempo). */
    fun fatiaMs(bpm: Int, subdiv: Int): Double = intervaloMs(bpm) / subdiv.coerceAtLeast(1)

    /** Quantas amostras de som cabem numa fatia, arredondado (o compasso inteiro é fatias × isto). */
    fun amostrasPorFatia(bpm: Int, subdiv: Int, taxa: Int): Int = (taxa * 60.0 / limitar(bpm) / subdiv.coerceAtLeast(1)).roundToInt()

    /** Em que fatia do compasso está o som que acabou de sair ([amostra] contada desde o começo, em laço). */
    fun fatiaNaAmostra(amostra: Long, porFatia: Int, fatias: Int): Int {
        if (porFatia <= 0 || fatias <= 0) return 0
        val dentro = Math.floorMod(amostra, porFatia.toLong() * fatias)
        return (dentro / porFatia).toInt().coerceIn(0, fatias - 1)
    }

    /** "um", "dois", ... para a voz contar os tempos. */
    val NUMEROS = listOf("um", "dois", "três", "quatro", "cinco", "seis")
}
