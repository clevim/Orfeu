package app.orfeu

import app.orfeu.tuner.Falas
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.faixaDoDesvio
import app.orfeu.ui.screens.recadoDeAjuste
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** O recado do afinador diz o que fazer e quanto falta, sem piscar entre as frases. */
class AfinadorRecadoTest {
    @Test fun faixasDoDesvio() {
        assertEquals(0, faixaDoDesvio(-6.0, -1))
        assertEquals(1, faixaDoDesvio(20.0, -1))
        assertEquals(2, faixaDoDesvio(-45.0, -1))
        // perto do limite fica na faixa de antes (o ponteiro tremendo em 12 não troca a frase a cada leitura)
        assertEquals(0, faixaDoDesvio(13.0, 0))
        assertEquals(1, faixaDoDesvio(11.0, 1))
        assertEquals(1, faixaDoDesvio(31.5, 1))
        assertEquals(2, faixaDoDesvio(29.0, 2))
        // longe do limite troca
        assertEquals(1, faixaDoDesvio(15.0, 0))
        assertEquals(2, faixaDoDesvio(-33.0, 1))
        assertEquals(0, faixaDoDesvio(4.0, 2))
        // de "bem" direto para perto de 12 não fica preso no "bem" (pula duas faixas)
        assertEquals(0, faixaDoDesvio(-12.0, 2))
        assertEquals(2, faixaDoDesvio(40.0, faixaDoDesvio(13.0, -1)))
    }

    @Test fun recadoDizOQueFazerEQuantoFalta() {
        assertEquals("Aperte só um pouquinho", recadoDeAjuste(true, 0, "Lá").first)
        assertTrue(recadoDeAjuste(true, 0, "Lá").second.contains("Falta bem pouco"))
        assertEquals("Aperte um pouco", recadoDeAjuste(true, 1, "Lá").first)
        assertEquals("Aperte a corda", recadoDeAjuste(true, 2, "Lá").first)
        assertEquals("Solte só um pouquinho", recadoDeAjuste(false, 0, "Mi").first)
        assertEquals("Solte a corda", recadoDeAjuste(false, 2, "Mi").first)
        // a frase principal é curta (cabe em duas linhas com a letra no dobro em 320 dp)
        for (g in listOf(true, false)) for (f in 0..2) assertTrue(recadoDeAjuste(g, f, "Sol sustenido (Sol♯)").first.length <= 24)
    }

    @Test fun vozDizQuantoFalta() {
        val violao = INSTRUMENTOS.first { it.id == "violao" }.afinacoes[0].cordas
        assertEquals("Aperte só um pouquinho a corda Lá.", Falas.ajustar(true, violao[1], false, 0))
        assertEquals("Aperte um pouco a corda Lá.", Falas.ajustar(true, violao[1], false, 1))
        assertEquals("Solte mais a corda Lá.", Falas.ajustar(false, violao[1], false, 2))
        // sem dizer a faixa, a frase de antes
        assertEquals("Solte um pouco a corda Mi.", Falas.ajustar(false, violao[0], false))
    }
}
