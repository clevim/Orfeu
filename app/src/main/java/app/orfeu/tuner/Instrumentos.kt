package app.orfeu.tuner

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Uma corda (ou um par de cordas, na viola). [midi] é a nota de referência (a que o botão
 * "Ouvir a nota" toca); [outra] é a outra corda do par quando ela é oitavada.
 */
data class Corda(val numero: String, val nome: String, val letra: String, val midi: Int, val outra: Int? = null) {
    /** Notas que essa corda (ou par) pode soar. */
    val alvos: List<Int> get() = if (outra == null) listOf(midi) else listOf(midi, outra)
}
data class Afinacao(val nome: String, val cordas: List<Corda>)
data class Instrumento(val id: String, val nome: String, val descricao: String, val emPares: Boolean, val afinacoes: List<Afinacao>)

/** Afinação [indice] do instrumento [instrumento] (índices em [INSTRUMENTOS]), sempre dentro dos limites. */
fun afinacaoDe(instrumento: Int, indice: Int): Afinacao {
    val inst = INSTRUMENTOS[instrumento.coerceIn(0, INSTRUMENTOS.size - 1)]
    return inst.afinacoes[indice.coerceIn(0, inst.afinacoes.size - 1)]
}

private fun c(n: String, nome: String, l: String, midi: Int, outra: Int? = null) = Corda(n, nome, l, midi, outra)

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
            // 5º, 4º e 3º pares são oitavados (a fina do 3º par é a nota mais aguda da viola)
            Afinacao("Cebolão em Mi", listOf(c("5ª", "Si", "B", 59, 47), c("4ª", "Mi", "E", 64, 52), c("3ª", "Sol#", "G#", 56, 68), c("2ª", "Si", "B", 59), c("1ª", "Mi", "E", 64))),
            Afinacao("Cebolão em Ré", listOf(c("5ª", "Lá", "A", 57, 45), c("4ª", "Ré", "D", 62, 50), c("3ª", "Fá#", "F#", 54, 66), c("2ª", "Lá", "A", 57), c("1ª", "Ré", "D", 62))),
            Afinacao("Rio Abaixo", listOf(c("5ª", "Sol", "G", 55, 43), c("4ª", "Ré", "D", 62, 50), c("3ª", "Sol", "G", 55, 67), c("2ª", "Si", "B", 59), c("1ª", "Ré", "D", 62))),
        ),
    ),
    Instrumento(
        "cavaco", "Cavaquinho", "4 cordas", false,
        listOf(
            Afinacao("Padrão", listOf(c("4ª", "Ré", "D", 62), c("3ª", "Sol", "G", 67), c("2ª", "Si", "B", 71), c("1ª", "Ré", "D", 74))),
            // "Natural": a 1ª corda em Mi, como as quatro cordas mais finas do violão (D-G-B-E)
            Afinacao("Natural (Ré-Sol-Si-Mi)", listOf(c("4ª", "Ré", "D", 62), c("3ª", "Sol", "G", 67), c("2ª", "Si", "B", 71), c("1ª", "Mi", "E", 76))),
        ),
    ),
)

fun frequencia(midi: Int, la: Int = 440): Double = la * 2.0.pow((midi - 69) / 12.0)

private fun centsAte(freq: Double, midi: Int, la: Int) = 1200 * log2(freq / frequencia(midi, la))

/**
 * Desvio em cents da frequência para a corda. Com [soNome] compara só o nome da nota;
 * sem ele aceita uma oitava de erro. Para escolher a corda e medir o desvio, use [avaliar].
 */
fun desvio(freq: Double, corda: Corda, la: Int, soNome: Boolean): Double {
    var melhor = Double.MAX_VALUE
    for (m in corda.alvos) {
        var cents = centsAte(freq, m, la)
        if (soNome || abs(cents) > 700) {
            cents %= 1200.0
            if (cents > 600) cents -= 1200
            if (cents < -600) cents += 1200
        }
        if (abs(cents) < abs(melhor)) melhor = cents
    }
    return melhor
}

/** Resultado de [avaliar]: qual corda está soando e quantos cents ela está fora. */
data class Avaliacao(val corda: Int, val cents: Double)

/** Quanto custa (em cents) supor que o detector leu uma oitava acima (fundamental fraca). */
const val CUSTO_OITAVA = 100.0

/** Vantagem da corda que já está escolhida, para a escolha não ficar pulando. */
const val VANTAGEM_ATUAL = 60.0

