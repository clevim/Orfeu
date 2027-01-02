package app.orfeu.data

import app.orfeu.music.Impressao
import app.orfeu.music.TempoDeLinha
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.roundToLong

/** Uma linha do LRC: quando começa (ms) e o texto ("" = pausa ou trecho instrumental). */
data class LinhaLrc(val tempoMs: Long, val texto: String)

/**
 * Leitura do formato LRC ("[01:02.50]texto"), como o LRCLIB manda em syncedLyrics.
 * Entende: várias marcas na mesma linha ("[00:10.00][01:20.00]refrão"), marca sem fração ("[00:10]"),
 * com 1 a 3 casas ("[00:10.5]", "[00:10.50]", "[00:10.500]"), com dois-pontos ("[00:10:50]"),
 * [offset:+/-ms] (positivo adianta a letra), etiquetas ([ar:], [ti:]...) ignoradas, marcas por palavra
 * ("<00:10.20>") tiradas do texto, linhas vazias (viram pausa), BOM e fim de linha do Windows.
 */
object Lrc {
    fun ler(bruto: String): List<LinhaLrc> {
        val out = ArrayList<LinhaLrc>()
        var offset = 0L
        val texto = bruto.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        for (linhaBruta in texto.split('\n')) {
            var l = linhaBruta.trim()
            val marcas = ArrayList<Long>()
            var etiqueta = false
            while (l.startsWith("[")) {
                val fecha = l.indexOf(']')
                if (fecha < 0) break
                val dentro = l.substring(1, fecha).trim()
                val t = tempo(dentro)
                when {
                    t != null -> marcas += t
                    dentro.startsWith("offset:", ignoreCase = true) -> {
                        offset = dentro.substring(7).trim().removePrefix("+").toLongOrNull() ?: offset
                        etiqueta = true
                    }
                    else -> etiqueta = true
                }
                l = l.substring(fecha + 1).trimStart()
                if (etiqueta && marcas.isEmpty()) break
            }
            if (marcas.isEmpty()) continue
            val frase = tirarMarcasDePalavra(l).trim()
            for (t in marcas) out += LinhaLrc(t, frase)
        }
        return out.map { it.copy(tempoMs = (it.tempoMs - offset).coerceAtLeast(0)) }.sortedBy { it.tempoMs }
    }

    /** "mm:ss", "mm:ss.f", "mm:ss.ff", "mm:ss.fff", "mm:ss:ff" em ms; null se não for marca de tempo. */
    fun tempo(s: String): Long? {
        val p = s.split(':')
        if (p.size !in 2..3) return null
        val min = p[0].takeIf { it.isNotEmpty() && it.length <= 3 && it.all { c -> c in '0'..'9' } }?.toLong() ?: return null
        val segParte: String
        val fracParte: String
        if (p.size == 3) {
            // formato antigo mm:ss:cc (centésimos)
            segParte = p[1]
            fracParte = p[2]
        } else {
            segParte = p[1].substringBefore('.')
            fracParte = if (p[1].contains('.')) p[1].substringAfter('.') else ""
        }
        if (segParte.isEmpty() || segParte.length > 2 || !segParte.all { it in '0'..'9' }) return null
        if (!fracParte.all { it in '0'..'9' }) return null
        val seg = segParte.toLong()
        if (seg > 59) return null
        val ms = if (fracParte.isEmpty()) 0L else fracParte.take(3).padEnd(3, '0').toLong()
        return min * 60_000 + seg * 1000 + ms
    }

    /** Tira as marcas por palavra do LRC "avançado": "<00:10.20>Ó <00:10.80>lua" vira "Ó lua". */
    fun tirarMarcasDePalavra(s: String): String {
        if (!s.contains('<')) return s
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            if (ch == '<') {
                val f = s.indexOf('>', i)
                if (f > i && tempo(s.substring(i + 1, f)) != null) {
                    i = f + 1
                    continue
                }
            }
            sb.append(ch)
            i++
        }
        return sb.toString().replace("  ", " ")
    }

    /** As linhas com a impressão no lugar do texto (o texto do LRC não fica guardado nem aparece). */
    fun paraTempos(linhas: List<LinhaLrc>): List<TempoDeLinha> = linhas.map { TempoDeLinha(it.tempoMs, Impressao.de(it.texto)) }
}

