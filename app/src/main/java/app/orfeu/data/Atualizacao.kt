package app.orfeu.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// =============================================================================================
// Atualização pelo GitHub: a parte que não depende do Android (testada na JVM).
// O que fala com o Android (instalar, conferir a assinatura, avisar a tela) fica em Atualizador.kt.
// =============================================================================================

/** Um arquivo anexado à Release (o APK). [tamanho] 0 quando o GitHub não disse. */
data class Anexo(val nome: String, val url: String, val tamanho: Long)

/**
 * Uma versão publicada no GitHub. [versao] é o número da tag sem o "v" ("1.0.1"); na versão de teste
 * (tag "teste") fica vazio e quem manda é o [commit] de onde o APK saiu.
 */
data class Lancamento(
    val tag: String,
    val versao: String,
    val titulo: String,
    /** novidades em texto simples e curto (sem Markdown nem links) */
    val notas: String,
    /** página da Release no navegador */
    val pagina: String,
    val apk: Anexo?,
    val preLancamento: Boolean,
    val rascunho: Boolean,
    val commit: String,
) {
    /** Como a versão aparece para a pessoa: "1.0.1" ou "de teste 8e60d53". */
    val nomeCurto: String get() = if (tag == Atualizacao.TAG_TESTE) "de teste ${commit.take(7)}" else versao

    /** O que se guarda quando a pessoa toca em "Depois" (a mesma versão não volta a aparecer por 3 dias). */
    val chave: String get() = if (tag == Atualizacao.TAG_TESTE) "teste-${commit.take(12)}" else versao
}

/** O que fazer com o que o GitHub respondeu. */
sealed interface Decisao {
    /** Há versão nova com APK para baixar. */
    data class Oferecer(val l: Lancamento) : Decisao
    /** A instalada já é a última (ou mais nova que a publicada). */
    data class EmDia(val l: Lancamento?) : Decisao
    /** Há versão nova, mas a Release ainda não tem o APK (o GitHub ainda está gerando). */
    data class SemApk(val l: Lancamento) : Decisao
    /** Não dá para saber (versão de teste sem o commit gravado, tag estranha). */
    data class NaoSei(val motivo: String) : Decisao
}

/** Canal de atualização: o app normal segue as versões; o de teste (app.orfeu.teste) segue o APK de teste. */
enum class Canal { ESTAVEL, TESTE }

/** Resposta ruim do GitHub, já com a frase para mostrar. [limite]: o GitHub pediu para esperar. */
class ErroAtualizacao(mensagem: String, val limite: Boolean = false) : Exception(mensagem)

object Atualizacao {
    const val REPO = "clevim/Orfeu"
    const val TAG_TESTE = "teste"
    const val API_ULTIMA = "https://api.github.com/repos/$REPO/releases/latest"
    const val API_TESTE = "https://api.github.com/repos/$REPO/releases/tags/$TAG_TESTE"
    const val PAGINA_VERSOES = "https://github.com/$REPO/releases"
    private const val PREFIXO_DOWNLOAD = "https://github.com/$REPO/releases/download/"

    /** Procura sozinho no máximo uma vez a cada 20 h (abrir o app várias vezes no dia não pergunta de novo). */
    const val INTERVALO_MS = 20L * 60 * 60 * 1000
    /** "Depois": a mesma versão só volta a aparecer no Início depois de 3 dias. */
    const val ADIAR_MS = 3L * 24 * 60 * 60 * 1000
    /** Tamanho máximo das novidades mostradas. */
    const val MAX_NOTAS = 600

    fun canal(pacote: String): Canal = if (pacote.endsWith(".teste")) Canal.TESTE else Canal.ESTAVEL

    // ------------------------------------------------------------------ versões

