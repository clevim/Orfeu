package app.orfeu

import app.orfeu.data.Ajustes
import app.orfeu.data.Anexo
import app.orfeu.data.Atualizacao
import app.orfeu.data.Canal
import app.orfeu.data.Decisao
import app.orfeu.data.ErroAtualizacao
import app.orfeu.data.Lancamento
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import kotlin.concurrent.thread

class AtualizacaoTest {
    private val H = 60L * 60 * 1000
    private val DIA = 24 * H
    private val URL_APK = "https://github.com/clevim/Orfeu/releases/download/v1.0.1/orfeu-1.0.1.apk"

    /** Resposta real da API (v1.0.0), encurtada. */
    private val RESPOSTA = """
        {"url":"https://api.github.com/repos/clevim/Orfeu/releases/1","html_url":"https://github.com/clevim/Orfeu/releases/tag/v1.0.1",
         "tag_name":"v1.0.1","target_commitish":"8e60d539abde8a4338255997275e66d537e70134","name":"Orfeu 1.0.1","draft":false,
         "prerelease":false,"assets":[{"name":"orfeu-1.0.1.apk","size":9421888,"content_type":"application/vnd.android.package-archive",
         "browser_download_url":"$URL_APK"}],
         "body":"Novidades do Orfeu 1.0.1:\n\n- O Orfeu se atualiza sozinho pelo GitHub\n- Afinador de ukulele\n\n**Full Changelog**: https://github.com/clevim/Orfeu/compare/v1.0.0...v1.0.1"}
    """.trimIndent()

    private fun lanc(versao: String, apk: Boolean = true, pre: Boolean = false, rascunho: Boolean = false, tag: String = "v$versao", commit: String = "") =
        Lancamento(
            tag, versao, "Orfeu $versao", "", "https://github.com/clevim/Orfeu/releases/tag/$tag",
            if (apk) Anexo("orfeu-$versao.apk", URL_APK, 100) else null, pre, rascunho, commit,
        )

    // ------------------------------------------------------------------ versões

    @Test fun comparaVersoesPeloNumero() {
        assertTrue(Atualizacao.maisNova("1.0.1", "1.0.0"))
        assertTrue(Atualizacao.maisNova("1.0.10", "1.0.9"))
        assertTrue(Atualizacao.maisNova("2.0.0", "1.9.9"))
        assertTrue(Atualizacao.maisNova("v1.1", "1.0.5"))
        assertFalse(Atualizacao.maisNova("1.0.0", "1.0.0"))
        assertFalse(Atualizacao.maisNova("1.0.0", "1.0.1"))
        assertEquals(0, Atualizacao.comparar("v1.2", "1.2.0"))
        // o "-teste" do app de teste não conta
        assertEquals(0, Atualizacao.comparar("1.0.0-teste", "1.0.0"))
        assertEquals(listOf(1, 0, 1), Atualizacao.numeros("v1.0.1"))
    }

    @Test fun versaoEstranhaNuncaEMaisNova() {
        for (v in listOf("", "teste", "abc", "1..2", "1.0.0.0.1", "1.a.0", "v", "1.0.0000000")) {
            assertNull(v, Atualizacao.numeros(v))
            assertFalse(v, Atualizacao.maisNova(v, "1.0.0"))
        }
        assertNull(Atualizacao.comparar("x", "1.0.0"))
    }

    // ------------------------------------------------------------------ resposta da API

    @Test fun leARespostaDaApi() {
        val l = Atualizacao.lerLancamento(RESPOSTA)
        assertEquals("v1.0.1", l.tag)
        assertEquals("1.0.1", l.versao)
        assertEquals("Orfeu 1.0.1", l.titulo)
        assertEquals("https://github.com/clevim/Orfeu/releases/tag/v1.0.1", l.pagina)
        assertEquals("8e60d539abde8a4338255997275e66d537e70134", l.commit)
        assertEquals(Anexo("orfeu-1.0.1.apk", URL_APK, 9421888), l.apk)
        assertFalse(l.preLancamento)
        assertFalse(l.rascunho)
        // novidades em texto simples, sem a linha do Full Changelog
        assertEquals("Novidades do Orfeu 1.0.1:\n\n• O Orfeu se atualiza sozinho pelo GitHub\n• Afinador de ukulele", l.notas)
    }