/**
 * Um registro do LRCLIB, sem o texto da letra: só os tempos e as impressões de cada linha.
 * [duracaoSeg] é a duração da gravação que o registro segue.
 */
data class RegistroLrclib(
    val id: Long,
    val titulo: String,
    val artista: String,
    val album: String,
    val duracaoSeg: Double,
    val instrumental: Boolean,
    val linhas: List<TempoDeLinha>,
) {
    /** Tem letra com tempo (não é só a letra solta, nem instrumental)? */
    val temTempo: Boolean get() = !instrumental && linhas.count { !it.impressao.vazia } >= 2
}

/** Quanto a duração da gravação bate com a da letra com tempo. */
enum class Casamento {
    /** Até 2 s de diferença: "A letra acompanha a música". */
    ACOMPANHA,

    /** De 2 a 5 s: dá para usar, mas a tela avisa que pode adiantar ou atrasar (e oferece Acertar). */
    APROXIMADO,

    /** Mais de 5 s ou nenhuma letra com tempo: plano B (no tempo da gravação). */
    NAO,
}

data class EscolhaLetra(val registro: RegistroLrclib, val diferencaSeg: Double, val casamento: Casamento) {
    /** A gravação acompanha a letra (o ✓ "letra com tempo" na lista de gravações). */
    val acompanha: Boolean get() = casamento == Casamento.ACOMPANHA
}

/** O que a busca da letra com tempo respondeu. */
sealed class BuscaLetra {
    data class Achou(val escolha: EscolhaLetra, val doCache: Boolean = false) : BuscaLetra()

    /** Não há letra com tempo para esta gravação ([instrumental]: o LRCLIB diz que a música não tem letra). */
    data class NaoAchou(val instrumental: Boolean = false) : BuscaLetra()

    /** Sem internet (e nada guardado): tentar de novo depois; a cifra segue no plano B. */
    object SemInternet : BuscaLetra()

    /** O LRCLIB respondeu com erro (fora do ar, mudou). */
    data class Falhou(val codigo: Int) : BuscaLetra()
}

/**
 * Letra com tempo do LRCLIB (https://lrclib.net/docs): grátis, sem chave e sem cadastro; pede o nome do app
 * no User-Agent. Usamos só os tempos: a letra mostrada continua sendo a da cifra, e no aparelho (cache em
 * cacheDir/letras) ficam só os tempos e as impressões das linhas, nunca o texto.
 *
 * Ordem: 1) /api/get com cantor, música e duração (o servidor casa em ±2 s); 2) /api/search por música e
 * cantor; 3) /api/search com tudo junto (q). Das respostas, a de duração mais perto da gravação
 * (±2 s acompanha; até ±5 s com aviso).
 */
object Lrclib {
    @Volatile
    var base = "https://lrclib.net"

    const val AGENTE = "Orfeu (https://github.com/clevim/Orfeu)"

    /** Diferença máxima para "acompanha" e para "aproximado" (segundos). */
    const val EXATO_SEG = 2.0
    const val PERTO_SEG = 5.0

    private const val TEMPO_PEDIDO = 15_000L
    private const val VALIDADE_ACHOU = 90L * 24 * 3600 * 1000
    private const val VALIDADE_NADA = 7L * 24 * 3600 * 1000
    private const val MAXIMO_ARQUIVOS = 300
    private const val VERSAO = 1

    /** Pasta usada nos testes (no app vem de [Rede.contexto]). */
    @Volatile
    var pastaDeTeste: File? = null

    /** Relógio (os testes trocam para ver a validade do cache). */
    @Volatile
    var agora: () -> Long = { System.currentTimeMillis() }

    // ---------- escolha pela duração ----------

    /** A letra com tempo de duração mais perto de [duracaoVideoSeg], se estiver a até [PERTO_SEG]. */
    fun escolherPorDuracao(candidatos: List<RegistroLrclib>, duracaoVideoSeg: Double): EscolhaLetra? {
        if (duracaoVideoSeg <= 0) return null
        val melhor = candidatos.filter { it.temTempo && it.duracaoSeg > 0 }
            .minByOrNull { abs(it.duracaoSeg - duracaoVideoSeg) } ?: return null
        val d = abs(melhor.duracaoSeg - duracaoVideoSeg)
        val c = casamentoPor(d)
        return if (c == Casamento.NAO) null else EscolhaLetra(melhor, d, c)
    }

