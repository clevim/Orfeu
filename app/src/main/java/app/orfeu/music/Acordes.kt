package app.orfeu.music

import kotlin.math.abs

object Acordes {
    val NOTAS = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val BEMOL = mapOf("Db" to "C#", "Eb" to "D#", "Gb" to "F#", "Ab" to "G#", "Bb" to "A#", "Cb" to "B", "Fb" to "E")
    private val RE_ACORDE = Regex("^([A-G])([#b]?)([^/]*)(/([A-G])([#b]?))?$")
    private val RE_SUFIXO = Regex("^(m|M|maj|min|dim|aug|sus|add|º|°|\\+|-|\\d|\\(|\\)|b|#|/)*$")

    fun indice(nota: String): Int {
        val n = BEMOL[nota] ?: nota
        return NOTAS.indexOf(n)
    }

    fun ehAcorde(tokenBruto: String): Boolean {
        val tok = tokenBruto.trim('(', ')', '|', '[', ']', ',', '.')
        if (tok.isEmpty() || tok.length > 12) return false
        val m = RE_ACORDE.matchEntire(tok) ?: return false
        return RE_SUFIXO.matches(m.groupValues[3])
    }

    fun linhaDeAcordes(linha: String): Boolean {
        val tokens = linha.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return false
        val n = tokens.count { ehAcorde(it) }
        return n * 10 >= tokens.size * 6
    }

    fun linhaDeTablatura(linha: String): Boolean =
        Regex("^[EADGBe|]?\\|?[-0-9hpb/\\\\~|x ]{6,}$").matches(linha.trim()) && linha.count { it == '-' } > 4

    private fun moverNota(n: String, s: Int): String {
        val i = indice(n)
        if (i < 0) return n
        return NOTAS[((i + s) % 12 + 12) % 12]
    }

    fun transpor(acorde: String, s: Int): String {
        if (s == 0) return acorde
        return Regex("[A-G][#b]?").replace(acorde) { moverNota(it.value, s) }
    }

    fun transporLinha(linha: String, s: Int): String {
        if (s == 0) return linha
        return Regex("\\S+").replace(linha) { if (ehAcorde(it.value)) transpor(it.value, s) else it.value }
    }

    fun acordesDoTexto(texto: String, s: Int): List<String> {
        val out = LinkedHashSet<String>()
        texto.lines().filter { linhaDeAcordes(it) }.forEach { l ->
            l.trim().split(Regex("\\s+")).forEach { t ->
                val limpo = t.trim('(', ')', '|', '[', ']', ',', '.')
                if (ehAcorde(limpo)) out += transpor(limpo, s)
            }
        }
        return out.toList()
    }

    /** Nome do tom para exibir, ex.: "G" vira "Sol (G)". */
    fun nomeTom(t: String): String {
        val nomes = mapOf("C" to "Dó", "D" to "Ré", "E" to "Mi", "F" to "Fá", "G" to "Sol", "A" to "Lá", "B" to "Si")
        val m = RE_ACORDE.matchEntire(t) ?: return t
        return "${nomes[m.groupValues[1]] ?: ""}${m.groupValues[2]}${if (m.groupValues[3].startsWith("m") && !m.groupValues[3].startsWith("maj")) " menor" else ""}"
    }

    fun intervalos(acorde: String): Pair<Int, List<Int>>? {
        val m = RE_ACORDE.matchEntire(acorde) ?: return null
        val raiz = indice(m.groupValues[1] + m.groupValues[2])
        if (raiz < 0) return null
        val suf = m.groupValues[3]
        val menor = suf.startsWith("m") && !suf.startsWith("maj")
        val iv = when {
            suf.contains("dim") || suf.contains("º") || suf.contains("°") -> listOf(0, 3, 6)
            suf.contains("sus4") || suf == "sus" -> listOf(0, 5, 7)
            suf.contains("sus2") -> listOf(0, 2, 7)
            suf.contains("aug") || suf.contains("+") -> listOf(0, 4, 8)
            menor && suf.contains("7") -> listOf(0, 3, 7, 10)
            menor -> listOf(0, 3, 7)
            suf.contains("maj7") || suf.contains("7M") -> listOf(0, 4, 7, 11)
            suf.contains("7") -> listOf(0, 4, 7, 10)
            else -> listOf(0, 4, 7)
        }
        return raiz to iv
    }
}

/** Uma posição de acorde: casa de cada corda (-1 = não tocar), da mais grave para a mais aguda. */
data class Forma(val casas: List<Int>, val base: Int)

