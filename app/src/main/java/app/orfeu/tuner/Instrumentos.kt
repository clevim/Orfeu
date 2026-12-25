package app.orfeu.tuner

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

data class Corda(val numero: String, val nome: String, val letra: String, val midi: Int)
data class Afinacao(val nome: String, val cordas: List<Corda>)
data class Instrumento(val id: String, val nome: String, val descricao: String, val emPares: Boolean, val afinacoes: List<Afinacao>)

private fun c(n: String, nome: String, l: String, midi: Int) = Corda(n, nome, l, midi)

/** Cordas da mais grave (no braço, à esquerda) para a mais aguda. */
val INSTRUMENTOS = listOf(
    Instrumento(
        "violao", "Violão", "6 cordas", false,
        listOf(
            Afinacao("Padrão", listOf(c("6ª", "Mi", "E", 40), c("5ª", "Lá", "A", 45), c("4ª", "Ré", "D", 50), c("3ª", "Sol", "G", 55), c("2ª", "Si", "B", 59), c("1ª", "Mi", "E", 64))),
        ),
    ),
    Instrumento(
        "viola", "Viola caipira", "10 cordas em 5 pares", true,
        listOf(
            Afinacao("Cebolão em Mi", listOf(c("5ª", "Si", "B", 59), c("4ª", "Mi", "E", 64), c("3ª", "Sol#", "G#", 56), c("2ª", "Si", "B", 59), c("1ª", "Mi", "E", 64))),
            Afinacao("Cebolão em Ré", listOf(c("5ª", "Lá", "A", 57), c("4ª", "Ré", "D", 62), c("3ª", "Fá#", "F#", 54), c("2ª", "Lá", "A", 57), c("1ª", "Ré", "D", 62))),
            Afinacao("Rio Abaixo", listOf(c("5ª", "Sol", "G", 55), c("4ª", "Ré", "D", 62), c("3ª", "Sol", "G", 55), c("2ª", "Si", "B", 59), c("1ª", "Ré", "D", 62))),
        ),
    ),
    Instrumento(
        "cavaco", "Cavaquinho", "4 cordas", false,
        listOf(
            Afinacao("Padrão", listOf(c("4ª", "Ré", "D", 62), c("3ª", "Sol", "G", 67), c("2ª", "Si", "B", 71), c("1ª", "Ré", "D", 74))),
        ),
    ),
)

fun frequencia(midi: Int, la: Int = 440): Double = la * 2.0.pow((midi - 69) / 12.0)

/**
 * Desvio em cents da frequência para a corda. Na viola compara só o nome da nota
 * (as cordas do par podem estar uma oitava acima); no resto aceita uma oitava de erro.
 */
fun desvio(freq: Double, corda: Corda, la: Int, soNome: Boolean): Double {
    val alvo = frequencia(corda.midi, la)
    var cents = 1200 * log2(freq / alvo)
    if (soNome || abs(cents) > 700) {
        cents %= 1200.0
        if (cents > 600) cents -= 1200
        if (cents < -600) cents += 1200
    }
    return cents
}

fun cordaMaisProxima(freq: Double, cordas: List<Corda>, la: Int, soNome: Boolean, atual: Int): Int {
    val atualCents = abs(desvio(freq, cordas[atual], la, soNome))
    if (atualCents < 60) return atual
    var melhor = atual
    var menor = Double.MAX_VALUE
    cordas.forEachIndexed { i, cd ->
        val d = abs(1200 * log2(freq / frequencia(cd.midi, la)))
        val dd = if (soNome) { val x = d % 1200; minOf(x, 1200 - x) } else d
        if (dd < menor) { menor = dd; melhor = i }
    }
    return melhor
}

fun centsTexto(c: Double): String {
    val r = c.roundToInt()
    return if (r > 0) "+$r" else "$r"
}
