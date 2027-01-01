package app.orfeu.music

import kotlin.math.abs

object Acordes {
    val NOTAS = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    val NOTAS_BEMOL = listOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")
    private val EQUIVALENTE = mapOf(
        "Db" to "C#", "Eb" to "D#", "Gb" to "F#", "Ab" to "G#", "Bb" to "A#", "Cb" to "B", "Fb" to "E", "E#" to "F", "B#" to "C",
    )

    /** Raiz, acidente, tipo (que pode ter "/9", "/13") e baixo opcional ("/F#"). */
    private val RE_ACORDE = Regex("^([A-G])([#b]?)((?:[^/]|/(?=[#b+-]?\\d))*)(/([A-G])([#b]?))?$")
    private val RE_SUFIXO = Regex("^(m|M|maj|min|dim|aug|sus|add|º|°|ø|\\+|-|\\d|\\(|\\)|b|#|/)*$")
    private val RE_NOTA = Regex("[A-G][#b]?")
    private val RE_REPETE = Regex("^\\(?\\s*(x\\s*\\d+|\\d+\\s*x|\\d+\\s*vezes|bis)\\s*\\)?:?$", RegexOption.IGNORE_CASE)
    private val RE_ROTULO_COLCHETE = Regex("\\[[^\\]]*\\]")
    private val RE_ROTULO_INICIO = Regex("^\\s*\\p{L}[\\p{L}\\d ºª'-]{0,24}:")
    private val RE_ESPACO = Regex("[\\s\\u00A0]+")
    private val RE_TOKEN = Regex("[^\\s\\u00A0]+")
    private val RE_SEXTA = Regex("(?<![b#\\d])6")
    private val RE_TAB = Regex("^[EADGBe]?\\|?[-0-9hpbrs/\\\\~|x()*.^ ]{6,}$")
    private val RE_SECAO = Regex("^\\[[^\\]]{1,40}\\]:?$")

    fun indice(nota: String): Int {
        val n = EQUIVALENTE[nota] ?: nota
        return NOTAS.indexOf(n)
    }

    private val EXTRAS = charArrayOf('|', '[', ']', ',', '.', ';', '*', '!', '?', '"', '\'')

    /** Tira pontuação em volta do acorde, mas mantém parênteses que fazem parte dele, como em C7(9). */
    fun limparToken(bruto: String): String {
        var t = bruto.trim(*EXTRAS)
        while (t.isNotEmpty()) {
            val abre = t.count { it == '(' }
            val fecha = t.count { it == ')' }
            t = when {
                t.length >= 2 && t.first() == '(' && t.last() == ')' && fechaNoFim(t) -> t.substring(1, t.length - 1)
                t.first() == '(' && abre > fecha -> t.substring(1)
                t.last() == ')' && fecha > abre -> t.substring(0, t.length - 1)
                else -> break
            }.trim(*EXTRAS)
        }
        return t
    }

    /** O "(" do começo só fecha no último caractere? (assim "(G)" vira "G", mas "(G)(D)" não). */
    private fun fechaNoFim(t: String): Boolean {
        var nivel = 0
        t.forEachIndexed { i, ch ->
            if (ch == '(') nivel++
            if (ch == ')') {
                nivel--
                if (nivel == 0 && i < t.length - 1) return false
            }
        }
        return nivel == 0
    }

    fun ehAcorde(tokenBruto: String): Boolean {
        val tok = limparToken(tokenBruto)
        if (tok.isEmpty() || tok.length > 14) return false
        val m = RE_ACORDE.matchEntire(tok) ?: return false
        return RE_SUFIXO.matches(m.groupValues[3])
    }

    /** Separadores ("|", "-"), repetição ("2x", "(bis)") e rótulos ("Intro:") não contam na decisão. */
    private fun ignoravel(tok: String): Boolean {
        if (tok.none { it.isLetterOrDigit() }) return true
        if (RE_REPETE.matches(tok)) return true
        if (tok.endsWith(":")) return true
        return false
    }

    private fun tokensUteis(linha: String): List<String> {
        val semRotulos = linha.replace(RE_ROTULO_COLCHETE, " ").replace(RE_ROTULO_INICIO, " ")
        return semRotulos.trim().split(RE_ESPACO).filter { it.isNotEmpty() && !ignoravel(it) }
    }

    /**
     * Linha só de acordes? Pelo menos 60% das palavras úteis precisam ser acordes.
     * Assim "A viola responde" ou "E o sol" continuam sendo letra.
     */
    fun linhaDeAcordes(linha: String): Boolean {
        val tokens = tokensUteis(linha)
        if (tokens.isEmpty()) return false
        val n = tokens.count { ehAcorde(it) }
        return n > 0 && n * 10 >= tokens.size * 6
    }

    fun linhaDeTablatura(linha: String): Boolean {
        val t = linha.trim()
        return RE_TAB.matches(t) && t.count { it == '-' } > 4
    }