/**
 * Mede a frequência contra uma corda: tenta cada nota do par e também a hipótese de o
 * detector ter lido uma oitava acima. Devolve (cents, custo); o custo serve para comparar cordas.
 */
fun medir(freq: Double, corda: Corda, la: Int): Pair<Double, Double> {
    var cents = 0.0
    var custo = Double.MAX_VALUE
    for (m in corda.alvos) {
        val direto = centsAte(freq, m, la)
        if (abs(direto) < custo) { custo = abs(direto); cents = direto }
        val meio = centsAte(freq / 2, m, la)
        if (abs(meio) + CUSTO_OITAVA < custo) { custo = abs(meio) + CUSTO_OITAVA; cents = meio }
    }
    return cents to custo
}

/**
 * Diz qual corda está soando e o desvio dela.
 * - No modo manual, mede só a corda [atual].
 * - No automático, escolhe a corda mais perto, com vantagem para a [atual] (não pula à toa)
 *   e, em empate (cordas de mesma nota, comum na viola), prefere uma ainda não [afinadas].
 * Compara frequências de verdade, não só o nome: o Mi grave e o Mi agudo do violão são cordas diferentes.
 */
fun avaliar(freq: Double, cordas: List<Corda>, la: Int, atual: Int, automatico: Boolean, afinadas: Set<Int> = emptySet()): Avaliacao {
    val a = atual.coerceIn(0, cordas.size - 1)
    if (!automatico) return Avaliacao(a, medir(freq, cordas[a], la).first)
    var melhor = a
    var menor = Double.MAX_VALUE
    var cents = 0.0
    cordas.forEachIndexed { i, cd ->
        val (ct, custo0) = medir(freq, cd, la)
        var custo = custo0
        if (i == a) custo -= VANTAGEM_ATUAL
        if (i in afinadas) custo += 5.0
        if (custo < menor) { menor = custo; melhor = i; cents = ct }
    }
    return Avaliacao(melhor, cents)
}

fun centsTexto(c: Double): String {
    val r = c.roundToInt()
    return if (r > 0) "+$r" else "$r"
}

private val ORDINAIS = listOf("primeira", "segunda", "terceira", "quarta", "quinta", "sexta")

/** "5ª" vira "quinta", para a voz ler direito. */
fun ordinal(numero: String): String {
    val n = numero.takeWhile { it.isDigit() }.toIntOrNull() ?: return numero
    return ORDINAIS.getOrNull(n - 1) ?: numero
}

private val ORDINAIS_M = listOf("primeiro", "segundo", "terceiro", "quarto", "quinto", "sexto")

/** "3ª" vira "terceiro" (os pares da viola: "o terceiro par"). */
fun ordinalMasculino(numero: String): String {
    val n = numero.takeWhile { it.isDigit() }.toIntOrNull() ?: return numero
    return ORDINAIS_M.getOrNull(n - 1) ?: numero
}

/** Nome da nota como se fala: "Sol#" vira "Sol sustenido", "Sib" vira "Si bemol" (a voz e o leitor de tela). */
fun notaFalada(nome: String): String = nome.replace("#", " sustenido").replace(Regex("(?<=[a-zà-ú])b$"), " bemol")

/** Nome da nota para ler na tela: "Sol#" vira "Sol♯" (o "#" parecia jogo da velha). */
fun notaVisivel(nome: String): String = nome.replace('#', '♯')

/** Como a voz chama a corda: "a corda Mi" ou, na viola, "o terceiro par, Sol sustenido". */
fun cordaFalada(cd: Corda, emPares: Boolean): String =
    if (emPares) "o ${ordinalMasculino(cd.numero)} par, ${notaFalada(cd.nome)}" else "a corda ${notaFalada(cd.nome)}"

/** Frases da voz do afinador (sem "#": o motor de voz lia "cerquilha"). */
object Falas {
    fun ajustar(grave: Boolean, cd: Corda, emPares: Boolean): String =
        "${if (grave) "Aperte" else "Solte"} um pouco ${cordaFalada(cd, emPares)}."

    fun afinada(cd: Corda, emPares: Boolean): String =
        if (emPares) "${cordaFalada(cd, true).replaceFirstChar { it.uppercase() }}, afinado." else "Corda ${notaFalada(cd.nome)} afinada."

    fun proxima(cd: Corda, emPares: Boolean): String =
        if (emPares) "Agora, ${cordaFalada(cd, true)}." else "Agora, a ${ordinal(cd.numero)} corda, ${notaFalada(cd.nome)}."

    const val TUDO = "Tudo afinado. Bom som!"
}
