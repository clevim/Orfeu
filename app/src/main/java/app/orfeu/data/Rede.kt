package app.orfeu.data

import app.orfeu.music.Acordes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.io.IOException
import java.net.URLEncoder
import java.text.Normalizer
import java.util.concurrent.TimeUnit

/** O site respondeu, mas com erro (404 = página não existe, 5xx = site com problema). */
class ErroHttp(val codigo: Int) : Exception("HTTP $codigo")

/** A página abriu, mas não tem o que procurávamos (a mensagem já vem pronta para mostrar). */
class ErroCifra(mensagem: String) : Exception(mensagem)

object Rede {
    val cliente: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        // Teto para o pedido inteiro (um site que manda a página aos pinguinhos não segura a tela para sempre).
        .callTimeout(40, TimeUnit.SECONDS)
        .build()

    private const val AGENTE =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    /** Contexto do app (posto pela MainActivity), para o navegador oculto. */
    @Volatile
    var contexto: android.content.Context? = null

    /**
     * Baixa a página como texto, com os mesmos cabeçalhos de um navegador de celular
     * (sem eles alguns sites de cifra respondem 403). Sem internet: IOException. Resposta de erro: ErroHttp.
     */
    fun texto(url: String): String {
        cliente.newCall(pedidoDeNavegador(url)).execute().use { r ->
            if (!r.isSuccessful) throw ErroHttp(r.code)
            return r.body?.string() ?: ""
        }
    }

    /** O mesmo que [texto], mas que para de verdade quando a busca é cancelada ou passa do tempo. */
    suspend fun textoSuspenso(url: String): String = executar(pedidoDeNavegador(url))

    /**
     * Faz o pedido sem prender uma thread: se a corrotina for cancelada (tempo esgotado, nova busca,
     * tela fechada), o pedido é cancelado junto. Com execute(), o withTimeout só valia depois que o
     * site respondesse (até 15 s para conectar mais 25 s para ler).
     */
    suspend fun executar(req: Request, cli: OkHttpClient = cliente): String = suspendCancellableCoroutine { cont ->
        val chamada = cli.newCall(req)
        cont.invokeOnCancellation { chamada.cancel() }
        chamada.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWith(Result.failure(e))
            }

            override fun onResponse(call: Call, response: Response) {
                val r = response.use { resp ->
                    runCatching {
                        if (!resp.isSuccessful) throw ErroHttp(resp.code)
                        resp.body?.string().orEmpty()
                    }
                }
                if (cont.isActive) cont.resumeWith(r)
            }
        })
    }

    /** Cliente que não segue redirecionamento (a API do Cifra Club redireciona para página de erro). */
    private val semRedirecionar: OkHttpClient by lazy { cliente.newBuilder().followRedirects(false).followSslRedirects(false).build() }

    /**
     * Pedido a uma API que responde JSON, como o app do site faz: Accept JSON, o site como Referer
     * (sem ele alguns servidores respondem 401) e sem seguir redirecionamento (um 3xx vira [ErroHttp]).
     */
    suspend fun json(url: String, referer: String): String = executar(
        Request.Builder().url(url)
            .header("User-Agent", AGENTE)
            .header("Accept", "application/json")
            .header("Accept-Language", "pt-BR,pt;q=0.9,en-US;q=0.8,en;q=0.7")
            .header("Referer", referer)
            .build(),
        semRedirecionar,
    )

    private fun pedidoDeNavegador(url: String): Request {
        return Request.Builder().url(url)
            .header("User-Agent", AGENTE)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
            .header("Accept-Language", "pt-BR,pt;q=0.9,en-US;q=0.8,en;q=0.7")
            .header("Referer", "https://www.google.com/")
            .header("Upgrade-Insecure-Requests", "1")
            .header("Sec-Fetch-Dest", "document")
            .header("Sec-Fetch-Mode", "navigate")
            .header("Sec-Fetch-Site", "cross-site")
            .header("Sec-Fetch-User", "?1")
            .header("sec-ch-ua", "\"Chromium\";v=\"131\", \"Not_A Brand\";v=\"24\", \"Google Chrome\";v=\"131\"")
            .header("sec-ch-ua-mobile", "?1")
            .header("sec-ch-ua-platform", "\"Android\"")
            .build()
    }

    /**
     * Página de cifra: tenta o pedido direto (rápido) e, se o site recusar (403/429/503)
     * ou mandar a checagem anti-robô, abre num navegador de verdade escondido (WebView).
     */
    suspend fun pagina(url: String): String {
        val direto = try {
            textoSuspenso(url)
        } catch (e: ErroHttp) {
            if (e.codigo != 403 && e.codigo != 429 && e.codigo != 503) throw e
            null
        }
        if (direto != null && !NavegadorOculto.ehChecagem(direto)) return direto
        val ctx = contexto ?: throw ErroHttp(403)
        val html = NavegadorOculto.baixar(ctx, url)
        if (html.isNullOrBlank()) throw ErroHttp(403)
        return html
    }

    fun cod(s: String): String = URLEncoder.encode(s, "UTF-8")

    fun slug(s: String): String {
        val semAcento = Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return semAcento.replace("'", "").replace(Regex("[^a-z0-9]+"), "-").trim('-')
    }
}

