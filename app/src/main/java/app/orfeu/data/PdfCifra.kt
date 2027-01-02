package app.orfeu.data

import app.orfeu.music.Acordes
import app.orfeu.music.Cifra
import app.orfeu.music.TipoLinha
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Conversor de PDF de cifras para cifras do Orfeu (texto com a linha de acordes em cima da letra).
 *
 * Trabalha só com uma lista de letras com posição ([DocumentoPdf]), sem nada do Android: quem lê o PDF
 * (PDFBox no celular, a PDFBox normal nos testes) entrega as letras pelo [ColetorPdf].
 *
 * Feito para o modelo "100 cifras simplificadas para violão" (cabeçalho e rodapé repetidos, índice, título
 * grande, artista, compositor, Tom, acordes em cima da letra em fonte de largura fixa, às vezes em duas colunas,
 * desenhos de acordes ao lado ou embaixo), mas sem depender dos textos dele: o que se repete em muitas páginas
 * na mesma altura é cabeçalho ou rodapé, o título é a letra grande, o corpo é a fonte de largura fixa.
 * Um PDF de outro jeito que tenha cifra reconhecível vira uma música só.
 */

/** Uma letra do PDF. Medidas em pontos; [y] é a linha de base, contada de cima da página para baixo. */
class LetraPdf(
    val pagina: Int,
    val x: Float,
    val y: Float,
    val largura: Float,
    val tam: Float,
    val ch: Char,
    /** índice em [DocumentoPdf.fontes] */
    val fonte: Int,
    /** cor RGB (0xRRGGBB), ou -1 se não se sabe */
    val cor: Int,
)

class DocumentoPdf(val paginas: Int, val alturas: FloatArray, val fontes: List<String>, val letras: List<LetraPdf>)

/**
 * Junta as letras que o leitor de PDF vai entregando, página por página. Letra repetida no mesmo lugar
 * (o "negrito falso" de alguns PDFs, que escrevem a mesma letra duas vezes) entra uma vez só.
 */
class ColetorPdf {
    private val fontes = ArrayList<String>()
    private val indiceFonte = HashMap<String, Int>()
    private val letras = ArrayList<LetraPdf>()
    private val alturas = ArrayList<Float>()
    private var inicioPagina = 0

    val paginaAtual: Int get() = alturas.size - 1

    fun novaPagina(altura: Float) {
        alturas += altura
        inicioPagina = letras.size
    }

    /** [texto] normalmente é uma letra só; ligaduras ("fi") chegam juntas e são repartidas na largura. */
    fun letra(texto: String, x: Float, y: Float, largura: Float, tam: Float, fonte: String?, cor: Int) {
        if (alturas.isEmpty()) novaPagina(842f)
        if (texto.isEmpty() || !x.isFinite() || !y.isFinite() || tam <= 0f || !tam.isFinite()) return
        val f = indiceFonte.getOrPut(fonte.orEmpty()) { fontes += fonte.orEmpty(); fontes.size - 1 }
        val n = texto.length
        val w = (if (largura.isFinite()) largura.coerceAtLeast(0f) else 0f) / n
        for (i in 0 until n) {
            val ch = texto[i]
            if (ch.isWhitespace() || ch.isISOControl()) continue
            val xi = x + i * w
            if (repetida(ch, xi, y)) continue
            letras += LetraPdf(paginaAtual, xi, y, w, tam, ch, f, cor)
        }
    }

    private fun repetida(ch: Char, x: Float, y: Float): Boolean {
        var i = letras.size - 1
        val ate = maxOf(inicioPagina, letras.size - 8)
        while (i >= ate) {
            val l = letras[i]
            if (l.ch == ch && abs(l.x - x) < 0.6f && abs(l.y - y) < 0.6f) return true
            i--
        }
        return false
    }

    fun documento(): DocumentoPdf = DocumentoPdf(alturas.size, alturas.toFloatArray(), fontes.toList(), letras)
}

data class CifraDoPdf(val titulo: String, val artista: String, val tom: String, val texto: String, val pagina: Int)

