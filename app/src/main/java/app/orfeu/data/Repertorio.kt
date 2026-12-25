package app.orfeu.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Musica(
    val id: String = UUID.randomUUID().toString(),
    val titulo: String,
    val artista: String = "",
    /** cifraclub, pdf ou texto */
    val fonte: String,
    val url: String = "",
    val tom: String = "",
    val texto: String = "",
    val transposicao: Int = 0,
    val abertoEm: Long = System.currentTimeMillis(),
) {
    fun json(): JSONObject = JSONObject()
        .put("id", id).put("titulo", titulo).put("artista", artista).put("fonte", fonte)
        .put("url", url).put("tom", tom).put("texto", texto).put("transposicao", transposicao)
        .put("abertoEm", abertoEm)

    companion object {
        fun de(o: JSONObject) = Musica(
            id = o.optString("id"), titulo = o.optString("titulo"), artista = o.optString("artista"),
            fonte = o.optString("fonte"), url = o.optString("url"), tom = o.optString("tom"),
            texto = o.optString("texto"), transposicao = o.optInt("transposicao"), abertoEm = o.optLong("abertoEm"),
        )
    }
}

/** Repertório salvo num arquivo JSON simples, dentro do próprio celular. */
object Repertorio {
    private val _lista = MutableStateFlow<List<Musica>>(emptyList())
    val lista: StateFlow<List<Musica>> = _lista
    private var arquivo: File? = null

    /** Última cifra aberta, mesmo sem estar salva (para o "Tocou por último"). */
    val ultima = MutableStateFlow<Musica?>(null)

    suspend fun carregar(ctx: Context) = withContext(Dispatchers.IO) {
        val f = File(ctx.filesDir, "repertorio.json")
        arquivo = f
        if (f.exists()) {
            runCatching {
                val arr = JSONArray(f.readText())
                _lista.value = (0 until arr.length()).map { Musica.de(arr.getJSONObject(it)) }
            }
        }
        val u = File(ctx.filesDir, "ultima.json")
        if (u.exists()) runCatching { ultima.value = Musica.de(JSONObject(u.readText())) }
        Unit
    }

    fun achar(id: String): Musica? = _lista.value.firstOrNull { it.id == id }
    fun acharPorUrl(url: String): Musica? = _lista.value.firstOrNull { it.url == url }

    suspend fun salvar(m: Musica) {
        val nova = _lista.value.filterNot { it.id == m.id || (m.url.isNotEmpty() && it.url == m.url) } + m
        _lista.value = nova.sortedBy { it.titulo.lowercase() }
        gravar()
    }

    suspend fun remover(id: String) {
        _lista.value = _lista.value.filterNot { it.id == id }
        gravar()
    }

    suspend fun marcarUltima(ctx: Context, m: Musica) = withContext(Dispatchers.IO) {
        val atual = m.copy(abertoEm = System.currentTimeMillis())
        ultima.value = atual
        runCatching { File(ctx.filesDir, "ultima.json").writeText(atual.json().toString()) }
    }

    private suspend fun gravar() = withContext(Dispatchers.IO) {
        val f = arquivo ?: return@withContext
        val arr = JSONArray()
        _lista.value.forEach { arr.put(it.json()) }
        runCatching { f.writeText(arr.toString()) }
    }
}
