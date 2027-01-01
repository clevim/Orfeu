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
    /** Instrumento em que a levada é mais comum (só para mostrar): "violao", "viola", "cavaco", "ukulele" ou null (qualquer). */
    val instrumento: String? = null,
    /** 1 fácil, 2 médio, 3 difícil: a lista vai da mais fácil para a mais difícil. */
    val nivel: Int = 1,
    /** O que esta levada treina, em uma frase (aparece quando ela está escolhida). */
    val treino: String = "",
) {
    val fatias: Int get() = tempos * subdiv

    /** Quantos tempos tem o compasso, para mostrar: "2 tempos", "3 tempos". */
    val compasso: String get() = "$tempos tempos"

    /** O desenho em texto ("↓ · ↓ ↑ · ↑ ↓ ↑"): leitor de tela, testes. */
    val desenho: String get() = golpes.joinToString(" ") { it.simbolo }

    /** "Fácil", "Médio", "Difícil". */
    val nomeNivel: String get() = Levadas.nomeNivel(nivel)

    /**
     * Como se conta cada fatia, do jeito que o professor fala: "1 e 2 e" (duas por tempo), "1 e 2 e 3 e";
     * com quatro por tempo, só o meio ganha o "e" ("1 · e · 2 · e ·"); uma por tempo, só o número.
     */
    fun contagem(fatia: Int): String {
        val noTempo = fatia % subdiv
        return when {
            noTempo == 0 -> "${fatia / subdiv + 1}"
            subdiv == 2 -> "e"
            subdiv == 4 && noTempo == 2 -> "e"
            else -> ""
        }
    }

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
 * Levadas simples, do jeito que se ensina na roda (escritas por nós, sem copiar de método nenhum),
 * da mais fácil para a mais difícil: primeiro as de poucos golpes (pum-chá), depois as de sobe e desce,
 * e por último as que pedem a mão solta (baião, bossa, samba).
 * Regra da mão que balança: nas levadas batidas a mão desce nas fatias pares e sobe nas ímpares,
 * mesmo quando não toca; por isso "↓" e "x" só caem em fatia par e "↑" só em fatia ímpar.
 */
object Levadas {
    val TODAS = listOf(
        Levada(
            "marcha", "Marcha / sertanejo", "Baixo e uma batida: pum-chá.", 2, 2, listOf(P, o, B, o), 80, nivel = 1,
            treino = "Firma o pulso: o baixo cai sempre no 1, a batida no 2.",
        ),
        Levada(
            "valsa", "Valsa (3 tempos)", "Baixo, desce, desce: um-dois-três.", 3, 1, listOf(P, B, B), 80, nivel = 1,
            treino = "Ensina a contar até 3, com o baixo forte no 1.",
        ),
        Levada(
            "toada", "Toada / moda de viola", "Polegar no baixo, depois desce e sobe.", 2, 2, listOf(P, o, B, C), 70, "viola", nivel = 1,
            treino = "Junta o polegar com a mão que desce e sobe. Muito usada na viola.",
        ),
        Levada(
            "pop", "Pop (4 tempos)", "Desce, desce-sobe, sobe-desce-sobe.", 4, 2, listOf(B, o, B, C, o, C, B, C), 70, nivel = 2,
            treino = "A mão nunca para: desce no número e sobe no \"e\", mesmo sem tocar.",
        ),
        Levada(
            "guarania", "Guarânia", "Baixo, desce-sobe, desce-sobe. Devagar.", 3, 2, listOf(P, o, B, C, B, C), 60, nivel = 2,
            treino = "Três tempos bem devagar, com a mão macia nas cordas.",
        ),
        Levada(
            "baiao", "Baião", "Desce, sobe e desce, no passo do forró.", 2, 4, listOf(B, o, o, C, o, o, B, o), 70, nivel = 3,
            treino = "O balanço do forró: a batida cai fora do número, como a zabumba.",
        ),
        Levada(
            "bossa", "Bossa simples", "Polegar no baixo e os dedos puxam as cordas finas.", 4, 2, listOf(P, D, o, D, P, o, D, o), 60, "violao", nivel = 3,
            treino = "Separa o polegar dos dedos: o baixo marca, os dedos respondem.",
        ),
        Levada(
            "samba", "Samba (cavaquinho)", "Desce-sobe sem parar, abafando no tempo.", 2, 4, listOf(X, C, B, C, X, C, B, C), 60, "cavaco", nivel = 3,
            treino = "A mão corre o tempo todo; a palma abafa no número.",
        ),
    )

    fun porId(id: String?): Levada? = TODAS.firstOrNull { it.id == id }

    fun nomeNivel(nivel: Int): String = when {
        nivel <= 1 -> "Fácil"
        nivel == 2 -> "Médio"
        else -> "Difícil"
    }
}

/**
 * "Acelerar aos poucos": começa no andamento escolhido e sobe [PASSO] a cada [CADA] compassos, até [SOBE] a mais.
 * Assim se ganha velocidade sem perder o ritmo (o jeito de treinar dos professores: devagar e firme primeiro).
 */
object Acelerar {
    const val CADA = 4
    const val PASSO = 5
    const val SOBE = 20

    /** Meta de quem começa em [inicio]. */
    fun meta(inicio: Int): Int = Andamento.limitar(inicio + SOBE)

    /** Andamento do compasso [k] (contado do primeiro com a levada, 0, 1, 2...). */
    fun bpm(inicio: Int, k: Int): Int {
        val base = Andamento.limitar(inicio)
        if (k < 0) return base
        return minOf(meta(base), base + (k / CADA) * PASSO)
    }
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
