package app.orfeu.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Um vídeo achado na busca.
 * [duracao] vem como o YouTube mostra ("4:12"); fica vazio quando não deu para ler.
 * [aoVivo] marca transmissões ao vivo, que são ruins para tocar junto e vão para o fim da lista.
 */
data class Video(
    val id: String,
    val titulo: String,
    val canal: String,
    val duracao: String = "",
    val aoVivo: Boolean = false,
)

/**
 * Busca no YouTube sem chave, lendo a página de resultados (não existe API sem chave).
 * Lê o JSON "ytInitialData" que vem dentro da página; se não achar, cai numa leitura
 * por expressão regular mais simples. Se o site mudar muito, esta parte precisa de ajuste.
 */
object YouTube {
    private const val LIMITE = 10

    // Navegador de computador: a versão de celular (m.youtube.com) manda o JSON escondido
    // em outro formato e com outros nomes de bloco.
    private const val AGENTE =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private val ID_VALIDO = Regex("[A-Za-z0-9_-]{11}")

    /** Blocos que trazem um vídeo, nos formatos de computador e de celular. */
    private val BLOCOS_VIDEO = listOf("videoRenderer", "videoWithContextRenderer", "compactVideoRenderer")

    /** Blocos que não interessam: anúncios e Shorts (vídeos curtos, em pé, ruins para tocar junto). */
    private val BLOCOS_IGNORADOS = setOf(
        "adSlotRenderer", "promotedVideoRenderer", "promotedSparklesWebRenderer", "searchPyvRenderer",
        "reelShelfRenderer", "reelItemRenderer", "shortsLockupViewModel",
    )

    suspend fun buscar(consulta: String): List<Video> = withContext(Dispatchers.IO) {
        val q = consulta.trim()
        if (q.isEmpty()) return@withContext emptyList()
        // sp=EgIQAQ%3D%3D é o filtro "Tipo: Vídeo" do próprio site (tira canais e playlists).
        val html = baixar("https://www.youtube.com/results?search_query=${Rede.cod(q)}&sp=EgIQAQ%3D%3D&hl=pt-BR&gl=BR")
        val pelaJson = runCatching { lerJson(html) }.getOrDefault(emptyList())
        val lista = pelaJson.ifEmpty { lerPorRegex(html) }
        // Ao vivo vai para o fim; o resto mantém a ordem do YouTube (sortedBy é estável).
        lista.sortedBy { it.aoVivo }.take(LIMITE)
    }

    private fun baixar(url: String): String {
        val req = Request.Builder().url(url)
            .header("User-Agent", AGENTE)
            .header("Accept-Language", "pt-BR,pt;q=0.9")
            .build()
        Rede.cliente.newCall(req).execute().use { r ->
            if (!r.isSuccessful) error("HTTP ${r.code}")
            return r.body?.string() ?: ""
        }
    }

    // ---------- leitura pelo JSON da página ----------

    private fun lerJson(html: String): List<Video> {
        val raiz = extrairDadosIniciais(html) ?: return emptyList()
        val out = mutableListOf<Video>()
        coletar(raiz, out, mutableSetOf(), 0)
        return out
    }

    /** Acha `ytInitialData = {...}` (ou a versão em texto com \xNN) e devolve o objeto. */
    private fun extrairDadosIniciais(html: String): JSONObject? {
        var de = 0
        while (true) {
            val i = html.indexOf("ytInitialData", de)
            if (i < 0) return null
            de = i + 13
            var j = de
            while (j < html.length && (html[j] == ' ' || html[j] == '"' || html[j] == ']')) j++
            if (j >= html.length || html[j] != '=') continue
            j++
            while (j < html.length && html[j].isWhitespace()) j++
            if (j >= html.length) return null
            when (html[j]) {
                '{' -> {
                    val v = runCatching { JSONTokener(html.substring(j)).nextValue() }.getOrNull()
                    if (v is JSONObject) return v
                }
                '\'', '"' -> {
                    val bruto = lerTextoJs(html, j) ?: continue
                    val v = runCatching { JSONTokener(bruto).nextValue() }.getOrNull()
                    if (v is JSONObject) return v
                }
            }
        }
    }

    /** Lê um texto entre aspas no estilo JavaScript, desfazendo \xNN, \uNNNN e afins. */
    private fun lerTextoJs(s: String, inicio: Int): String? {
        val aspa = s[inicio]
        val sb = StringBuilder()
        var i = inicio + 1
        while (i < s.length) {
            val ch = s[i]
            if (ch == aspa) return sb.toString()
            if (ch == '\\' && i + 1 < s.length) {
                when (val n = s[i + 1]) {
                    'x' -> {
                        val cod = s.substring(i + 2, minOf(s.length, i + 4)).toIntOrNull(16) ?: return null
                        sb.append(cod.toChar())
                        i += 4
                    }
                    'u' -> {
                        val cod = s.substring(i + 2, minOf(s.length, i + 6)).toIntOrNull(16) ?: return null
                        sb.append(cod.toChar())
                        i += 6
                    }
                    'n' -> { sb.append('\n'); i += 2 }
                    't' -> { sb.append('\t'); i += 2 }
                    'r' -> { sb.append('\r'); i += 2 }
                    else -> { sb.append(n); i += 2 }
                }
            } else {
                sb.append(ch)
                i++
            }
        }
        return null
    }

