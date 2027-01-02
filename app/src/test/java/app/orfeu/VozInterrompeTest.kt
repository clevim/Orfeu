package app.orfeu

import app.orfeu.tuner.CorteDaVoz
import org.junit.Assert.assertEquals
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
 * Voz sintética parecida com a do motor de voz saindo pelo alto-falante do celular e chegando no microfone:
 * - pulsos da glote (harmônicos caindo ~12 dB por oitava) com o tom subindo e descendo (entonação, ±3 semitons,
 *   mais um tremidinho), em sílabas de ~150 a 260 ms com vãos curtos e sílabas tônicas mais fortes (+4 dB);
 * - vogais com formantes (a, é, i, ó, u), trocando a cada sílaba, e chiado de consoante (s, f) no começo de algumas;
 * - alto-falante de celular: passa-alta de 2ª ordem em 300 Hz (quase não toca grave);
 * - ruído do ambiente por baixo.
 */
object VozSintetica {
    private val FORMANTES = arrayOf(
        doubleArrayOf(800.0, 1200.0, 2500.0), // a
        doubleArrayOf(550.0, 1800.0, 2500.0), // é
        doubleArrayOf(300.0, 2300.0, 3000.0), // i
        doubleArrayOf(500.0, 900.0, 2400.0),  // ó
        doubleArrayOf(320.0, 800.0, 2300.0),  // u
    )

    fun gerar(taxa: Int, segundos: Double, nivel: Double, semente: Int, f0Base: Double = 205.0, atraso: Double = 0.15, ruido: Double = 0.0004): FloatArray {
        val r = Random(semente)
        val n = (taxa * segundos).toInt()
        val som = DoubleArray(n)
        var t0 = (atraso * taxa).toInt()
        var fase = 0.0
        var sil = 0
        while (t0 < n) {
            val dur = ((0.15 + 0.11 * r.nextDouble()) * taxa).toInt()
            val vao = ((0.02 + 0.05 * r.nextDouble()) * taxa).toInt()
            val forte = if (sil % 3 == 1) 10.0.pow(4.0 / 20) else 1.0
            val vogal = FORMANTES[r.nextInt(FORMANTES.size)]
            val sobe = (r.nextDouble() * 2 - 1) * 3.0 // semitons ao longo da sílaba
            val partida = (r.nextDouble() * 2 - 1) * 2.0 - sil * 0.08 // declinação
            // consoante: chiado no começo (~40 ms)
            if (r.nextDouble() < 0.5) {
                val cn = (0.04 * taxa).toInt()
                var hp = 0.0; var ant = 0.0
                for (i in 0 until cn) {
                    val k = t0 + i
                    if (k >= n) break
                    val x = r.nextDouble() * 2 - 1
                    hp = 0.6 * (hp + x - ant); ant = x
                    som[k] += hp * nivel * 0.5
                }
                t0 += cn
            }
            for (i in 0 until dur) {
                val k = t0 + i
                if (k >= n) break
                val u = i.toDouble() / dur
                val semitons = partida + sobe * u + 0.15 * sin(2 * PI * 5.5 * i / taxa)
                val f0 = f0Base * 2.0.pow(semitons / 12)
                fase += 2 * PI * f0 / taxa
                if (fase > 2 * PI * 1000) fase -= 2 * PI * 1000
                val env = sin(PI * u).pow(0.6) * forte
                var v = 0.0
                var h = 1
                while (h * f0 < 4000 && h <= 30) {
                    val fh = h * f0
                    var g = 0.0
                    for (fm in vogal) { val d = (fh - fm) / (fm * 0.12); g += 1.0 / (1 + d * d) }
                    v += g / h.toDouble().pow(1.0) * sin(h * fase)
                    h++
                }
                som[k] += v * env * nivel * 0.35
            }
            t0 += dur + vao
            sil++
        }
        return altoFalanteEMicrofone(som, taxa, ruido, r)
    }

