package app.orfeu

import app.orfeu.data.BuscaLetra
import app.orfeu.data.Casamento
import app.orfeu.data.Lrc
import app.orfeu.data.Lrclib
import app.orfeu.data.RegistroLrclib
import app.orfeu.music.Impressao
import app.orfeu.music.TempoDeLinha
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.json.JSONObject
import java.io.File
import java.net.ServerSocket
import java.nio.file.Files
import java.util.Collections

/** Letras inventadas (o repositório é público): nada aqui é letra de música de verdade. */
class LetraSincronizadaTest {

    // ---------- LRC ----------

    @Test fun lrcSimples() {
        val l = Lrc.ler("[00:01.50]Abre a porteira, compadre\n[00:05.25]que o gado quer passar")
        assertEquals(listOf(1500L, 5250L), l.map { it.tempoMs })
        assertEquals("Abre a porteira, compadre", l[0].texto)
    }

    @Test fun lrcCasosEstranhos() {
        val bruto = "\uFEFF[ar:Tião Inventado]\r\n[ti:Porteira de Teste]\r\n[length: 03:12]\r\n" +
            "[00:10.00][01:20.00]Ô porteira velha\r\n" +
            "[00:14]range devagar\r\n" +
            "[00:18.5]quem passa não volta\r\n" +
            "[00:22.123]pro mesmo lugar\r\n" +
            "[00:26:50]formato antigo\r\n" +
            "[00:30.00]\r\n" +
            "[00:31.00]<00:31.00>Palavra <00:31.60>por <00:32.10>palavra\r\n" +
            "linha sem marca nenhuma\r\n" +
            "[xx:yy]lixo\r\n" +
            "[00:99.00]segundo errado\r\n" +
            "[00:35.00] [00:40.00] com espaço entre as marcas\r\n"
        val l = Lrc.ler(bruto)
        val tempos = l.map { it.tempoMs }
        assertEquals(tempos.sorted(), tempos)
        assertEquals(listOf(10_000L, 14_000L, 18_500L, 22_123L, 26_500L, 30_000L, 31_000L, 35_000L, 40_000L, 80_000L), tempos)
        assertEquals("Ô porteira velha", l.last().texto)
        assertEquals("", l.first { it.tempoMs == 30_000L }.texto)
        assertEquals("Palavra por palavra", l.first { it.tempoMs == 31_000L }.texto)
        assertEquals("com espaço entre as marcas", l.first { it.tempoMs == 40_000L }.texto)
        assertTrue(l.none { it.texto.contains("lixo") || it.texto.contains("errado") || it.texto.contains("sem marca") })
    }

    @Test fun lrcOffset() {
        // positivo adianta a letra (tira do tempo); negativo atrasa; nunca fica abaixo de zero
        assertEquals(listOf(0L, 4_750L), Lrc.ler("[offset:+250]\n[00:00.10]a\n[00:05.00]b").map { it.tempoMs })
        assertEquals(listOf(5_500L), Lrc.ler("[offset:-500]\n[00:05.00]b").map { it.tempoMs })
        assertEquals(emptyList<Any>(), Lrc.ler(""))
        assertEquals(emptyList<Any>(), Lrc.ler("só texto\nsem tempo"))
    }

    @Test fun marcaDeTempo() {
        assertEquals(62_500L, Lrc.tempo("01:02.5"))
        assertEquals(62_050L, Lrc.tempo("01:02:05"))
        assertEquals(600_000L, Lrc.tempo("10:00"))
        assertNull(Lrc.tempo("ar:fulano"))
        assertNull(Lrc.tempo("-00:01.00"))
        assertNull(Lrc.tempo("1:2:3:4"))
    }

    // ---------- escolha pela duração ----------

    private fun reg(id: Long, d: Double, inst: Boolean = false, comTempo: Boolean = true) = RegistroLrclib(
        id, "t", "a", "", d, inst,
        if (comTempo) listOf(TempoDeLinha(1000, Impressao.de("uma linha")), TempoDeLinha(3000, Impressao.de("outra linha"))) else emptyList(),
    )

    @Test fun escolheADuracaoMaisPerto() {
        val c = listOf(reg(1, 180.0), reg(2, 192.4), reg(3, 240.0))
        val e = Lrclib.escolherPorDuracao(c, 192.0)!!
        assertEquals(2L, e.registro.id)
        assertEquals(Casamento.ACOMPANHA, e.casamento)
        assertTrue(e.acompanha)
        assertEquals(Casamento.ACOMPANHA, Lrclib.casamento(c, 194.0))
        val aprox = Lrclib.escolherPorDuracao(c, 196.5)!!
        assertEquals(Casamento.APROXIMADO, aprox.casamento)
        assertFalse(aprox.acompanha)
        assertNull(Lrclib.escolherPorDuracao(c, 210.0))
        assertEquals(Casamento.NAO, Lrclib.casamento(c, 210.0))
        assertNull(Lrclib.escolherPorDuracao(c, 0.0))
    }