    fun casamentoPor(diferencaSeg: Double): Casamento = when {
        diferencaSeg <= EXATO_SEG + 1e-9 -> Casamento.ACOMPANHA
        diferencaSeg <= PERTO_SEG + 1e-9 -> Casamento.APROXIMADO
        else -> Casamento.NAO
    }

    /** Para marcar cada gravação da lista do "Ouvir junto": a duração dela casa com alguma letra com tempo? */
    fun casamento(candidatos: List<RegistroLrclib>, duracaoVideoSeg: Double): Casamento =
        escolherPorDuracao(candidatos, duracaoVideoSeg)?.casamento ?: Casamento.NAO

    /**
     * A duração que a busca do YouTube mostra ("3:12", "1:02:03") em segundos; 0 quando não dá para ler
     * ("", "ao vivo"). Serve antes de o player dizer a duração exata (onVideoDuration).
     */
    fun segundosDe(duracao: String): Double {
        val p = duracao.trim().split(':')
        if (p.size !in 2..3 || p.any { it.isEmpty() || !it.all { c -> c in '0'..'9' } }) return 0.0
        if (p[0].length > 3 || p.drop(1).any { it.length != 2 }) return 0.0
        val n = p.map { it.toLong() }
        if (n.drop(1).any { it > 59 }) return 0.0
        return n.fold(0L) { s, x -> s * 60 + x }.toDouble()
    }

    // ---------- leitura das respostas ----------

    /** Um registro da resposta (objeto do /api/get ou item do /api/search); null se faltar o essencial. */
    fun lerRegistro(o: JSONObject): RegistroLrclib? {
        val duracao = o.optDouble("duration", 0.0).takeIf { !it.isNaN() } ?: 0.0
        val instrumental = o.optBoolean("instrumental", false)
        val linhas = Lrc.paraTempos(Lrc.ler(o.campoTexto("syncedLyrics")))
        if (!o.has("id") && linhas.isEmpty()) return null
        return RegistroLrclib(
            o.optLong("id", 0L), o.campoTexto("trackName"), o.campoTexto("artistName"), o.campoTexto("albumName"),
            duracao, instrumental, linhas,
        )
    }

    /** Resposta do /api/get (um objeto) ou do /api/search (uma lista). JSON estranho: lista vazia. */
    fun lerResposta(bruto: String): List<RegistroLrclib> {
        val t = bruto.trim()
        return try {
            when {
                t.startsWith("[") -> JSONArray(t).let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::lerRegistro) } }
                t.startsWith("{") -> listOfNotNull(lerRegistro(JSONObject(t)))
                else -> emptyList()
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ---------- endereços ----------

    fun enderecoGet(artista: String, titulo: String, duracaoSeg: Double, album: String? = null): String? {
        val b = "$base/api/get".toHttpUrlOrNull()?.newBuilder() ?: return null
        b.addQueryParameter("artist_name", artista.trim())
        b.addQueryParameter("track_name", titulo.trim())
        if (!album.isNullOrBlank()) b.addQueryParameter("album_name", album.trim())
        if (duracaoSeg > 0) b.addQueryParameter("duration", duracaoSeg.roundToLong().toString())
        return b.build().toString()
    }

    fun enderecoBusca(artista: String, titulo: String): String? {
        val b = "$base/api/search".toHttpUrlOrNull()?.newBuilder() ?: return null
        b.addQueryParameter("track_name", titulo.trim())
        if (artista.isNotBlank()) b.addQueryParameter("artist_name", artista.trim())
        return b.build().toString()
    }

    fun enderecoBuscaLivre(texto: String): String? {
        val b = "$base/api/search".toHttpUrlOrNull()?.newBuilder() ?: return null
        b.addQueryParameter("q", texto.trim())
        return b.build().toString()
    }

