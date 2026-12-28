package app.orfeu.data

import app.orfeu.music.Acordes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.withPermit
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import java.io.IOException
import java.net.URI
import java.net.URLDecoder

/** Uma versão de cifra de uma música, num site. */
data class Versao(
    /** id da fonte: cifraclub, cifrascombr, ultimate, web */
    val fonte: String,
    val url: String,
    /** "Principal", "Simplificada", "Viola caipira", "Versão 2"... */
    val rotulo: String,
    /** detalhe curto: nota dos usuários, tom... */
    val detalhe: String = "",
)

/** Uma música achada na busca, com todas as versões encontradas nos sites. */
data class Achado(val titulo: String, val artista: String, val versoes: List<Versao>) {
    val chave: String get() = Fontes.chave(titulo, artista)
    val sites: List<String> get() = versoes.map { Fontes.nome(it.fonte) }.distinct()
}

/** Um site de cifras. Cada um sabe buscar e ler a própria página; o Orfeu mostra tudo no motor dele. */
interface Fonte {
    val id: String
    val nome: String
    fun eDaqui(url: String): Boolean
    suspend fun buscar(q: String): List<Achado>
    fun lerPagina(html: String, url: String): CifraBaixada
    fun endereco(url: String): String = url
    /** false para a fonte que só monta o endereço, sem ir à internet na busca. */
    val usaRede: Boolean get() = true
}

object Fontes {
    /** Ordem de preferência quando a mesma música aparece em vários sites. */
    val lista: List<Fonte> = listOf(FonteCifraClub, FonteCifrasComBr, FonteUltimateGuitar)

    fun nome(id: String): String = when (id) {
        "cifraclub" -> "Cifra Club"
        "cifrascombr" -> "Cifras.com.br"
        "ultimate" -> "Ultimate Guitar"
        "texto" -> "Colada"
        "pdf" -> "PDF"
        else -> lista.firstOrNull { it.id == id }?.nome ?: "Outro site"
    }

    fun paraUrl(url: String): Fonte? = lista.firstOrNull { it.eDaqui(url) }

    fun idDaUrl(url: String): String = paraUrl(url)?.id ?: "web"

    /** Chave para juntar a mesma música vinda de sites diferentes. */
    fun chave(titulo: String, artista: String): String {
        val t = Rede.slug(titulo.replace(Regex("\\(.*?\\)|\\[.*?]"), " "))
        return t + "|" + Rede.slug(artista)
    }

    /**
     * Procura em todos os sites ao mesmo tempo e junta as versões da mesma música.
     * Um site fora do ar não atrapalha os outros; só dá erro se nenhum respondeu por falta de internet.
     */
    suspend fun buscar(consulta: String): List<Achado> = withContext(Dispatchers.IO) {
        val q = consulta.trim()
        if (q.isEmpty()) return@withContext emptyList()
        // Link colado: abre direto, de qualquer site conhecido (ou tenta ler como página de cifra).
        achaLink(q)?.let { url ->
            val f = paraUrl(url)
            val limpo = f?.endereco(url) ?: url
            return@withContext listOf(Achado("Abrir este link", nome(f?.id ?: "web"), listOf(Versao(f?.id ?: "web", limpo, "Link colado"))))
        }
        val falhasDeRede = java.util.concurrent.atomic.AtomicInteger(0)
        val tarefas = lista.map { f -> suspend { f.buscar(q) } } + listOf(suspend { BuscaNaWeb.buscar(q) })
        // Quantas buscas vão de fato à internet (o Cifras.com.br só monta o endereço e nunca falha).
        val comRede = lista.count { it.usaRede } + 1
        val partes = supervisorScope {
            tarefas.map { t ->
                async {
                    try {
                        withTimeoutOrNull(15_000) { t() } ?: emptyList()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IOException) {
                        falhasDeRede.incrementAndGet()
                        emptyList()
                    } catch (e: Exception) {
                        emptyList()
                    }
                }
            }.awaitAll()
        }
        val juntos = juntar(partes.flatten())
        if (juntos.isEmpty() && falhasDeRede.get() >= comRede) throw IOException("sem internet")
        if (juntos.isNotEmpty()) guardarBusca(q, juntos)
        juntos
    }