    /** Passa-alta de 2ª ordem em [corte] Hz (alto-falante pequeno) e ruído do ambiente. */
    fun altoFalanteEMicrofone(som: DoubleArray, taxa: Int, ruido: Double, r: Random, corte: Double = 300.0): FloatArray {
        val w = 2 * PI * corte / taxa
        val alfa = sin(w) / (2 * 0.7071)
        val cw = cos(w)
        val a0 = 1 + alfa
        val b0 = (1 + cw) / 2 / a0; val b1 = -(1 + cw) / a0; val a1 = -2 * cw / a0; val a2 = (1 - alfa) / a0
        var x1 = 0.0; var x2 = 0.0; var y1 = 0.0; var y2 = 0.0
        return FloatArray(som.size) { i ->
            val x = som[i]
            val y = b0 * x + b1 * x1 + b0 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x; y2 = y1; y1 = y
            (y + ruido * (r.nextDouble() * 2 - 1)).toFloat()
        }
    }
}

/**
 * Corda pelo Karplus-Strong (linha de atraso com média: o som de corda dedilhada mais simples que existe). O ruído do
 * começo passa por uma média algumas vezes ([dedo]): toque com a ponta do dedo, mais macio que uma palheta.
 */
object KarplusStrong {
    fun corda(taxa: Int, f0: Double, segundos: Double, semente: Int, queda: Double = 0.996, dedo: Int = 3): DoubleArray {
        val r = Random(semente)
        val n = (taxa * segundos).toInt()
        val p = (taxa / f0).toInt().coerceAtLeast(2)
        val linha = DoubleArray(p) { r.nextDouble() * 2 - 1 }
        repeat(dedo) {
            val c = linha.copyOf()
            for (k in 0 until p) linha[k] = (c[(k + p - 1) % p] + 2 * c[k] + c[(k + 1) % p]) / 4
        }
        val saida = DoubleArray(n)
        var i = 0
        for (k in 0 until n) {
            val a = linha[i]
            val b = linha[(i + 1) % p]
            linha[i] = queda * 0.5 * (a + b)
            saida[k] = a
            i = (i + 1) % p
        }
        return saida
    }

    /** Acorde batido: as cordas uma depois da outra ([entre] s), do grave para o agudo. */
    fun acorde(taxa: Int, freqs: List<Double>, segundos: Double, semente: Int, entre: Double = 0.015): DoubleArray {
        val n = (taxa * segundos).toInt()
        val s = DoubleArray(n)
        freqs.forEachIndexed { j, f ->
            val c = corda(taxa, f, segundos, semente + j)
            val d = (entre * j * taxa).toInt()
            for (k in 0 until n - d) s[k + d] += c[k] / freqs.size * 2
        }
        return s
    }
}

class VozInterrompeTest {
    private val taxa = 48000
    private val bloco = 1024

    private fun rms(x: FloatArray, de: Int = 0, ate: Int = x.size): Double {
        var s = 0.0
        for (i in de until ate) s += x[i].toDouble() * x[i]
        return sqrt(s / (ate - de).coerceAtLeast(1))
    }

    /** Nível das partes fortes (o maior RMS de bloco). */
    private fun pico(x: FloatArray): Double {
        var m = 0.0
        var i = 0
        while (i + bloco <= x.size) { m = maxOf(m, rms(x, i, i + bloco)); i += bloco }
        return m
    }

    /** Passa [som] pelo corte, com a voz saindo entre [vozDe] e [vozAte] (s). Devolve o tempo do corte (s) ou -1. */
    private fun cortaEm(som: FloatArray, vozDe: Double, vozAte: Double, antes: FloatArray? = null, falaAntes: FloatArray? = null): Double {
        val c = CorteDaVoz(taxa)
        // um pouco de ambiente antes (o piso)
        val r = Random(99)
        val amb = antes ?: FloatArray(taxa / 2) { ((r.nextDouble() * 2 - 1) * 0.0004).toFloat() }
        var i = 0
        val b = FloatArray(bloco)
        while (i + bloco <= amb.size) { System.arraycopy(amb, i, b, 0, bloco); c.ouvir(b, bloco, false); i += bloco }
        if (falaAntes != null) {
            // uma frase inteira antes (sem ninguém tocando) e meio segundo de silêncio: o eco dela fica aprendido
            i = 0
            while (i + bloco <= falaAntes.size) { System.arraycopy(falaAntes, i, b, 0, bloco); assertEquals(false, c.ouvir(b, bloco, true)); i += bloco }
            i = 0
            while (i + bloco <= amb.size) { System.arraycopy(amb, i, b, 0, bloco); c.ouvir(b, bloco, false); i += bloco }
        }
        i = 0
        while (i + bloco <= som.size) {
            System.arraycopy(som, i, b, 0, bloco)
            val t = i.toDouble() / taxa
            if (c.ouvir(b, bloco, t in vozDe..vozAte)) return (i + bloco).toDouble() / taxa
            i += bloco
        }
        return -1.0
    }