    private fun coletar(no: Any?, out: MutableList<Video>, ids: MutableSet<String>, prof: Int) {
        if (out.size >= LIMITE * 2 || prof > 64) return
        when (no) {
            is JSONObject -> {
                for (b in BLOCOS_VIDEO) {
                    no.optJSONObject(b)?.let { r -> deBloco(r)?.let { v -> if (ids.add(v.id)) out += v } }
                }
                no.optJSONObject("lockupViewModel")?.let { r -> deLockup(r)?.let { v -> if (ids.add(v.id)) out += v } }
                val chaves = no.keys()
                while (chaves.hasNext()) {
                    val k = chaves.next()
                    if (k in BLOCOS_IGNORADOS || k in BLOCOS_VIDEO || k == "lockupViewModel") continue
                    val filho = no.opt(k)
                    if (filho is JSONObject || filho is JSONArray) coletar(filho, out, ids, prof + 1)
                }
            }
            is JSONArray -> for (i in 0 until no.length()) coletar(no.opt(i), out, ids, prof + 1)
        }
    }

    private fun deBloco(r: JSONObject): Video? {
        val id = r.campoTexto("videoId")
        if (!ID_VALIDO.matches(id)) return null
        val titulo = texto(r.optJSONObject("title")).ifEmpty { texto(r.optJSONObject("headline")) }
        if (titulo.isBlank()) return null
        val canal = texto(r.optJSONObject("ownerText"))
            .ifEmpty { texto(r.optJSONObject("longBylineText")) }
            .ifEmpty { texto(r.optJSONObject("shortBylineText")) }
        var duracao = texto(r.optJSONObject("lengthText"))
        var aoVivo = false
        r.optJSONArray("thumbnailOverlays")?.let { arr ->
            for (i in 0 until arr.length()) {
                val s = arr.optJSONObject(i)?.optJSONObject("thumbnailOverlayTimeStatusRenderer") ?: continue
                if (s.campoTexto("style") == "LIVE") aoVivo = true
                if (duracao.isEmpty()) duracao = texto(s.optJSONObject("text"))
            }
        }
        r.optJSONArray("badges")?.let { arr ->
            for (i in 0 until arr.length()) {
                val estilo = arr.optJSONObject(i)?.optJSONObject("metadataBadgeRenderer")?.campoTexto("style").orEmpty()
                if (estilo.contains("LIVE")) aoVivo = true
            }
        }
        return Video(id, titulo.trim(), canal.trim(), if (aoVivo) "" else duracao.trim(), aoVivo)
    }

    /** Formato novo que o YouTube vem usando em parte das listas. */
    private fun deLockup(r: JSONObject): Video? {
        if (r.campoTexto("contentType") != "LOCKUP_CONTENT_TYPE_VIDEO") return null
        val id = r.campoTexto("contentId")
        if (!ID_VALIDO.matches(id)) return null
        val meta = r.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel") ?: return null
        val titulo = meta.optJSONObject("title")?.campoTexto("content").orEmpty()
        if (titulo.isBlank()) return null
        val canal = meta.optJSONObject("metadata")?.optJSONObject("contentMetadataViewModel")
            ?.optJSONArray("metadataRows")?.optJSONObject(0)
            ?.optJSONArray("metadataParts")?.optJSONObject(0)
            ?.optJSONObject("text")?.campoTexto("content").orEmpty()
        return Video(id, titulo.trim(), canal.trim())
    }

    /** Texto de um campo do YouTube: {"simpleText": ...} ou {"runs": [{"text": ...}, ...]}. */
    private fun texto(o: JSONObject?): String {
        if (o == null) return ""
        val simples = o.campoTexto("simpleText")
        if (simples.isNotEmpty()) return simples
        val runs = o.optJSONArray("runs") ?: return o.campoTexto("content")
        val sb = StringBuilder()
        for (i in 0 until runs.length()) sb.append(runs.optJSONObject(i)?.campoTexto("text").orEmpty())
        return sb.toString()
    }

    // ---------- plano B: expressão regular na página ----------

    private fun lerPorRegex(html: String): List<Video> {
        val re = Regex("\"videoRenderer\":\\{\"videoId\":\"([A-Za-z0-9_-]{11})\"")
        val reTitulo = Regex("\"title\":\\{\"runs\":\\[\\{\"text\":\"((?:[^\"\\\\]|\\\\.)*)\"")
        val reCanal = Regex("\"ownerText\":\\{\"runs\":\\[\\{\"text\":\"((?:[^\"\\\\]|\\\\.)*)\"")
        val out = mutableListOf<Video>()
        val ids = mutableSetOf<String>()
        for (m in re.findAll(html)) {
            val id = m.groupValues[1]
            if (id in ids) continue
            // Só olha até o próximo vídeo, para não pegar o título do vizinho.
            val fim = re.find(html, m.range.last + 1)?.range?.first ?: html.length
            val trecho = html.substring(m.range.last, minOf(fim, m.range.last + 6000))
            val titulo = reTitulo.find(trecho)?.groupValues?.get(1) ?: continue
            val canal = reCanal.find(trecho)?.groupValues?.get(1)
            ids += id
            out += Video(id, desfazer(titulo), desfazer(canal ?: ""))
            if (out.size >= LIMITE) break
        }
        return out
    }

    /** Desfaz os escapes de JSON (\" \u00e9 ...) de um trecho de texto. */
    private fun desfazer(s: String): String =
        runCatching { JSONObject("{\"v\":\"$s\"}").getString("v") }.getOrDefault(s)
}