    /** Últimas buscas feitas: ao voltar da página da música, a lista de resultados aparece de novo sem buscar outra vez. */
    private val buscas = object : LinkedHashMap<String, List<Achado>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Achado>>?) = size > 6
    }

    fun guardarBusca(consulta: String, achados: List<Achado>) {
        val q = consulta.trim()
        if (q.isNotEmpty()) synchronized(buscas) { buscas[q] = achados }
    }

    fun buscaGuardada(consulta: String): List<Achado>? =
        consulta.trim().takeIf { it.isNotEmpty() }?.let { q -> synchronized(buscas) { buscas[q] } }

    private val RE_URL = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

    private fun achaLink(q: String): String? {
        RE_URL.find(q)?.let { return it.value.trimEnd('.', ',', ')') }
        CifraClub.normalizarLink(q)?.let { return it }
        return null
    }

    /** Junta achados com a mesma música (mesmo título e cantor) e tira versões repetidas. */
    fun juntar(achados: List<Achado>): List<Achado> {
        val mapa = LinkedHashMap<String, Achado>()
        for (a in achados) {
            if (a.versoes.isEmpty()) continue
            // Sem cantor (vindo da busca na web): junta com a primeira de mesmo título.
            val k = if (a.artista.isBlank()) mapa.keys.firstOrNull { it.substringBefore('|') == a.chave.substringBefore('|') } ?: a.chave else a.chave
            val ja = mapa[k]
            mapa[k] = if (ja == null) a else ja.copy(
                artista = ja.artista.ifBlank { a.artista },
                versoes = (ja.versoes + a.versoes).distinctBy { limparUrl(it.url) },
            )
        }
        val ordem = lista.map { it.id } + "web"
        return mapa.values.map { a -> a.copy(versoes = a.versoes.sortedBy { v -> ordem.indexOf(v.fonte).let { if (it < 0) 99 else it } }) }
            // Músicas achadas em mais sites tendem a ser a certa: sobem, mantendo a ordem da busca no empate.
            .withIndex().sortedWith(compareByDescending<IndexedValue<Achado>> { it.value.sites.size.coerceAtMost(2) }.thenBy { it.index })
            .map { it.value }
    }

    private fun limparUrl(u: String) = u.substringBefore('#').substringBefore('?').trimEnd('/').lowercase()
        .replace("://m.", "://www.").replace("http://", "https://")

    private val _acessivel = kotlinx.coroutines.flow.MutableStateFlow<Map<String, Boolean>>(emptyMap())

    /**
     * Endereços já testados: true = a cifra abriu, false = o site não deixou ler (ou não tem cifra).
     * A busca e a página da música usam isso para pôr primeiro as versões que abrem.
     */
    val acessivel: kotlinx.coroutines.flow.StateFlow<Map<String, Boolean>> = _acessivel

    private val testes = kotlinx.coroutines.sync.Semaphore(3)

    /** Testa se a versão abre (baixando de verdade; o resultado fica guardado e a cifra também). */
    suspend fun verificar(url: String): Boolean {
        _acessivel.value[url]?.let { return it }
        val ok = testes.withPermit {
            _acessivel.value[url] ?: try {
                baixar(url)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                // sem internet não quer dizer que a versão é ruim: não marca
                return@withPermit null
            } catch (e: Exception) {
                false
            }
        } ?: return true
        _acessivel.update { it + (url to ok) }
        return ok
    }

    /** Marca o resultado de um download feito fora do teste (ex.: a pessoa abriu a versão). */
    fun marcar(url: String, ok: Boolean) {
        _acessivel.update { it + (url to ok) }
    }

    /**
     * Ordena para cima o que abre: versões testadas que abriram primeiro, depois as ainda não testadas,
     * e por último as que o site não deixou ler. Dentro de cada grupo mantém a ordem original.
     */
    fun ordenarVersoes(v: List<Versao>, estado: Map<String, Boolean>): List<Versao> =
        v.withIndex().sortedWith(compareBy<IndexedValue<Versao>> { when (estado[it.value.url]) { true -> 0; null -> 1; false -> 2 } }.thenBy { it.index }).map { it.value }

    fun ordenarAchados(a: List<Achado>, estado: Map<String, Boolean>): List<Achado> =
        a.map { it.copy(versoes = ordenarVersoes(it.versoes, estado)) }.withIndex().sortedWith(
            compareBy<IndexedValue<Achado>> { iv ->
                val ach = iv.value
                when {
                    ach.versoes.any { estado[it.url] == true } -> 0
                    ach.versoes.all { estado[it.url] == false } -> 2
                    else -> 1
                }
            }.thenBy { it.index },
        ).map { it.value }

    /** Cifras baixadas há pouco (a página da música e a tela da cifra usam a mesma, sem baixar duas vezes). */
    private val guardadas = object : LinkedHashMap<String, CifraBaixada>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CifraBaixada>?) = size > 24
    }

    /** Baixa e lê a cifra de qualquer site, sempre mostrada no motor do Orfeu. */
    suspend fun baixar(url: String): CifraBaixada = withContext(Dispatchers.IO) {
        synchronized(guardadas) { guardadas[url] }?.let { return@withContext it }
        val f = paraUrl(url)
        val endereco = enderecoParaBaixar(url)
        // Cifra Club: API do app primeiro, depois a página, depois o navegador oculto.
        val b = if (f === FonteCifraClub) {
            CifraClub.baixar(endereco)
        } else {
            val html = Rede.pagina(endereco)
            if (f != null) f.lerPagina(html, endereco) else Generica.lerPagina(html, endereco)
        }
        synchronized(guardadas) { guardadas[url] = b }
        b
    }

    /**
     * Endereço que de fato é baixado: o limpo do site e sempre com https. Link "http://" (vindo da busca
     * na web) o Android recusa (só https é permitido), e o erro aparecia como "sem internet".
     */
    fun enderecoParaBaixar(url: String): String =
        (paraUrl(url)?.endereco(url) ?: url).replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")

    fun mensagemDeErro(e: Throwable): String = when (e) {
        is ErroCifra -> e.message ?: "Não consegui ler esta cifra."
        is ErroHttp -> if (e.codigo == 404 || e.codigo == 410) {
            "Esta versão não existe mais no site. Escolha outra versão da música."
        } else if (e.codigo == 403 || e.codigo == 429) {
            "O site não deixou abrir agora. Escolha outra versão ou tente daqui a pouco."
        } else {
            "O site não respondeu direito agora. Tente de novo daqui a pouco."
        }
        is IOException -> "Sem internet agora, ou o site não respondeu. Confira a internet e tente de novo."
        else -> "Não consegui ler esta cifra. O site pode ter mudado a página; escolha outra versão."
    }

    /**
     * Outras versões que a página da música aponta: links para o mesmo caminho da música
     * terminando em .html (Cifra Club: simplificada.html, viola-caipira.html...).
     */
    fun versoesDaPagina(doc: Document, base: String, fonte: String, atual: String): List<Versao> {
        val caminhoBase = runCatching { URI(base).path }.getOrNull()?.trimEnd('/') ?: return emptyList()
        if (caminhoBase.count { it == '/' } < 2) return emptyList()
        val host = runCatching { URI(base).host }.getOrNull() ?: return emptyList()
        val vistos = mutableSetOf(limparUrl(atual))
        val out = mutableListOf<Versao>()
        if (limparUrl(base) !in vistos) {
            out += Versao(fonte, base, "Principal")
            vistos += limparUrl(base)
        }
        for (a in doc.select("a[href]")) {
            val abs = a.absUrl("href").substringBefore('#').substringBefore('?')
            val u = runCatching { URI(abs) }.getOrNull() ?: continue
            if (u.host == null || !u.host.endsWith(host.removePrefix("www."))) continue
            val p = u.path ?: continue
            if (!p.startsWith("$caminhoBase/") || !p.endsWith(".html")) continue
            val nomeArq = p.substringAfterLast('/').removeSuffix(".html")
            if (Regex("imprimir|letra|video|print|traducao|playlist|download", RegexOption.IGNORE_CASE).containsMatchIn(nomeArq)) continue
            val chave = limparUrl(abs)
            if (!vistos.add(chave)) continue
            val texto = a.text().trim().takeIf { it.length in 3..40 && !it.contains("http") }
            out += Versao(fonte, abs, texto ?: rotuloDoArquivo(nomeArq))
            if (out.size >= 8) break
        }
        return out
    }

    fun rotuloDoArquivo(nome: String): String = when {
        nome.contains("simplificada") -> "Simplificada"
        nome.contains("viola") -> "Viola caipira"
        nome.contains("cavaco") || nome.contains("cavaquinho") -> "Cavaquinho"
        nome.contains("ukulele") -> "Ukulele"
        nome.contains("teclado") -> "Teclado"
        else -> nome.replace('-', ' ').replaceFirstChar { it.uppercase() }
    }

    /** Separa "Asa Branca - Luiz Gonzaga - Cifra Club" em título e artista, tirando o nome do site. */
    fun tituloEArtista(bruto: String): Pair<String, String> {
        val lixo = Regex("cifra club|cifras|cifra|chords|acordes|tabs?\\b|ultimate guitar|ultimate-guitar|e-chords|letras|para violão|para guitarra|by\\b", RegexOption.IGNORE_CASE)
        val partes = bruto.split(Regex("\\s+[-–—|]\\s+|\\s+\\|\\s+"))
            .map { it.replace(Regex("(?i)\\b(cifra|chords|acordes)\\b"), " ").replace(Regex("\\s+"), " ").trim(' ', ':', '-') }
            .filter { it.isNotBlank() && lixo.replace(it, "").isNotBlank() && !it.contains(".com") }
        val t = partes.getOrNull(0).orEmpty().replace(Regex("\\s+(?i)(chords|cifra)$"), "").trim()
        val a = partes.getOrNull(1).orEmpty().removePrefix("by ").trim()
        return t to a
    }

    /** Texto de um elemento mantendo as quebras de linha (<br>, blocos) e os espaços da cifra. */
    fun textoComQuebras(e: Element): String {
        val sb = StringBuilder()
        fun anda(n: org.jsoup.nodes.Node) {
            when (n) {
                is TextNode -> sb.append(n.wholeText)
                is Element -> {
                    val nome = n.normalName()
                    if (nome == "br") { sb.append('\n'); return }
                    if (nome == "script" || nome == "style" || nome == "button") return
                    val bloco = nome in setOf("p", "div", "li", "h1", "h2", "h3", "h4", "pre", "section", "tr")
                    if (bloco && sb.isNotEmpty() && sb.last() != '\n') sb.append('\n')
                    n.childNodes().forEach { anda(it) }
                    if (bloco && sb.isNotEmpty() && sb.last() != '\n') sb.append('\n')
                }
            }
        }
        anda(e)
        return sb.toString()
    }

    /** Quantas linhas de acordes um texto tem (para saber se é mesmo uma cifra). */
    fun linhasDeAcorde(texto: String): Int = texto.lines().count { it.isNotBlank() && Acordes.linhaDeAcordes(it) }
}