    @Test fun instrumentalESemTempoNaoContam() {
        val c = listOf(reg(1, 192.0, inst = true, comTempo = false), reg(2, 192.0, comTempo = false), reg(3, 196.0))
        val e = Lrclib.escolherPorDuracao(c, 192.0)!!
        assertEquals(3L, e.registro.id)
        assertEquals(Casamento.APROXIMADO, e.casamento)
    }

    // ---------- cliente com servidor local ----------

    private lateinit var pasta: File
    private var servidor: java.net.ServerSocket? = null
    private val pedidos = Collections.synchronizedList(mutableListOf<String>())
    private val agentes = Collections.synchronizedList(mutableListOf<String>())

    @Before fun antes() {
        pasta = Files.createTempDirectory("letras").toFile()
        Lrclib.pastaDeTeste = pasta
    }

    @After fun depois() {
        servidor?.close()
        Lrclib.pastaDeTeste = null
        Lrclib.base = "https://lrclib.net"
        Lrclib.agora = { System.currentTimeMillis() }
        pasta.deleteRecursively()
    }

    private val lrcInventado = "[00:05.00]Abre a porteira, compadre\\n[00:09.00]que o gado quer passar\\n[00:13.00]a lua vem subindo a serra"

    private fun registroJson(id: Int, duracao: Double, synced: String? = lrcInventado, inst: Boolean = false) =
        """{"id":$id,"trackName":"Porteira de Teste","artistName":"Tião Inventado","albumName":"Disco","duration":$duracao,""" +
            """"instrumental":$inst,"plainLyrics":null,"syncedLyrics":${if (synced == null) "null" else "\"$synced\""}}"""

    /**
     * Sobe um servidor local; [resposta] devolve (código, corpo) para cada caminho com consulta. Feito com ServerSocket
     * porque o com.sun.net.httpserver não existe no classpath dos testes do Android (o build do GitHub não compilava).
     */
    private fun subir(resposta: (String) -> Pair<Int, String>) {
        val s = java.net.ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"))
        Thread {
            while (!s.isClosed) {
                val c = try { s.accept() } catch (e: java.io.IOException) { break }
                try {
                    c.use { sock ->
                        val entrada = sock.getInputStream().bufferedReader(Charsets.ISO_8859_1)
                        val linha = entrada.readLine() ?: return@use
                        var agente = ""
                        while (true) {
                            val h = entrada.readLine() ?: break
                            if (h.isEmpty()) break
                            if (h.startsWith("User-Agent:", ignoreCase = true)) agente = h.substringAfter(':').trim()
                        }
                        val alvo = linha.split(' ').getOrElse(1) { "/" }.let { if ('?' in it) it else "$it?" }
                        pedidos += alvo
                        agentes += agente
                        val (cod, corpo) = resposta(alvo)
                        val b = corpo.toByteArray()
                        val saida = sock.getOutputStream()
                        saida.write(("HTTP/1.1 $cod X\r\nContent-Type: application/json\r\nContent-Length: ${b.size}\r\nConnection: close\r\n\r\n").toByteArray(Charsets.ISO_8859_1))
                        saida.write(b)
                        saida.flush()
                    }
                } catch (e: java.io.IOException) {
                }
            }
        }.apply { isDaemon = true }.start()
        servidor = s
        Lrclib.base = "http://127.0.0.1:${s.localPort}"
    }

    private val nao404 = 404 to """{"code":404,"name":"TrackNotFound","message":"Failed to find specified track"}"""

    @Test fun getAchaDeCaraEGuardaNoAparelho() = runBlocking {
        subir { alvo -> if (alvo.startsWith("/api/get")) 200 to registroJson(7, 192.0) else nao404 }
        val r = Lrclib.buscar("Tião Inventado", "Porteira de Teste", 192.6)
        assertTrue(r.toString(), r is BuscaLetra.Achou)
        val e = (r as BuscaLetra.Achou).escolha
        assertEquals(7L, e.registro.id)
        assertEquals(Casamento.ACOMPANHA, e.casamento)
        assertEquals(listOf(5000L, 9000L, 13000L), e.registro.linhas.map { it.tempoMs })
        assertFalse(r.doCache)
        // pedido com cantor, música e duração (arredondada) e o nome do app no User-Agent
        assertTrue(pedidos[0], pedidos[0].contains("artist_name=Ti%C3%A3o%20Inventado") && pedidos[0].contains("duration=193"))
        assertTrue(agentes.all { it.startsWith("Orfeu") && it.contains("github.com/clevim/Orfeu") })
        // a segunda vez vem do aparelho, sem pedir de novo
        val n = pedidos.size
        val r2 = Lrclib.buscar("tiao inventado", "PORTEIRA DE TESTE!", 192.6)
        assertTrue(r2 is BuscaLetra.Achou && r2.doCache)
        assertEquals(n, pedidos.size)
        // o cache não guarda o texto da letra
        val gravado = pasta.listFiles()!!.filter { it.name.endsWith(".json") }.joinToString("") { it.readText() }
        assertFalse(gravado.contains("porteira", ignoreCase = true) && gravado.contains("compadre", ignoreCase = true))
        assertFalse(gravado.contains("gado"))
    }

