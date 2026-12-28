package app.orfeu.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import org.jsoup.Jsoup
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
    suspend fun executar(req: Request): String = suspendCancellableCoroutine { cont ->
        val chamada = cliente.newCall(req)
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
        if (lista.isEmpty()) lista += palpites(q)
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
            val artistaSlug = d.optString("d")
            val musicaSlug = d.optString("u")
            val musica = d.optString("m")
            if (artistaSlug.isNotEmpty() && musicaSlug.isNotEmpty() && musica.isNotEmpty()) {
                out += Resultado(musica, d.optString("a"), "$SITE/$artistaSlug/$musicaSlug/")
            }
        }
        return out
    }

    /**
     * Plano B sem a busca: monta o endereço a partir de "música - artista"
     * ou "música do/da/de artista" (vale o último "do/da/de", por causa de títulos como "Chão de Giz").
     */
    fun palpites(q: String): List<Resultado> {
        val traco = Regex("\\s+[-–—]\\s+").split(q, limit = 2)
        val partes = if (traco.size == 2) {
            traco
        } else {
            val m = Regex("\\s+(?:de|do|da|dos|das)\\s+", RegexOption.IGNORE_CASE).findAll(q).lastOrNull()
            if (m == null) emptyList() else listOf(q.substring(0, m.range.first), q.substring(m.range.last + 1))
        }
        if (partes.size != 2) return emptyList()
        val musica = partes[0].trim()
        val artista = partes[1].trim()
        val sm = Rede.slug(musica)
        val sa = Rede.slug(artista)
        if (sm.isEmpty() || sa.isEmpty()) return emptyList()
        return listOf(Resultado(musica, artista, "$SITE/$sa/$sm/"))
    }

    suspend fun baixar(url: String): CifraBaixada {
        val endereco = normalizarLink(url) ?: url
        return lerPagina(baixarHtml(endereco), url)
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

    /** Tira a cifra, o título, o artista e o tom da página da música. */
    fun lerPagina(html: String, url: String): CifraBaixada {
        val doc = Jsoup.parse(html, url)
        val pre = doc.selectFirst("div.cifra_cnt pre") ?: doc.selectFirst(".cifra-mono pre") ?: doc.selectFirst("pre")
            ?: throw ErroCifra("A página abriu, mas não encontrei a cifra nela. Tente outra versão da música.")
        val corpo = limparTexto(pre.wholeText())
        if (corpo.isBlank()) throw ErroCifra("Esta página não tem a cifra escrita. Tente outra versão da música.")

        // "Asa Branca - Luiz Gonzaga - Cifra Club": usado só se faltar o título na página.
        val og = doc.selectFirst("meta[property=og:title]")?.attr("content").orEmpty()
            .split(" - ").map { it.trim() }.filter { it.isNotEmpty() && !it.contains("Cifra Club", ignoreCase = true) }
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
        val base = normalizarLink(url)?.let { u -> if (u.endsWith(".html")) u.substringBeforeLast('/') + "/" else u }
        val versoes = if (base == null) emptyList() else Fontes.versoesDaPagina(doc, base, "cifraclub", url)
        val comp = doc.selectFirst(".cifra_footer, .cifra-footer")?.text()?.let { Regex("Composição de ([^.]+)").find(it)?.groupValues?.get(1)?.trim() }.orEmpty()
        return CifraBaixada(titulo, artista, tom, texto, url, "cifraclub", versoes, comp)
    }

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