    @Test fun camposNulosOuFaltandoNaoViramNull() {
        val l = Atualizacao.lerLancamento("""{"tag_name":"v1.0.2","name":null,"body":null,"html_url":null,"assets":null,"target_commitish":null}""")
        assertEquals("1.0.2", l.versao)
        assertEquals("Orfeu 1.0.2", l.titulo)
        assertEquals("", l.notas)
        assertEquals("", l.commit)
        assertEquals(Atualizacao.PAGINA_VERSOES, l.pagina)
        assertNull(l.apk)
        assertFalse(l.titulo.contains("null"))
        val vazio = Atualizacao.lerLancamento("{}")
        assertEquals("", vazio.tag)
        assertEquals(Atualizacao.PAGINA_VERSOES, vazio.pagina)
    }

    @Test fun jsonQuebradoViraErroComFrase() {
        for (j in listOf("", "<html>rate limit</html>", "[1,2]", "{\"tag_name\":")) {
            val e = runCatching { Atualizacao.lerLancamento(j) }.exceptionOrNull()
            assertTrue("$j: $e", e is ErroAtualizacao)
            assertTrue(e!!.message!!.contains("GitHub"))
        }
    }

    @Test fun preLancamentoERascunhoSaoLidos() {
        val l = Atualizacao.lerLancamento("""{"tag_name":"v2.0.0","prerelease":true,"draft":true,"assets":[]}""")
        assertTrue(l.preLancamento)
        assertTrue(l.rascunho)
        assertTrue(Atualizacao.decidirEstavel("1.0.0", l) is Decisao.EmDia)
    }

    @Test fun anexoDeOutroLugarOuSemNomeEIgnorado() {
        val l = Atualizacao.lerLancamento(
            """{"tag_name":"v1.0.1","assets":[
                {"name":"orfeu-1.0.1.apk","size":10,"browser_download_url":"https://exemplo.com/orfeu-1.0.1.apk"},
                {"name":null,"size":10,"browser_download_url":"$URL_APK"},
                {"name":"orfeu-1.0.1.apk","size":-5,"browser_download_url":"http://github.com/clevim/Orfeu/releases/download/v1.0.1/orfeu-1.0.1.apk"}]}""",
        )
        assertNull(l.apk)
        val ok = Atualizacao.lerLancamento("""{"tag_name":"v1.0.1","assets":[{"name":"orfeu-1.0.1.apk","browser_download_url":"$URL_APK"}]}""")
        assertEquals(0L, ok.apk!!.tamanho)
    }

    // ------------------------------------------------------------------ escolha do APK

    @Test fun escolheOApkCertoDoCanal() {
        val p = "https://github.com/clevim/Orfeu/releases/download/"
        val anexos = listOf(
            Anexo("notas.txt", p + "v1.0.1/notas.txt", 1),
            Anexo("orfeu-teste-abc1234.apk", p + "v1.0.1/orfeu-teste-abc1234.apk", 2),
            Anexo("outro.apk", p + "v1.0.1/outro.apk", 3),
            Anexo("orfeu-1.0.1.apk", p + "v1.0.1/orfeu-1.0.1.apk", 4),
        )
        assertEquals("orfeu-1.0.1.apk", Atualizacao.escolherApk(anexos, "1.0.1", Canal.ESTAVEL)?.nome)
        // sem o de nome certo: qualquer .apk que não seja o de teste
        assertEquals("outro.apk", Atualizacao.escolherApk(anexos.dropLast(1), "1.0.1", Canal.ESTAVEL)?.nome)
        assertNull(Atualizacao.escolherApk(anexos.take(2), "1.0.1", Canal.ESTAVEL))
        assertEquals("orfeu-teste-abc1234.apk", Atualizacao.escolherApk(anexos, "", Canal.TESTE)?.nome)
        assertNull(Atualizacao.escolherApk(emptyList(), "1.0.1", Canal.ESTAVEL))
        // maiúsculas no nome
        assertEquals("Orfeu-1.0.1.APK", Atualizacao.escolherApk(listOf(Anexo("Orfeu-1.0.1.APK", p + "v1.0.1/Orfeu-1.0.1.APK", 5)), "1.0.1", Canal.ESTAVEL)?.nome)
    }

