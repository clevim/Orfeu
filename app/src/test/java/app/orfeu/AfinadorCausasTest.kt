package app.orfeu

import app.orfeu.tuner.Acompanhador
import app.orfeu.tuner.Analisador
import app.orfeu.tuner.Estado
import app.orfeu.tuner.Estimativa
import app.orfeu.tuner.Filtro
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.Leitura
import app.orfeu.tuner.Mpm
import app.orfeu.tuner.Ouvido
import app.orfeu.tuner.UmEuro
import app.orfeu.tuner.frequencia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sin
import kotlin.random.Random

/** Uma prova para cada causa achada nas medidas do afinador (dez. 2026). */
class AfinadorCausasTest {
    private val taxa = 48000
    private val violao = INSTRUMENTOS.first { it.id == "violao" }
    private fun cents(a: Double, b: Double) = 1200 * ln(a / b) / ln(2.0)

    /** Passa pelo Ouvido em blocos de 1024 (como o app agora) e devolve (tempo, leitura crua) das aceitas. */
    private fun ouvir(som: FloatArray, o: Ouvido = Ouvido(taxa, violao)): List<Pair<Long, Double>> {
        val saida = mutableListOf<Pair<Long, Double>>()
        var i = 0
        while (i + 1024 <= som.size) {
            val t = (i + 1024) * 1000L / taxa
            val f = o.ouvir(som.copyOfRange(i, i + 1024), 1024, t)
            if (f != null && f > 0) saida += t to f
            i += 1024
        }
        return saida
    }

    /** Corda fraca com ronco de 60 Hz quase do tamanho dela (geladeira, ventilador, fonte). */
    private fun comRonco(midi: Int, nivel: Double, ronco: Double, semente: Int): FloatArray {
        val som = CordaSintetica.gerar(taxa, frequencia(midi), nivel, 0.0003, 2.8, semente)
        for (i in som.indices) som[i] += (ronco * sin(2 * PI * 60 * i / taxa)).toFloat()
        return som
    }

    @Test fun roncoDe60HzNaoFazLerOitavaAbaixo() {
        // antes: o Ré (147 Hz) fraco com ronco era lido como 73,5 Hz e a tela mostrava o Mi grave a −200 cents
        for (midi in listOf(50, 45, 55, 64)) for (s in 0 until 3) {
            val f = frequencia(midi)
            val lidas = ouvir(comRonco(midi, 0.006, 0.002, s)).map { it.second }
            assertTrue("midi $midi: poucas leituras (${lidas.size})", lidas.size >= 30)
            val longe = lidas.count { abs(cents(it, f)) > 300 }
            assertEquals("midi $midi semente $s: $longe leituras fora da nota", 0, longe)
        }
    }

    @Test fun filtroTiraORoncoMasNaoACordaGrave() {
        fun ganho(hz: Double): Double {
            val fl = Filtro(taxa)
            val b = FloatArray(taxa) { sin(2 * PI * hz * it / taxa).toFloat() }
            fl.aplicar(b)
            var s = 0.0
            for (i in taxa / 2 until taxa) s += b[i] * b[i]
            return kotlin.math.sqrt(s / (taxa / 2)) / 0.7071
        }
        assertTrue("60 Hz: ${ganho(60.0)}", ganho(60.0) < 0.05)
        assertTrue("50 Hz: ${ganho(50.0)}", ganho(50.0) < 0.05)
        // (o bloqueio de DC, que já existia, sozinho deixa ~0,91 no Mi grave)
        assertTrue("Mi grave: ${ganho(82.4)}", ganho(82.4) > 0.86)
        assertTrue("Sol da viola: ${ganho(98.0)}", ganho(98.0) > 0.9)
    }

    @Test fun memoriaDaNotaSegueACordaCertaNoRuido() {
        // corda fraca num lugar barulhento: sem a memória da nota, no fim do som a tela pulava para outra corda
        // (Sol e Si lidos 200 cents longe, o Mi agudo trocado por outra corda em 20-40% das leituras)
        val cordas = violao.afinacoes[0].cordas
        fun erradas(memoria: Boolean): Int {
            var total = 0
            for ((corda, midi) in listOf(3 to 55, 4 to 59, 5 to 64)) for (dev in listOf(-12.0, -3.0, 0.0, 2.0, 8.0)) for (s in 0 until 2) {
                val som = CordaSintetica.gerar(taxa, frequencia(midi) * Math.pow(2.0, dev / 1200), 0.006, 0.004, 2.8, 100 * corda + s + dev.toInt())
                val o = Ouvido(taxa, violao, memoria = memoria)
                val an = Analisador()
                var l = Leitura(corda = 0)
                var i = 0
                while (i + 1024 <= som.size) {
                    val t = (i + 1024) * 1000L / taxa
                    val f = o.ouvir(som.copyOfRange(i, i + 1024), 1024, t)
                    i += 1024
                    if (f != null) an.passo(f, t, l, cordas, 440, true, o.firme)?.let { l = it }
                    if (t > 300 && l.soando && l.corda != corda) total++
                }
            }
            return total
        }
        val sem = erradas(false)
        val com = erradas(true)
        assertTrue("sem memória devia errar (o teste perdeu o sentido): $sem", sem > 20)
        assertEquals("com memória", 0, com)
    }