    /** Linha de título de parte, como "[Refrão]" ou "[Primeira Parte]". */
    fun linhaDeSecao(linha: String): Boolean = RE_SECAO.matches(linha.trim())

    private fun moverNota(n: String, s: Int, bemol: Boolean): String {
        val i = indice(n)
        if (i < 0) return n
        val tabela = if (bemol) NOTAS_BEMOL else NOTAS
        return tabela[((i + s) % 12 + 12) % 12]
    }

    /** Transpõe um acorde em s meios-tons. bemol = escrever Bb, Eb... em vez de A#, D#... */
    fun transpor(acorde: String, s: Int, bemol: Boolean = false): String {
        if (s % 12 == 0) return acorde
        return RE_NOTA.replace(acorde) { moverNota(it.value, s, bemol) }
    }

    /** Transposição simples, palavra por palavra (a coluna dos acordes pode andar um pouco). */
    fun transporLinha(linha: String, s: Int, bemol: Boolean = false): String {
        if (s % 12 == 0) return linha
        return RE_TOKEN.replace(linha) { if (ehAcorde(it.value)) transpor(it.value, s, bemol) else it.value }
    }

    /**
     * Transposição que mantém cada acorde na mesma coluna, em cima da sílaba certa.
     * Se o acorde novo ficar mais comprido, usa os espaços seguintes (sempre sobra 1 espaço).
     * Texto entre colchetes ("[Intro]") não é mexido.
     */
    fun transporLinhaAlinhada(linha: String, s: Int, bemol: Boolean = false): String {
        if (s % 12 == 0) return linha
        val rotulos = RE_ROTULO_COLCHETE.findAll(linha).map { it.range }.toList()
        val out = StringBuilder()
        for (m in RE_TOKEN.findAll(linha)) {
            val dentroDeRotulo = rotulos.any { m.range.first in it }
            val novo = if (!dentroDeRotulo && ehAcorde(m.value)) transpor(m.value, s, bemol) else m.value
            val alvo = m.range.first
            if (out.length < alvo) repeat(alvo - out.length) { out.append(' ') } else if (out.isNotEmpty()) out.append(' ')
            out.append(novo)
        }
        return out.toString()
    }

    fun acordesDoTexto(texto: String, s: Int, bemol: Boolean = false): List<String> {
        val out = LinkedHashSet<String>()
        texto.lines().filter { linhaDeAcordes(it) }.forEach { l ->
            tokensUteis(l).forEach { t ->
                val limpo = limparToken(t)
                if (ehAcorde(limpo)) out += transpor(limpo, s, bemol)
            }
        }
        return out.toList()
    }

    /** Tom com bemóis? (Fá, Sib, Mib, Láb, Réb maiores; Rém, Solm, Dóm, Fám, Sibm, Mibm menores.) */
    fun usaBemol(tom: String): Boolean {
        val m = RE_ACORDE.matchEntire(tom.trim()) ?: return false
        val i = indice(m.groupValues[1] + m.groupValues[2])
        if (i < 0) return false
        val suf = m.groupValues[3]
        val menor = suf.startsWith("m") && !suf.startsWith("maj")
        return if (menor) i in setOf(0, 2, 3, 5, 7, 10) else i in setOf(1, 3, 5, 8, 10)
    }

    /** Ao transpor a música do tom original em s meios-tons, escrever com bemóis? */
    fun bemolPara(tomOriginal: String, s: Int): Boolean =
        tomOriginal.isNotBlank() && s % 12 != 0 && usaBemol(transpor(tomOriginal.trim(), s))

    /** Mantém a transposição entre −11 e +11 (12 meios-tons = mesmo tom). */
    fun normalizarTransposicao(s: Int): Int = s % 12

    /** "+2" vira "1 tom acima"; "−3" vira "1 tom e meio abaixo". */
    fun descreverTransposicao(s: Int): String {
        val t = normalizarTransposicao(s)
        if (t == 0) return "tom original"
        val a = abs(t)
        val tons = a / 2
        val meio = a % 2 == 1
        val palavra = if (tons == 1) "tom" else "tons"
        val quanto = when {
            tons == 0 -> "meio tom"
            meio -> "$tons $palavra e meio"
            else -> "$tons $palavra"
        }
        return quanto + if (t > 0) " acima" else " abaixo"
    }

    /** Nome do tom para exibir, ex.: "G" vira "Sol", "Am" vira "Lá menor". */
    fun nomeTom(t: String): String {
        val nomes = mapOf("C" to "Dó", "D" to "Ré", "E" to "Mi", "F" to "Fá", "G" to "Sol", "A" to "Lá", "B" to "Si")
        val m = RE_ACORDE.matchEntire(t.trim()) ?: return t
        val suf = m.groupValues[3]
        val menor = suf.startsWith("m") && !suf.startsWith("maj")
        return "${nomes[m.groupValues[1]] ?: ""}${m.groupValues[2]}${if (menor) " menor" else ""}"
    }

