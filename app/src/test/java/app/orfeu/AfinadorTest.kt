package app.orfeu

import app.orfeu.tuner.Acompanhador
import app.orfeu.tuner.Detector
import app.orfeu.tuner.Estimativa
import app.orfeu.tuner.Mpm
import app.orfeu.tuner.Ouvido
import app.orfeu.tuner.PassaAlta
import app.orfeu.tuner.duracaoDaFala
import app.orfeu.tuner.faixaDe
import app.orfeu.tuner.fontesDeAudio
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

    // ---------------- Caminho novo: passa-alta do instrumento + MPM + acompanhador ----------------

    /** Corda dedilhada sintética em qualquer taxa: harmônicos com decaimento, leve inarmonicidade e chiado. */
    private fun som(taxaS: Int, f: Double, amps: DoubleArray, amplitude: Double, ruido: Double, segundos: Double, semente: Int, decai: Boolean = true): FloatArray {
        val r = Random(semente)
        val fases = DoubleArray(amps.size) { r.nextDouble() * 2 * PI }
        val soma = amps.sum()
        val n = (taxaS * segundos).toInt()
        return FloatArray(n) { i ->
            val t = i / taxaS.toDouble()
            var s = 0.0
            for (k in amps.indices) {
                val h = k + 1
                val env = if (decai) exp(-t * (0.8 + h * 0.5)) else 1.0
                s += amps[k] * sin(2 * PI * f * h * sqrt(1 + 0.0002 * h * h) * t + fases[k]) * env
            }
            (s / soma * amplitude + ruido * (r.nextDouble() * 2 - 1)).toFloat()
        }
    }

    /** Passa o som pelo [Ouvido] em blocos de 2048 (como o app) e devolve as frequências aceitas. */
    private fun ouvirTudo(o: Ouvido, som: FloatArray): List<Double> {
        val saida = mutableListOf<Double>()
        var i = 0
        while (i + 2048 <= som.size) {
            val bloco = som.copyOfRange(i, i + 2048)
            val f = o.ouvir(bloco, 2048, (i + 2048) * 1000L / o.taxa)
            if (f != null && f > 0) saida += f
            i += 2048
        }
        return saida
    }

    private val inst = { id: String -> INSTRUMENTOS.first { it.id == id } }
    private val SENO = doubleArrayOf(1.0)
    private val NORMAL = doubleArrayOf(1.0, 0.6, 0.4, 0.25, 0.15)
    /** Corda grave no microfone de celular: fundamental quase sumida, harmônicos fortes. */
    private val FUNDAMENTAL_FRACA = doubleArrayOf(0.12, 1.0, 0.8, 0.55, 0.35, 0.2)

    private fun conferir(id: String, notas: Collection<Int>, taxaS: Int, amplitude: Double, ruido: Double) {
        for (midi in notas) for ((nomeTimbre, amps) in listOf("seno" to SENO, "normal" to NORMAL, "fundamental fraca" to FUNDAMENTAL_FRACA)) for (s in 0 until 2) {
            val f = frequencia(midi)
            val o = Ouvido(taxaS, inst(id))
            val lidas = ouvirTudo(o, som(taxaS, f, amps, amplitude, ruido, 1.2, s))
            val ctx = "$id midi $midi $nomeTimbre ${taxaS}Hz amp $amplitude ruído $ruido"
            assertTrue("$ctx: poucas leituras (${lidas.size})", lidas.size >= 8)
            val m = mediana(lidas)
            val nota = Math.round(69 + 12 * ln(m / 440.0) / ln(2.0)).toInt()
            assertEquals("$ctx: nota (lido $m Hz)", midi, nota)
            assertTrue("$ctx: errou ${cents(m, f)} cents", abs(cents(m, f)) <= 3)
            // quase todas as leituras na nota certa (nada de oitava pulando no meio)
            val certas = lidas.count { abs(cents(it, f)) <= 25 }
            assertTrue("$ctx: só $certas de ${lidas.size} na nota", certas >= lidas.size * 0.9)
        }
    }

    private val notasViolao = violao.flatMap { it.alvos }.toSet()
    private val notasViola = cebolaoMi.flatMap { it.alvos }.toSet()
    private val notasCavaco = cavaco.flatMap { it.alvos }.toSet()

    @Test fun ouvidoViolaoLimpoEComRuido() {
        conferir("violao", notasViolao, 48000, 0.3, 0.0)
        conferir("violao", notasViolao, 48000, 0.3, 0.05)
        conferir("violao", notasViolao, 44100, 0.3, 0.05)
    }

    @Test fun ouvidoViolaCebolaoLimpoEComRuido() {
        conferir("viola", notasViola, 48000, 0.3, 0.0)
        conferir("viola", notasViola, 48000, 0.3, 0.05)
        conferir("viola", notasViola, 44100, 0.3, 0.05)
    }

    /** Ukulele: Sol agudo (G4-C4-E4-A4) e Sol grave (G3), as duas afinações no mesmo ouvido. */
    private val notasUkulele = inst("ukulele").afinacoes.flatMap { af -> af.cordas.flatMap { it.alvos } }.toSet()

    @Test fun ouvidoUkuleleLimpoEComRuido() {
        assertEquals(setOf(67, 60, 64, 69, 55), notasUkulele)
        conferir("ukulele", notasUkulele, 48000, 0.3, 0.0)
        conferir("ukulele", notasUkulele, 48000, 0.3, 0.05)
        conferir("ukulele", notasUkulele, 44100, 0.3, 0.05)
        conferir("ukulele", notasUkulele, 48000, 0.01, 0.001)
    }

    @Test fun ouvidoCavaquinhoLimpoEComRuido() {
        conferir("cavaco", notasCavaco, 48000, 0.3, 0.0)
        conferir("cavaco", notasCavaco, 48000, 0.3, 0.05)
        conferir("cavaco", notasCavaco, 44100, 0.3, 0.05)
    }

    @Test fun ouvidoSinalFraco() {
        // celular longe do violão, fonte sem ganho (UNPROCESSED): amplitude 0,01 com um chiado bem baixo
        conferir("violao", notasViolao, 48000, 0.01, 0.001)
        conferir("viola", notasViola, 48000, 0.01, 0.001)
        conferir("cavaco", notasCavaco, 48000, 0.01, 0.001)
        conferir("violao", notasViolao, 44100, 0.01, 0.0)
    }

    @Test fun ouvidoSilencioERuidoNaoViramNota() {
        for (id in listOf("violao", "viola", "cavaco", "ukulele")) {
            val o = Ouvido(48000, inst(id))
            assertTrue(ouvirTudo(o, FloatArray(48000)).isEmpty())
            val r = Random(3)
            val chiado = FloatArray(48000 * 2) { ((r.nextDouble() * 2 - 1) * 0.2).toFloat() }
            val lidas = ouvirTudo(Ouvido(48000, inst(id)), chiado)
            assertTrue("$id: chiado virou nota ${lidas.size} vezes", lidas.size <= 1)
        }
    }

    @Test fun faixaECortePorInstrumento() {
        val v = faixaDe(inst("violao"))
        assertTrue(abs(v.corteHz - 70.0) < 1)
        assertTrue(v.minHz < 82.4 && v.maxHz > 659)
        val vi = faixaDe(inst("viola"))
        assertTrue(vi.corteHz in 80.0..95.0)
        assertTrue(vi.minHz < frequencia(43))
        val c = faixaDe(inst("cavaco"))
        assertEquals(200.0, c.corteHz, 0.01)
        assertTrue(c.minHz < 293.7 && c.maxHz > 587)
    }

    @Test fun passaAltaTiraORoncoEDeixaACordaGrave() {
        fun ganho(hz: Double, corte: Double): Double {
            val n = 48000
            val b = FloatArray(n) { sin(2 * PI * hz * it / 48000).toFloat() }
            PassaAlta(48000, corte).aplicarDoRepouso(b)
            return Detector(48000).volume(b, n / 2, n) / 0.7071
        }
        assertTrue(ganho(30.0, 70.0) < 0.25)
        assertTrue(ganho(82.4, 70.0) > 0.7)
        assertTrue(ganho(293.7, 200.0) > 0.8)
        assertTrue(ganho(60.0, 200.0) < 0.1)
    }

    @Test fun mpmNaoLeOitavaAbaixo() {
        // senoide pura e com harmônicos: o MPM pega o período e não o dobro dele
        val taxaS = 48000
        for (midi in listOf(40, 45, 50, 55, 59, 64, 74)) {
            val f = frequencia(midi)
            val b = som(taxaS, f, NORMAL, 0.5, 0.0, 0.2, 1, decai = false)
            val lido = Mpm(taxaS).detectar(b, 0, 60.0, 1400.0)
            assertTrue("midi $midi: $lido", abs(cents(lido, f)) < 3)
        }
    }

    @Test fun acompanhadorIgnoraOAtaque() {
        val a = Acompanhador()
        var t = 0L
        repeat(5) { t += 43; a.passo(Estimativa(-1.0, 0f, 0.001f), t) }
        t += 43
        assertEquals(Acompanhador.SEM_NOTA, a.passo(Estimativa(-1.0, 0f, 0.001f), t), 0.0)
        // barulho que sobe sem nota (porta batendo) não é ataque de corda
        t += 43
        assertEquals(Acompanhador.SEM_NOTA, a.passo(Estimativa(-1.0, 0.1f, 0.01f), t), 0.0)
        t += 43
        a.passo(Estimativa(-1.0, 0f, 0.001f), t)
        // corda tocada: o nível dobra, os primeiros ~60 ms não contam
        t += 43
        assertEquals(Acompanhador.ATAQUE, a.passo(Estimativa(200.0, 0.9f, 0.1f), t), 0.0)
        t += 43
        assertEquals(Acompanhador.SEM_NOTA, a.passo(Estimativa(150.0, 0.9f, 0.1f), t), 0.0)
        t += 43
        assertEquals(110.0, a.passo(Estimativa(110.0, 0.9f, 0.1f), t), 0.0)
    }

    @Test fun acompanhadorNaoPulaOitavaComANotaMorrendo() {
        val a = Acompanhador()
        var t = 0L
        assertEquals(Acompanhador.ATAQUE, a.passo(Estimativa(82.4, 0.9f, 0.2f), t), 0.0)
        t += 43
        assertEquals(Acompanhador.SEM_NOTA, a.passo(Estimativa(82.4, 0.9f, 0.2f), t), 0.0)
        for (i in 0 until 6) { t += 43; assertEquals(82.4, a.passo(Estimativa(82.4, 0.9f, 0.2f - i * 0.01f), t), 0.0) }
        // som já fraco (menos da metade do toque) e o detector lê uma oitava acima: é erro, ignora
        t += 43
        assertEquals(Acompanhador.SEM_NOTA, a.passo(Estimativa(164.8, 0.8f, 0.05f), t), 0.0)
        t += 43
        assertEquals(82.4, a.passo(Estimativa(82.4, 0.8f, 0.05f), t), 0.0)
        // outra nota de verdade (não oitava) passa mesmo fraca
        t += 43
        assertEquals(110.0, a.passo(Estimativa(110.0, 0.8f, 0.045f), t), 0.0)
        // e a oitava forte (novo toque) passa
        t += 43
        assertEquals(Acompanhador.ATAQUE, a.passo(Estimativa(164.8, 0.9f, 0.3f), t), 0.0)
        t += 86
        assertEquals(164.8, a.passo(Estimativa(164.8, 0.9f, 0.3f), t), 0.0)
    }

    @Test fun acompanhadorAprendeORuidoDoAmbiente() {
        val a = Acompanhador()
        var t = 0L
        // 6 s de ventilador (sem nota) em 0,01
        repeat(140) { t += 43; a.passo(Estimativa(-1.0, 0.2f, 0.01f), t) }
        assertTrue(a.pisoDeRuido > 0.009f)
        // uma "nota" quase no nível do ruído não passa; uma de verdade, acima de 2× o piso, passa
        t += 43; a.passo(Estimativa(-1.0, 0.2f, 0.01f), t)
        t += 43
        val fraca = a.passo(Estimativa(196.0, 0.7f, 0.015f), t)
        assertEquals(Acompanhador.SEM_NOTA, fraca, 0.0)
        t += 43; a.passo(Estimativa(196.0, 0.9f, 0.05f), t) // ataque
        t += 86
        assertEquals(196.0, a.passo(Estimativa(196.0, 0.9f, 0.05f), t), 0.0)
        // o piso desce na hora quando o ruído some
        t += 43; a.passo(Estimativa(-1.0, 0.1f, 0.001f), t)
        assertTrue(a.pisoDeRuido <= 0.001f)
    }

    @Test fun vozNaoDeixaOAfinadorSurdoMaisQueAFrase() {
        // frases que o afinador fala: o microfone fica parado no máximo o tempo da frase (antes eram até 8 s)
        val frases = listOf(
            "Tudo afinado. Bom som!", "Corda Sol# afinada.", "Aperte um pouco a corda Sol#.",
            "Afrouxe um pouco a corda Mi.", "Agora, a terceira corda, Sol#.",
        )
        for (f in frases) {
            val ms = duracaoDaFala(f)
            assertTrue("$f: $ms ms", ms in 1500..3500)
        }
        assertTrue(duracaoDaFala("x".repeat(500)) <= 6000)
    }

    @Test fun fontesDeAudioNaOrdem() {
        // UNPROCESSED = 9, VOICE_RECOGNITION = 6, MIC = 1
        assertEquals(listOf(9, 6, 1), fontesDeAudio(true).toList())
        assertEquals(listOf(6, 1), fontesDeAudio(false).toList())
    }
}