    private fun pedido(url: String): Request = Request.Builder().url(url)
        .header("User-Agent", AGENTE)
        .header("Lrclib-Client", AGENTE)
        .header("Accept", "application/json")
        .build()

    /** Resultado de um pedido: o corpo, o código de erro, ou falta de rede. */
    private sealed class Resposta {
        class Ok(val corpo: String) : Resposta()
        class Erro(val codigo: Int) : Resposta()
        object SemRede : Resposta()
    }

    private suspend fun pedir(url: String?): Resposta {
        if (url == null) return Resposta.Erro(0)
        return try {
            withTimeoutOrNull(TEMPO_PEDIDO) { Resposta.Ok(Rede.executar(pedido(url))) } ?: Resposta.SemRede
        } catch (e: CancellationException) {
            throw e
        } catch (e: ErroHttp) {
            Resposta.Erro(e.codigo)
        } catch (e: IOException) {
            Resposta.SemRede
        } catch (e: Exception) {
            Resposta.Erro(0)
        }
    }

    // ---------- busca ----------

    /**
     * Letra com tempo para a gravação de [duracaoVideoSeg] segundos (a duração que o player informa).
     * Consulta uma vez por música + duração; a resposta (também "não tem") fica guardada no aparelho.
     */
    suspend fun buscar(artista: String, titulo: String, duracaoVideoSeg: Double, album: String? = null): BuscaLetra {
        if (titulo.isBlank() || duracaoVideoSeg <= 0) return BuscaLetra.NaoAchou()
        val chave = chave("get", artista, titulo, duracaoVideoSeg.roundToLong().toString())
        lerCache(chave)?.let { (lista, _) ->
            val e = escolherPorDuracao(lista, duracaoVideoSeg)
            return if (e != null) BuscaLetra.Achou(e, doCache = true) else BuscaLetra.NaoAchou(lista.any { it.instrumental })
        }
        var semRede = false
        var erro = 0
        val vistos = ArrayList<RegistroLrclib>()
        val tentativas = listOf(
            { enderecoGet(artista, titulo, duracaoVideoSeg, album) },
            { enderecoBusca(artista, titulo) },
            { enderecoBuscaLivre("$artista $titulo") },
        )
        for (t in tentativas) {
            when (val r = pedir(t())) {
                is Resposta.Ok -> {
                    vistos += lerResposta(r.corpo)
                    val e = escolherPorDuracao(vistos, duracaoVideoSeg)
                    if (e != null) {
                        gravarCache(chave, listOf(e.registro))
                        return BuscaLetra.Achou(e)
                    }
                }
                is Resposta.Erro -> if (r.codigo != 404) erro = r.codigo
                Resposta.SemRede -> { semRede = true; break }
            }
        }
        val instrumental = vistos.any { it.instrumental && abs(it.duracaoSeg - duracaoVideoSeg) <= PERTO_SEG }
        return when {
            semRede && vistos.isEmpty() -> BuscaLetra.SemInternet
            erro != 0 && vistos.isEmpty() -> BuscaLetra.Falhou(erro)
            else -> {
                // "Não tem" também fica guardado (por menos tempo), para não perguntar de novo a cada vez.
                gravarCache(chave, vistos.filter { it.instrumental }.take(1), nada = true)
                BuscaLetra.NaoAchou(instrumental)
            }
        }
    }

    /**
     * Todas as letras com tempo da música (para marcar as gravações da lista de uma vez, com [casamento]).
     * null: sem internet ou o site falhou (e nada guardado).
     */
    suspend fun candidatos(artista: String, titulo: String): List<RegistroLrclib>? {
        if (titulo.isBlank()) return emptyList()
        val chave = chave("busca", artista, titulo, "")
        lerCache(chave)?.let { return it.first }
        val r = pedir(enderecoBusca(artista, titulo))
        val lista = when (r) {
            is Resposta.Ok -> lerResposta(r.corpo).filter { it.temTempo || it.instrumental }
            is Resposta.Erro -> if (r.codigo == 404) emptyList() else return null
            Resposta.SemRede -> return null
        }
        gravarCache(chave, lista, nada = lista.isEmpty())
        return lista
    }

    // ---------- cache no aparelho ----------