data class Resultado(val titulo: String, val artista: String, val url: String)

data class CifraBaixada(
    val titulo: String,
    val artista: String,
    val tom: String,
    val texto: String,
    val url: String,
    /** id da fonte (cifraclub, cifrascombr, ultimate, web) */
    val fonte: String = "cifraclub",
    /** outras versões que a própria página aponta (simplificada, viola, cavaco...) */
    val versoes: List<Versao> = emptyList(),
    /** "Composição de ..." quando a página traz */
    val composicao: String = "",
    /** id do vídeo do YouTube que o próprio site liga à música (11 caracteres), ou "" quando não veio */
    val youtubeId: String = "",
    /** veio da cópia gravada no aparelho porque não havia internet (a tela avisa) */
    val copiaGuardada: Boolean = false,
    /** o ritmo que o Cifra Club traz junto da cifra (andamento, compasso e o desenho da batida); vazio nos outros sites */
    val ritmos: List<Ritmo> = emptyList(),
)

/**
 * Leitura da cifra direto da página do Cifra Club (não existe API oficial).
 * Uso pessoal: se o site mudar, esta parte precisa de ajuste.
 */
object CifraClub {
    private const val SITE = "https://www.cifraclub.com.br"

    /** Sugestões usadas pelo campo de busca do próprio site. Endereço não confirmado: se falhar, usamos os planos B. */
    private const val SUGESTOES = "https://solr.sscdn.co/cc/h2/?q="

    private val RE_LINK = Regex("(?:https?://)?(?:[a-z0-9-]+\\.)*cifraclub\\.com(?:\\.br)?(/\\S*)?", RegexOption.IGNORE_CASE)
    private val RE_TOM = Regex("[A-G][#b]?(?:m(?!aj))?")
    private val RE_TOM_EXATO = Regex("^[A-G][#b]?m?$")
    private val RE_YT = Regex("^[A-Za-z0-9_-]{11}$")
    private val RE_TAB_API = Regex("#t(\\d)#[\\s\\S]*?#/t\\1#")

    /** API de versão usada pelo app do Cifra Club (responde JSON; a página às vezes responde 403). */
    private const val API = "https://api.cifraclub.com.br/v3/version/"
    private const val TEMPO_API = 8_000L

    /**
     * Acha um link do Cifra Club no texto (pode vir colado no meio de uma mensagem)
     * e devolve o endereço limpo da música, ou null se não for link de música.
     */
    fun normalizarLink(texto: String): String? {
        val m = RE_LINK.find(texto.trim()) ?: return null
        val caminho = m.groupValues[1].substringBefore('#').substringBefore('?')
        val partes = caminho.split('/').filter { it.isNotEmpty() }
        if (partes.size < 2) return null
        val extra = partes.getOrNull(2)?.takeIf { it.endsWith(".html") }.orEmpty()
        return "$SITE/${partes[0]}/${partes[1]}/$extra"
    }

    /** O texto tem um link do Cifra Club (mesmo que não seja de música)? */
    fun pareceLink(texto: String): Boolean = RE_LINK.containsMatchIn(texto)