/** Cifra Club: a maior biblioteca brasileira. Busca e leitura já existentes, mais as versões da página. */
object FonteCifraClub : Fonte {
    override val id = "cifraclub"
    override val nome = "Cifra Club"
    override fun eDaqui(url: String) = Regex("cifraclub\\.com(\\.br)?(/|$)", RegexOption.IGNORE_CASE).containsMatchIn(url)
    override fun endereco(url: String) = CifraClub.normalizarLink(url) ?: url
    override suspend fun buscar(q: String): List<Achado> = CifraClub.buscar(q).map { r ->
        Achado(r.titulo, r.artista, listOf(Versao(id, r.url, "Principal"), Versao(id, r.url + "simplificada.html", "Simplificada")))
    }
    override fun lerPagina(html: String, url: String) = CifraClub.lerPagina(html, url)
}

/** Cifras.com.br: endereço no formato /cifra/artista/musica. */
object FonteCifrasComBr : Fonte {
    override val id = "cifrascombr"
    override val nome = "Cifras.com.br"
    private const val SITE = "https://www.cifras.com.br"
    override fun eDaqui(url: String) = url.contains("cifras.com.br", ignoreCase = true)
    override val usaRede: Boolean get() = false

    override suspend fun buscar(q: String): List<Achado> {
        // O site não tem busca aberta conhecida: monta o endereço a partir de "música - cantor".
        // A busca na web completa com o resto.
        return CifraClub.palpites(q).map { p ->
            val partes = p.url.removePrefix("https://www.cifraclub.com.br/").trim('/').split('/')
            Achado(p.titulo, p.artista, listOf(Versao(id, "$SITE/cifra/${partes[0]}/${partes[1]}", "Principal")))
        }
    }

