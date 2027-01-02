package app.orfeu.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    /** velocidade da rolagem guardada para esta música (0 = usar a dos Ajustes) */
    val velocidade: Int = 0,
    /** casa do capotraste escolhida para esta música (0 = sem capotraste) */
    val capotraste: Int = 0,
    val abertoEm: Long = System.currentTimeMillis(),
) {
    fun json(): JSONObject = JSONObject()
        .put("id", id).put("titulo", titulo).put("artista", artista).put("fonte", fonte)
        .put("url", url).put("tom", tom).put("texto", texto).put("transposicao", transposicao).put("velocidadeV2", velocidade)
        .put("capotraste", capotraste).put("abertoEm", abertoEm)

    companion object {
        fun de(o: JSONObject) = Musica(
            id = o.campoTexto("id").ifEmpty { UUID.randomUUID().toString() },
            titulo = o.campoTexto("titulo").ifEmpty { "Sem nome" }, artista = o.campoTexto("artista"),
            fonte = o.campoTexto("fonte").ifEmpty { "texto" }, url = o.campoTexto("url"), tom = o.campoTexto("tom"),
            texto = o.campoTexto("texto"), transposicao = o.optInt("transposicao"), velocidade = velocidadeDaMusica(o),
            capotraste = o.optInt("capotraste").coerceIn(0, 11), abertoEm = o.optLong("abertoEm"),
        )
    }
}

/**
 * Velocidade guardada na música: "velocidadeV2" já está na escala de 16; o "velocidade" antigo (1 a 10) anda
 * as casas da escala nova. 0 continua sendo "usar a dos Ajustes".
 */
internal fun velocidadeDaMusica(o: JSONObject): Int = when {
    o.has("velocidadeV2") -> o.optInt("velocidadeV2")
    o.optInt("velocidade") > 0 -> Tamanhos.velocidadeGravada(o.optInt("velocidade"), null)
    else -> 0
}

/** Nome e artista sem acento nem maiúscula: a mesma música vinda de novo de um PDF não duplica. */
internal fun chaveNomeArtista(titulo: String, artista: String): String = Texto.normalizar(titulo) + "|" + Texto.normalizar(artista)

/** Cifra que veio de um PDF convertido (texto com acordes em cima da letra, como as colada; mostra o artista). */
const val FONTE_PDF_CIFRA = "pdfcifra"

/** Repertório salvo num arquivo JSON simples, dentro do próprio celular. */
object Repertorio {
    private val _lista = MutableStateFlow<List<Musica>>(emptyList())
    val lista: StateFlow<List<Musica>> = _lista

    private val _pronto = MutableStateFlow(false)

    /** Fica verdadeiro depois que o arquivo foi lido (o app só abre as telas depois disso). */
    val pronto: StateFlow<Boolean> = _pronto

    private var pasta: File? = null

    /** Uma gravação por vez: duas gravações juntas podiam estragar o arquivo. */
    private val trava = Mutex()

    /** Última cifra aberta, mesmo sem estar salva (para o "Tocou por último"). */
    val ultima = MutableStateFlow<Musica?>(null)

    suspend fun carregar(ctx: Context) = withContext(Dispatchers.IO) {
        trava.withLock {
            // Lê uma vez só por processo: ler de novo podia desfazer uma gravação ainda em andamento.
            if (_pronto.value) return@withLock
            // O app só sai da tela de abertura com o pronto ligado: liga mesmo se a leitura falhar.
            try {
                val dir = ctx.applicationContext.filesDir
                pasta = dir
                val f = File(dir, "repertorio.json")
                if (f.exists()) {
                    runCatching {
                        val arr = JSONArray(f.readText())
                        val lidas = (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { Musica.de(it) } }
                        _lista.value = lidas.distinctBy { it.id }
                    }
                }
                val u = File(dir, "ultima.json")
                if (u.exists() && ultima.value == null) {
                    runCatching { ultima.value = Musica.de(JSONObject(u.readText())) }
                }
            } finally {
                _pronto.value = true
            }
        }
        Unit
    }

    /**
     * Acha a música pelo id no repertório. Se não estiver salva, devolve a última aberta quando o id
     * for o dela (assim "Tocou por último" abre até uma cifra colada que não foi salva, e sem internet).
     * Para saber se a música está SALVA use [salva].
     */
    fun achar(id: String): Musica? =
        _lista.value.firstOrNull { it.id == id } ?: ultima.value?.takeIf { it.id == id }

    fun acharPorUrl(url: String): Musica? =
        if (url.isEmpty()) null else _lista.value.firstOrNull { it.url == url }

    /** Verdadeiro se a música (pelo id ou pelo endereço) está no repertório. */
    fun salva(m: Musica): Boolean =
        _lista.value.any { it.id == m.id || (m.url.isNotEmpty() && it.url == m.url) }

    suspend fun salvar(m: Musica) {
        _lista.update { atual ->
            (atual.filterNot { it.id == m.id || (m.url.isNotEmpty() && it.url == m.url) } + m)
                .sortedBy { it.titulo.lowercase() }
        }
        if (ultima.value?.id == m.id) ultima.value = m.copy(abertoEm = ultima.value?.abertoEm ?: m.abertoEm)
        gravar()
    }

    /**
     * Guarda várias de uma vez (uma gravação só do arquivo, em vez de uma por música): as cifras vindas de um PDF.
     * A que já estiver no repertório com o mesmo nome e artista não entra de novo. Devolve quantas entraram.
     */
    suspend fun salvarVarias(novas: List<Musica>): Int {
        var entraram = 0
        _lista.update { atual ->
            val jaTem = atual.map { chaveNomeArtista(it.titulo, it.artista) }.toMutableSet()
            val soNovas = novas.filter { jaTem.add(chaveNomeArtista(it.titulo, it.artista)) }
            entraram = soNovas.size
            (atual + soNovas).sortedBy { it.titulo.lowercase() }
        }
        if (entraram > 0) gravar()
        return entraram
    }

    /** Já tem no repertório uma música com este nome e artista (sem contar acento e maiúscula)? */
    fun temNomeArtista(titulo: String, artista: String): Boolean {
        val k = chaveNomeArtista(titulo, artista)
        return _lista.value.any { chaveNomeArtista(it.titulo, it.artista) == k }
    }

    suspend fun remover(id: String) {
        _lista.update { atual -> atual.filterNot { it.id == id } }
        gravar()
    }

    suspend fun marcarUltima(ctx: Context, m: Musica) = withContext(Dispatchers.IO) {
        val atual = m.copy(abertoEm = System.currentTimeMillis())
        ultima.value = atual
        trava.withLock {
            val dir = pasta ?: ctx.applicationContext.filesDir
            runCatching { gravarSeguro(File(dir, "ultima.json"), atual.json().toString()) }
        }
        Unit
    }

    private suspend fun gravar() = withContext(Dispatchers.IO) {
        trava.withLock {
            val dir = pasta ?: return@withLock
            // Grava a lista mais nova que existir na hora: a última gravação sempre ganha.
            val arr = JSONArray()
            _lista.value.forEach { arr.put(it.json()) }
            runCatching { gravarSeguro(File(dir, "repertorio.json"), arr.toString()) }
        }
        Unit
    }

    /** Escreve num arquivo temporário e troca de nome: se o celular desligar no meio, o arquivo antigo fica inteiro. */
    private fun gravarSeguro(destino: File, conteudo: String) {
        val tmp = File(destino.parentFile, destino.name + ".tmp")
        tmp.writeText(conteudo)
        if (!tmp.renameTo(destino)) {
            destino.writeText(conteudo)
            tmp.delete()
        }
    }
}