data class EntradaIndice(val titulo: String, val artista: String, val pagina: Int)

data class LeituraPdf(
    val musicas: List<CifraDoPdf>,
    /** falso: o PDF não tem texto (é imagem, escaneado) */
    val temTexto: Boolean,
    val indice: List<EntradaIndice> = emptyList(),
)

object PdfCifra {
    private val RE_TOM = Regex("^\\s*tom\\s*:?\\s*(\\S+)", RegexOption.IGNORE_CASE)
    private val RE_COMPOSITOR = Regex("^\\W*(compositor|compositores|composição|composicao|autor|autores|letra e música)", RegexOption.IGNORE_CASE)
    private val RE_PARENTESES = Regex("\\(.*\\)")
    private val RE_INDICE = Regex("^(.+?)\\s+-\\s+(.+?)\\s*\\.{3,}\\s*(\\d{1,4})$")
    private val RE_ESPACOS = Regex("\\s+")
    private val RE_ROMANO = Regex("^[IVX]{2,5}$")
    private val PEQUENAS = setOf(
        "a", "o", "e", "as", "os", "de", "da", "do", "das", "dos", "em", "no", "na", "nos", "nas", "por", "pra", "pro",
        "com", "um", "uma", "que", "se", "ao", "à", "é", "ou", "me", "te", "y",
    )

    /** Lê o documento. Nunca lança erro por causa do conteúdo (texto estranho só deixa de virar música). */
    fun ler(doc: DocumentoPdf): LeituraPdf {
        val letras = doc.letras
        if (letras.count { it.ch.isLetter() } < 20) return LeituraPdf(emptyList(), temTexto = false)
        val fora = cabecalhosERodapes(doc)
        val uteis = letras.filter { it !in fora }
        if (uteis.isEmpty()) return LeituraPdf(emptyList(), temTexto = true)

        val mono = fontesDeLarguraFixa(doc, uteis)
        val monoLetras = uteis.filter { it.fonte in mono }
        val modoMono = monoLetras.size >= 50
        val tamCorpo = mediana((if (modoMono) monoLetras else uteis).map { it.tam })
        val corpo: (LetraPdf) -> Boolean = if (modoMono) {
            { it.fonte in mono && it.tam in tamCorpo * 0.6f..tamCorpo * 1.6f }
        } else {
            { it.tam in tamCorpo * 0.75f..tamCorpo * 1.3f }
        }
        val letrasCorpo = uteis.filter(corpo)
        val cw = mediana(letrasCorpo.filter { it.largura > 0f }.map { it.largura }).takeIf { it > 0f } ?: (tamCorpo * 0.6f)
        val indice = lerIndice(uteis)

        val titulos = acharTitulos(uteis, tamCorpo).ifEmpty { titulosPeloTom(uteis, corpo, tamCorpo) }
        val musicas = ArrayList<CifraDoPdf>()
        for ((i, t) in titulos.withIndex()) {
            val prox = titulos.getOrNull(i + 1)
            val regiao = uteis.filter { depois(it, t.pagina, t.yFim + t.tam * 0.3f) && (prox == null || antes(it, prox.pagina, prox.yInicio - prox.tam)) }
            val musica = montarMusica(t, regiao, corpo, tamCorpo, cw, indice) ?: continue
            musicas += musica
        }
        if (musicas.isEmpty()) {
            // Sem títulos no modelo: o PDF inteiro é uma música, se tiver cifra de verdade.
            val texto = montarTexto(letrasCorpo, tamCorpo, cw)
            val (tom, semTom) = tirarTom(texto)
            if (linhasDeAcordes(semTom) >= 3) {
                val grande = uteis.filter { it.pagina == uteis.first().pagina && it.tam >= tamCorpo * 1.3f }
                val titulo = agruparLinhas(grande).firstOrNull()?.let { nomeBonito(limparTitulo(textoSimples(it))) }.orEmpty()
                musicas += CifraDoPdf(titulo, "", tom, semTom, uteis.first().pagina + 1)
            }
        }
        return LeituraPdf(musicas, temTexto = true, indice = indice)
    }