    @Test fun memoriaNaoPrendeUmaNotaNovaMaisAguda() {
        // memória no Mi grave, mas soa o Mi agudo de verdade (seno puro): fica o agudo
        val f = frequencia(64)
        val b = FloatArray(4096) { i -> (0.3 * sin(2 * PI * f * i / taxa)).toFloat() }
        val lido = Mpm(taxa).detectar(b, 0, 65.0, 1400.0, esperadoHz = frequencia(40))
        assertTrue("lido $lido", abs(cents(lido, f)) < 3)
        // e o Mi grave "de verdade" com memória no Mi grave continua o Mi grave
        val g = frequencia(40)
        val c = FloatArray(4096) { i -> (0.1 * sin(2 * PI * g * i / taxa) + 0.3 * sin(4 * PI * g * i / taxa) + 0.2 * sin(6 * PI * g * i / taxa)).toFloat() }
        val grave = Mpm(taxa).detectar(c, 0, 65.0, 1400.0, esperadoHz = g)
        assertTrue("grave $grave", abs(cents(grave, g)) < 3)
    }

    @Test fun pisoNaoSobeComACordaMorrendo() {
        // antes: as janelas sem nota no fim do som contavam como ruído do ambiente e o piso subia até calar a corda
        val a = Acompanhador()
        var t = 0L
        repeat(20) { t += 21; a.passo(Estimativa(-1.0, 0f, 0.0005f), t) }
        val pisoAntes = a.pisoDeRuido
        t += 21; a.passo(Estimativa(110.0, 0.9f, 0.05f), t)
        repeat(20) { t += 21; a.passo(Estimativa(110.0, 0.9f, 0.05f), t) }
        // 1 s de corda soando sem leitura clara
        repeat(48) { t += 21; a.passo(Estimativa(-1.0, 0.5f, 0.02f), t) }
        assertTrue("piso subiu para ${a.pisoDeRuido}", a.pisoDeRuido < pisoAntes * 2)
        // muito depois da nota, o ambiente volta a ensinar o piso
        repeat(150) { t += 21; a.passo(Estimativa(-1.0, 0.1f, 0.003f), t) }
        assertTrue("piso ${a.pisoDeRuido}", a.pisoDeRuido > 0.002f)
    }

    @Test fun umEuroAlisaParadoESegueAndando() {
        val r = Random(1)
        val f = UmEuro()
        var t = 0L
        var maior = 0.0
        // parado em 0 com ±2 cents de ruído: depois de assentar, o valor treme bem menos
        repeat(200) { k ->
            t += 21
            val v = f.filtrar(r.nextDouble() * 4 - 2, t)
            if (k > 50) maior = maxOf(maior, abs(v))
        }
        assertTrue("parado tremeu $maior", maior < 1.3)
        // andando a 25 cents/s: fica menos de 3 cents para trás
        var atraso = 0.0
        repeat(60) { k ->
            t += 21
            val alvo = k * 0.021 * 25
            val v = f.filtrar(alvo, t)
            if (k > 20) atraso = maxOf(atraso, alvo - v)
        }
        assertTrue("andando ficou $atraso cents para trás", atraso < 3.0)
    }

    @Test fun leituraDeTrilhaNaoConfirmaAfinadoSozinha() {
        val cordas = violao.afinacoes[0].cordas
        val alvo = frequencia(45)
        fun rodar(firme: Boolean): Leitura {
            val an = Analisador()
            var l = Leitura(corda = 1)
            var t = 0L
            repeat(60) { t += 21; an.passo(alvo, t, l, cordas, 440, false, firme)?.let { l = it } }
            return l
        }
        assertEquals(Estado.AFINADO, rodar(true).estado)
        val fraca = rodar(false)
        assertNotEquals(Estado.AFINADO, fraca.estado)
        assertEquals(Estado.QUASE, fraca.estado)
    }

    @Test fun primeiraLeituraChegaRapido() {
        // antes (blocos de 2048): a tela mostrava a nota ~0,3 s depois do toque; agora ~0,17 s
        val cordas = violao.afinacoes[0].cordas
        for ((i, cd) in cordas.withIndex()) {
            val som = CordaSintetica.gerar(taxa, frequencia(cd.midi), 0.1, 0.0005, 1.0, i)
            val o = Ouvido(taxa, violao)
            val an = Analisador()
            var l = Leitura(corda = (i + 3) % cordas.size)
            var primeira = -1L
            var k = 0
            while (k + 1024 <= som.size && primeira < 0) {
                val t = (k + 1024) * 1000L / taxa
                val f = o.ouvir(som.copyOfRange(k, k + 1024), 1024, t)
                k += 1024
                if (f != null) an.passo(f, t, l, cordas, 440, true, o.firme)?.let { l = it }
                if (l.soando && l.corda == i) primeira = t - 300
            }
            assertTrue("${cd.nome}: $primeira ms", primeira in 1..220)
        }
    }
}