    /** Raiz (0 a 11), nome simplificado do tipo (ex.: "m7", "7M", "sus4"), intervalos e baixo, se houver. */
    data class Analise(val raiz: Int, val tipo: String, val intervalos: List<Int>, val baixo: Int?)

    fun analisar(acorde: String): Analise? {
        val m = RE_ACORDE.matchEntire(limparToken(acorde)) ?: return null
        val raiz = indice(m.groupValues[1] + m.groupValues[2])
        if (raiz < 0) return null
        val baixo = if (m.groupValues[5].isNotEmpty()) indice(m.groupValues[5] + m.groupValues[6]).takeIf { it >= 0 } else null
        val (tipo, iv) = tipo(m.groupValues[3])
        return Analise(raiz, tipo, iv, baixo)
    }

    fun intervalos(acorde: String): Pair<Int, List<Int>>? = analisar(acorde)?.let { it.raiz to it.intervalos }

    /** Interpreta o tipo do acorde na escrita usada no Brasil (A4 = Asus4, C7+ = C7M, Bº = diminuto). */
    private fun tipo(sufBruto: String): Pair<String, List<Int>> {
        val s = sufBruto.replace(" ", "")
        val menor = s.startsWith("m") && !s.startsWith("maj")
        val resto = when {
            s.startsWith("min") -> s.drop(3)
            menor -> s.drop(1)
            else -> s
        }
        if (s.contains("ø") || (menor && (resto.contains("b5") || resto.contains("5-") || resto.contains("-5")))) {
            return "m7(b5)" to listOf(0, 3, 6, 10)
        }
        if (s.contains("º") || s.contains("°") || s.contains("dim")) return "º" to listOf(0, 3, 6, 9)
        if (resto == "5") return "5" to listOf(0, 7)
        val setimaMaior = resto.contains("7M") || resto.contains("maj7") || resto.contains("7+") || resto.startsWith("M7")
        val setima = !setimaMaior && resto.contains("7")
        val sexta = !setimaMaior && !setima && RE_SEXTA.containsMatchIn(resto)
        val sus4 = resto.contains("sus4") || resto == "sus" || resto.startsWith("4") || resto.contains("(4") || resto.startsWith("7sus")
        val sus2 = !sus4 && (resto.contains("sus2") || resto.contains("sus9") || resto.startsWith("2"))
        val aum = resto.startsWith("+") || resto.contains("aug") || resto.contains("#5") || resto.contains("5+") || resto.contains("(+5")
        val quintaDim = !aum && (resto.contains("b5") || resto.contains("5-") || resto.contains("-5"))
        val terca = when {
            sus4 -> 5
            sus2 -> 2
            menor -> 3
            else -> 4
        }
        val quinta = when {
            aum -> 8
            quintaDim -> 6
            else -> 7
        }
        val extra = when {
            setimaMaior -> 11
            setima -> 10
            sexta -> 9
            else -> null
        }
        val nome = buildString {
            if (menor && !sus4 && !sus2) append("m")
            if (setimaMaior) append("7M") else if (setima) append("7") else if (sexta) append("6")
            if (sus4) append("sus4") else if (sus2) append("sus2")
            if (aum) append("+") else if (quintaDim) append("(b5)")
        }
        return nome to listOfNotNull(0, terca, quinta, extra)
    }
}

/** Como cada linha da cifra deve aparecer na tela. */
enum class TipoLinha { ACORDES, LETRA, TAB, SECAO, VAZIA }

data class LinhaCifra(val texto: String, val tipo: TipoLinha)

/**
 * Prepara a cifra para a tela: transpõe sem desalinhar e quebra as linhas compridas
 * levando junto o acorde e a letra de baixo, para o acorde não sair de cima da sílaba.
 */
object Cifra {
    fun limpar(texto: String): List<String> {
        val linhas = texto.replace("\r\n", "\n").replace('\r', '\n').replace('\u00A0', ' ')
            .lines().map { expandirTab(it).trimEnd() }
        val ini = linhas.indexOfFirst { it.isNotBlank() }
        if (ini < 0) return emptyList()
        val fim = linhas.indexOfLast { it.isNotBlank() }
        return linhas.subList(ini, fim + 1)
    }

