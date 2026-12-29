package app.orfeu

import app.orfeu.data.Musica
import app.orfeu.data.Tamanhos
import app.orfeu.ui.components.linhasPorMinuto
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VelocidadeTest {
    @Test
    fun dezesseisVelocidadesDeBemDevagarABemRapido() {
        assertEquals(16, Tamanhos.VEL_MAX)
        val v = (Tamanhos.VEL_MIN..Tamanhos.VEL_MAX).map { linhasPorMinuto(it) }
        assertTrue(v.zipWithNext().all { (a, b) -> b > a })
        // mais devagar que a antiga mínima (8) e mais rápido que a antiga máxima (95)
        assertTrue(v.first() < 8f / 2)
        assertTrue(v.last() >= 2.4f * 95f)
        // as 10 de antes continuam lá, 2 casas para cima
        assertEquals(listOf(8f, 12f, 17f, 23f, 30f, 38f, 48f, 60f, 75f, 95f), v.subList(2, 12))
        // a padrão continua rolando como a antiga padrão (3 → 17 linhas por minuto)
        assertEquals(17f, linhasPorMinuto(Tamanhos.VEL_PADRAO))
    }

    @Test
    fun velocidadeGuardadaContinuaIgual() {
        assertEquals(Tamanhos.VEL_PADRAO, Tamanhos.velocidadeGravada(null, null))
        // antiga 3 (17 linhas/min) vira 5, que também é 17
        assertEquals(5, Tamanhos.velocidadeGravada(3, null))
        assertEquals(17f, linhasPorMinuto(Tamanhos.velocidadeGravada(3, null)))
        assertEquals(12, Tamanhos.velocidadeGravada(10, null))
        assertEquals(1, Tamanhos.velocidadeGravada(3, 1))
        assertEquals(Tamanhos.VEL_MAX, Tamanhos.velocidadeGravada(null, 99))
    }

    @Test
    fun musicaDoRepertorioAntigoAndaDuasCasas() {
        val antiga = JSONObject().put("titulo", "A").put("fonte", "texto").put("velocidade", 4)
        assertEquals(6, Musica.de(antiga).velocidade)
        val semVel = JSONObject().put("titulo", "A").put("fonte", "texto").put("velocidade", 0)
        assertEquals(0, Musica.de(semVel).velocidade)
        val nova = Musica(titulo = "B", fonte = "texto", velocidade = 1)
        assertEquals(1, Musica.de(nova.json()).velocidade)
    }
}