    override fun lerPagina(html: String, url: String): CifraBaixada {
        val doc = Jsoup.parse(html, url)
        val bloco = doc.selectFirst("pre") ?: doc.selectFirst("#cifra, .cifra, [class*=cifra]")
        val base = Generica.lerPagina(html, url, preferido = bloco)
        val comp = Regex("Composição de \\(?([^)\\n]+)\\)?").find(doc.text())?.groupValues?.get(1)?.trim().orEmpty()
        val partes = runCatching { URI(url).path.trim('/').split('/') }.getOrDefault(emptyList())
        val versoes = if (partes.size >= 3) {
            val (a, m) = partes[1] to partes[2]
            listOf("cifra" to "Violão", "cifra-viola" to "Viola caipira", "cifra-cavaco" to "Cavaquinho", "cifra-simplificada" to "Simplificada")
                .filter { it.first != partes[0] }
                .filter { (pre, _) -> doc.select("a[href]").any { el -> el.attr("href").contains("/$pre/$a/$m") } }
                .map { (pre, nome) -> Versao(id, "$SITE/$pre/$a/$m", nome) }
        } else emptyList()
        return base.copy(fonte = id, versoes = versoes, composicao = comp)
    }
}

/** Ultimate Guitar: a maior biblioteca do mundo, com várias versões e notas dos usuários. */
object FonteUltimateGuitar : Fonte {
    override val id = "ultimate"
    override val nome = "Ultimate Guitar"
    override fun eDaqui(url: String) = url.contains("ultimate-guitar.com", ignoreCase = true)

