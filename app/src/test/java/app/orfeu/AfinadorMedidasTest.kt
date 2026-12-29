package app.orfeu

import app.orfeu.tuner.Analisador
import app.orfeu.tuner.Corda
import app.orfeu.tuner.Estado
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.Instrumento
import app.orfeu.tuner.Leitura
import app.orfeu.tuner.Ouvido
import app.orfeu.tuner.frequencia
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Corda dedilhada sintética, parecida com o que chega no microfone do celular:
 * - harmônicos com a forma do ponto onde a corda é tocada, inarmonicidade (B) e decaimento mais rápido nos agudos;
 * - a corda começa um pouco aguda e assenta (tensão do toque, ~0,15 s);
 * - ruído de ataque (unha/palheta) nos primeiros milissegundos;
 * - microfone de celular: passa-alta por volta de 150 Hz (a fundamental do Mi grave chega fraca);
 * - ambiente: chiado e ronco de 60 Hz, que continuam antes e depois do toque.
 */
object CordaSintetica {
    fun gerar(
        taxa: Int, f0: Double, nivel: Double, ruido: Double, segundos: Double, semente: Int,
        antes: Double = 0.3, glide: Double = 6.0, sustento: Double = 1.6, ponto: Double = 0.17, b: Double = 1e-4,
        /** desvio extra em cents ao longo do tempo depois do toque (a tarraxa girando) */
        tarraxa: (Double) -> Double = { 0.0 },
    ): FloatArray {
        val r = Random(semente)
        val n = (taxa * segundos).toInt()
        val inicio = (taxa * antes).toInt()
        val som = DoubleArray(n)
        val maxH = minOf(40, (5000 / f0).toInt())
        var soma = 0.0
        val amps = DoubleArray(maxH + 1)
        for (k in 1..maxH) {
            amps[k] = abs(sin(PI * k * ponto)) / k.toDouble().pow(0.9) * (0.7 + 0.6 * r.nextDouble())
            soma += amps[k]
        }
        for (k in 1..maxH) {
            val fk = f0 * k * sqrt(1 + b * k * k)
            if (fk > taxa / 2.2) continue
            val fase = r.nextDouble() * 2 * PI
            val tau = sustento / (1 + 0.35 * (k - 1)) * (82.0 / f0).pow(0.3).coerceIn(0.5, 1.5)
            val a = amps[k] / soma * nivel * 2.5
            // fasor girando (cos, sen), frequência atualizada a cada 32 amostras (glide), envelope multiplicativo
            var re = cos(fase); var im = sin(fase)
            var env = a
            val queda = exp(-1.0 / (tau * taxa))
            var i = inicio
            while (i < n) {
                val t = (i - inicio).toDouble() / taxa
                val w = 2 * PI * fk * 2.0.pow((glide * exp(-t / 0.15) + tarraxa(t)) / 1200) / taxa
                val cr = cos(w); val ci = sin(w)
                val fim = minOf(n, i + 32)
                while (i < fim) {
                    val j = i - inicio
                    som[i] += env * im * (if (j < 24) j / 24.0 else 1.0)
                    val nr = re * cr - im * ci
                    im = re * ci + im * cr
                    re = nr
                    env *= queda
                    i++
                }
            }
        }
        // ruído de ataque (~8 ms)
        for (i in inicio until minOf(n, inicio + taxa / 120)) som[i] += nivel * 0.6 * (r.nextDouble() * 2 - 1) * exp(-(i - inicio) / (taxa * 0.003))
        // microfone: passa-alta de 2ª ordem em 150 Hz
        val w = 2 * PI * 150 / taxa
        val alfa = sin(w) / (2 * 0.7071)
        val cw = cos(w)
        val a0 = 1 + alfa
        val b0 = (1 + cw) / 2 / a0; val b1 = -(1 + cw) / a0; val a1 = -2 * cw / a0; val a2 = (1 - alfa) / a0
        var x1 = 0.0; var x2 = 0.0; var y1 = 0.0; var y2 = 0.0
        val saida = FloatArray(n)
        var rosa = 0.0
        for (i in 0 until n) {
            val x = som[i]
            val y = b0 * x + b1 * x1 + b0 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x; y2 = y1; y1 = y
            // chiado (um pouco "rosa") e ronco de 60 Hz
            rosa = 0.97 * rosa + 0.03 * (r.nextDouble() * 2 - 1) * 6
            val amb = ruido * (0.6 * (r.nextDouble() * 2 - 1) + 0.6 * rosa) + ruido * 0.5 * sin(2 * PI * 60 * i / taxa)
            saida[i] = (y + amb).toFloat()
        }
        return saida
    }
}