    // ------------------------------------------------------------------ decisão

    @Test fun decideParaOAppNormal() {
        assertTrue(Atualizacao.decidirEstavel("1.0.0", lanc("1.0.1")) is Decisao.Oferecer)
        assertTrue(Atualizacao.decidirEstavel("1.0.1", lanc("1.0.1")) is Decisao.EmDia)
        assertTrue(Atualizacao.decidirEstavel("1.0.2", lanc("1.0.1")) is Decisao.EmDia)
        assertTrue(Atualizacao.decidirEstavel("1.0.0", lanc("1.0.1", apk = false)) is Decisao.SemApk)
        assertTrue(Atualizacao.decidirEstavel("1.0.0", lanc("1.0.1", pre = true)) is Decisao.EmDia)
        assertTrue(Atualizacao.decidirEstavel("1.0.0", lanc("1.0.1", rascunho = true)) is Decisao.EmDia)
        assertTrue(Atualizacao.decidirEstavel("1.0.0", lanc("abc", tag = "abc")) is Decisao.NaoSei)
        // a Release "teste" nunca é oferecida ao app normal
        assertTrue(Atualizacao.decidirEstavel("1.0.0", lanc("", tag = "teste", commit = "abcdef1234")) is Decisao.EmDia)
    }

    @Test fun decideParaOAppDeTestePeloCommit() {
        val t = lanc("", tag = "teste", commit = "8e60d539abde8a4338255997275e66d537e70134")
        assertTrue(Atualizacao.decidirTeste("8e60d539abde8a4338255997275e66d537e70134", t) is Decisao.EmDia)
        assertTrue(Atualizacao.decidirTeste("8E60D53", t) is Decisao.EmDia)
        assertTrue(Atualizacao.decidirTeste("1234567890abcdef", t) is Decisao.Oferecer)
        // gerado fora do GitHub (sem commit): não dá para saber, não oferece
        assertTrue(Atualizacao.decidirTeste("", t) is Decisao.NaoSei)
        assertTrue(Atualizacao.decidirTeste("1234567890abcdef", t.copy(commit = "")) is Decisao.NaoSei)
        assertTrue(Atualizacao.decidirTeste("1234567890abcdef", lanc("1.0.1")) is Decisao.NaoSei)
        assertTrue(Atualizacao.decidirTeste("1234567890abcdef", t.copy(apk = null)) is Decisao.SemApk)
        // o canal certo decide
        assertTrue(Atualizacao.decidir(Canal.TESTE, "1.0.0", "1234567890abcdef", t) is Decisao.Oferecer)
        assertTrue(Atualizacao.decidir(Canal.ESTAVEL, "1.0.0", "1234567890abcdef", t) is Decisao.EmDia)
    }

    @Test fun canalPeloPacote() {
        assertEquals(Canal.ESTAVEL, Atualizacao.canal("app.orfeu"))
        assertEquals(Canal.TESTE, Atualizacao.canal("app.orfeu.teste"))
    }

    @Test fun nomeEChaveDaVersao() {
        assertEquals("1.0.1", lanc("1.0.1").nomeCurto)
        assertEquals("1.0.1", lanc("1.0.1").chave)
        val t = lanc("", tag = "teste", commit = "8e60d539abde8a43")
        assertEquals("de teste 8e60d53", t.nomeCurto)
        assertEquals("teste-8e60d539abde", t.chave)
        assertEquals("orfeu-1.0.1.apk", Atualizacao.nomeArquivo(lanc("1.0.1")))
        assertEquals("orfeu-teste-8e60d539abde.apk", Atualizacao.nomeArquivo(t))
    }