    // ------------------------------------------------------------------------------------------ cabeçalho e rodapé

    /** Linhas que se repetem em muitas páginas na mesma altura (sem contar os números) e números de página. */
    private fun cabecalhosERodapes(doc: DocumentoPdf): Set<LetraPdf> {
        val fora = HashSet<LetraPdf>()
        val porPagina = doc.letras.groupBy { it.pagina }
        class Ocorrencia(val pagina: Int, val y: Float, val letras: List<LetraPdf>)
        val porChave = HashMap<String, MutableList<Ocorrencia>>()
        for ((p, ls) in porPagina) {
            val altura = doc.alturas.getOrElse(p) { 842f }
            for (linha in agruparLinhas(ls)) {
                val txt = String(linha.map { it.ch }.toCharArray())
                if (txt.all { it.isDigit() } && txt.length <= 4) {
                    val y = linha.first().y
                    if (y < altura * 0.12f || y > altura * 0.88f) fora += linha
                    continue
                }
                val chave = txt.filter { !it.isDigit() }.lowercase()
                if (chave.length < 2) continue
                porChave.getOrPut(chave) { ArrayList() } += Ocorrencia(p, linha.first().y, linha)
            }
        }
        val minimo = maxOf(3, ceil(doc.paginas * 0.3).toInt())
        for (ocs in porChave.values) {
            if (ocs.map { it.pagina }.distinct().size < minimo) continue
            val yTipico = mediana(ocs.map { it.y })
            ocs.filter { abs(it.y - yTipico) <= 3f }.takeIf { o -> o.map { it.pagina }.distinct().size >= minimo }?.forEach { fora += it.letras }
        }
        return fora
    }

    /** Fontes em que todas as letras têm a mesma largura (Courier e parecidas): nelas está a cifra. */
    private fun fontesDeLarguraFixa(doc: DocumentoPdf, letras: List<LetraPdf>): Set<Int> {
        val out = HashSet<Int>()
        for ((f, ls) in letras.groupBy { it.fonte }) {
            val comLargura = ls.filter { it.largura > 0f && it.tam > 0f }
            if (comLargura.size < 8) continue
            if (comLargura.map { it.ch }.filter { it.isLetter() }.distinct().size < 4) continue
            val r = comLargura.map { it.largura / it.tam }.sorted()
            val med = r[r.size / 2]
            val p10 = r[(r.size * 0.1).toInt()]
            val p90 = r[((r.size - 1) * 0.9).toInt()]
            if (med > 0f && (p90 - p10) / med <= 0.06f) out += f
        }
        // Nome de fonte de largura fixa conhecido (caso as larguras venham zeradas).
        doc.fontes.forEachIndexed { i, nome ->
            val n = nome.lowercase()
            if (("courier" in n || "mono" in n || "consolas" in n) && letras.any { it.fonte == i }) out += i
        }
        return out
    }

    // ------------------------------------------------------------------------------------------ títulos

    private class Titulo(val pagina: Int, val yInicio: Float, val yFim: Float, val tam: Float, val texto: String)

    private fun acharTitulos(letras: List<LetraPdf>, tamCorpo: Float): List<Titulo> {
        val grandes = letras.filter { it.tam >= tamCorpo * 1.6f }
        val out = ArrayList<Titulo>()
        for ((p, ls) in grandes.groupBy { it.pagina }.toSortedMap()) {
            var atual: Titulo? = null
            for (linha0 in agruparLinhas(ls)) {
                val linha = daFontePrincipal(linha0)
                val texto = limparTitulo(textoSimples(linha))
                if (texto.count { it.isLetter() } < 2) continue
                val y = linha.first().y
                val tam = linha.maxOf { it.tam }
                val a = atual
                atual = if (a != null && y - a.yFim < a.tam * 1.8f) {
                    Titulo(p, a.yInicio, y, a.tam, a.texto + " " + texto)
                } else {
                    a?.let { out += it }
                    Titulo(p, y, y, tam, texto)
                }
            }
            atual?.let { out += it }
        }
        return out
    }