    /** Os dados da página vêm num JSON dentro de <div class="js-store" data-content="...">. */
    fun dados(html: String): JSONObject? {
        val doc = Jsoup.parse(html)
        val bruto = doc.selectFirst(".js-store")?.attr("data-content")?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { JSONObject(bruto) }.getOrNull()
    }

    override suspend fun buscar(q: String): List<Achado> = withContext(Dispatchers.IO) {
        val html = Rede.pagina("https://www.ultimate-guitar.com/search.php?search_type=title&value=${Rede.cod(q)}")
        lerBusca(html)
    }

    fun lerBusca(html: String): List<Achado> {
        val d = dados(html) ?: return emptyList()
        val res: JSONArray = d.optJSONObject("store")?.optJSONObject("page")?.optJSONObject("data")?.optJSONArray("results")
            ?: return emptyList()
        val out = mutableListOf<Achado>()
        for (i in 0 until res.length()) {
            val o = res.optJSONObject(i) ?: continue
            val tipo = o.optString("type")
            if (!tipo.equals("Chords", true)) continue
            val url = o.optString("tab_url")
            if (url.isEmpty()) continue
            val versao = o.optInt("version", 1)
            val nota = o.optDouble("rating", 0.0)
            val votos = o.optInt("votes", 0)
            val detalhe = buildList {
                if (nota > 0) add("★ " + String.format(java.util.Locale("pt", "BR"), "%.1f", nota))
                if (votos > 0) add("$votos votos")
                o.optString("tonality_name").takeIf { it.isNotBlank() }?.let { add("tom $it") }
            }.joinToString(" · ")
            out += Achado(
                o.optString("song_name").trim(), o.optString("artist_name").trim(),
                listOf(Versao(id, url, if (versao <= 1) "Versão 1" else "Versão $versao", detalhe)),
            )
            if (out.size >= 25) break
        }
        return out
    }