    @Test fun getNaoAchaEABuscaEscolhePelaDuracao() = runBlocking {
        subir { alvo ->
            when {
                alvo.startsWith("/api/get") -> nao404
                alvo.startsWith("/api/search") -> 200 to "[${registroJson(1, 240.0)},${registroJson(2, 195.0)},${registroJson(3, 191.0, synced = null)}]"
                else -> nao404
            }
        }
        val r = Lrclib.buscar("Tião Inventado", "Porteira de Teste", 192.0)
        val e = (r as BuscaLetra.Achou).escolha
        assertEquals(2L, e.registro.id)
        assertEquals(Casamento.APROXIMADO, e.casamento)
        assertEquals(3.0, e.diferencaSeg, 0.001)
    }

    @Test fun nadaEmLugarNenhumENaoPerguntaDeNovo() = runBlocking {
        subir { alvo -> if (alvo.startsWith("/api/search")) 200 to "[]" else nao404 }
        assertEquals(BuscaLetra.NaoAchou(), Lrclib.buscar("Fulano", "Canção Inventada", 180.0))
        assertEquals(3, pedidos.size)
        assertEquals(BuscaLetra.NaoAchou(), Lrclib.buscar("Fulano", "Canção Inventada", 180.0))
        assertEquals(3, pedidos.size)
        // o "não tem" vence em uma semana: depois pergunta de novo
        Lrclib.agora = { System.currentTimeMillis() + 8L * 24 * 3600 * 1000 }
        Lrclib.buscar("Fulano", "Canção Inventada", 180.0)
        assertEquals(6, pedidos.size)
    }

    @Test fun instrumental() = runBlocking {
        subir { alvo -> if (alvo.startsWith("/api/get")) 200 to registroJson(9, 180.0, synced = null, inst = true) else 200 to "[]" }
        assertEquals(BuscaLetra.NaoAchou(instrumental = true), Lrclib.buscar("Fulano", "Tema Inventado", 180.0))
    }

    @Test fun siteComErro() = runBlocking {
        subir { 500 to "erro" }
        assertEquals(BuscaLetra.Falhou(500), Lrclib.buscar("Fulano", "Canção Inventada", 180.0))
        // erro não fica guardado: a próxima vez pergunta de novo
        val n = pedidos.size
        Lrclib.buscar("Fulano", "Canção Inventada", 180.0)
        assertTrue(pedidos.size > n)
    }

    @Test fun jsonEstranho() = runBlocking {
        subir { 200 to "<html>manutenção</html>" }
        assertEquals(BuscaLetra.NaoAchou(), Lrclib.buscar("Fulano", "Canção Inventada", 180.0))
        assertTrue(Lrclib.lerResposta("{quebrado").isEmpty())
        assertTrue(Lrclib.lerResposta("""[1, "x", {"id":3,"duration":"longa","syncedLyrics":12}]""").all { !it.temTempo })
    }

    @Test fun semInternet() = runBlocking {
        // porta que ninguém escuta
        val porta = ServerSocket(0).use { it.localPort }
        Lrclib.base = "http://127.0.0.1:$porta"
        assertEquals(BuscaLetra.SemInternet, Lrclib.buscar("Fulano", "Canção Inventada", 180.0))
        assertNull(Lrclib.candidatos("Fulano", "Canção Inventada"))
    }

    @Test fun candidatosParaMarcarAsGravacoes() = runBlocking {
        subir { 200 to "[${registroJson(1, 192.0)},${registroJson(2, 280.0)},${registroJson(3, 100.0, synced = null)}]" }
        val c = Lrclib.candidatos("Tião Inventado", "Porteira de Teste")
        assertNotNull(c)
        assertEquals(listOf(1L, 2L), c!!.map { it.id })
        assertEquals(Casamento.ACOMPANHA, Lrclib.casamento(c, 193.0))
        assertEquals(Casamento.ACOMPANHA, Lrclib.casamento(c, 279.0))
        assertEquals(Casamento.NAO, Lrclib.casamento(c, 230.0))
        val n = pedidos.size
        Lrclib.candidatos("Tião Inventado", "Porteira de Teste")
        assertEquals(n, pedidos.size)
    }

    @Test fun registroIdaEVoltaNoJson() {
        val r = Lrclib.lerRegistro(JSONObject(registroJson(5, 181.5)))!!
        val volta = Lrclib.registroDeJson(Lrclib.registroParaJson(r))!!
        assertEquals(r.linhas.map { it.tempoMs }, volta.linhas.map { it.tempoMs })
        assertEquals(1f, Impressao.semelhanca(r.linhas[0].impressao, volta.linhas[0].impressao), 0.0001f)
        assertEquals(181.5, volta.duracaoSeg, 0.0001)
    }
}
