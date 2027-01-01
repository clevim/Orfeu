package app.orfeu

import app.orfeu.data.Fontes
import app.orfeu.data.Tamanhos
import app.orfeu.data.Versao
import app.orfeu.learn.Levadas
import app.orfeu.learn.Sugestao
import app.orfeu.tuner.CAVACO_LIGADO
import app.orfeu.ui.components.trastesDaEscada
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bugs achados na revisão antes da 1.0.1 (cada teste reprova no código de antes da correção). */
class Bugs101Test {

    /** A conta de antes (traste de 3 dp, cada vão 0,94 do anterior), para mostrar o defeito. */
    private fun folgasAntigas(total: Int, largura: Float, px: Float): List<Float> {
        val razao = 0.94f
        var soma = 0f
        var e = 1f
        repeat(total - 1) { soma += e; e *= razao }
        var vao = (largura - 3 * px) / soma
        val folgas = ArrayList<Float>()
        repeat(total - 1) { folgas += vao - 3 * px; vao *= razao }
        return folgas
    }

    @Test
    fun escadaDe16TrastesAntigaEncostavaOsUltimos() {
        // 60 dp a 2x: 120 px. Com a conta antiga os últimos vãos ficam menores que o traste (folga negativa).
        val f = folgasAntigas(Tamanhos.VEL_MAX, 120f, 2f)
        assertTrue("a conta antiga deveria encostar trastes: $f", f.count { it <= 0f } >= 4)
    }

    @Test
    fun escadaDe16TrastesDeixaFundoEntreTodos() {
        for (dens in listOf(1.5f, 2f, 2.625f, 3f, 4f)) {
            val largura = 60 * dens
            val (barra, xs) = trastesDaEscada(Tamanhos.VEL_MAX, largura, 3 * dens, dens)
            assertEquals(Tamanhos.VEL_MAX, xs.size)
            assertTrue(barra > 0f)
            for (k in 1 until xs.size) {
                val folga = xs[k] - xs[k - 1] - barra
                assertTrue("densidade $dens, traste $k: folga $folga px", folga >= dens - 0.01f)
            }
            // cabe na faixa e os vãos encolhem (como num braço)
            assertTrue(xs.last() + barra <= largura + 0.01f)
            assertTrue(xs[1] - xs[0] > xs.last() - xs[xs.size - 2])
        }
    }

    @Test
    fun escadaPequenaContinuaComTrasteGrosso() {
        val (barra, xs) = trastesDaEscada(6, 120f, 6f, 2f)
        assertEquals(6f, barra, 0.001f)
        assertEquals(6, xs.size)
        assertEquals(0f, xs[0], 0.001f)
        assertTrue(trastesDaEscada(0, 120f, 6f, 2f).second.isEmpty())
        assertEquals(1, trastesDaEscada(1, 120f, 6f, 2f).second.size)
    }

    @Test
    fun batidasNaoMostramLevadaDoCavaquinhoDesligado() {
        val ids = Sugestao.levadasLigadas().map { it.id }
        assertEquals(CAVACO_LIGADO, "samba" in ids)
        // as outras ficam (a bossa é do violão, a toada da viola, as gerais de todos)
        assertTrue(ids.containsAll(listOf("marcha", "valsa", "toada", "pop", "guarania", "bossa")))
        assertEquals(Levadas.TODAS.count { it.instrumento != "cavaco" || CAVACO_LIGADO }, ids.size)
    }

    @Test
    fun musicaQueNaoAbreNaoPulaParaVersaoDeCavaquinho() {
        if (CAVACO_LIGADO) return
        val principal = "https://www.cifraclub.com.br/artista/musica/"
        val versoes = listOf(
            Versao("cifraclub", principal, "Principal"),
            Versao("cifraclub", principal + "cifra-cavaco.html", "Cavaquinho"),
            Versao("cifraclub", principal + "simplificada.html", "Simplificada"),
        )
        val est = mapOf(principal to false, principal + "cifra-cavaco.html" to true)
        // o que a página da música faz agora quando a versão tocada na busca não abre
        val escolhida = Fontes.ordenarVersoes(Fontes.versoesVisiveis(versoes, manter = principal), est).firstOrNull { est[it.url] != false }?.url
        assertFalse("não pode abrir a do cavaquinho: $escolhida", escolhida?.contains("cavaco") == true)
        // e antes (a lista sem filtro) abria a do cavaquinho escondido
        val antes = Fontes.ordenarVersoes(versoes, est).firstOrNull { est[it.url] != false }?.url
        assertTrue(antes?.contains("cavaco") == true)
    }
}