    /**
     * Números da versão: "v1.0.1" e "1.0.1-teste" viram [1, 0, 1]. Parte que não é número (ou versão vazia)
     * devolve null: uma tag estranha nunca é tida como "mais nova".
     */
    fun numeros(v: String): List<Int>? {
        var s = v.trim()
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1)
        val corte = s.indexOfFirst { it == '-' || it == '+' || it == ' ' }
        if (corte >= 0) s = s.substring(0, corte)
        if (s.isEmpty()) return null
        val partes = s.split('.')
        if (partes.size > 4) return null
        return partes.map { p -> if (p.isEmpty() || p.length > 6 || !p.all { it in '0'..'9' }) return null else p.toInt() }
    }

    /** Compara duas versões (1.0.10 é maior que 1.0.9; 1.0 é igual a 1.0.0). Versão inválida: null. */
    fun comparar(a: String, b: String): Int? {
        val x = numeros(a) ?: return null
        val y = numeros(b) ?: return null
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 }.compareTo(y.getOrElse(i) { 0 })
            if (d != 0) return d
        }
        return 0
    }

    /** [nova] é maior que [instalada]? Se alguma não for uma versão de verdade, não. */
    fun maisNova(nova: String, instalada: String): Boolean = (comparar(nova, instalada) ?: 0) > 0

    // ------------------------------------------------------------------ resposta da API

    /**
     * Lê a resposta de /releases/latest ou /releases/tags/teste. Campos que faltam ou vêm null ficam vazios.
     * JSON que não é um objeto: [ErroAtualizacao].
     */
    fun lerLancamento(json: String, canal: Canal = Canal.ESTAVEL): Lancamento {
        val o = try {
            JSONObject(json)
        } catch (e: JSONException) {
            throw ErroAtualizacao("A resposta do GitHub veio diferente do esperado. Tente de novo mais tarde.")
        }
        val tag = o.campoTexto("tag_name").trim()
        val versao = if (tag == TAG_TESTE) "" else tag.removePrefix("v").removePrefix("V").trim()
        val anexos = mutableListOf<Anexo>()
        val arr = o.optJSONArray("assets")
        if (arr != null) for (i in 0 until arr.length()) {
            val a = arr.optJSONObject(i) ?: continue
            val nome = a.campoTexto("name")
            val url = a.campoTexto("browser_download_url")
            if (nome.isEmpty() || url.isEmpty()) continue
            anexos += Anexo(nome, url, a.optLong("size", 0L).coerceAtLeast(0L))
        }
        return Lancamento(
            tag = tag,
            versao = versao,
            titulo = o.campoTexto("name").ifEmpty { if (versao.isNotEmpty()) "Orfeu $versao" else "Orfeu" },
            notas = notasSimples(o.campoTexto("body")),
            pagina = o.campoTexto("html_url").takeIf { it.startsWith("https://github.com/") } ?: PAGINA_VERSOES,
            apk = escolherApk(anexos, versao, canal),
            preLancamento = o.optBoolean("prerelease", false),
            rascunho = o.optBoolean("draft", false),
            commit = o.campoTexto("target_commitish").trim(),
        )
    }

    /**
     * O APK da Release: primeiro o de nome certo ("orfeu-1.0.1.apk" ou "orfeu-teste-<commit>.apk"), senão
     * qualquer .apk do canal. Só vale endereço https do próprio repositório no GitHub.
     */
    fun escolherApk(anexos: List<Anexo>, versao: String, canal: Canal): Anexo? {
        val apks = anexos.filter { it.nome.lowercase().endsWith(".apk") && it.url.startsWith(PREFIXO_DOWNLOAD) }
        return when (canal) {
            Canal.ESTAVEL -> apks.firstOrNull { versao.isNotEmpty() && it.nome.equals("orfeu-$versao.apk", ignoreCase = true) }
                ?: apks.firstOrNull { !it.nome.lowercase().contains("teste") }
            Canal.TESTE -> apks.firstOrNull { it.nome.lowercase().startsWith("orfeu-teste") } ?: apks.firstOrNull()
        }
    }

    /** Decide para o app normal: só versões publicadas (nem rascunho nem pré-lançamento) e mais novas. */
    fun decidirEstavel(instalada: String, l: Lancamento): Decisao {
        if (l.rascunho || l.preLancamento || l.tag == TAG_TESTE) return Decisao.EmDia(null)
        if (numeros(l.versao) == null) return Decisao.NaoSei("A versão publicada tem um número estranho (${l.tag.ifEmpty { "sem nome" }}).")
        if (!maisNova(l.versao, instalada)) return Decisao.EmDia(l)
        return if (l.apk == null) Decisao.SemApk(l) else Decisao.Oferecer(l)
    }

    /**
     * Decide para o app de teste: compara o commit de onde ele saiu com o commit do APK de teste publicado.
     * Sem o commit gravado (gerado fora do GitHub), não dá para saber.
     */
    fun decidirTeste(commitInstalado: String, l: Lancamento): Decisao {
        if (l.tag != TAG_TESTE || l.rascunho) return Decisao.NaoSei("Não há APK de teste publicado.")
        val meu = commitInstalado.trim().lowercase()
        val dele = l.commit.trim().lowercase()
        if (meu.length < 7) return Decisao.NaoSei("Esta versão de teste foi gerada fora do GitHub; não dá para comparar.")
        if (dele.length < 7) return Decisao.NaoSei("O APK de teste publicado não diz de onde saiu.")
        if (dele.startsWith(meu) || meu.startsWith(dele)) return Decisao.EmDia(l)
        return if (l.apk == null) Decisao.SemApk(l) else Decisao.Oferecer(l)
    }

    fun decidir(canal: Canal, versaoInstalada: String, commitInstalado: String, l: Lancamento): Decisao =
        if (canal == Canal.TESTE) decidirTeste(commitInstalado, l) else decidirEstavel(versaoInstalada, l)

    // ------------------------------------------------------------------ quando perguntar e quando avisar

    /** Já passou o intervalo desde a última procura? (Relógio que voltou no tempo também conta.) */
    fun deveProcurar(ultima: Long, agora: Long): Boolean = ultima <= 0L || agora < ultima || agora - ultima >= INTERVALO_MS

    /**
     * Mostra o aviso no Início? Não, se a pessoa tocou "Depois" nesta mesma versão há menos de 3 dias.
     * Versão nova (outra chave) aparece na hora.
     */
    fun deveAvisar(chave: String, adiadaChave: String, adiadaEm: Long, agora: Long): Boolean {
        if (adiadaChave.isEmpty() || chave != adiadaChave) return true
        return agora < adiadaEm || agora - adiadaEm >= ADIAR_MS
    }

    /** Baixa sozinha? Só no app normal, com o ajuste ligado, no Wi-Fi e se a pessoa não adiou esta versão. */
    fun baixarSozinho(canal: Canal, ligado: Boolean, wifi: Boolean, avisar: Boolean): Boolean =
        canal == Canal.ESTAVEL && ligado && wifi && avisar

    // ------------------------------------------------------------------ novidades em texto simples

    /**
     * Corpo da Release (Markdown do GitHub) em texto simples e curto: sem títulos "#", negrito, links,
     * endereços, "by @fulano in https://…" e a linha "Full Changelog". Itens viram "• ".
     */
    fun notasSimples(corpo: String, max: Int = MAX_NOTAS): String {
        val linhas = mutableListOf<String>()
        for (bruta in corpo.replace("\r\n", "\n").replace('\r', '\n').split('\n')) {
            var s = bruta.trim()
            if (s.contains("Full Changelog", ignoreCase = true) || s.contains("made their first contribution") || s.startsWith("<!--")) continue
            while (s.startsWith("#")) s = s.substring(1)
            s = s.trim()
            var item = false
            if (s.startsWith("- ") || s.startsWith("* ") || s.startsWith("+ ")) {
                item = true
                s = s.substring(2).trim()
            }
            s = semLinks(s).replace("**", "").replace("__", "").replace("`", "")
            val por = s.indexOf(" by @")
            if (por > 0) s = s.substring(0, por)
            s = s.split(' ').filter { p -> !p.startsWith("http://") && !p.startsWith("https://") && !p.startsWith("@") }.joinToString(" ").trim()
            if (s == "What's Changed" || s == "New Contributors") continue
            if (s.isEmpty()) {
                if (linhas.isNotEmpty() && linhas.last().isNotEmpty()) linhas += ""
                continue
            }
            linhas += if (item) "• $s" else s
        }
        while (linhas.isNotEmpty() && linhas.last().isEmpty()) linhas.removeAt(linhas.size - 1)
        val sb = StringBuilder()
        for (l in linhas) {
            val mais = if (sb.isEmpty()) l.length else l.length + 1
            if (sb.length + mais > max) {
                // A primeira linha sozinha já passa: corta a linha. Senão, para antes dela.
                return if (sb.isEmpty()) l.take(max - 1).trimEnd() + "…" else sb.append("\n…").toString()
            }
            if (sb.isNotEmpty()) sb.append('\n')
            sb.append(l)
        }
        return sb.toString()
    }

    /**
     * Prévia das novidades para o aviso e os Ajustes: sem linhas em branco e sem o cabeçalho
     * "Novidades do Orfeu 1.0.1:" (a tela já diz a versão).
     */
    fun previaNotas(notas: String): String {
        val linhas = notas.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        val semTitulo = if (linhas.size > 1 && linhas[0].startsWith("Novidades", ignoreCase = true) && linhas[0].endsWith(":")) linhas.drop(1) else linhas
        return semTitulo.joinToString("\n")
    }

    /** "[texto](endereço)" vira "texto"; "![imagem](endereço)" some. */
    private fun semLinks(s: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val imagem = s[i] == '!' && i + 1 < s.length && s[i + 1] == '['
            val ini = if (imagem) i + 1 else i
            if (ini < s.length && s[ini] == '[') {
                val fecha = s.indexOf("](", ini)
                val fim = if (fecha > 0) s.indexOf(')', fecha + 2) else -1
                if (fecha > 0 && fim > 0) {
                    if (!imagem) sb.append(s, ini + 1, fecha)
                    i = fim + 1
                    continue
                }
            }
            sb.append(s[i])
            i++
        }
        return sb.toString()
    }

    // ------------------------------------------------------------------ rede

    /** Cliente sem o teto de 40 s do pedido inteiro (o APK tem ~10 MB e o celular pode estar devagar). */
    val clienteDownload: OkHttpClient by lazy {
        Rede.cliente.newBuilder().callTimeout(0, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    }

    private const val AGENTE = "Orfeu-atualizador (app Android)"

    /** Frase para uma resposta de erro da API do GitHub. */
    fun mensagemHttp(codigo: Int, restante: String?): ErroAtualizacao = when {
        codigo == 429 || (codigo == 403 && restante == "0") ->
            ErroAtualizacao("O GitHub pediu para esperar um pouco antes de procurar de novo. Tente daqui a uma hora.", limite = true)
        codigo == 404 -> ErroAtualizacao("Ainda não há versão publicada no GitHub.")
        codigo == 403 -> ErroAtualizacao("O GitHub recusou o pedido agora. Tente de novo mais tarde.", limite = true)
        codigo >= 500 -> ErroAtualizacao("O GitHub está com problema agora. Tente de novo mais tarde.")
        else -> ErroAtualizacao("O GitHub respondeu com erro (código $codigo). Tente de novo mais tarde.")
    }

    /** Pergunta ao GitHub pela última versão do [canal]. Sem internet: IOException. Resposta ruim: [ErroAtualizacao]. */
    suspend fun consultar(canal: Canal, url: String = if (canal == Canal.TESTE) API_TESTE else API_ULTIMA): Lancamento {
        val req = Request.Builder().url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", AGENTE)
            .build()
        val texto = chamar(Rede.cliente, req) { r ->
            if (!r.isSuccessful) throw mensagemHttp(r.code, r.header("X-RateLimit-Remaining"))
            r.body?.string().orEmpty()
        }
        return withContext(Dispatchers.Default) { lerLancamento(texto, canal) }
    }

    /**
     * Baixa [url] para [destino] (primeiro num ".part", que só vira o arquivo final se veio inteiro).
     * [tamanho] > 0: o arquivo precisa ter exatamente esse tamanho. [progresso] recebe (baixado, total).
     * Cancelar a corrotina cancela o download e apaga o pedaço.
     */
    suspend fun baixar(url: String, destino: File, tamanho: Long, progresso: (Long, Long) -> Unit, cliente: OkHttpClient = clienteDownload) {
        val parte = File(destino.parentFile, destino.name + ".part")
        try {
            withContext(Dispatchers.IO) {
                destino.parentFile?.mkdirs()
                parte.delete()
                val req = Request.Builder().url(url).header("User-Agent", AGENTE).header("Accept", "application/octet-stream").build()
                val chamada = cliente.newCall(req)
                // A leitura é bloqueante: um vigia cancela o pedido na hora em que a corrotina for cancelada
                // (senão um "Parar" esperaria o próximo pedaço chegar, até 60 s).
                val vigia = launch { try { awaitCancellation() } finally { chamada.cancel() } }
                try {
                    chamada.execute().use { r ->
                        if (!r.isSuccessful) throw ErroAtualizacao(
                            if (r.code == 404) "O arquivo da versão nova não está mais no GitHub. Procure de novo." else "O download falhou (código ${r.code}). Tente de novo.",
                        )
                        val corpo = r.body ?: throw ErroAtualizacao("O download veio vazio. Tente de novo.")
                        val total = if (tamanho > 0) tamanho else corpo.contentLength().coerceAtLeast(0L)
                        var feito = 0L
                        var avisado = -1L
                        corpo.byteStream().use { ent ->
                            parte.outputStream().use { sai ->
                                val buf = ByteArray(64 * 1024)
                                while (true) {
                                    ensureActive()
                                    val n = ent.read(buf)
                                    if (n < 0) break
                                    sai.write(buf, 0, n)
                                    feito += n
                                    if (tamanho > 0 && feito > tamanho) throw ErroAtualizacao("O arquivo baixado veio maior que o esperado. Tente de novo.")
                                    // Avisa a tela a cada 1% (ou 256 KB sem o total), não a cada pedacinho.
                                    val passo = if (total > 0) total / 100 else 256L * 1024
                                    if (feito - avisado >= passo.coerceAtLeast(1)) {
                                        avisado = feito
                                        progresso(feito, total)
                                    }
                                }
                                sai.fd.sync()
                            }
                        }
                        progresso(feito, total)
                        if (tamanho > 0 && feito != tamanho) throw ErroAtualizacao("O download parou no meio. Tente de novo (de preferência no Wi-Fi).")
                    }
                } finally {
                    vigia.cancel()
                }
                destino.delete()
                if (!parte.renameTo(destino)) throw IOException("não deu para renomear")
            }
        } finally {
            parte.delete()
        }
    }

    /** Pedido assíncrono que para quando a corrotina é cancelada. */
    private suspend fun <T> chamar(cliente: OkHttpClient, req: Request, ler: (Response) -> T): T = suspendCancellableCoroutine { cont ->
        val c = cliente.newCall(req)
        cont.invokeOnCancellation { c.cancel() }
        c.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val r = try {
                    response.use { Result.success(ler(it)) }
                } catch (e: Throwable) {
                    Result.failure(e)
                }
                if (cont.isActive) r.fold({ cont.resume(it) }, { cont.resumeWithException(it) })
            }
        })
    }

    // ------------------------------------------------------------------ assinatura

    /** Impressão digital SHA-256 de um certificado (bytes DER), em "AB:CD:…". */
    fun impressao(der: ByteArray): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(der).joinToString(":") { "%02X".format(it) }

    /** Versão curta para mostrar nos Ajustes: "0E:1D:73:00 … 39:51:AA:0C". */
    fun impressaoCurta(completa: String): String {
        val p = completa.split(':')
        return if (p.size <= 8) completa else p.take(4).joinToString(":") + " … " + p.takeLast(4).joinToString(":")
    }

    /**
     * A versão nova pode instalar por cima? Mesmo conjunto de certificados, ou (rotação de chave) o certificado
     * instalado está no histórico do novo. [novos] vazio: não deu para ler (o Android confere de novo na instalação).
     */
    fun mesmaAssinatura(instalados: Set<String>, novos: Set<String>, historicoNovo: Set<String> = emptySet()): Boolean? {
        if (instalados.isEmpty() || novos.isEmpty()) return null
        if (instalados == novos) return true
        if (instalados.size == 1 && instalados.first() in historicoNovo) return true
        return false
    }

    /** Nome do arquivo baixado para a versão (usado para reaproveitar um download já feito). */
    fun nomeArquivo(l: Lancamento): String = if (l.tag == TAG_TESTE) "orfeu-teste-${l.commit.take(12)}.apk" else "orfeu-${l.versao}.apk"

    /**
     * Arquivos da pasta de atualização que podem ficar: só o APK de uma versão mais nova que a instalada
     * (baixado e ainda não instalado). O resto (versão já instalada, pedaços, teste) é apagado.
     */
    fun manterArquivo(nome: String, instalada: String, canal: Canal): Boolean {
        if (canal != Canal.ESTAVEL || !nome.startsWith("orfeu-") || !nome.endsWith(".apk") || nome.startsWith("orfeu-teste")) return false
        val v = nome.removePrefix("orfeu-").removeSuffix(".apk")
        return maisNova(v, instalada)
    }
}
