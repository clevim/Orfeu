package app.orfeu

import app.orfeu.data.ErroHttp
import app.orfeu.data.Rede
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class RedeTest {
    /** Servidor local mínimo: responde [resposta] (ou nunca responde, se null). */
    private fun servidor(resposta: String?): ServerSocket {
        val s = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            runCatching {
                while (true) {
                    val c = s.accept()
                    thread(isDaemon = true) {
                        runCatching {
                            c.getInputStream().read(ByteArray(4096))
                            if (resposta == null) Thread.sleep(60_000)
                            else c.getOutputStream().apply { write(resposta.toByteArray()); flush() }
                            c.close()
                        }
                    }
                }
            }
        }
        return s
    }

    @Test
    fun tempoEsgotadoCancelaOPedidoNaHora() = runBlocking {
        // Antes (execute()), o withTimeout só voltava quando o site respondesse: até 25 s de espera.
        val s = servidor(null)
        val inicio = System.currentTimeMillis()
        val r = withTimeoutOrNull(500) { Rede.executar(Request.Builder().url("http://127.0.0.1:${s.localPort}/").build()) }
        assertNull(r)
        assertTrue("demorou ${System.currentTimeMillis() - inicio} ms", System.currentTimeMillis() - inicio < 3000)
        s.close()
    }

    @Test
    fun respostaDeErroViraErroHttp() = runBlocking {
        val s = servidor("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
        val e = runCatching { Rede.executar(Request.Builder().url("http://127.0.0.1:${s.localPort}/").build()) }.exceptionOrNull()
        assertEquals(404, (e as ErroHttp).codigo)
        s.close()
    }

    @Test
    fun respostaCertaDevolveOTexto() = runBlocking {
        val s = servidor("HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nContent-Length: 2\r\nConnection: close\r\n\r\nok")
        assertEquals("ok", Rede.executar(Request.Builder().url("http://127.0.0.1:${s.localPort}/").build()))
        s.close()
    }
}