/** Resultado de um toque passado pelo caminho inteiro do app (Ouvido → Analisador). */
data class Medida(
    val primeiraMs: Long, val estavelMs: Long, val erro: Double, val tremor: Double, val saltos: Int,
    val cordaErrada: Double, val afinou: Boolean, val afinouEmMs: Long, val duracaoMs: Long, val leituras: Int,
)

object Ensaio {
    const val TAXA = 48000
    const val BLOCO = 1024

    /**
     * Toca [som] (com o toque em [antesS]) no caminho do app e mede. [verdade] é o desvio real em cents.
     * [corda]: a corda tocada; [auto]: escolha automática da corda.
     */
    fun medir(som: FloatArray, inst: Instrumento, af: Int, corda: Int, auto: Boolean, verdade: Double, antesS: Double = 0.3, bloco: Int = BLOCO): Medida {
        val cordas = inst.afinacoes[af].cordas
        val ouvido = Ouvido(TAXA, inst)
        val an = Analisador()
        var l = Leitura(corda = if (auto) 0 else corda, instrumento = INSTRUMENTOS.indexOf(inst), afinacao = af)
        if (auto && corda == 0) l = l.copy(corda = cordas.size - 1)
        val toque = (antesS * 1000).toLong()
        var primeira = -1L
        val serie = mutableListOf<Pair<Long, Leitura>>()
        var afinouEm = -1L
        var i = 0
        while (i + bloco <= som.size) {
            val agora = (i + bloco) * 1000L / TAXA
            val f = ouvido.ouvir(som.copyOfRange(i, i + bloco), bloco, agora)
            i += bloco
            if (f == null) continue
            val nova = an.passo(f, agora, l, cordas, 440, auto, ouvido.firme)
            if (nova != null) l = nova
            if (agora >= toque && l.soando) {
                if (primeira < 0) primeira = agora - toque
                serie += agora to l
            }
            if (afinouEm < 0 && agora >= toque && (l.estado == Estado.AFINADO || l.estado == Estado.TUDO)) afinouEm = agora - toque
        }
        if (serie.isEmpty()) return Medida(-1, -1, 99.0, 0.0, 0, 1.0, afinouEm >= 0, afinouEm, 0, 0)
        val certas = serie.map { (_, x) -> x.corda == corda }
        // tempo até estabilizar: daí em diante (até 1,5 s depois do toque) tudo a ±3 cents na corda certa
        val ok = serie.map { (t, x) -> x.corda == corda && abs(x.cents - verdade) <= 3.0 }
        var estavel = -1L
        for (k in serie.indices) {
            val fim = serie.indexOfFirst { it.first > toque + 1500 }.let { if (it < 0) serie.size else it }
            if (k < fim && (k until fim).all { ok[it] }) { estavel = serie[k].first - toque; break }
        }
        val meio = serie.filter { (t, _) -> t - toque in 600..2200 }.map { it.second }
        val erro = if (meio.isEmpty()) 99.0 else meio.map { abs(it.cents - verdade) }.sorted()[meio.size / 2]
        var tremor = 0.0
        var saltos = 0
        for (k in 1 until meio.size) {
            val d = abs(meio[k].cents - meio[k - 1].cents)
            tremor += d
            if (Math.round(meio[k].cents) != Math.round(meio[k - 1].cents)) saltos++
        }
        if (meio.size > 1) tremor /= (meio.size - 1)
        return Medida(
            primeira, estavel, erro, tremor, saltos, certas.count { !it } / certas.size.toDouble(),
            afinouEm >= 0, afinouEm, serie.last().first - toque, serie.size,
        )
    }
}

class AfinadorMedidasTest {
    private fun inst(id: String) = INSTRUMENTOS.first { it.id == id }

    private data class Caso(val inst: Instrumento, val af: Int, val corda: Int, val midi: Int, val auto: Boolean)

    private fun casos(): List<Caso> {
        val out = mutableListOf<Caso>()
        val violao = inst("violao")
        violao.afinacoes[0].cordas.forEachIndexed { i, cd -> out += Caso(violao, 0, i, cd.midi, true) }
        val viola = inst("viola")
        viola.afinacoes[0].cordas.forEachIndexed { i, cd -> cd.alvos.forEach { m -> out += Caso(viola, 0, i, m, false) } }
        val cavaco = inst("cavaco")
        cavaco.afinacoes[0].cordas.forEachIndexed { i, cd -> out += Caso(cavaco, 0, i, cd.midi, true) }
        return out
    }

