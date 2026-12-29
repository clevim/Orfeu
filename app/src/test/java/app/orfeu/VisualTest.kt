package app.orfeu

import app.orfeu.ui.components.dedilhado
import app.orfeu.ui.components.nomeTomExibir
import app.orfeu.ui.components.rotuloTom
import app.orfeu.ui.components.textoVelocidade
import app.orfeu.ui.components.tituloFaixaAcordes
import app.orfeu.ui.components.zeroLimpo
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Partes de lógica do sistema visual (rodada 4, parte A). */
class VisualTest {

    @Test
    fun tomComNomeFalado() {
        assertEquals("Tom G (Sol)", rotuloTom("G"))
        assertEquals("Tom Am (Lá menor)", rotuloTom("Am"))
        assertEquals("Tom Bb (Si bemol)", rotuloTom("Bb"))
        assertEquals("Tom F#m (Fá sustenido menor)", rotuloTom("F#m"))
        assertEquals("", rotuloTom(""))
        assertEquals("Si bemol", nomeTomExibir("Bb"))
        assertEquals("Dó", nomeTomExibir("C"))
    }

    @Test
    fun velocidadeIgualEmTodoLugar() {
        assertEquals("2 de 10", textoVelocidade(2))
    }

    @Test
    fun zeroSemRiscoSoNosZeros() {
        val t = zeroLimpo("440 Hz")
        assertEquals("440 Hz", t.text)
        assertEquals(1, t.spanStyles.size)
        assertEquals(2, t.spanStyles[0].start)
        assertTrue(zeroLimpo("Asa Branca").spanStyles.isEmpty())
    }

    @Test
    fun tituloDaFaixaDeAcordes() {
        assertEquals("Acordes para violão", tituloFaixaAcordes(0, 0))
        assertEquals("Acordes para viola caipira · Cebolão em Mi", tituloFaixaAcordes(1, 0))
        assertEquals("Acordes para viola caipira · Cebolão em Ré", tituloFaixaAcordes(1, 1))
        assertEquals("Acordes para cavaquinho", tituloFaixaAcordes(2, 0))
    }

    @Test
    fun dedosDosAcordesAbertos() {
        // C x32010: 2ª corda dedo 1, 4ª dedo 2, 5ª dedo 3
        assertArrayEquals(intArrayOf(0, 3, 2, 0, 1, 0), dedilhado(listOf(-1, 3, 2, 0, 1, 0)).dedo)
        // Am x02210: 2ª dedo 1, 4ª dedo 2, 3ª dedo 3
        assertArrayEquals(intArrayOf(0, 0, 2, 3, 1, 0), dedilhado(listOf(-1, 0, 2, 2, 1, 0)).dedo)
        // D xx0232: 3ª dedo 1, 1ª dedo 2, 2ª dedo 3 (sem pestana: bastam 3 dedos)
        val d = dedilhado(listOf(-1, -1, 0, 2, 3, 2))
        assertArrayEquals(intArrayOf(0, 0, 0, 1, 3, 2), d.dedo)
        assertNull(d.pestana)
    }

    @Test
    fun pestanaQuandoFaltamDedos() {
        // F 133211: pestana na 1ª casa da 6ª à 1ª corda; 3ª corda dedo 2, 5ª dedo 3, 4ª dedo 4
        val f = dedilhado(listOf(1, 3, 3, 2, 1, 1))
        assertEquals(Triple(1, 0, 5), f.pestana)
        assertArrayEquals(intArrayOf(0, 3, 4, 2, 0, 0), f.dedo)
        // Bm x24432: pestana na 2ª casa da 5ª à 1ª corda
        val bm = dedilhado(listOf(-1, 2, 4, 4, 3, 2))
        assertEquals(Triple(2, 1, 5), bm.pestana)
        assertArrayEquals(intArrayOf(0, 0, 3, 4, 2, 0), bm.dedo)
    }

    @Test
    fun travaSeparaAbrirDeVoltar() {
        var agora = 1_000L
        val t = Trava { agora }
        assertTrue(t.podeAbrir("musica"))
        // toque duplo na mesma tela: segundo ignorado
        agora += 100
        assertFalse(t.podeAbrir("musica"))
        // outra tela logo em seguida: abre
        assertTrue(t.podeAbrir("cifra"))
        // Voltar logo depois de abrir: não é engolido
        agora += 50
        assertTrue(t.podeVoltar())
        // dois Voltar seguidos: o segundo é ignorado
        agora += 100
        assertFalse(t.podeVoltar())
        // abrir outra tela logo depois de um Voltar: abre (antes era engolido)
        assertTrue(t.podeAbrir("cifra"))
        agora += Trava.JANELA
        assertTrue(t.podeVoltar())
    }
}