    private fun misturar(voz: FloatArray, outro: DoubleArray, em: Double, ganho: Double): FloatArray {
        val s = voz.copyOf()
        val d = (em * taxa).toInt()
        for (k in outro.indices) if (k + d < s.size) s[k + d] += (outro[k] * ganho).toFloat()
        return s
    }

    /** Microfone do celular: passa-alta em 150 Hz (como na corda sintética do afinador). */
    private fun microfone(x: DoubleArray): DoubleArray {
        val y = VozSintetica.altoFalanteEMicrofone(x, taxa, 0.0, Random(1), corte = 150.0)
        return DoubleArray(y.size) { y[it].toDouble() }
    }

    @Test fun aVozNaoSeCalaOuvindoASiMesma() {
        var falsos = 0
        val casos = mutableListOf<String>()
        for (semente in 1..24) for (nivel in listOf(0.02, 0.08, 0.3)) for (f0 in listOf(120.0, 205.0)) {
            val voz = VozSintetica.gerar(taxa, 4.0, nivel, semente, f0Base = f0)
            val t = cortaEm(voz, 0.0, 4.0)
            if (t >= 0) { falsos++; casos += "semente $semente nível $nivel f0 $f0: cortou em %.2f s".format(t) }
            // a frase seguinte, com o eco da de antes lembrado, um pouco mais alta (+3 dB: o volume mexido)
            val antes = VozSintetica.gerar(taxa, 2.0, nivel, semente + 100, f0Base = f0)
            val t2 = cortaEm(VozSintetica.gerar(taxa, 3.0, nivel * 1.41, semente + 200, f0Base = f0), 0.0, 3.0, falaAntes = antes)
            if (t2 >= 0) { falsos++; casos += "frase seguinte, semente $semente nível $nivel f0 $f0: cortou em %.2f s".format(t2) }
        }
        assertEquals("a voz se calou sozinha: $casos", 0, falsos)
    }

    /** Corta (de [n] toques) e quanto demorou; guarda o relatório em MEDIDAS_VOZ, se pedido. */
    private class Conta(val nome: String) {
        var n = 0
        var cortou = 0
        var cedo = 0
        val demoras = mutableListOf<Double>()
        val ruins = mutableListOf<String>()
        fun anotar(t: Double, em: Double, prazo: Double, caso: String) {
            n++
            when {
                t in 0.0..(em - 1e-9) -> { cedo++; ruins += "$caso: cortou antes do toque (%.2f s)".format(t) }
                t >= em && t - em <= prazo -> { cortou++; demoras += t - em }
                else -> ruins += "$caso: ${if (t < 0) "não cortou" else "cortou tarde (%.2f s)".format(t - em)}"
            }
        }
        val taxa get() = cortou.toDouble() / n
        override fun toString(): String {
            val d = demoras.sorted()
            fun p(q: Double) = if (d.isEmpty()) -1.0 else d[((d.size - 1) * q).toInt()]
            return "$nome: cortou $cortou/$n (%.0f%%), antes do toque $cedo, demora mediana %.0f ms, p90 %.0f ms".format(100 * taxa, 1000 * p(0.5), 1000 * p(0.9))
        }
    }

    private fun anotarRelatorio(vararg c: Conta) {
        System.getenv("MEDIDAS_VOZ")?.let { java.io.File(it).appendText(c.joinToString("\n") + "\n") }
    }

