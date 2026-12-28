package app.orfeu.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

/** O que se sabe da música (ou do cantor), para a aba "Sobre". */
data class Sobre(
    val titulo: String,
    val texto: String,
    val descricao: String,
    val url: String,
    /** true quando não achou a música e mostra o cantor */
    val doArtista: Boolean,
)

/** Resumo da Wikipédia em português (API aberta, sem chave). */
object SobreMusica {
    private const val API = "https://pt.wikipedia.org"

    private fun json(url: String): JSONObject {
        val req = Request.Builder().url(url)
            .header("User-Agent", "Orfeu/1.0 (app Android de cifras)")
            .header("Accept", "application/json")
            .build()
        Rede.cliente.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw ErroHttp(r.code)
            return JSONObject(r.body?.string().orEmpty())
        }
    }

    private fun procurar(q: String): List<String> {
        val o = json("$API/w/api.php?action=query&list=search&format=json&srlimit=6&srsearch=${Rede.cod(q)}")
        val arr = o.optJSONObject("query")?.optJSONArray("search") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.campoTexto("title")?.takeIf { t -> t.isNotBlank() } }
    }

    private fun resumo(titulo: String): JSONObject? = runCatching {
        json("$API/api/rest_v1/page/summary/${Rede.cod(titulo.replace(' ', '_')).replace("+", "%20")}")
    }.getOrNull()?.takeIf { it.campoTexto("type") != "disambiguation" && it.campoTexto("extract").length > 40 }

    private fun montar(r: JSONObject, doArtista: Boolean) = Sobre(
        r.campoTexto("title"), r.campoTexto("extract"), r.campoTexto("description"),
        r.optJSONObject("content_urls")?.optJSONObject("mobile")?.campoTexto("page").orEmpty(), doArtista,
    )

    suspend fun buscar(titulo: String, artista: String): Sobre? = withContext(Dispatchers.IO) {
        val st = Rede.slug(titulo)
        val sa = Rede.slug(artista)
        if (st.isNotEmpty()) {
            val nomes = procurar(if (artista.isNotBlank()) "\"$titulo\" $artista canção" else "\"$titulo\" canção")
            for (n in nomes.take(4)) {
                if (!Rede.slug(n).startsWith(st)) continue
                val r = resumo(n) ?: continue
                val txt = Rede.slug(r.campoTexto("extract") + " " + r.campoTexto("description"))
                val ehMusica = Regex("cancao|musica|single|samba|baiao|toada|marcha|bolero|composta|gravada|lancad").containsMatchIn(txt)
                val doCantor = sa.isEmpty() || sa.split('-').filter { it.length > 2 }.any { txt.contains(it) }
                if (ehMusica && doCantor) return@withContext montar(r, false)
            }
        }
        if (sa.isNotEmpty()) {
            for (n in procurar(artista).take(3)) {
                if (!Rede.slug(n).startsWith(sa.split('-').first())) continue
                val r = resumo(n) ?: continue
                return@withContext montar(r, true)
            }
        }
        null
    }
}
