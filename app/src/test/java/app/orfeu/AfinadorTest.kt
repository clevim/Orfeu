package app.orfeu

import app.orfeu.tuner.Detector
import app.orfeu.tuner.Filtro
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.avaliar
import app.orfeu.tuner.frequencia
import app.orfeu.tuner.ordinal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class AfinadorTest {
    private val taxa = 44100
    private val violao = INSTRUMENTOS.first { it.id == "violao" }.afinacoes[0].cordas
    private val cavaco = INSTRUMENTOS.first { it.id == "cavaco" }.afinacoes[0].cordas
    private val viola = INSTRUMENTOS.first { it.id == "viola" }
    private val cebolaoMi = viola.afinacoes.first { it.nome == "Cebolão em Mi" }.cordas

    private fun cents(a: Double, b: Double) = 1200 * ln(a / b) / ln(2.0)

    /** Som parecido com corda dedilhada: harmônicos que decaem, leve inarmonicidade e chiado. */
    private fun corda(f: Double, amps: DoubleArray, ruido: Double, n: Int, semente: Int): FloatArray {
        val r = Random(semente)
        val fases = DoubleArray(amps.size) { r.nextDouble() * 2 * PI }
        return FloatArray(n) { i ->
            val t = i / taxa.toDouble()
            var s = 0.0
            for (k in amps.indices) {
                val h = k + 1
                s += amps[k] * sin(2 * PI * f * h * sqrt(1 + 0.0002 * h * h) * t + fases[k]) * exp(-t * (1 + h * 0.6))
            }
            (s * 0.3 + ruido * (r.nextDouble() * 2 - 1)).toFloat()
        }
    }

    /** Passa o som pelo mesmo caminho do app: blocos de 2048, filtro contínuo, janela de 4096. */
    private fun detectarComoOApp(som: FloatArray): List<Double> {
        val d = Detector(taxa)
        val filtro = Filtro(taxa)
        val janela = FloatArray(4096)
        val saida = mutableListOf<Double>()
        var cheio = 0
        var i = 0
        while (i + 2048 <= som.size) {
            val bloco = som.copyOfRange(i, i + 2048)
            filtro.aplicar(bloco)
            System.arraycopy(janela, 2048, janela, 0, 2048)
            System.arraycopy(bloco, 0, janela, 2048, 2048)
            cheio += 2048
            if (cheio >= 4096) saida += d.detectar(janela)
            i += 2048
        }
        return saida
    }

    private fun mediana(v: List<Double>) = v.sorted()[v.size / 2]

    @Test fun detectorComRuidoTodasAsCordas() {
        val normal = doubleArrayOf(1.0, 0.6, 0.4, 0.25, 0.15)
        val fundamentalFraca = doubleArrayOf(0.15, 1.0, 0.5, 0.4, 0.3, 0.2)
        val notas = (violao + cavaco + viola.afinacoes.flatMap { it.cordas }).flatMap { it.alvos }.toSet()
        for (midi in notas) for (amps in listOf(normal, fundamentalFraca)) for (s in 0 until 3) {
            val f = frequencia(midi)
            val lidas = detectarComoOApp(corda(f, amps, 0.08, taxa / 2, s)).filter { it > 0 }
            assertTrue("midi $midi sem leitura", lidas.size >= 5)
            val c = cents(mediana(lidas), f)
            assertTrue("midi $midi errou $c cents", abs(c) < 5)
        }
    }

    @Test fun silencioERuidoNaoViramNota() {
        val d = Detector(taxa)
        assertTrue(d.detectar(FloatArray(4096)) < 0)
        val r = Random(7)
        val chiado = FloatArray(4096) { (r.nextDouble() * 2 - 1).toFloat() * 0.2f }
        Filtro(taxa).aplicar(chiado)
        assertTrue(d.detectar(chiado) < 0)
    }

    @Test fun filtroTiraDcEAgudoMasDeixaAsNotas() {
        val filtro = Filtro(taxa)
        val n = taxa
        val dc = FloatArray(n) { 0.5f }
        filtro.aplicar(dc)
        assertTrue(abs(dc.last()) < 0.01f)
        fun ganho(hz: Double): Double {
            val fl = Filtro(taxa)
            val b = FloatArray(n) { sin(2 * PI * hz * it / taxa).toFloat() }
            fl.aplicar(b)
            val d = Detector(taxa)
            return d.volume(b, n / 2, n) / 0.7071
        }
        assertTrue(ganho(82.4) > 0.8)
        assertTrue(ganho(587.3) > 0.8)
        assertTrue(ganho(6000.0) < 0.1)
    }

    @Test fun mudaDoMiGraveParaOMiAgudo() {
        // antes o app comparava só o nome da nota e ficava preso na 6ª
        val e4 = frequencia(64)
        assertEquals(5, avaliar(e4, violao, 440, atual = 0, automatico = true).corda)
        assertEquals(0, avaliar(frequencia(40), violao, 440, atual = 5, automatico = true).corda)
        assertEquals(3, avaliar(frequencia(74), cavaco, 440, atual = 0, automatico = true).corda)
        assertEquals(0, avaliar(frequencia(62), cavaco, 440, atual = 3, automatico = true).corda)
    }

    @Test fun oitavaErradaDoDetectorNaCordaGrave() {
        // o detector leu o Mi grave uma oitava acima (fundamental fraca no microfone)
        for (atual in violao.indices) {
            val a = avaliar(frequencia(52) * 1.002, violao, 440, atual = atual, automatico = true)
            assertEquals("partindo da corda $atual", 0, a.corda)
            assertTrue(abs(a.cents - 3.5) < 0.5)
        }
        val manual = avaliar(frequencia(57) * 0.99, violao, 440, atual = 1, automatico = false)
        assertEquals(1, manual.corda)
        assertTrue(abs(manual.cents + 17.4) < 0.5)
    }

    @Test fun cordaDesafinadaContinuaSendoAAtual() {
        // Lá bem frouxo (-150 cents): não pula para o Mi
        val la = frequencia(45) * Math.pow(2.0, -150 / 1200.0)
        val a = avaliar(la, violao, 440, atual = 1, automatico = true)
        assertEquals(1, a.corda)
        assertTrue(abs(a.cents + 150) < 0.5)
        // mesmo pedido partindo de outra corda, o Lá ainda é o mais perto
        assertEquals(1, avaliar(la, violao, 440, atual = 3, automatico = true).corda)
    }

    @Test fun violaParesOitavadosESmesmaNota() {
        // bordão (corda grossa, oitava abaixo) do 5º par
        val bordao = avaliar(frequencia(47) * 1.001, cebolaoMi, 440, atual = 4, automatico = true)
        assertEquals(0, bordao.corda)
        assertTrue(abs(bordao.cents - 1.7) < 0.5)
        // a fina do 3º par é a mais aguda da viola
        assertEquals(2, avaliar(frequencia(68), cebolaoMi, 440, atual = 0, automatico = true).corda)
        // Si 3 existe no 5º e no 2º par: fica na atual, ou vai para a que falta afinar
        val si = frequencia(59)
        assertEquals(3, avaliar(si, cebolaoMi, 440, atual = 3, automatico = true).corda)
        assertEquals(0, avaliar(si, cebolaoMi, 440, atual = 0, automatico = true).corda)
        assertEquals(3, avaliar(si, cebolaoMi, 440, atual = 1, automatico = true, afinadas = setOf(0)).corda)
        assertEquals(0, avaliar(si, cebolaoMi, 440, atual = 1, automatico = true, afinadas = setOf(3)).corda)
    }

    @Test fun todasAsAfinacoesAchamCadaCorda() {
        for (inst in INSTRUMENTOS) for (af in inst.afinacoes) {
            af.cordas.forEachIndexed { i, cd ->
                for (m in cd.alvos) {
                    val a = avaliar(frequencia(m, 442) * 1.001, af.cordas, 442, atual = i, automatico = true)
                    assertEquals("${inst.id} ${af.nome} ${cd.numero}", i, a.corda)
                    assertTrue(abs(a.cents - 1.7) < 0.5)
                }
            }
        }
    }

    @Test fun laDeReferencia() {
        val a = avaliar(frequencia(45, 432), violao, 432, atual = 1, automatico = true)
        assertTrue(abs(a.cents) < 0.01)
        val b = avaliar(frequencia(45, 432), violao, 440, atual = 1, automatico = true)
        assertTrue(abs(b.cents + 31.8) < 0.5)
    }

    @Test fun ordinalParaAVoz() {
        assertEquals("quinta", ordinal("5ª"))
        assertEquals("primeira", ordinal("1ª"))
        assertEquals("x", ordinal("x"))
    }
}