    /**
     * Só as letras da fonte que mais aparece na linha: setas de batida feitas com fonte de símbolos (que às vezes
     * viram letras como "â" e "ê") ficam de fora do título e do artista.
     */
    private fun daFontePrincipal(linha: List<LetraPdf>): List<LetraPdf> {
        if (linha.isEmpty()) return linha
        val principal = linha.groupingBy { it.fonte }.eachCount().maxByOrNull { it.value }?.key ?: return linha
        return linha.filter { it.fonte == principal }
    }

    /**
     * Plano B, para PDF sem título em letra grande (ou com o título em imagem): cada "Tom: X" começa uma música.
     * O título é a linha de letra maior logo acima do Tom (na mesma página, depois da música anterior).
     */
    private fun titulosPeloTom(letras: List<LetraPdf>, corpo: (LetraPdf) -> Boolean, tamCorpo: Float): List<Titulo> {
        val out = ArrayList<Titulo>()
        for ((p, ls) in letras.groupBy { it.pagina }.toSortedMap()) {
            val linhas = agruparLinhas(ls)
            var desde = -1f
            for ((i, linha) in linhas.withIndex()) {
                val m = RE_TOM.find(textoSimples(linha)) ?: continue
                if (tomDoToken(m.groupValues[1]) == null) continue
                val acima = linhas.subList(0, i).filter { l -> l.first().y > desde && l.none(corpo) && limparTitulo(textoSimples(l)).count { it.isLetter() } >= 2 }
                val tituloLinha = acima.filter { l -> !RE_COMPOSITOR.containsMatchIn(textoSimples(l)) }.maxByOrNull { l -> l.maxOf { it.tam } }
                desde = linha.first().y
                if (tituloLinha == null) continue
                val y = tituloLinha.first().y
                out += Titulo(p, y, y, tituloLinha.maxOf { it.tam }.coerceAtLeast(tamCorpo), limparTitulo(textoSimples(daFontePrincipal(tituloLinha))))
            }
        }
        return out
    }

    /** Só letras, números e pontuação comum (tira setas de batida e símbolos). */
    private fun limparTitulo(s: String): String =
        s.filter { it.isLetterOrDigit() || it == ' ' || it in "'’&-.,!?/()ºª" }.replace(RE_ESPACOS, " ").trim()

    // ------------------------------------------------------------------------------------------ música

    private fun montarMusica(
        t: Titulo, regiao: List<LetraPdf>, corpo: (LetraPdf) -> Boolean, tamCorpo: Float, cw: Float, indice: List<EntradaIndice>,
    ): CifraDoPdf? {
        val letrasCorpo = regiao.filter(corpo)
        if (letrasCorpo.isEmpty()) return null
        // Cabeçalho da música: o que não é corpo, entre o título e a primeira linha do corpo (na página do título).
        val primeiroCorpo = letrasCorpo.filter { it.pagina == t.pagina }.minOfOrNull { it.y } ?: (t.yFim + tamCorpo * 8f)
        val cabecalho = regiao.filter { it.pagina == t.pagina && !corpo(it) && it.y < primeiroCorpo - tamCorpo * 0.3f && (it.tam < t.tam * 0.9f || t.tam < tamCorpo * 1.6f) }
        var artista = ""
        var tom = ""
        for (linha in agruparLinhas(cabecalho)) {
            val txt = textoSimples(daFontePrincipal(linha)).trim()
            if (txt.count { it.isLetter() } < 2) continue
            val mTom = RE_TOM.find(txt)
            if (mTom != null) {
                tomDoToken(mTom.groupValues[1])?.let { if (tom.isEmpty()) tom = it }
                continue
            }
            if (RE_COMPOSITOR.containsMatchIn(txt)) continue
            if (artista.isEmpty()) artista = limparTitulo(txt.replace(RE_PARENTESES, " "))
        }
        val bruto = montarTexto(letrasCorpo, tamCorpo, cw)
        val (tomCorpo, texto) = tirarTom(bruto)
        if (tom.isEmpty()) tom = tomCorpo
        if (linhasDeAcordes(texto) < 1) return null
        val titulo = nomeBonito(t.texto)
        if (artista.isEmpty()) {
            val chave = Texto.normalizar(t.texto)
            artista = indice.firstOrNull { Texto.normalizar(it.titulo) == chave }?.artista.orEmpty()
        }
        return CifraDoPdf(titulo, nomeBonito(artista), tom, texto, t.pagina + 1)
    }