    private fun pasta(): File? {
        pastaDeTeste?.let { return it }
        val ctx = Rede.contexto ?: return null
        return File(ctx.cacheDir, "letras")
    }

    /** Chave do cache: tipo + cantor + música (sem acento nem caixa) + duração em segundos. */
    fun chave(tipo: String, artista: String, titulo: String, duracao: String): String =
        "$tipo|${Texto.normalizar(artista)}|${Texto.normalizar(titulo)}|$duracao"

    fun nomeDoArquivo(chave: String): String {
        val d = MessageDigest.getInstance("SHA-1").digest(chave.toByteArray(Charsets.UTF_8))
        return d.joinToString("") { "%02x".format(it) } + ".json"
    }

    /** Lê o cache ainda válido: a lista e se era um "não tem". */
    private suspend fun lerCache(chave: String): Pair<List<RegistroLrclib>, Boolean>? = withContext(Dispatchers.IO) {
        val p = pasta() ?: return@withContext null
        runCatching {
            val f = File(p, nomeDoArquivo(chave))
            if (!f.isFile) return@runCatching null
            val o = JSONObject(f.readText(Charsets.UTF_8))
            if (o.optInt("v", 0) != VERSAO || o.campoTexto("chave") != chave) return@runCatching null
            val nada = o.optBoolean("nada", false)
            val idade = agora() - o.optLong("em", 0L)
            if (idade < 0 || idade > (if (nada) VALIDADE_NADA else VALIDADE_ACHOU)) return@runCatching null
            val a = o.optJSONArray("r") ?: JSONArray()
            (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::registroDeJson) } to nada
        }.getOrNull()
    }

    private suspend fun gravarCache(chave: String, lista: List<RegistroLrclib>, nada: Boolean = false) = withContext(Dispatchers.IO) {
        val p = pasta() ?: return@withContext
        runCatching {
            p.mkdirs()
            val o = JSONObject()
                .put("v", VERSAO).put("chave", chave).put("em", agora()).put("nada", nada)
                .put("r", JSONArray().also { a -> lista.forEach { a.put(registroParaJson(it)) } })
            val f = File(p, nomeDoArquivo(chave))
            val tmp = File(p, f.name + ".tmp")
            tmp.writeText(o.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
            limpar(p)
        }
    }

    private fun limpar(p: File) {
        val arqs = p.listFiles { f -> f.isFile && f.name.endsWith(".json") } ?: return
        if (arqs.size <= MAXIMO_ARQUIVOS) return
        arqs.sortedByDescending { it.lastModified() }.drop(MAXIMO_ARQUIVOS).forEach { it.delete() }
    }

    /** Registro em JSON, só com tempos e impressões (números): o texto da letra não é gravado. */
    fun registroParaJson(r: RegistroLrclib): JSONObject {
        val linhas = JSONArray()
        for (l in r.linhas) {
            linhas.put(
                JSONArray().put(l.tempoMs)
                    .put(JSONArray().also { a -> l.impressao.palavras.forEach { a.put(it) } })
                    .put(JSONArray().also { a -> l.impressao.trios.forEach { a.put(it) } }),
            )
        }
        return JSONObject().put("id", r.id).put("t", r.titulo).put("a", r.artista).put("al", r.album)
            .put("d", r.duracaoSeg).put("inst", r.instrumental).put("l", linhas)
    }

    fun registroDeJson(o: JSONObject): RegistroLrclib? = runCatching {
        val a = o.optJSONArray("l") ?: JSONArray()
        fun ints(x: JSONArray?): IntArray = if (x == null) IntArray(0) else IntArray(x.length()) { x.optInt(it) }.also { it.sort() }
        val linhas = (0 until a.length()).mapNotNull { i ->
            val l = a.optJSONArray(i) ?: return@mapNotNull null
            TempoDeLinha(l.optLong(0), Impressao(ints(l.optJSONArray(1)), ints(l.optJSONArray(2))))
        }
        RegistroLrclib(o.optLong("id"), o.campoTexto("t"), o.campoTexto("a"), o.campoTexto("al"), o.optDouble("d", 0.0), o.optBoolean("inst"), linhas)
    }.getOrNull()
}