object Formas {
    private val abertasViolao = mapOf(
        "C" to listOf(-1, 3, 2, 0, 1, 0), "D" to listOf(-1, -1, 0, 2, 3, 2), "E" to listOf(0, 2, 2, 1, 0, 0),
        "G" to listOf(3, 2, 0, 0, 0, 3), "A" to listOf(-1, 0, 2, 2, 2, 0), "F" to listOf(1, 3, 3, 2, 1, 1),
        "Am" to listOf(-1, 0, 2, 2, 1, 0), "Em" to listOf(0, 2, 2, 0, 0, 0), "Dm" to listOf(-1, -1, 0, 2, 3, 1),
        "C7" to listOf(-1, 3, 2, 3, 1, 0), "D7" to listOf(-1, -1, 0, 2, 1, 2), "E7" to listOf(0, 2, 0, 1, 0, 0),
        "G7" to listOf(3, 2, 0, 0, 0, 1), "A7" to listOf(-1, 0, 2, 0, 2, 0), "B7" to listOf(-1, 2, 1, 2, 0, 2),
        "Am7" to listOf(-1, 0, 2, 0, 1, 0), "Em7" to listOf(0, 2, 0, 0, 0, 0), "Bm" to listOf(-1, 2, 4, 4, 3, 2),
        "F#m" to listOf(2, 4, 4, 2, 2, 2), "Cmaj7" to listOf(-1, 3, 2, 0, 0, 0),
    )

    private val cache = HashMap<String, Forma?>()

    /** afinacao: notas MIDI das cordas, da mais grave para a mais aguda. */
    fun forma(acorde: String, instrumento: String, afinacao: List<Int>): Forma? {
        val chave = "$instrumento|$acorde|${afinacao.joinToString()}"
        return cache.getOrPut(chave) {
            val semBaixo = acorde.substringBefore('/')
            if (instrumento == "violao") abertasViolao[semBaixo]?.let { return@getOrPut Forma(it, 1) }
            calcular(semBaixo, instrumento == "violao", afinacao)
        }
    }

    private fun calcular(acorde: String, podeAbafar: Boolean, afinacao: List<Int>): Forma? {
        val (raiz, iv) = Acordes.intervalos(acorde) ?: return null
        val notas = iv.map { (raiz + it) % 12 }.toSet()
        val n = afinacao.size
        var melhor: List<Int>? = null
        var melhorNota = Int.MAX_VALUE
        var melhorBase = 1
        for (base in 0..9) {
            val opcoes = (if (base == 0) (0..3) else (base..base + 3)).toList() + (if (base > 0) listOf(0) else emptyList())
            val escolha = IntArray(n)
            fun tenta(i: Int) {
                if (i == n) {
                    val tocadas = escolha.withIndex().filter { it.value >= 0 }
                    if (tocadas.size < n - 2) return
                    val classes = tocadas.map { (afinacao[it.index] + it.value) % 12 }.toSet()
                    val precisa = if (n <= 4 && notas.size >= 4) notas - ((raiz + 7) % 12) else notas
                    if (!classes.containsAll(precisa)) return
                    val grave = tocadas.first()
                    val baixoRaiz = (afinacao[grave.index] + grave.value) % 12 == raiz
                    val presas = tocadas.map { it.value }.filter { it > 0 }
                    val abertura = if (presas.isEmpty()) 0 else presas.max() - presas.min()
                    if (abertura > 3) return
                    val abafadas = n - tocadas.size
                    val pontos = abertura * 3 + abafadas * 4 + (if (baixoRaiz) 0 else 6) + (presas.maxOrNull() ?: 0) + (if (abafadas > 0 && escolha.indexOfFirst { it >= 0 } != abafadas) 20 else 0)
                    if (pontos < melhorNota) {
                        melhorNota = pontos
                        melhor = escolha.toList()
                        melhorBase = maxOf(1, presas.minOrNull() ?: 1)
                    }
                    return
                }
                for (c in opcoes) {
                    if ((afinacao[i] + c) % 12 in notas) { escolha[i] = c; tenta(i + 1) }
                }
                if (podeAbafar && i < 2) { escolha[i] = -1; tenta(i + 1) }
            }
            tenta(0)
            if (melhor != null && base >= 3 && melhorNota < 12) break
        }
        val m = melhor ?: return null
        val maior = m.filter { it > 0 }.maxOrNull() ?: 0
        val base = if (maior <= 4) 1 else melhorBase
        return Forma(m, base)
    }

    fun distancia(a: Int, b: Int) = abs(a - b)
}