    private fun tomDoToken(bruto: String): String? {
        val t = Acordes.limparToken(bruto)
        return t.takeIf { Acordes.ehAcorde(it) }
    }

    /** O "Tom: Am" das primeiras linhas vira o tom da música e sai do texto. */
    private fun tirarTom(texto: String): Pair<String, String> {
        val ls = texto.lines().toMutableList()
        var tom = ""
        for (i in 0 until minOf(4, ls.size)) {
            val m = RE_TOM.find(ls[i]) ?: continue
            val t = tomDoToken(m.groupValues[1]) ?: continue
            tom = t
            ls.removeAt(i)
            break
        }
        return tom to arrumar(ls)
    }

    private fun linhasDeAcordes(texto: String): Int = texto.lines().count { Cifra.tipo(it) == TipoLinha.ACORDES }

    // ------------------------------------------------------------------------------------------ texto da cifra

    /**
     * Monta o texto do corpo: página por página, coluna por coluna (a da esquerda inteira, depois a da direita),
     * cada letra na coluna de caractere que ocupa na página, para o acorde ficar em cima da sílaba certa.
     */
    internal fun montarTexto(letras: List<LetraPdf>, tamCorpo: Float, cw: Float): String {
        val blocos = ArrayList<List<List<LetraPdf>>>()
        for ((_, ls) in letras.groupBy { it.pagina }.toSortedMap()) {
            val linhas = agruparLinhas(ls, tamCorpo * 0.35f)
            blocos += separarColunas(linhas, cw, tamCorpo, 0)
        }
        // Passo entre linhas (o mais comum): um vão bem maior é uma linha em branco entre estrofes.
        val vaos = blocos.flatMap { col -> col.zipWithNext { a, b -> b.first().y - a.first().y } }.filter { it > 0f }
        val passo = if (vaos.size >= 3) percentil(vaos, 0.35f) else tamCorpo * 1.2f
        val out = ArrayList<String>()
        for (col in blocos) {
            if (col.isEmpty()) continue
            if (out.isNotEmpty()) out += ""
            val esquerda = col.minOf { l -> l.minOf { it.x } }
            var yAntes = Float.NaN
            for (linha in col) {
                val y = linha.first().y
                if (!yAntes.isNaN() && y - yAntes > passo * 1.5f) out += ""
                yAntes = y
                out += linhaNaGrade(linha, esquerda, cw)
            }
        }
        return arrumar(out)
    }

    /** Cada letra na sua coluna de caractere (x dividido pela largura de uma letra). */
    private fun linhaNaGrade(linha: List<LetraPdf>, esquerda: Float, cw: Float): String {
        val sb = StringBuilder()
        var fimAntes = Float.NaN
        for (l in linha.sortedBy { it.x }) {
            var pos = ((l.x - esquerda) / cw).roundToInt().coerceAtLeast(0)
            val palavraNova = !fimAntes.isNaN() && l.x - fimAntes > cw * 0.5f
            if (pos < sb.length) pos = sb.length
            if (palavraNova && pos == sb.length && sb.isNotEmpty()) pos++
            while (sb.length < pos) sb.append(' ')
            sb.append(l.ch)
            fimAntes = l.x + (if (l.largura > 0f) l.largura else cw)
        }
        return sb.toString().trimEnd()
    }