    @Test fun cortaQuandoACordaComecaPorCimaDaVoz() {
        val primeira = Conta("primeira frase (ainda aprendendo o eco nos primeiros 0,45 s), corda 6 dB acima da voz, corte em até 0,3 s")
        val forte = Conta("frase seguinte, corda 6 dB acima da voz, corte em até 0,3 s")
        val igual = Conta("frase seguinte, corda no nível da voz, corte em até 0,5 s")
        for (semente in 1..10) for (f0 in listOf(82.4, 110.0, 146.8, 196.0, 246.9, 329.6)) for (em in listOf(0.3, 1.4)) {
            val voz = VozSintetica.gerar(taxa, 3.0, 0.08, semente)
            val antes = VozSintetica.gerar(taxa, 2.0, 0.08, semente + 50)
            // metade Karplus-Strong, metade a corda sintética do afinador (harmônicos, inarmonicidade, microfone)
            val corda = if (semente % 2 == 0) microfone(KarplusStrong.corda(taxa, f0, 3.0 - em, semente))
                else CordaSintetica.gerar(taxa, f0, 0.1, 0.0, 3.0 - em, semente, antes = 0.0).let { c -> DoubleArray(c.size) { c[it].toDouble() } }
            // a corda chega no microfone no mesmo nível (ou +6 dB) das partes fortes da voz
            val base = pico(voz) / pico(FloatArray(corda.size) { corda[it].toFloat() })
            val caso = "f0 $f0 em $em s semente $semente"
            primeira.anotar(cortaEm(misturar(voz, corda, em, base * 2), 0.0, 3.0), em, 0.3, caso)
            forte.anotar(cortaEm(misturar(voz, corda, em, base * 2), 0.0, 3.0, falaAntes = antes), em, 0.3, caso)
            igual.anotar(cortaEm(misturar(voz, corda, em, base), 0.0, 3.0, falaAntes = antes), em, 0.5, caso)
        }
        anotarRelatorio(primeira, forte, igual)
        // nunca antes do toque; com a corda mais forte que a voz, quase sempre e rápido
        assertEquals(forte.ruins.toString(), 0, primeira.cedo + forte.cedo + igual.cedo)
        // (medido com estes sinais: 85%, 50% e 55%; a folga é para mexidas pequenas nos números)
        assertTrue("$forte ${forte.ruins.take(8)}", forte.taxa >= 0.8)
        assertTrue("$primeira ${primeira.ruins.take(8)}", primeira.taxa >= 0.4)
        assertTrue("$igual ${igual.ruins.take(8)}", igual.taxa >= 0.45)
    }

    @Test fun cortaComAcordeBatido() {
        val acorde = Conta("frase seguinte, acorde batido (Dó) 6 dB acima da voz, corte em até 0,3 s")
        val do3 = listOf(130.8, 164.8, 196.0, 261.6, 329.6)
        for (semente in 1..12) for (em in listOf(0.35, 1.5)) {
            val voz = VozSintetica.gerar(taxa, 3.0, 0.08, semente)
            val som = microfone(KarplusStrong.acorde(taxa, do3, 3.0 - em, semente))
            val g = pico(voz) / pico(FloatArray(som.size) { som[it].toFloat() }) * 2
            acorde.anotar(cortaEm(misturar(voz, som, em, g), 0.0, 3.0, falaAntes = VozSintetica.gerar(taxa, 2.0, 0.08, semente + 50)), em, 0.3, "acorde em $em s semente $semente")
        }
        anotarRelatorio(acorde)
        assertEquals(acorde.ruins.toString(), 0, acorde.cedo)
        assertTrue("$acorde ${acorde.ruins}", acorde.taxa >= 0.7)
    }

    @Test fun semVozNaoCortaNada() {
        val corda = microfone(KarplusStrong.corda(taxa, 110.0, 2.0, 3))
        val som = FloatArray(taxa * 3)
        for (k in corda.indices) som[k + taxa / 2] = (corda[k] * 0.2).toFloat()
        assertEquals(-1.0, cortaEm(som, 10.0, 11.0), 0.0)
    }

    @Test fun cordaQueJaSoavaNaoCortaAVozQueComeca() {
        // a corda tocando desde antes, morrendo, e a voz começa por cima: não é um toque novo
        val corda = microfone(KarplusStrong.corda(taxa, 110.0, 4.0, 5, queda = 0.999))
        val voz = VozSintetica.gerar(taxa, 4.0, 0.08, 5, atraso = 1.0)
        val ganho = pico(voz) / pico(FloatArray(corda.size) { corda[it].toFloat() }) * 0.3
        val som = FloatArray(voz.size) { (voz[it] + corda[it] * ganho).toFloat() }
        val t = cortaEm(som, 0.9, 4.0)
        assertEquals("cortou em $t", -1.0, t, 0.0)
    }
}