    private class Soma {
        var n = 0; var semLeitura = 0
        val primeira = mutableListOf<Long>(); val estavel = mutableListOf<Long>(); val erro = mutableListOf<Double>()
        val tremor = mutableListOf<Double>(); var saltos = 0; var leituras = 0
        var cordaErrada = 0.0; val duracao = mutableListOf<Long>(); var naoEstabilizou = 0
        var falsoAfinado = 0; var longe = 0; var perto = 0; var perdeuAfinado = 0; val afinouEm = mutableListOf<Long>()
        fun p(v: List<Long>, q: Double) = if (v.isEmpty()) -1 else v.sorted()[((v.size - 1) * q).toInt()]
        fun pd(v: List<Double>, q: Double) = if (v.isEmpty()) -1.0 else v.sorted()[((v.size - 1) * q).toInt()]
        override fun toString() = "n=$n semLeitura=$semLeitura | 1ª leitura med ${p(primeira, .5)} ms p90 ${p(primeira, .9)} | " +
            "estável med ${p(estavel, .5)} ms p90 ${p(estavel, .9)} (não estabilizou $naoEstabilizou) | " +
            "erro med %.2f p90 %.2f c | tremor med %.2f p90 %.2f c/leitura | número muda %.0f%% das leituras | corda errada %.1f%% | ".format(
                pd(erro, .5), pd(erro, .9), pd(tremor, .5), pd(tremor, .9), 100.0 * saltos / maxOf(1, leituras), 100 * cordaErrada / maxOf(1, n),
            ) + "dura med ${p(duracao, .5)} ms | falso afinado $falsoAfinado/$longe | afinado perdido $perdeuAfinado/$perto (em med ${p(afinouEm, .5)} ms)"
    }

    /** Roda a bateria inteira e devolve o resumo por grupo (impresso no relatório do teste). */
    private val detalhes = mutableListOf<String>()

    private fun bateria(): Map<String, Soma> {
        val grupos = linkedMapOf<String, Soma>()
        val desvios = listOf(-40.0, -12.0, -6.0, -3.0, 0.0, 2.0, 8.0, 25.0)
        val niveis = listOf("forte" to 0.25, "medio" to 0.03, "fraco" to 0.006)
        var semente = 1
        for (c in casos()) for ((nomeN, nivel) in niveis) for (ruido in listOf(0.0008, 0.004)) for (dev in desvios) {
            val f = frequencia(c.midi) * 2.0.pow(dev / 1200)
            val som = CordaSintetica.gerar(Ensaio.TAXA, f, nivel, ruido, 2.8, semente++)
            val m = Ensaio.medir(som, c.inst, c.af, c.corda, c.auto, dev)
            if (m.leituras == 0 || m.estavelMs < 0 || (abs(dev) <= 2 && !m.afinou) || m.cordaErrada > 0) {
                detalhes += "${c.inst.id} midi ${c.midi} corda ${c.corda} $nomeN ruído $ruido dev $dev: $m"
            }
            val extremo = nomeN == "fraco" && ruido > 0.002
            for (g in listOf("todos", if (extremo) "extremo (fraco + ruído alto)" else "sem o extremo", c.inst.id, "nivel-$nomeN", if (ruido > 0.002) "ruido-alto" else "ruido-baixo")) {
                val s = grupos.getOrPut(g) { Soma() }
                s.n++
                if (m.leituras == 0) { s.semLeitura++; continue }
                s.primeira += m.primeiraMs
                if (m.estavelMs >= 0) s.estavel += m.estavelMs else s.naoEstabilizou++
                s.erro += m.erro; s.tremor += m.tremor; s.saltos += m.saltos; s.leituras += m.leituras
                s.cordaErrada += m.cordaErrada; s.duracao += m.duracaoMs
                if (abs(dev) >= 8) { s.longe++; if (m.afinou) s.falsoAfinado++ }
                if (abs(dev) <= 2) { s.perto++; if (!m.afinou) s.perdeuAfinado++ else s.afinouEm += m.afinouEmMs }
            }
        }
        return grupos
    }