    suspend fun buscar(consulta: String): List<Resultado> = withContext(Dispatchers.IO) {
        val q = consulta.trim()
        if (q.isEmpty()) return@withContext emptyList()
        normalizarLink(q)?.let { return@withContext listOf(Resultado("Abrir este link", "Cifra Club", it)) }
        if (pareceLink(q)) throw ErroCifra("Esse link não é de uma música. Abra a música no Cifra Club e copie o link dela.")
        val lista = mutableListOf<Resultado>()
        var semInternet: IOException? = null
        try {
            lista += lerSugestoes(Rede.textoSuspenso("$SUGESTOES${Rede.cod(q)}&limit=20"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            semInternet = e
        } catch (e: Exception) {
            // A busca do site mudou ou respondeu com erro: seguimos com o plano B.
        }
        // Os endereços adivinhados (palpites) ficam com a busca geral (Fontes), que sabe se já há resultado real.
        if (lista.isEmpty() && semInternet != null) throw semInternet
        lista.distinctBy { it.url }
    }

    /** Lê a resposta da busca (JSON, às vezes embrulhado numa função: "callback({...})"). */
    fun lerSugestoes(bruto: String): List<Resultado> {
        val ini = bruto.indexOf('{')
        val fim = bruto.lastIndexOf('}')
        if (ini < 0 || fim <= ini) return emptyList()
        val json = JSONObject(bruto.substring(ini, fim + 1))
        val docs = json.optJSONObject("response")?.optJSONArray("docs") ?: return emptyList()
        val out = mutableListOf<Resultado>()
        for (i in 0 until docs.length()) {
            val d = docs.optJSONObject(i) ?: continue
            val artistaSlug = d.campoTexto("d")
            val musicaSlug = d.campoTexto("u")
            val musica = d.campoTexto("m")
            if (artistaSlug.isNotEmpty() && musicaSlug.isNotEmpty() && musica.isNotEmpty()) {
                out += Resultado(musica, d.campoTexto("a"), "$SITE/$artistaSlug/$musicaSlug/")
            }
        }
        return out
    }

    /**
     * Plano B sem a busca: monta o endereço a partir de "música - artista"
     * ou "música do/da/de artista" (vale o último "do/da/de", por causa de títulos como "Chão de Giz").
     */
    fun palpites(q: String, artistasReais: List<String> = emptyList()): List<Resultado> {
        val (musica, artista) = separar(q, artistasReais) ?: return emptyList()
        val sm = Rede.slug(musica)
        val sa = Rede.slug(artista)
        if (sm.isEmpty() || sa.isEmpty()) return emptyList()
        return listOf(Resultado(musica, artista, "$SITE/$sa/$sm/"))
    }

    private val RE_TRACO = Regex("\\s+[-–—]\\s+")
    private val RE_DE = Regex("\\s+(?:de|do|da|dos|das)\\s+", RegexOption.IGNORE_CASE)
    private val LIGACOES = setOf("de", "do", "da", "dos", "das", "e")

    /**
     * Separa a consulta em (música, cantor), ou null. Com traço ("Asa Branca - Luiz Gonzaga") separa sempre.
     * Com "do/da/de/dos/das" (o último), só quando o que sobra parece nome de cantor: duas palavras ou mais
     * com inicial maiúscula, ou parecido com o cantor de um resultado real ([artistasReais]).
     */
    fun separar(q: String, artistasReais: List<String> = emptyList()): Pair<String, String>? {
        val traco = RE_TRACO.split(q.trim(), limit = 2)
        if (traco.size == 2) {
            val m = traco[0].trim()
            val a = traco[1].trim()
            return if (m.isEmpty() || a.isEmpty()) null else m to a
        }
        val m = RE_DE.findAll(q).lastOrNull() ?: return null
        val musica = q.substring(0, m.range.first).trim()
        val artista = q.substring(m.range.last + 1).trim()
        if (musica.isEmpty() || artista.isEmpty()) return null
        val palavras = artista.split(Regex("\\s+")).filter { it.lowercase() !in LIGACOES }
        val maiusculas = palavras.count { it.firstOrNull()?.isUpperCase() == true }
        val pareceNome = maiusculas >= 2 && maiusculas == palavras.size
        val bateComReal = artistasReais.any { r -> r.isNotBlank() && Texto.parecido(artista, r) }
        return if (pareceNome || bateComReal) musica to artista else null
    }

    /**
     * Baixa a cifra. Ordem: 1) a API que o app do Cifra Club usa (JSON, leve, e não costuma dar 403);
     * 2) a página; 3) a página no navegador oculto (já dentro de [Rede.pagina]).
     * A API só dá a versão principal: para simplificada, viola etc. (link terminando em .html) vai direto à página.
     */
    suspend fun baixar(url: String): CifraBaixada {
        val endereco = normalizarLink(url) ?: url
        if (!endereco.substringBefore('?').endsWith(".html")) {
            daApi(endereco, url)?.let { return it }
        }
        return lerPagina(baixarHtml(endereco), url)
    }

    /** Endereço da API de versão para o link da música, ou null se o link não tiver artista e música limpos. */
    fun enderecoApi(url: String): String? {
        val (a, m) = slugs(url) ?: return null
        return "$API$a/$m"
    }

    /** Os dois primeiros pedaços do caminho (artista e música), em minúsculas e só com [a-z0-9-]. */
    fun slugs(url: String): Pair<String, String>? {
        val caminho = RE_LINK.find(url.trim())?.groupValues?.get(1) ?: return null
        val partes = caminho.substringBefore('#').substringBefore('?').split('/').filter { it.isNotEmpty() }.map { it.lowercase() }
        if (partes.size < 2) return null
        val ok = Regex("^[a-z0-9-]+$")
        if (!ok.matches(partes[0]) || !ok.matches(partes[1])) return null
        return partes[0] to partes[1]
    }

    /** Tenta a API (no máximo [TEMPO_API] ms); qualquer falha devolve null e quem chamou segue para a página. */
    private suspend fun daApi(endereco: String, url: String): CifraBaixada? {
        val api = enderecoApi(endereco) ?: return null
        val bruto = try {
            withTimeoutOrNull(TEMPO_API) { Rede.json(api, "$SITE/") }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } ?: return null
        val b = lerApi(bruto, url) ?: return null
        val base = normalizarLink(url)
        return if (base == null) b else b.copy(versoes = versoesConhecidas(base))
    }

    /**
     * A API não lista as outras versões: montamos as que o site costuma ter para cada instrumento
     * (simplificada, cavaquinho, viola caipira). O teste em segundo plano (Fontes.verificar) confirma
     * quais abrem; as que não abrem ficam por último na página da música.
     */
    fun versoesConhecidas(base: String): List<Versao> {
        val raiz = if (base.endsWith(".html")) base.substringBeforeLast('/') + "/" else base
        return listOf(
            "simplificada.html" to "Simplificada",
            "cavaquinho.html" to "Cavaquinho",
            "viola-caipira.html" to "Viola caipira",
        ).map { (arq, rot) -> Versao("cifraclub", raiz + arq, rot) }
    }

    /**
     * Lê a resposta da API de versão (v3/version/{artista}/{musica}). Devolve null se não for JSON
     * ou não tiver a cifra escrita. Campos: content (cifra com <b>acorde</b>), stdShapeKey (o tom
     * mostrado no site; "key" muda com o capotraste), capo, youtubeId, music.name, artist.name.
     */
    fun lerApi(json: String, url: String): CifraBaixada? {
        val o = try {
            JSONObject(json.trim())
        } catch (e: Exception) {
            return null
        }
        val conteudo = o.campoTexto("content")
        if (conteudo.isBlank()) return null
        val semTab = tirarTabsDaApi(conteudo)
        val texto = tirarPontos(limparTexto(Jsoup.parse("<pre>$semTab</pre>").selectFirst("pre")?.wholeText().orEmpty()))
        if (texto.isBlank()) return null
        val tom = o.campoTexto("stdShapeKey").trim().takeIf { RE_TOM_EXATO.matches(it) }.orEmpty()
        val capo = o.optInt("capo", 0)
        val corpo = if (capo in 1..12) "Capotraste na ${capo}ª casa\n\n$texto" else texto
        val yt = o.campoTexto("youtubeId").trim().takeIf { RE_YT.matches(it) }.orEmpty()
        return CifraBaixada(
            o.optJSONObject("music")?.campoTexto("name")?.trim().orEmpty().ifEmpty { "Cifra" },
            o.optJSONObject("artist")?.campoTexto("name")?.trim().orEmpty(),
            tom, corpo, url, "cifraclub", youtubeId = yt, ritmos = RitmoCifraClub.daApi(json),
        )
    }

    /** Na API a tablatura vem entre #t1#...#/t1# (e #t2#...#/t2# dentro): sai inteira. */
    fun tirarTabsDaApi(s: String): String {
        var t = s
        repeat(4) {
            val novo = RE_TAB_API.replace(t, "")
            if (novo == t) return t
            t = novo
        }
        return t
    }

    /**
     * O layout novo do Cifra Club põe um ponto na letra onde o acorde ataca ("U.ma", "f.az", ".O").
     * Os acordes estão alinhados com a letra COM os pontos: tira cada ponto e puxa uma coluna para a
     * esquerda os acordes que vêm depois dele, para continuar alinhado. Só mexe em letra logo abaixo de
     * uma linha de acordes, e só em ponto colado numa letra (reticências e fim de frase ficam).
     */
    fun tirarPontos(texto: String): String {
        val linhas = texto.lines().toMutableList()
        for (i in 1 until linhas.size) {
            val acima = linhas[i - 1]
            val letra = linhas[i]
            if (acima.isBlank() || !Acordes.linhaDeAcordes(acima) || Acordes.linhaDeAcordes(letra) || Acordes.linhaDeTablatura(letra)) continue
            val pontos = (letra.indices).filter { c -> pontoDeAcorde(letra, c) }
            if (pontos.isEmpty()) continue
            val sb = StringBuilder(letra)
            for (c in pontos.asReversed()) sb.deleteCharAt(c)
            linhas[i] = sb.toString()
            linhas[i - 1] = puxarAcordes(acima, pontos)
        }
        return linhas.joinToString("\n")
    }

    private fun pontoDeAcorde(l: String, c: Int): Boolean {
        if (l[c] != '.') return false
        val depois = l.getOrNull(c + 1) ?: return false
        val antes = l.getOrNull(c - 1)
        if (antes == '.' || depois == '.') return false
        return (depois.isLetter() || depois == '-') && (antes == null || antes.isLetter() || antes == ' ')
    }

    /** Cada acorde que começa depois de um ponto tirado anda uma coluna para a esquerda (sem grudar no anterior). */
    private fun puxarAcordes(linha: String, pontos: List<Int>): String {
        val toks = Regex("\\S+").findAll(linha).map { it.range.first to it.value }.toList()
        val sb = StringBuilder()
        for ((ini, tok) in toks) {
            var novo = ini - pontos.count { it < ini }
            if (sb.isNotEmpty()) novo = maxOf(novo, sb.length + 1)
            while (sb.length < novo) sb.append(' ')
            sb.append(tok)
        }
        return sb.toString()
    }

    /** id do YouTube que a página liga à música (o clipe; a videoaula vem depois de "videoLesson" e é ignorada). */
    fun youtubeDaPagina(html: String): String {
        val vista = html.replace("\\\"", "\"")
        val corte = vista.indexOf("\"videoLesson\"")
        val cabeca = if (corte >= 0) vista.substring(0, corte) else vista
        return Regex("\"youtubeI[Dd]\"\\s*:\\s*\"([A-Za-z0-9_-]{11})\"").find(cabeca)?.groupValues?.get(1).orEmpty()
    }

    /**
     * O Cifra Club passou a usar também www.cifraclub.com (o .com.br redireciona).
     * Tenta os dois endereços; cada um já cai no navegador oculto se o site recusar.
     */
    suspend fun baixarHtml(endereco: String): String {
        val alternativo = if (endereco.contains("cifraclub.com.br")) endereco.replace("cifraclub.com.br", "cifraclub.com") else null
        return try {
            Rede.pagina(endereco)
        } catch (e: ErroHttp) {
            if (alternativo == null || e.codigo == 404) throw e
            Rede.pagina(alternativo)
        }
    }

    /**
     * Tira a cifra, o título, o artista e o tom da página da música. Entende os dois layouts:
     * - antigo: div.cifra_cnt pre, h1.t1, h2.t3, #cifra_tom, #cifra_capo;
     * - novo (Next.js, 2025/26): pre[data-chord-content] com b[data-chord-name], tom em [data-anchor=--chord-tone],
     *   título e artista no JSON-LD (MusicComposition), capotraste e vídeo no songData embutido,
     *   pontos na letra marcando o acorde e tablatura em div.tabs (descartada).
     */
    fun lerPagina(html: String, url: String): CifraBaixada {
        val doc = Jsoup.parse(html, url)
        val novo = doc.selectFirst("pre[data-chord-content]")
        if (novo != null) return lerPaginaNova(doc, novo, html, url)
        val pre = doc.selectFirst("div.cifra_cnt pre") ?: doc.selectFirst(".cifra-mono pre") ?: doc.selectFirst("pre")
            ?: throw ErroCifra("A página abriu, mas não encontrei a cifra nela. Tente outra versão da música.")
        val corpo = limparTexto(pre.wholeText())
        if (corpo.isBlank()) throw ErroCifra("Esta página não tem a cifra escrita. Tente outra versão da música.")

        // "Asa Branca - Luiz Gonzaga - Cifra Club": usado só se faltar o título na página.
        val og = tituloOg(doc)
        val titulo = doc.selectFirst("h1.t1")?.text()?.trim()?.ifEmpty { null }
            ?: og.getOrNull(0) ?: doc.selectFirst("h1")?.text()?.trim()?.ifEmpty { null } ?: "Cifra"
        val artista = doc.selectFirst("h2.t3 a")?.text()?.trim()?.ifEmpty { null }
            ?: doc.selectFirst("h2.t3")?.text()?.trim()?.ifEmpty { null } ?: og.getOrNull(1) ?: ""
        val tomBruto = doc.selectFirst("#cifra_tom a")?.text() ?: doc.selectFirst("#cifra_tom")?.text().orEmpty()
        val tom = RE_TOM.find(tomBruto.replace(Regex("(?i)tom:?"), " "))?.value.orEmpty()

        // Capotraste e afinação diferente vão para o topo da cifra (quando a página traz).
        val avisos = listOf("#cifra_capo", "#cifra_afi").mapNotNull { sel ->
            doc.selectFirst(sel)?.text()?.trim()?.takeIf { it.isNotEmpty() && it.any { ch -> ch.isDigit() || ch.isUpperCase() } }
                ?.replaceFirstChar { it.uppercase() }
        }
        val texto = if (avisos.isEmpty()) corpo else avisos.joinToString("\n") + "\n\n" + corpo
        return CifraBaixada(titulo, artista, tom, texto, url, "cifraclub", versoesDe(doc, url), composicaoDe(doc), youtubeDaPagina(html), ritmos = RitmoCifraClub.daPagina(html))
    }

    private fun lerPaginaNova(doc: Document, pre: Element, html: String, url: String): CifraBaixada {
        val copia = pre.clone()
        copia.select("div.tabs, .tablatura, script, style, button").remove()
        val corpo = tirarPontos(limparTexto(copia.wholeText()))
        if (corpo.isBlank() || !corpo.any { it.isLetter() }) throw ErroCifra("Esta página não tem a cifra escrita. Tente outra versão da música.")
        val (ldTitulo, ldArtista) = jsonLd(doc)
        val og = tituloOg(doc)
        val titulo = ldTitulo.ifEmpty { null } ?: doc.selectFirst("h1")?.text()?.trim()?.ifEmpty { null } ?: og.getOrNull(0) ?: "Cifra"
        val artista = ldArtista.ifEmpty { null }
            ?: doc.selectFirst("a[href] > h2, h2 > a[href]")?.text()?.trim()?.ifEmpty { null } ?: og.getOrNull(1) ?: ""
        val vista = html.replace("\\\"", "\"")
        val tom = doc.selectFirst("[data-anchor=--chord-tone]")?.text()?.trim()?.takeIf { RE_TOM_EXATO.matches(it) }
            ?: Regex("\"keyShape\"\\s*:\\s*\"([A-G][#b]?m?)\"").find(vista)?.groupValues?.get(1)
            ?: Regex("\\bTom:\\s*([A-G][#b]?m?)\\b").find(doc.text())?.groupValues?.get(1).orEmpty()
        val capo = Regex("\"capo\"\\s*:\\s*(\\d+)").find(vista)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val texto = if (capo in 1..12) "Capotraste na ${capo}ª casa\n\n$corpo" else corpo
        return CifraBaixada(titulo, artista, tom, texto, url, "cifraclub", versoesDe(doc, url), composicaoDe(doc), youtubeDaPagina(html), ritmos = RitmoCifraClub.daPagina(html))
    }

    /** Título (MusicComposition) e artista (byArtist) dos blocos JSON-LD da página. */
    fun jsonLd(doc: Document): Pair<String, String> {
        var titulo = ""
        var artista = ""
        fun tipos(o: JSONObject): List<String> {
            val t = o.opt("@type")
            return when (t) {
                is String -> listOf(t)
                is org.json.JSONArray -> (0 until t.length()).map { t.campoTexto(it) }
                else -> emptyList()
            }
        }
        fun nomeDe(v: Any?): String = when (v) {
            is JSONObject -> v.campoTexto("name").trim()
            is org.json.JSONArray -> (0 until v.length()).map { nomeDe(v.opt(it)) }.firstOrNull { it.isNotEmpty() }.orEmpty()
            else -> ""
        }
        for (sc in doc.select("script[type=application/ld+json]")) {
            val bruto = sc.data().trim()
            val objs = try {
                if (bruto.startsWith("[")) org.json.JSONArray(bruto).let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }
                else listOf(JSONObject(bruto))
            } catch (e: Exception) {
                continue
            }
            for (o in objs) {
                val ehComposicao = "MusicComposition" in tipos(o)
                if (ehComposicao && titulo.isEmpty()) titulo = o.campoTexto("name").trim()
                val a = nomeDe(o.opt("byArtist"))
                if (a.isNotEmpty() && (artista.isEmpty() || ehComposicao)) artista = a
            }
        }
        return titulo to artista
    }

    private fun tituloOg(doc: Document): List<String> = doc.selectFirst("meta[property=og:title]")?.attr("content").orEmpty()
        .split(" - ").map { it.trim() }.filter { it.isNotEmpty() && !it.contains("Cifra Club", ignoreCase = true) }

    private fun versoesDe(doc: Document, url: String): List<Versao> {
        val base = normalizarLink(url)?.let { u -> if (u.endsWith(".html")) u.substringBeforeLast('/') + "/" else u }
        return if (base == null) emptyList() else Fontes.versoesDaPagina(doc, base, "cifraclub", url)
    }

    private fun composicaoDe(doc: Document): String =
        doc.selectFirst(".cifra_footer, .cifra-footer")?.text()?.let { Regex("Composição de ([^.]+)").find(it)?.groupValues?.get(1)?.trim() }.orEmpty()

    /** Arruma quebras de linha, espaços especiais e tabulações; tira linhas vazias do começo e do fim. */
    fun limparTexto(bruto: String): String {
        val linhas = bruto.replace("\r\n", "\n").replace('\r', '\n').replace('\u00A0', ' ').replace("\t", "    ")
            .lines().map { it.trimEnd() }
        val ini = linhas.indexOfFirst { it.isNotBlank() }
        if (ini < 0) return ""
        val fim = linhas.indexOfLast { it.isNotBlank() }
        return linhas.subList(ini, fim + 1).joinToString("\n")
    }

    /** Mensagem clara para cada tipo de falha ao buscar ou abrir uma cifra. */
    fun mensagemDeErro(e: Throwable): String = when (e) {
        is ErroCifra -> e.message ?: "Não consegui ler esta cifra."
        is ErroHttp -> if (e.codigo == 404 || e.codigo == 410) {
            "Não achei esta música no Cifra Club. O endereço pode estar errado: busque pelo nome ou cole o link da cifra."
        } else {
            "O Cifra Club não respondeu direito agora. Tente de novo daqui a pouco."
        }
        is IOException -> "Sem internet agora, ou o site não respondeu. Confira a internet e tente de novo."
        else -> "Não consegui ler esta cifra. O Cifra Club pode ter mudado a página."
    }
}