    /**
     * Procura um corredor vazio de cima a baixo (duas colunas de texto). Um lado só de nomes de acorde que não
     * fica nas linhas do outro lado são os desenhos de acordes: sai. Se fica nas mesmas linhas (acorde depois do
     * fim da letra), não é coluna: continua tudo junto.
     */
    private fun separarColunas(linhas: List<List<LetraPdf>>, cw: Float, tamCorpo: Float, nivel: Int): List<List<List<LetraPdf>>> {
        if (linhas.size < 2 || nivel > 3) return listOf(linhas)
        val todas = linhas.flatten()
        val minX = todas.minOf { it.x }
        val maxX = todas.maxOf { it.x + it.largura }
        val bin = cw / 2f
        val n = ((maxX - minX) / bin).toInt() + 2
        if (n < 8 || n > 20000) return listOf(linhas)
        val ocupado = IntArray(n)
        for (l in todas) {
            val a = floor((l.x - minX) / bin).toInt().coerceIn(0, n - 1)
            val b = floor((l.x + maxOf(l.largura, cw * 0.5f) * 0.9f - minX) / bin).toInt().coerceIn(a, n - 1)
            for (k in a..b) ocupado[k]++
        }
        val minBins = ceil(2.5f * cw / bin).toInt()
        val corredores = ArrayList<Pair<Int, Int>>() // início, tamanho
        var k = 0
        while (k < n) {
            if (ocupado[k] == 0) {
                val ini = k
                while (k < n && ocupado[k] == 0) k++
                if (ini > 0 && k < n && k - ini >= minBins) corredores += ini to (k - ini)
            } else {
                k++
            }
        }
        for ((ini, tam) in corredores.sortedByDescending { it.second }) {
            val corte = minX + (ini + tam / 2f) * bin
            val esq = linhas.map { l -> l.filter { it.x < corte } }.filter { it.isNotEmpty() }
            val dir = linhas.map { l -> l.filter { it.x >= corte } }.filter { it.isNotEmpty() }
            if (esq.size < 2 || dir.size < 2) continue
            val dirSoAcordes = dir.all { soAcordes(it) }
            val esqSoAcordes = esq.all { soAcordes(it) }
            if (dirSoAcordes != esqSoAcordes) {
                val (acordes, outro) = if (dirSoAcordes) dir to esq else esq to dir
                if (naMesmaGrade(acordes, outro, tamCorpo)) continue
                return separarColunas(outro, cw, tamCorpo, nivel + 1)
            }
            if (dirSoAcordes) continue
            if (esq.size < 3 || dir.size < 3 || !alinhadaAEsquerda(dir, cw)) continue
            return separarColunas(esq, cw, tamCorpo, nivel + 1) + separarColunas(dir, cw, tamCorpo, nivel + 1)
        }
        return listOf(linhas)
    }

    private fun soAcordes(linha: List<LetraPdf>): Boolean = Cifra.tipo(textoSimples(linha)) == TipoLinha.ACORDES

    /** Quase todas as linhas de [a] estão na mesma altura de uma linha de [b], ou logo acima de uma letra de [b]. */
    private fun naMesmaGrade(a: List<List<LetraPdf>>, b: List<List<LetraPdf>>, tamCorpo: Float): Boolean {
        val ysB = b.map { it.first().y }
        val letrasB = b.filter { !soAcordes(it) }.map { it.first().y }
        val tol = tamCorpo * 0.35f
        val juntas = a.count { l ->
            val y = l.first().y
            ysB.any { abs(it - y) <= tol } || letrasB.any { it - y in tamCorpo * 0.7f..tamCorpo * 1.9f }
        }
        return juntas * 4 >= a.size * 3
    }

    /** Coluna de texto de verdade: a maioria das linhas começa na mesma margem. */
    private fun alinhadaAEsquerda(linhas: List<List<LetraPdf>>, cw: Float): Boolean {
        // Pedaços do fim de linhas compridas começam cada um num lugar; uma coluna tem uma margem (ou duas, com recuo).
        val inicios = linhas.map { l -> (l.minOf { it.x } / cw).roundToInt() }
        val maisComum = inicios.groupingBy { it }.eachCount().maxOf { it.value }
        return maisComum * 5 >= inicios.size * 2
    }