    // ------------------------------------------------------------------ não insistir

    @Test fun procuraNoMaximoUmaVezPorDia() {
        val t0 = 1_800_000_000_000L
        assertTrue(Atualizacao.deveProcurar(0, t0))
        assertFalse(Atualizacao.deveProcurar(t0, t0 + H))
        assertFalse(Atualizacao.deveProcurar(t0, t0 + 19 * H))
        assertTrue(Atualizacao.deveProcurar(t0, t0 + 20 * H))
        // relógio voltou no tempo: procura
        assertTrue(Atualizacao.deveProcurar(t0, t0 - H))
    }

    @Test fun depoisEscondePorTresDiasSoAMesmaVersao() {
        val t0 = 1_800_000_000_000L
        assertTrue(Atualizacao.deveAvisar("1.0.1", "", 0, t0))
        assertFalse(Atualizacao.deveAvisar("1.0.1", "1.0.1", t0, t0 + H))
        assertFalse(Atualizacao.deveAvisar("1.0.1", "1.0.1", t0, t0 + 2 * DIA + 23 * H))
        assertTrue(Atualizacao.deveAvisar("1.0.1", "1.0.1", t0, t0 + 3 * DIA))
        // saiu outra versão: aparece na hora
        assertTrue(Atualizacao.deveAvisar("1.0.2", "1.0.1", t0, t0 + H))
        // relógio voltou no tempo: aparece
        assertTrue(Atualizacao.deveAvisar("1.0.1", "1.0.1", t0, t0 - H))
    }

    @Test fun baixaSozinhoSoNoWifiComOAjusteLigado() {
        assertTrue(Atualizacao.baixarSozinho(Canal.ESTAVEL, ligado = true, wifi = true, avisar = true))
        assertFalse(Atualizacao.baixarSozinho(Canal.ESTAVEL, ligado = true, wifi = false, avisar = true))
        assertFalse(Atualizacao.baixarSozinho(Canal.ESTAVEL, ligado = false, wifi = true, avisar = true))
        assertFalse(Atualizacao.baixarSozinho(Canal.ESTAVEL, ligado = true, wifi = true, avisar = false))
        assertFalse(Atualizacao.baixarSozinho(Canal.TESTE, ligado = true, wifi = true, avisar = true))
    }

    @Test fun ajustesNovosTemPadraoCerto() {
        val a = Ajustes()
        assertTrue(a.atualizarSozinho)
        assertEquals(0L, a.ultimaChecagem)
        assertEquals("", a.adiadaChave)
        assertEquals(0L, a.adiadaEm)
    }

    // ------------------------------------------------------------------ novidades

    @Test fun novidadesDoGitHubViramTextoSimples() {
        val corpo = "## What's Changed\r\n* Afinador de **ukulele** by @clevim in https://github.com/clevim/Orfeu/pull/3\r\n" +
            "* Veja [a página](https://exemplo.com) e `código` ![foto](https://x/y.png)\r\n\r\n\r\n" +
            "## New Contributors\r\n* @fulano made their first contribution\r\n\r\n**Full Changelog**: https://github.com/clevim/Orfeu/compare/v1.0.0...v1.0.1"
        val n = Atualizacao.notasSimples(corpo)
        assertEquals("• Afinador de ukulele\n• Veja a página e código", n)
        assertFalse(n.contains("http"))
        assertFalse(n.contains("**"))
        assertEquals("", Atualizacao.notasSimples(""))
        assertEquals("", Atualizacao.notasSimples("**Full Changelog**: https://github.com/clevim/Orfeu/commits/v1.0.0"))
    }