    override fun lerPagina(html: String, url: String): CifraBaixada {
        val d = dados(html)?.optJSONObject("store")?.optJSONObject("page")?.optJSONObject("data")
            ?: throw ErroCifra("O Ultimate Guitar não mostrou a cifra agora. Escolha outra versão.")
        val tab = d.optJSONObject("tab")
        val vista = d.optJSONObject("tab_view")
        val bruto = vista?.optJSONObject("wiki_tab")?.optString("content").orEmpty()
        if (bruto.isBlank()) throw ErroCifra("Esta versão do Ultimate Guitar não tem a cifra escrita. Escolha outra.")
        val texto = converter(bruto)
        val capo = vista?.optJSONObject("meta")?.optInt("capo", 0) ?: 0
        val tom = tab?.optString("tonality_name").orEmpty().ifBlank { vista?.optJSONObject("meta")?.optString("tonality").orEmpty() }
        val corpo = CifraClub.limparTexto(texto)
        val final = if (capo > 0) "Capotraste na ${capo}ª casa\n\n$corpo" else corpo
        return CifraBaixada(
            tab?.optString("song_name").orEmpty().ifBlank { "Cifra" }, tab?.optString("artist_name").orEmpty(),
            tom, final, url, id,
        )
    }

    /** "[ch]C[/ch]" vira "C"; tira [tab], [Verse] fica como título de parte. */
    fun converter(bruto: String): String = bruto
        .replace("\r\n", "\n")
        .replace(Regex("\\[/?tab]"), "")
        .replace(Regex("\\[ch](.*?)\\[/ch]"), "$1")
}

/** Leitor genérico: acha a cifra em qualquer página (o maior bloco com linhas de acordes). */
object Generica {
    fun lerPagina(html: String, url: String, preferido: Element? = null): CifraBaixada {
        val doc = Jsoup.parse(html, url)
        val candidatos = buildList {
            preferido?.let { add(it) }
            addAll(doc.select("pre"))
            addAll(doc.select("[class*=cifra], [id*=cifra], [class*=chord], [id*=chord], [class*=tab-content], article"))
        }.distinct()
        var melhor: String? = null
        var nota = 0
        for (c in candidatos) {
            val t = CifraClub.limparTexto(if (c.normalName() == "pre") c.wholeText() else Fontes.textoComQuebras(c))
            if (t.length > 20_000) continue
            val n = Fontes.linhasDeAcorde(t)
            if (n > nota) { nota = n; melhor = t }
        }
        if (melhor == null || nota < 2) throw ErroCifra("Esta página não tem uma cifra que eu consiga ler. Escolha outra versão.")
        val og = doc.selectFirst("meta[property=og:title]")?.attr("content").orEmpty()
        val (t, a) = Fontes.tituloEArtista(og.ifBlank { doc.title() })
        val titulo = doc.selectFirst("h1")?.text()?.trim()?.takeIf { it.isNotEmpty() && it.length < 80 } ?: t.ifBlank { "Cifra" }
        val artista = doc.selectFirst("h2 a, h2")?.text()?.trim()?.takeIf { it.isNotEmpty() && it.length < 60 } ?: a
        val tom = Regex("(?i)\\btom:?\\s*([A-G][#b]?m?)\\b").find(doc.text())?.groupValues?.get(1).orEmpty()
        return CifraBaixada(titulo, artista, tom, melhor, url, Fontes.idDaUrl(url))
    }
}

