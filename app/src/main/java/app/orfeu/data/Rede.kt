package app.orfeu.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLEncoder
import java.text.Normalizer
import java.util.concurrent.TimeUnit

object Rede {
    val cliente: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private const val AGENTE =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"

    fun texto(url: String): String {
        val req = Request.Builder().url(url)
            .header("User-Agent", AGENTE)
            .header("Accept-Language", "pt-BR,pt;q=0.9")
            .build()
        cliente.newCall(req).execute().use { r ->
            if (!r.isSuccessful) error("HTTP ${r.code}")
            return r.body?.string() ?: ""
        }
    }

    fun cod(s: String): String = URLEncoder.encode(s, "UTF-8")

    fun slug(s: String): String {
        val semAcento = Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return semAcento.replace(Regex("[^a-z0-9]+"), "-").trim('-')
    }
}

data class Resultado(val titulo: String, val artista: String, val url: String)

data class CifraBaixada(val titulo: String, val artista: String, val tom: String, val texto: String, val url: String)

/**
 * Leitura da cifra direto da página do Cifra Club (não existe API oficial).
 * Uso pessoal: se o site mudar, esta parte precisa de ajuste.
 */
object CifraClub {
    private const val SITE = "https://www.cifraclub.com.br"

    suspend fun buscar(consulta: String): List<Resultado> = withContext(Dispatchers.IO) {
        val q = consulta.trim()
        if (q.isEmpty()) return@withContext emptyList()
        if (q.startsWith("http") && q.contains("cifraclub.com.br")) {
            return@withContext listOf(Resultado("Abrir este link", "Cifra Club", q))
        }
        val lista = mutableListOf<Resultado>()
        // Busca usada pelo campo de busca do próprio site (sugestões).
        runCatching {
            val bruto = Rede.texto("https://solr.sscdn.co/cc/h2/?q=${Rede.cod(q)}&limit=20")
            val json = JSONObject(bruto.substring(bruto.indexOf('{'), bruto.lastIndexOf('}') + 1))
            val docs = json.getJSONObject("response").getJSONArray("docs")
            for (i in 0 until docs.length()) {
                val d = docs.getJSONObject(i)
                val artistaSlug = d.optString("d")
                val musicaSlug = d.optString("u")
                val musica = d.optString("m")
                if (artistaSlug.isNotEmpty() && musicaSlug.isNotEmpty() && musica.isNotEmpty()) {
                    lista += Resultado(musica, d.optString("a"), "$SITE/$artistaSlug/$musicaSlug/")
                }
            }
        }
        if (lista.isEmpty()) {
            // Sem resposta da busca: tenta montar o endereço com "música - artista".
            val partes = q.split(Regex("\\s+-\\s+|\\s+de\\s+|\\s+do\\s+|\\s+da\\s+"), limit = 2)
            if (partes.size == 2) {
                lista += Resultado(partes[0].trim(), partes[1].trim(), "$SITE/${Rede.slug(partes[1])}/${Rede.slug(partes[0])}/")
            }
        }
        lista.distinctBy { it.url }
    }

    suspend fun baixar(url: String): CifraBaixada = withContext(Dispatchers.IO) {
        val html = Rede.texto(url)
        val doc = Jsoup.parse(html, url)
        val pre = doc.selectFirst("div.cifra_cnt pre") ?: doc.selectFirst("pre")
            ?: error("Não achei a cifra nesta página")
        val titulo = doc.selectFirst("h1.t1")?.text() ?: doc.selectFirst("h1")?.text() ?: "Cifra"
        val artista = doc.selectFirst("h2.t3 a")?.text() ?: doc.selectFirst("h2 a")?.text() ?: ""
        val tom = doc.selectFirst("#cifra_tom a")?.text() ?: ""
        CifraBaixada(titulo, artista, tom.trim(), pre.wholeText().trimEnd(), url)
    }
}

data class Video(val id: String, val titulo: String, val canal: String)

/** Busca no YouTube sem chave, lendo a página de resultados. */
object YouTube {
    suspend fun buscar(consulta: String): List<Video> = withContext(Dispatchers.IO) {
        val html = Rede.texto("https://www.youtube.com/results?search_query=${Rede.cod(consulta)}&hl=pt-BR")
        val re = Regex("\"videoRenderer\":\\{\"videoId\":\"([A-Za-z0-9_-]{11})\"")
        val out = mutableListOf<Video>()
        for (m in re.findAll(html)) {
            val id = m.groupValues[1]
            val trecho = html.substring(m.range.last, minOf(html.length, m.range.last + 4000))
            val titulo = Regex("\"title\":\\{\"runs\":\\[\\{\"text\":\"((?:[^\"\\\\]|\\\\.)*)\"").find(trecho)?.groupValues?.get(1)
            val canal = Regex("\"ownerText\":\\{\"runs\":\\[\\{\"text\":\"((?:[^\"\\\\]|\\\\.)*)\"").find(trecho)?.groupValues?.get(1)
            if (titulo != null) out += Video(id, desfazer(titulo), desfazer(canal ?: ""))
            if (out.size >= 8) break
        }
        out.distinctBy { it.id }
    }

    private fun desfazer(s: String): String =
        runCatching { JSONObject("{\"v\":\"$s\"}").getString("v") }.getOrDefault(s)
}