    @Test fun previaSemCabecalhoNemLinhaEmBranco() {
        assertEquals("• A\n• B", Atualizacao.previaNotas("Novidades do Orfeu 1.0.1:\n\n• A\n\n• B"))
        assertEquals("Novidades do Orfeu 1.0.1:", Atualizacao.previaNotas("Novidades do Orfeu 1.0.1:"))
        assertEquals("Corrige o afinador", Atualizacao.previaNotas("\nCorrige o afinador\n"))
        assertEquals("", Atualizacao.previaNotas(""))
    }

    @Test fun novidadesLongasSaoCortadas() {
        val corpo = (1..80).joinToString("\n") { "- Mudança número $it com um texto mais comprido" }
        val n = Atualizacao.notasSimples(corpo)
        assertTrue(n.length <= Atualizacao.MAX_NOTAS + 2)
        assertTrue(n.endsWith("…"))
        assertTrue(n.startsWith("• Mudança número 1 "))
        val umaSo = Atualizacao.notasSimples("x".repeat(1000), max = 50)
        assertTrue(umaSo.length <= 50)
        assertTrue(umaSo.endsWith("…"))
    }

    // ------------------------------------------------------------------ assinatura e arquivos

    @Test fun comparaAssinaturas() {
        val a = "0E:1D"
        val b = "AA:BB"
        assertEquals(true, Atualizacao.mesmaAssinatura(setOf(a), setOf(a)))
        assertEquals(false, Atualizacao.mesmaAssinatura(setOf(a), setOf(b)))
        // chave trocada com rotação: o certificado antigo está no histórico do novo
        assertEquals(true, Atualizacao.mesmaAssinatura(setOf(a), setOf(b), historicoNovo = setOf(a, b)))
        assertNull(Atualizacao.mesmaAssinatura(setOf(a), emptySet()))
        assertNull(Atualizacao.mesmaAssinatura(emptySet(), setOf(a)))
    }

    @Test fun impressaoDigitalNoFormatoDoKeytool() {
        val i = Atualizacao.impressao("abc".toByteArray())
        assertEquals("BA:78:16:BF:8F:01:CF:EA:41:41:40:DE:5D:AE:22:23:B0:03:61:A3:96:17:7A:9C:B4:10:FF:61:F2:00:15:AD", i)
        assertEquals("BA:78:16:BF … F2:00:15:AD", Atualizacao.impressaoCurta(i))
        assertEquals("AB:CD", Atualizacao.impressaoCurta("AB:CD"))
    }

    @Test fun soGuardaOApkDeVersaoMaisNova() {
        assertTrue(Atualizacao.manterArquivo("orfeu-1.0.1.apk", "1.0.0", Canal.ESTAVEL))
        assertFalse(Atualizacao.manterArquivo("orfeu-1.0.1.apk", "1.0.1", Canal.ESTAVEL))
        assertFalse(Atualizacao.manterArquivo("orfeu-1.0.1.apk.part", "1.0.0", Canal.ESTAVEL))
        assertFalse(Atualizacao.manterArquivo("orfeu-teste-abc.apk", "1.0.0", Canal.ESTAVEL))
        assertFalse(Atualizacao.manterArquivo("orfeu-1.0.1.apk", "1.0.0", Canal.TESTE))
        assertFalse(Atualizacao.manterArquivo("lixo.apk", "1.0.0", Canal.ESTAVEL))
    }

    @Test fun errosDoGitHubTemFraseClara() {
        assertTrue(Atualizacao.mensagemHttp(403, "0").limite)
        assertTrue(Atualizacao.mensagemHttp(429, null).limite)
        assertTrue(Atualizacao.mensagemHttp(404, null).message!!.contains("Ainda não há versão"))
        assertFalse(Atualizacao.mensagemHttp(500, null).limite)
    }

    // ------------------------------------------------------------------ rede (servidor local)

