package app.orfeu.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Cópia das cifras baixadas, gravada no aparelho (cacheDir/cifras/<sha1 do endereço>.json), para abrir
 * de novo sem internet. Ficam as últimas [MAXIMO]; as mais antigas saem. Falha ao gravar ou ler não
 * atrapalha nada (sem cópia, segue o aviso de sem internet de sempre).
 */
object CopiasDeCifra {
    const val MAXIMO = 40

    /** Pasta usada nos testes (no app vem do contexto de [Rede.contexto]). */
    @Volatile
    var pastaDeTeste: File? = null

    private fun pasta(): File? {
        pastaDeTeste?.let { return it }
        val ctx = Rede.contexto ?: return null
        return File(ctx.cacheDir, "cifras")
    }

    fun nomeDoArquivo(url: String): String {
        val d = MessageDigest.getInstance("SHA-1").digest(url.trim().toByteArray(Charsets.UTF_8))
        return d.joinToString("") { "%02x".format(it) } + ".json"
    }

    fun gravar(url: String, b: CifraBaixada) {
        val p = pasta() ?: return
        runCatching {
            p.mkdirs()
            val f = File(p, nomeDoArquivo(url))
            val tmp = File(p, f.name + ".tmp")
            tmp.writeText(paraJson(b.copy(copiaGuardada = false)).toString(), Charsets.UTF_8)
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
            f.setLastModified(System.currentTimeMillis())
            limpar(p)
        }
    }

    fun ler(url: String): CifraBaixada? {
        val p = pasta() ?: return null
        return runCatching {
            val f = File(p, nomeDoArquivo(url))
            if (!f.isFile) null else deJson(JSONObject(f.readText(Charsets.UTF_8)))
        }.getOrNull()
    }

    /** Deixa só as [MAXIMO] cópias mais recentes. */
    private fun limpar(p: File) {
        val arquivos = p.listFiles { f -> f.isFile && f.name.endsWith(".json") } ?: return
        if (arquivos.size <= MAXIMO) return
        arquivos.sortedByDescending { it.lastModified() }.drop(MAXIMO).forEach { it.delete() }
    }

    fun paraJson(b: CifraBaixada): JSONObject = JSONObject()
        .put("titulo", b.titulo).put("artista", b.artista).put("tom", b.tom).put("texto", b.texto)
        .put("url", b.url).put("fonte", b.fonte).put("composicao", b.composicao).put("youtubeId", b.youtubeId)
        .put(
            "versoes",
            JSONArray().apply {
                b.versoes.forEach { v ->
                    put(JSONObject().put("fonte", v.fonte).put("url", v.url).put("rotulo", v.rotulo).put("detalhe", v.detalhe))
                }
            },
        )
        .put(
            "ritmos",
            JSONArray().apply {
                b.ritmos.forEach { r ->
                    put(
                        JSONObject().put("bpm", r.bpm ?: JSONObject.NULL).put("tempos", r.tempos ?: JSONObject.NULL)
                            .put("compasso", r.compasso).put("parte", r.parte).put("padrao", JSONArray(r.padrao)),
                    )
                }
            },
        )

    fun deJson(o: JSONObject): CifraBaixada? {
        val texto = o.campoTexto("texto")
        if (texto.isBlank()) return null
        val vs = o.optJSONArray("versoes")
        val versoes = if (vs == null) emptyList() else (0 until vs.length()).mapNotNull { i ->
            val v = vs.optJSONObject(i) ?: return@mapNotNull null
            val u = v.campoTexto("url")
            if (u.isBlank()) null else Versao(v.campoTexto("fonte"), u, v.campoTexto("rotulo"), v.campoTexto("detalhe"))
        }
        // cópias antigas não têm "ritmos": a lista fica vazia
        val rs = o.optJSONArray("ritmos")
        val ritmos = if (rs == null) emptyList() else (0 until rs.length()).mapNotNull { i ->
            val r = rs.optJSONObject(i) ?: return@mapNotNull null
            val bpm = if (r.isNull("bpm")) null else r.optInt("bpm").takeIf { it in 30..300 }
            val tempos = if (r.isNull("tempos")) null else r.optInt("tempos").takeIf { it in 1..12 }
            val pad = r.optJSONArray("padrao")?.let { p -> (0 until p.length()).map { p.optInt(it) } }.orEmpty()
            Ritmo(bpm, tempos, r.campoTexto("compasso"), r.campoTexto("parte"), pad)
        }
        return CifraBaixada(
            o.campoTexto("titulo").ifBlank { "Cifra" }, o.campoTexto("artista"), o.campoTexto("tom"), texto,
            o.campoTexto("url"), o.campoTexto("fonte").ifBlank { "web" }, versoes, o.campoTexto("composicao"), o.campoTexto("youtubeId"),
            ritmos = ritmos,
        )
    }
}