    /**
     * Tarraxa girando com a corda soando: de −30 cents até o ponto em 1,2 s (25 cents/s), depois parada.
     * Mede o atraso do ponteiro (quando ele entra em ±5 depois do som de verdade) e quanto ele fica para trás no meio.
     */
    private fun rampa(midi: Int, inst: Instrumento, corda: Int, auto: Boolean, nivel: Double): Pair<Long, Double> {
        val f = frequencia(midi)
        val rampa = { t: Double -> if (t < 0.3) -30.0 else if (t < 1.5) -30.0 + 25.0 * (t - 0.3) else 0.0 }
        val som = CordaSintetica.gerar(Ensaio.TAXA, f, nivel, 0.0008, 3.0, 11, sustento = 3.0, tarraxa = rampa)
        val ouvido = Ouvido(Ensaio.TAXA, inst)
        val an = Analisador()
        val cordas = inst.afinacoes[0].cordas
        var l = Leitura(corda = corda)
        var entrou = -1L
        var atrasoMax = 0.0
        var i = 0
        while (i + Ensaio.BLOCO <= som.size) {
            val agora = (i + Ensaio.BLOCO) * 1000L / Ensaio.TAXA
            val r = ouvido.ouvir(som.copyOfRange(i, i + Ensaio.BLOCO), Ensaio.BLOCO, agora)
            i += Ensaio.BLOCO
            if (r == null) continue
            an.passo(r, agora, l, cordas, 440, auto, ouvido.firme)?.let { l = it }
            val t = agora / 1000.0 - 0.3
            // o som de verdade 85 ms atrás (meio da janela): é o melhor que qualquer leitura pode fazer
            val verdade = rampa(t - 0.045)
            if (l.soando && t in 0.7..1.4) atrasoMax = maxOf(atrasoMax, abs(l.cents - verdade))
            if (entrou < 0 && l.soando && abs(l.cents) <= 5) entrou = agora - 300
        }
        // o som de verdade entra em ±5 cents em t = 1,3 s
        return (entrou - 1300) to atrasoMax
    }

    @Test fun ponteiroAcompanhaATarraxa() {
        val violao = inst("violao")
        val cavaco = inst("cavaco")
        val linhas = mutableListOf<String>()
        for ((m, ins, cd) in listOf(Triple(40, violao, 0), Triple(45, violao, 1), Triple(55, violao, 3), Triple(64, violao, 5), Triple(62, cavaco, 0), Triple(74, cavaco, 3))) {
            for (nivel in listOf(0.25, 0.03)) {
                val (atraso, fica) = rampa(m, ins, cd, auto = false, nivel = nivel)
                linhas += "midi $m nível $nivel: entra em ±5 ${atraso} ms depois do som; no meio da volta fica até %.1f cents para trás".format(fica)
                assertTrue("midi $m nível $nivel: atraso $atraso ms", atraso in -60..160)
                assertTrue("midi $m nível $nivel: ficou $fica cents para trás", fica <= 6.0)
            }
        }
        println("TARRAXA\n" + linhas.joinToString("\n"))
        System.getenv("MEDIDAS_SAIDA")?.let { java.io.File("$it.tarraxa").writeText(linhas.joinToString("\n")) }
    }

    @Test fun medidasDoCaminhoInteiro() {
        val g = bateria()
        val txt = g.entries.joinToString("\n") { (k, v) -> "$k: $v" }
        println("MEDIDAS\n$txt")
        System.getenv("MEDIDAS_SAIDA")?.let { java.io.File(it).writeText(txt + "\n\nCASOS RUINS\n" + detalhes.joinToString("\n")) }
        val t = g.getValue("todos")
        // antes: 13 toques sem nenhuma leitura, 1,5% das leituras na corda errada, 1ª leitura com ~0,3 s
        assertTrue(t.toString(), t.semLeitura == 0)
        assertTrue(t.toString(), t.cordaErrada / t.n < 0.002)
        assertTrue(t.toString(), t.falsoAfinado == 0)
        assertTrue(t.toString(), t.p(t.primeira, 0.5) <= 200)
        val normal = g.getValue("sem o extremo")
        // tudo menos o extremo (corda fraca num lugar barulhento): estabiliza, afina e não treme
        assertTrue(normal.toString(), normal.naoEstabilizou <= normal.n / 100)
        assertTrue(normal.toString(), normal.perdeuAfinado == 0)
        assertTrue(normal.toString(), normal.pd(normal.erro, 0.9) <= 1.5)
        assertTrue(normal.toString(), normal.pd(normal.tremor, 0.9) <= 0.3)
        assertTrue(normal.toString(), normal.p(normal.afinouEm, 0.5) <= 900)
    }
}