    /** Servidor local que responde [cabecalho] e depois [corpo] a cada pedido. */
    private fun servidor(cabecalho: String, corpo: ByteArray = ByteArray(0)): ServerSocket {
        val s = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            runCatching {
                while (true) {
                    val c = s.accept()
                    thread(isDaemon = true) {
                        runCatching {
                            c.getInputStream().read(ByteArray(8192))
                            c.getOutputStream().apply { write(cabecalho.toByteArray()); write(corpo); flush() }
                            c.close()
                        }
                    }
                }
            }
        }
        return s
    }

    private fun pasta(): File = Files.createTempDirectory("orfeu-atualizacao").toFile()

    @Test fun baixaOArquivoInteiroComProgresso() = runBlocking {
        val dados = ByteArray(300_000) { (it % 251).toByte() }
        val s = servidor("HTTP/1.1 200 OK\r\nContent-Length: ${dados.size}\r\nConnection: close\r\n\r\n", dados)
        val destino = File(pasta(), "orfeu-1.0.1.apk")
        var ultimo = 0L to 0L
        var vezes = 0
        Atualizacao.baixar("http://127.0.0.1:${s.localPort}/a.apk", destino, dados.size.toLong(), { f, t -> ultimo = f to t; vezes++ })
        assertTrue(destino.readBytes().contentEquals(dados))
        assertEquals(dados.size.toLong() to dados.size.toLong(), ultimo)
        assertTrue("avisou $vezes vezes", vezes in 2..110)
        assertFalse(File(destino.parentFile, destino.name + ".part").exists())
        s.close()
    }

    @Test fun downloadIncompletoNaoDeixaArquivo() = runBlocking {
        val dados = ByteArray(1000) { 1 }
        val s = servidor("HTTP/1.1 200 OK\r\nConnection: close\r\n\r\n", dados)
        val destino = File(pasta(), "orfeu-1.0.1.apk")
        // a Release diz 5000 bytes, chegaram 1000
        val e = runCatching { Atualizacao.baixar("http://127.0.0.1:${s.localPort}/a.apk", destino, 5000, { _, _ -> }) }.exceptionOrNull()
        assertTrue("$e", e is ErroAtualizacao)
        assertFalse(destino.exists())
        assertFalse(File(destino.parentFile, destino.name + ".part").exists())
        s.close()
    }

    @Test fun downloadMaiorQueOEsperadoPara() = runBlocking {
        val dados = ByteArray(5000) { 1 }
        val s = servidor("HTTP/1.1 200 OK\r\nContent-Length: 5000\r\nConnection: close\r\n\r\n", dados)
        val destino = File(pasta(), "orfeu-1.0.1.apk")
        val e = runCatching { Atualizacao.baixar("http://127.0.0.1:${s.localPort}/a.apk", destino, 1000, { _, _ -> }) }.exceptionOrNull()
        assertTrue("$e", e is ErroAtualizacao)
        assertFalse(destino.exists())
        s.close()
    }

    @Test fun downloadComErroHttpViraFrase() = runBlocking {
        val s = servidor("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
        val destino = File(pasta(), "orfeu-1.0.1.apk")
        val e = runCatching { Atualizacao.baixar("http://127.0.0.1:${s.localPort}/a.apk", destino, 10, { _, _ -> }) }.exceptionOrNull()
        assertTrue("$e", e is ErroAtualizacao)
        assertTrue(e!!.message!!.contains("não está mais no GitHub"))
        assertFalse(destino.exists())
        s.close()
    }

    @Test fun consultaLeAVersaoEOLimiteDoGitHub() = runBlocking {
        val corpo = RESPOSTA.toByteArray()
        val ok = servidor("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${corpo.size}\r\nConnection: close\r\n\r\n", corpo)
        val l = Atualizacao.consultar(Canal.ESTAVEL, "http://127.0.0.1:${ok.localPort}/releases/latest")
        assertEquals("1.0.1", l.versao)
        assertNotNull(l.apk)
        ok.close()
        val limite = servidor("HTTP/1.1 403 Forbidden\r\nX-RateLimit-Remaining: 0\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
        val e = runCatching { Atualizacao.consultar(Canal.ESTAVEL, "http://127.0.0.1:${limite.localPort}/releases/latest") }.exceptionOrNull()
        assertTrue("$e", e is ErroAtualizacao && e.limite)
        limite.close()
    }
}