/**
 * Busca de cifras na web (DuckDuckGo, com o Bing como reserva): acha versões em sites que não têm busca aberta.
 * Só ficam os sites de cifra conhecidos, para não trazer página qualquer.
 */
object BuscaNaWeb {
    private val SITES = listOf("cifraclub.com.br", "cifraclub.com", "cifras.com.br", "ultimate-guitar.com", "e-chords.com", "cifrasonline.com.br")

    suspend fun buscar(q: String): List<Achado> = withContext(Dispatchers.IO) {
        val termo = "cifra $q"
        // Os dois buscadores sem internet: avisa (antes virava "nada encontrado" e nunca "sem internet").
        var semRede = 0
        suspend fun tentar(f: suspend () -> List<Pair<String, String>>): List<Pair<String, String>> = try {
            f()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            semRede++
            emptyList()
        } catch (e: Exception) {
            emptyList()
        }
        val links = tentar { duck(termo) }.ifEmpty { tentar { bing(termo) } }
        if (links.isEmpty() && semRede == 2) throw IOException("sem internet")
        links.mapNotNull { (url, titulo) -> paraAchado(url, titulo) }.take(12)
    }

    private suspend fun pedir(url: String): String = Rede.executar(
        Request.Builder().url(url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36")
            .header("Accept-Language", "pt-BR,pt;q=0.9")
            .build(),
    )

    suspend fun duck(q: String): List<Pair<String, String>> = lerDuck(pedir("https://html.duckduckgo.com/html/?q=${Rede.cod(q)}&kl=br-pt"))

    fun lerDuck(html: String): List<Pair<String, String>> {
        val doc = Jsoup.parse(html, "https://html.duckduckgo.com/")
        return doc.select("a.result__a").mapNotNull { a ->
            val href = a.attr("href")
            val real = Regex("[?&]uddg=([^&]+)").find(href)?.groupValues?.get(1)?.let { URLDecoder.decode(it, "UTF-8") }
                ?: href.takeIf { it.startsWith("http") } ?: return@mapNotNull null
            real to a.text()
        }
    }

    suspend fun bing(q: String): List<Pair<String, String>> {
        val doc = Jsoup.parse(pedir("https://www.bing.com/search?q=${Rede.cod(q)}&setlang=pt-br&cc=BR"), "https://www.bing.com/")
        return doc.select("li.b_algo h2 a[href]").map { it.absUrl("href") to it.text() }
    }

    fun paraAchado(url: String, tituloPagina: String): Achado? {
        val host = runCatching { URI(url).host }.getOrNull()?.lowercase() ?: return null
        if (SITES.none { host.endsWith(it) }) return null
        val caminho = runCatching { URI(url).path }.getOrNull().orEmpty().trim('/')
        // Só página de música (tem pelo menos artista/música no caminho).
        if (caminho.count { it == '/' } < 1) return null
        if (Regex("letra|imprimir|video|artist|playlist|search|busca").containsMatchIn(caminho.substringAfterLast('/'))) return null
        val f = Fontes.paraUrl(url)
        val fid = f?.id ?: "web"
        val (t, a) = Fontes.tituloEArtista(tituloPagina)
        if (t.isBlank()) return null
        val rot = when {
            caminho.endsWith(".html") -> Fontes.rotuloDoArquivo(caminho.substringAfterLast('/').removeSuffix(".html"))
            fid == "web" -> host.removePrefix("www.")
            else -> "Principal"
        }
        return Achado(t, a, listOf(Versao(fid, f?.endereco(url) ?: url, rot)))
    }
}