    private fun expandirTab(l: String): String {
        if (!l.contains('\t')) return l
        val sb = StringBuilder()
        for (ch in l) {
            if (ch == '\t') {
                do sb.append(' ') while (sb.length % 4 != 0)
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun tipo(linha: String): TipoLinha = when {
        linha.isBlank() -> TipoLinha.VAZIA
        Acordes.linhaDeTablatura(linha) -> TipoLinha.TAB
        Acordes.linhaDeAcordes(linha) -> TipoLinha.ACORDES
        Acordes.linhaDeSecao(linha) -> TipoLinha.SECAO
        else -> TipoLinha.LETRA
    }

    /** colunas = quantos caracteres cabem na largura da tela (0 ou menos = não quebrar). */
    fun montar(texto: String, s: Int, bemol: Boolean, colunas: Int): List<LinhaCifra> {
        val col = if (colunas <= 0) Int.MAX_VALUE else colunas.coerceAtLeast(8)
        val ls = limpar(texto)
        val tipos = ls.map { tipo(it) }
        val out = mutableListOf<LinhaCifra>()
        var i = 0
        while (i < ls.size) {
            val l = ls[i]
            when (tipos[i]) {
                TipoLinha.ACORDES -> {
                    val a = semColchete(Acordes.transporLinhaAlinhada(l, s, bemol))
                    if (tipos.getOrNull(i + 1) == TipoLinha.LETRA) {
                        val (a2, l2) = tirarRecuo(a, ls[i + 1])
                        out += quebrar(a2, l2, col)
                        i++
                    } else {
                        out += quebrar(a, "", col)
                    }
                }
                TipoLinha.LETRA -> out += quebrar("", l.trimStart(), col)
                TipoLinha.TAB -> out += LinhaCifra(l, TipoLinha.TAB)
                // "[Primeira Parte]" vira "Primeira Parte" (a tela mostra em destaque)
                TipoLinha.SECAO -> out += LinhaCifra(nomeDaParte(l), TipoLinha.SECAO)
                // várias linhas vazias seguidas viram uma só
                TipoLinha.VAZIA -> if (out.isNotEmpty() && out.last().tipo != TipoLinha.VAZIA) out += LinhaCifra("", TipoLinha.VAZIA)
            }
            i++
        }
        while (out.isNotEmpty() && out.last().tipo == TipoLinha.VAZIA) out.removeAt(out.size - 1)
        return out
    }

    private val RE_PARTE_NO_INICIO = Regex("^(\\s*)\\[([^\\]]{1,40})\\]")

    /**
     * Rótulo no começo de uma linha de acordes ("Intro:", "Solo:", "Final:"): devolve o tamanho do rótulo
     * (com os dois-pontos), ou 0. A tela mostra o rótulo no estilo de título de parte e só os acordes na cor de acorde.
     */
    fun rotuloDaLinha(l: String): Int {
        val m = RE_ROTULO_LINHA.find(l) ?: return 0
        return if (Acordes.ehAcorde(m.groupValues[1])) 0 else m.range.last + 1
    }

    private val RE_ROTULO_LINHA = Regex("^\\s*(\\p{L}[\\p{L}\\d ºª'-]{0,24}):")

    /** "[Refrão]" ou "[Refrão]:" vira "Refrão". */
    fun nomeDaParte(l: String): String = l.trim().trim('[', ']', ':').trim()

    /**
     * "[Intro] G  C" vira "Intro:  G  C": mesmo tamanho (o resto da linha não sai do lugar), sem colchetes.
     */
    fun semColchete(l: String): String = RE_PARTE_NO_INICIO.replace(l) { m -> m.groupValues[1] + m.groupValues[2] + ": " }

    /**
     * Tira o recuo do começo da letra (os sites põem 2 ou mais espaços), levando os acordes junto
     * para continuarem em cima da mesma sílaba. Um acorde que estava dentro do recuo (antes da letra
     * começar) encosta na margem, na ordem.
     */
    fun tirarRecuo(acordes: String, letra: String): Pair<String, String> {
        val k = letra.length - letra.trimStart().length
        if (k == 0 || letra.isBlank()) return acordes to letra
        val sb = StringBuilder()
        Regex("\\S+").findAll(acordes).forEach { t ->
            val pos = maxOf(t.range.first - k, if (sb.isEmpty()) 0 else sb.length + 1)
            while (sb.length < pos) sb.append(' ')
            sb.append(t.value)
        }
        return sb.toString() to letra.substring(k)
    }

    /** Só a letra: tira acordes e tablaturas, mantém os títulos de parte ([Refrão]) e uma linha vazia entre estrofes. */
    fun letra(texto: String): List<LinhaCifra> {
        val out = mutableListOf<LinhaCifra>()
        for (l in limpar(texto)) {
            when (tipo(l)) {
                TipoLinha.LETRA -> out += LinhaCifra(l.trim().replace(Regex("\\s{2,}"), " "), TipoLinha.LETRA)
                TipoLinha.SECAO -> {
                    if (out.isNotEmpty() && out.last().tipo != TipoLinha.VAZIA) out += LinhaCifra("", TipoLinha.VAZIA)
                    out += LinhaCifra(l.trim().trim('[', ']', ':').trim(), TipoLinha.SECAO)
                }
                TipoLinha.VAZIA -> if (out.isNotEmpty() && out.last().tipo != TipoLinha.VAZIA) out += LinhaCifra("", TipoLinha.VAZIA)
                else -> Unit
            }
        }
        while (out.isNotEmpty() && out.last().tipo == TipoLinha.VAZIA) out.removeAt(out.size - 1)
        // Títulos de parte sem letra embaixo (ex.: [Intro], [Solo]) não interessam na letra.
        return out.filterIndexed { i, l -> l.tipo != TipoLinha.SECAO || out.getOrNull(i + 1)?.tipo == TipoLinha.LETRA }
    }

    /** Linhas de tablatura seguidas ficam num bloco só (rolam juntas para o lado). */
    fun agrupar(linhas: List<LinhaCifra>): List<List<LinhaCifra>> {
        val out = mutableListOf<MutableList<LinhaCifra>>()
        for (l in linhas) {
            if (l.tipo == TipoLinha.TAB && out.isNotEmpty() && out.last().first().tipo == TipoLinha.TAB) out.last() += l
            else out += mutableListOf(l)
        }
        return out
    }

    /** Quebra o par acorde/letra nas mesmas colunas. Qualquer um dos dois pode vir vazio. */
    fun quebrar(acordes: String, letra: String, col: Int): List<LinhaCifra> {
        val out = mutableListOf<LinhaCifra>()
        val temLetra = letra.isNotBlank()
        // Acorde órfão: a linha de acordes passa do fim da letra. A letra é completada com espaços até o fim
        // dos acordes, e o pedaço que sobra só com acordes ganha uma linha de letra vazia embaixo; assim ele
        // não fica encostado na letra da linha seguinte, como se fosse dela.
        var a = acordes
        var l = if (temLetra && acordes.length > letra.length) letra.padEnd(acordes.length) else letra
        fun emite(pa: String, pl: String) {
            if (pa.isNotBlank()) out += LinhaCifra(pa.trimEnd(), TipoLinha.ACORDES)
            if (pl.isNotBlank()) out += LinhaCifra(pl.trimEnd(), TipoLinha.LETRA)
            else if (pa.isNotBlank() && temLetra) out += LinhaCifra("", TipoLinha.LETRA)
        }
        var voltas = 0
        while (maxOf(a.length, l.length) > col && voltas++ < 500) {
            val corte = acharCorte(a, l, col)
            emite(a.take(corte), l.take(corte))
            a = a.drop(corte)
            l = l.drop(corte)
            var k = 0
            while (k < maxOf(a.length, l.length) && a.getOrElse(k) { ' ' } == ' ' && l.getOrElse(k) { ' ' } == ' ') k++
            a = a.drop(k)
            l = l.drop(k)
        }
        emite(a, l)
        return out
    }

    private fun acharCorte(a: String, l: String, col: Int): Int {
        fun acordeInteiro(c: Int) = c >= a.length || a[c] == ' ' || a[c - 1] == ' '
        fun espacoNaLetra(c: Int) = c >= l.length || l[c] == ' ' || l[c - 1] == ' '
        val minimo = maxOf(1, col / 3)
        for (c in col downTo minimo) if (acordeInteiro(c) && espacoNaLetra(c)) return c
        for (c in col downTo minimo) if (acordeInteiro(c)) return c
        return col
    }
}

/** Uma posição de acorde: casa de cada corda (-1 = não tocar), da mais grave para a mais aguda. */
data class Forma(val casas: List<Int>, val base: Int)

object Formas {
    val VIOLAO_PADRAO = listOf(40, 45, 50, 55, 59, 64)

    /** Desenhos mais usados no violão (afinação padrão), pelo nome simplificado do acorde. */
    private val abertasViolao = mapOf(
        "C" to listOf(-1, 3, 2, 0, 1, 0), "D" to listOf(-1, -1, 0, 2, 3, 2), "E" to listOf(0, 2, 2, 1, 0, 0),
        "F" to listOf(1, 3, 3, 2, 1, 1), "G" to listOf(3, 2, 0, 0, 0, 3), "A" to listOf(-1, 0, 2, 2, 2, 0),
        "B" to listOf(-1, 2, 4, 4, 4, 2),
        "Am" to listOf(-1, 0, 2, 2, 1, 0), "Bm" to listOf(-1, 2, 4, 4, 3, 2), "Cm" to listOf(-1, 3, 5, 5, 4, 3),
        "Dm" to listOf(-1, -1, 0, 2, 3, 1), "Em" to listOf(0, 2, 2, 0, 0, 0), "Fm" to listOf(1, 3, 3, 1, 1, 1),
        "Gm" to listOf(3, 5, 5, 3, 3, 3), "F#m" to listOf(2, 4, 4, 2, 2, 2), "C#m" to listOf(-1, 4, 6, 6, 5, 4),
        "A7" to listOf(-1, 0, 2, 0, 2, 0), "B7" to listOf(-1, 2, 1, 2, 0, 2), "C7" to listOf(-1, 3, 2, 3, 1, 0),
        "D7" to listOf(-1, -1, 0, 2, 1, 2), "E7" to listOf(0, 2, 0, 1, 0, 0), "F7" to listOf(1, 3, 1, 2, 1, 1),
        "G7" to listOf(3, 2, 0, 0, 0, 1),
        "Am7" to listOf(-1, 0, 2, 0, 1, 0), "Bm7" to listOf(-1, 2, 0, 2, 0, 2), "Dm7" to listOf(-1, -1, 0, 2, 1, 1),
        "Em7" to listOf(0, 2, 0, 0, 0, 0), "F#m7" to listOf(2, 4, 2, 2, 2, 2),
        "C7M" to listOf(-1, 3, 2, 0, 0, 0), "D7M" to listOf(-1, -1, 0, 2, 2, 2), "E7M" to listOf(0, 2, 1, 1, 0, 0),
        "F7M" to listOf(-1, -1, 3, 2, 1, 0), "G7M" to listOf(3, 2, 0, 0, 0, 2), "A7M" to listOf(-1, 0, 2, 1, 2, 0),
        "Asus4" to listOf(-1, 0, 2, 2, 3, 0), "Dsus4" to listOf(-1, -1, 0, 2, 3, 3), "Esus4" to listOf(0, 2, 2, 2, 0, 0),
        "Asus2" to listOf(-1, 0, 2, 2, 0, 0), "Dsus2" to listOf(-1, -1, 0, 2, 3, 0),
        "A7sus4" to listOf(-1, 0, 2, 0, 3, 0), "E7sus4" to listOf(0, 2, 0, 2, 0, 0),
        "A6" to listOf(-1, 0, 2, 2, 2, 2), "C6" to listOf(-1, 3, 2, 2, 1, 0), "D6" to listOf(-1, -1, 0, 2, 0, 2),
        "E6" to listOf(0, 2, 2, 1, 2, 0), "G6" to listOf(3, 2, 0, 0, 0, 0),
    )

    /**
     * Desenhos mais usados no ukulele (cordas Sol-Dó-Mi-Lá, da 4ª para a 1ª, como nos métodos e no chords-db),
     * pelo nome simplificado do acorde. Servem para o Sol agudo e para o Sol grave (Low G): as notas são as mesmas.
     * Conferidos com o chords-db (MIT, lib/ukulele.json) e com os quadros de acordes mais comuns; onde o banco dá
     * uma posição alta ou esticada, fica a de quem começa (Lá♭ 5343, Dó♯m 1104, Ré7 2223).
     */
    private val abertasUkulele = mapOf(
        "C" to listOf(0, 0, 0, 3), "C#" to listOf(1, 1, 1, 4), "D" to listOf(2, 2, 2, 0), "D#" to listOf(0, 3, 3, 1),
        "E" to listOf(1, 4, 0, 2), "F" to listOf(2, 0, 1, 0), "F#" to listOf(3, 1, 2, 1), "G" to listOf(0, 2, 3, 2),
        "G#" to listOf(5, 3, 4, 3), "A" to listOf(2, 1, 0, 0), "A#" to listOf(3, 2, 1, 1), "B" to listOf(4, 3, 2, 2),
        "Cm" to listOf(0, 3, 3, 3), "C#m" to listOf(1, 1, 0, 4), "Dm" to listOf(2, 2, 1, 0), "D#m" to listOf(3, 3, 2, 1),
        "Em" to listOf(0, 4, 3, 2), "Fm" to listOf(1, 0, 1, 3), "F#m" to listOf(2, 1, 2, 0), "Gm" to listOf(0, 2, 3, 1),
        "G#m" to listOf(4, 3, 4, 2), "Am" to listOf(2, 0, 0, 0), "A#m" to listOf(3, 1, 1, 1), "Bm" to listOf(4, 2, 2, 2),
        "C7" to listOf(0, 0, 0, 1), "C#7" to listOf(1, 1, 1, 2), "D7" to listOf(2, 2, 2, 3), "D#7" to listOf(3, 3, 3, 4),
        "E7" to listOf(1, 2, 0, 2), "F7" to listOf(2, 3, 1, 3), "F#7" to listOf(3, 4, 2, 4), "G7" to listOf(0, 2, 1, 2),
        "G#7" to listOf(1, 3, 2, 3), "A7" to listOf(0, 1, 0, 0), "A#7" to listOf(1, 2, 1, 1), "B7" to listOf(2, 3, 2, 2),
        "Cm7" to listOf(3, 3, 3, 3), "C#m7" to listOf(1, 1, 0, 2), "Dm7" to listOf(2, 2, 1, 3), "D#m7" to listOf(3, 3, 2, 4),
        "Em7" to listOf(0, 2, 0, 2), "Fm7" to listOf(1, 3, 1, 3), "F#m7" to listOf(2, 4, 2, 4), "Gm7" to listOf(0, 2, 1, 1),
        "G#m7" to listOf(1, 3, 2, 2), "Am7" to listOf(0, 0, 0, 0), "A#m7" to listOf(1, 1, 1, 1), "Bm7" to listOf(2, 2, 2, 2),
        "C7M" to listOf(0, 0, 0, 2), "D7M" to listOf(2, 2, 2, 4), "E7M" to listOf(1, 3, 0, 2), "F7M" to listOf(2, 4, 1, 3),
        "G7M" to listOf(0, 2, 2, 2), "A7M" to listOf(1, 1, 0, 0), "A#7M" to listOf(3, 2, 1, 0), "B7M" to listOf(4, 3, 2, 1),
        "Csus4" to listOf(0, 0, 1, 3), "Dsus4" to listOf(0, 2, 3, 0), "Fsus4" to listOf(3, 0, 1, 1), "Gsus4" to listOf(0, 2, 3, 3),
        "Asus4" to listOf(2, 2, 0, 0), "Csus2" to listOf(0, 2, 3, 3), "Gsus2" to listOf(0, 2, 3, 0), "Asus2" to listOf(2, 4, 5, 2),
        "C6" to listOf(0, 0, 0, 0), "D6" to listOf(2, 2, 2, 2), "F6" to listOf(2, 2, 1, 3), "G6" to listOf(0, 2, 0, 2),
        "A6" to listOf(2, 4, 2, 4), "E6" to listOf(1, 1, 0, 2),
    )

    /** Afinações em que os desenhos de [abertasUkulele] valem: Sol agudo e Sol grave (mesmas notas, G-C-E-A). */
    private fun eUkulele(afinacao: List<Int>) = afinacao.size == 4 && afinacao.map { Math.floorMod(it, 12) } == listOf(7, 0, 4, 9)

    private val cache = HashMap<String, Forma?>()

    /** afinacao: notas MIDI das cordas, da mais grave para a mais aguda. */
    fun forma(acorde: String, instrumento: String, afinacao: List<Int>): Forma? {
        val chave = "$instrumento|$acorde|${afinacao.joinToString()}"
        if (cache.containsKey(chave)) return cache[chave]
        val f = montar(acorde, instrumento, afinacao)
        cache[chave] = f
        return f
    }

    private fun montar(acorde: String, instrumento: String, afinacao: List<Int>): Forma? {
        val a = Acordes.analisar(acorde) ?: return null
        val violao = instrumento == "violao"
        val ukulele = instrumento == "ukulele"
        // No ukulele o baixo não muda o desenho (a 4ª corda é aguda): D/F# vira o desenho do Ré.
        if (ukulele && eUkulele(afinacao)) abertasUkulele[Acordes.NOTAS[a.raiz] + a.tipo]?.let { return Forma(it, 1) }
        // No violão o baixo (D/F#) muda o desenho; na viola e no cavaquinho mostramos o acorde sem ele.
        val baixo = if (violao) a.baixo?.takeIf { it != a.raiz } else null
        val padrao = violao && afinacao == VIOLAO_PADRAO
        if (padrao && baixo == null) {
            abertasViolao[Acordes.NOTAS[a.raiz] + a.tipo]?.let { return Forma(it, 1) }
            // desenhos do chords-db (MIT), já conferidos contra a análise do app; faltando, segue o cálculo
            DesenhosViolao.melhor(acorde)?.let { return it }
            pestana(a.raiz, a.tipo)?.let { return it }
        }
        // Acorde com baixo (E/G#, D/F#): o banco primeiro (posições conferidas e da mais fácil para a mais
        // difícil); o cálculo achava desenhos esquisitos para alguns deles.
        // Fica o mais fácil dos dois (empate: o do banco).
        val calculada = calcular(a.raiz, a.intervalos, baixo, violao, afinacao, viola = instrumento == "viola", semBaixo = ukulele)
        if (padrao && baixo != null) {
            val doBanco = DesenhosViolao.melhor(acorde)
            if (doBanco != null && (calculada == null ||
                    DesenhosViolao.pontos(doBanco.casas, a.raiz) <= DesenhosViolao.pontos(calculada.casas, a.raiz))) return doBanco
        }
        return calculada
            ?: (if (baixo != null) calcular(a.raiz, a.intervalos, null, violao, afinacao, viola = instrumento == "viola", semBaixo = ukulele) else null)
            // Ukulele sem desenho com as 4 cordas (o Si♭5, de duas notas, não cabe na mão): deixa a 4ª corda sem tocar,
            // como nos quadros de ukulele (3x11 e parecidos).
            ?: if (ukulele) calcular(a.raiz, a.intervalos, null, false, afinacao, viola = true, semBaixo = true) else null
    }

    /** Esquece os desenhos já montados (quando o banco de desenhos acaba de ser carregado). */
    fun esquecerCache() {
        synchronized(cache) { cache.clear() }
    }

    /** Desenhos com pestana que andam pelo braço: formato de Mi (raiz na 6ª corda) e de Lá (raiz na 5ª). */
    private val moldeMi = mapOf(
        "" to listOf(0, 2, 2, 1, 0, 0), "m" to listOf(0, 2, 2, 0, 0, 0),
        "7" to listOf(0, 2, 0, 1, 0, 0), "m7" to listOf(0, 2, 0, 0, 0, 0),
    )
    private val moldeLa = mapOf(
        "" to listOf(-1, 0, 2, 2, 2, 0), "m" to listOf(-1, 0, 2, 2, 1, 0),
        "7" to listOf(-1, 0, 2, 0, 2, 0), "m7" to listOf(-1, 0, 2, 0, 1, 0), "7M" to listOf(-1, 0, 2, 1, 2, 0),
    )

    private fun pestana(raiz: Int, tipo: String): Forma? {
        val opcoes = listOfNotNull(
            moldeMi[tipo]?.let { it to ((raiz - 4) % 12 + 12) % 12 },
            moldeLa[tipo]?.let { it to ((raiz - 9) % 12 + 12) % 12 },
        ).filter { it.second >= 1 }
        val (molde, casa) = opcoes.minByOrNull { it.second } ?: return null
        val casas = molde.map { if (it < 0) -1 else it + casa }
        return Forma(casas, if ((casas.maxOrNull() ?: 0) <= 4) 1 else casa)
    }

    /** Quantos dedos o desenho pede e se usa pestana (um dedo deitado nas cordas de cima). */
    fun dedos(casas: List<Int>): Pair<Int, Boolean> {
        val presas = casas.filter { it > 0 }
        if (presas.isEmpty()) return 0 to false
        val menor = presas.min()
        val inicio = casas.indexOfFirst { it == menor }
        val pestanaOk = (inicio until casas.size).all { casas[it] >= menor }
        if (pestanaOk && presas.count { it == menor } >= 2) {
            val comPestana = 1 + presas.count { it > menor }
            if (comPestana < presas.size) return comPestana to true
        }
        return presas.size to false
    }

    /** Pena por abafar o 5º par da viola (além da de toda corda abafada): só vale quando poupa uma pestana alta. */
    private const val PENA_ABAFAR_PAR = 2

    /**
     * [viola]: na viola pode-se deixar de tocar o 5º par (o mais grave), com pena. Sem isso o Dó no
     * Cebolão em Ré e o Ré no Cebolão em Mi só tinham desenho com pestana na 10ª casa.
     * [semBaixo]: a corda da esquerda não é o baixo (ukulele, com o Sol agudo na 4ª corda): não pesa a nota dela.
     */
    private fun calcular(raiz: Int, iv: List<Int>, baixo: Int?, violao: Boolean, afinacao: List<Int>, viola: Boolean = false, semBaixo: Boolean = false): Forma? {
        val notas = iv.map { (raiz + it) % 12 }.toSet()
        val permitidas = if (baixo != null) notas + baixo else notas
        val n = afinacao.size
        if (n == 0) return null
        val quinta = (raiz + 7) % 12
        // Com 4 cordas e acorde de 4 notas, a quinta justa pode ficar de fora.
        val precisa = (if (n <= 4 && notas.size >= 4 && quinta in notas) notas - quinta else notas) + listOfNotNull(baixo)
        var melhor: List<Int>? = null
        var melhorPontos = Int.MAX_VALUE
        val escolha = IntArray(n)

        fun avaliar() {
            val tocadas = escolha.withIndex().filter { it.value >= 0 }
            if (tocadas.isEmpty() || tocadas.size < n - 2) return
            val abafadas = n - tocadas.size
            // cordas abafadas só nas mais graves, todas juntas
            if (abafadas > 0 && tocadas.first().index != abafadas) return
            val classes = tocadas.map { (afinacao[it.index] + it.value) % 12 }.toSet()
            if (!classes.containsAll(precisa)) return
            val grave = (afinacao[tocadas.first().index] + tocadas.first().value) % 12
            if (baixo != null && grave != baixo) return
            val presas = tocadas.map { it.value }.filter { it > 0 }
            val abertura = if (presas.isEmpty()) 0 else presas.max() - presas.min()
            if (abertura > 3) return
            val (qtDedos, pestana) = dedos(escolha.toList())
            if (qtDedos > 4) return
            val penalBaixo = if (semBaixo) 0 else if (baixo == null && grave != raiz) (if (violao) 6 else 2) else 0
            val penaPar = if (viola && abafadas > 0) PENA_ABAFAR_PAR else 0
            // casa alta pesa mais: para quem está começando, desenho perto da cabeça do braço é mais fácil
            val pontos = abertura * 2 + abafadas * 4 + qtDedos + (if (pestana) 2 else 0) + penalBaixo + penaPar + (presas.maxOrNull() ?: 0) * 2
            if (pontos < melhorPontos) {
                melhorPontos = pontos
                melhor = escolha.toList()
            }
        }

        for (base in 1..9) {
            val opcoes = listOf(0) + (base..base + 3)
            fun tenta(i: Int) {
                if (i == n) {
                    avaliar()
                    return
                }
                for (c in opcoes) {
                    if ((afinacao[i] + c) % 12 in permitidas) {
                        escolha[i] = c
                        tenta(i + 1)
                    }
                }
                if ((violao && i < 2) || (viola && i == 0)) {
                    escolha[i] = -1
                    tenta(i + 1)
                }
            }
            tenta(0)
        }
        val m = melhor ?: return null
        val presas = m.filter { it > 0 }
        val maior = presas.maxOrNull() ?: 0
        val base = if (maior <= 4) 1 else presas.min()
        return Forma(m, base)
    }

    fun distancia(a: Int, b: Int) = abs(a - b)
}