    /** Tira espaços do fim, linhas só de símbolos (setas de batida), linhas em branco repetidas e nas pontas. */
    private fun arrumar(linhas: List<String>): String {
        val out = ArrayList<String>()
        for (l0 in linhas) {
            val l = l0.trimEnd()
            if (l.isNotEmpty() && l.none { it.isLetterOrDigit() }) continue
            if (l.isEmpty() && (out.isEmpty() || out.last().isEmpty())) continue
            out += l
        }
        while (out.isNotEmpty() && out.last().isEmpty()) out.removeAt(out.size - 1)
        return out.joinToString("\n")
    }

    // ------------------------------------------------------------------------------------------ índice

    private fun lerIndice(letras: List<LetraPdf>): List<EntradaIndice> {
        val out = ArrayList<EntradaIndice>()
        for ((_, ls) in letras.groupBy { it.pagina }.toSortedMap()) {
            for (linha in agruparLinhas(ls)) {
                val m = RE_INDICE.find(textoSimples(linha).replace(RE_ESPACOS, " ").trim()) ?: continue
                val pagina = m.groupValues[3].toIntOrNull() ?: continue
                out += EntradaIndice(m.groupValues[1].trim(), m.groupValues[2].trim().trimEnd('.', ' '), pagina)
            }
        }
        return out
    }

    // ------------------------------------------------------------------------------------------ ajudantes

    private fun depois(l: LetraPdf, pagina: Int, y: Float) = l.pagina > pagina || (l.pagina == pagina && l.y > y)

    private fun antes(l: LetraPdf, pagina: Int, y: Float) = l.pagina < pagina || (l.pagina == pagina && l.y < y)

    /** Agrupa as letras em linhas pela altura (linha de base). Cada linha sai em ordem de x. */
    internal fun agruparLinhas(letras: List<LetraPdf>, tolerancia: Float = -1f): List<List<LetraPdf>> {
        if (letras.isEmpty()) return emptyList()
        val ordenadas = letras.sortedWith(compareBy({ it.y }, { it.x }))
        val out = ArrayList<List<LetraPdf>>()
        var atual = ArrayList<LetraPdf>()
        var yLinha = ordenadas.first().y
        for (l in ordenadas) {
            val tol = if (tolerancia > 0f) tolerancia else l.tam * 0.4f
            if (atual.isNotEmpty() && l.y - yLinha > tol) {
                out += atual.sortedBy { it.x }
                atual = ArrayList()
            }
            if (atual.isEmpty()) yLinha = l.y
            atual += l
        }
        if (atual.isNotEmpty()) out += atual.sortedBy { it.x }
        return out
    }

    /** Texto de uma linha em fonte qualquer: espaço onde o vão entre duas letras é grande. */
    internal fun textoSimples(linha: List<LetraPdf>): String {
        val sb = StringBuilder()
        var fim = Float.NaN
        for (l in linha.sortedBy { it.x }) {
            if (!fim.isNaN() && l.x - fim > l.tam * 0.2f) sb.append(' ')
            sb.append(l.ch)
            fim = l.x + l.largura
        }
        return sb.toString()
    }

    /** "BOATE DE PAPEL" vira "Boate de Papel" (só quando vem tudo em maiúsculas). */
    fun nomeBonito(s: String): String {
        val t = s.replace(RE_ESPACOS, " ").trim()
        if (t.none { it.isLetter() } || t.any { it.isLowerCase() && it != 'º' && it != 'ª' }) return t
        return t.split(' ').mapIndexed { i, p ->
            when {
                RE_ROMANO.matches(p) -> p
                i > 0 && p.lowercase() in PEQUENAS -> p.lowercase()
                else -> p.lowercase().replaceFirstChar { it.uppercaseChar() }
            }
        }.joinToString(" ")
    }

    private fun mediana(v: List<Float>): Float = if (v.isEmpty()) 0f else v.sorted()[v.size / 2]

    private fun percentil(v: List<Float>, p: Float): Float {
        val s = v.sorted()
        return s[((s.size - 1) * p).toInt().coerceIn(0, s.size - 1)]
    }
}
