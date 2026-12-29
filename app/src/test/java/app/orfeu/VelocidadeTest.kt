package app.orfeu

import app.orfeu.data.Tamanhos
import app.orfeu.ui.components.linhasPorMinuto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VelocidadeTest {
    @Test
    fun velocidadesSobemAteDez() {
        assertEquals(10, Tamanhos.VEL_MAX)
        val v = (Tamanhos.VEL_MIN..Tamanhos.VEL_MAX).map { linhasPorMinuto(it) }
        assertTrue(v.zipWithNext().all { (a, b) -> b > a })
        // As 6 de antes continuam iguais (a velocidade guardada nas músicas não muda).
        assertEquals(listOf(8f, 12f, 17f, 23f, 30f, 38f), v.take(6))
        assertTrue(v.last() >= 2.5f * 38f)
    }
}
