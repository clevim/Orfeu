package app.orfeu

import app.orfeu.music.Acordes
import app.orfeu.music.Formas
import app.orfeu.tuner.Detector
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.desvio
import app.orfeu.tuner.frequencia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class LogicaTest {
    @Test fun transpoe() {
        assertEquals("A", Acordes.transpor("G", 2))
        assertEquals("C#m7/G#", Acordes.transpor("Bm7/F#", 2))
        assertEquals("A#", Acordes.transpor("Bb", 0).let { Acordes.transpor("A", 1) })
        assertEquals("F#  E7", Acordes.transporLinha("E  D7", 2))
    }

    @Test fun reconheceLinhas() {
        assertTrue(Acordes.linhaDeAcordes("G        D7    Em"))
        assertTrue(Acordes.linhaDeAcordes("  C7(9)   F/A"))
        assertFalse(Acordes.linhaDeAcordes("Lá no alto da serra"))
        assertFalse(Acordes.linhaDeAcordes("A viola responde"))
    }

    @Test fun listaAcordes() {
        val t = "G         D7\nLá no alto\nC   G\n"
        assertEquals(listOf("A", "E7", "D"), Acordes.acordesDoTexto(t, 2))
    }

    @Test fun formasDeTodosInstrumentos() {
        for (inst in INSTRUMENTOS) {
            val af = inst.afinacoes[0].cordas.map { it.midi }
            for (a in listOf("C", "D", "E", "F", "G", "A", "B", "Am", "Em", "Dm", "D7", "G7", "A7", "F#m", "Bb", "C#m")) {
                val f = Formas.forma(a, inst.id, af)
                assertNotNull("${inst.id} $a", f)
                assertEquals(af.size, f!!.casas.size)
            }
        }
    }

    @Test fun formaCalculadaTemNotasCertas() {
        val af = INSTRUMENTOS.first { it.id == "cavaco" }.afinacoes[0].cordas.map { it.midi }
        val f = Formas.forma("C", "cavaco", af)!!
        val notas = f.casas.mapIndexed { i, c -> (af[i] + c) % 12 }.toSet()
        assertEquals(setOf(0, 4, 7), notas)
    }

    @Test fun detectorAchaNotas() {
        val d = Detector(44100)
        for (midi in listOf(40, 45, 50, 55, 59, 64, 62, 67, 71, 74)) {
            val f = frequencia(midi)
            val buf = FloatArray(4096) { i -> (0.5 * sin(2 * PI * f * i / 44100) + 0.25 * sin(4 * PI * f * i / 44100) + 0.1 * sin(6 * PI * f * i / 44100)).toFloat() }
            val achou = d.detectar(buf)
            assertTrue("midi $midi esperado $f achou $achou", abs(1200 * kotlin.math.ln(achou / f) / kotlin.math.ln(2.0)) < 5)
        }
    }

    @Test fun desvioViolaIgnoraOitava() {
        val corda = INSTRUMENTOS.first { it.id == "viola" }.afinacoes[0].cordas[0]
        val f = frequencia(corda.midi - 12) * 1.003
        assertTrue(abs(desvio(f, corda, 440, true) - 5.2) < 1)
    }
}
