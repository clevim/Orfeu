package app.orfeu.tuner

import kotlin.math.sqrt

/**
 * Detector de nota pelo algoritmo YIN (de Cheveigné e Kawahara, 2002).
 * Recebe um bloco de amostras e devolve a frequência em Hz, ou -1 se não houver nota clara.
 */
class Detector(private val taxa: Int = 44100, private val minHz: Double = 60.0, private val maxHz: Double = 1100.0) {
    private var dif = FloatArray(0)

    fun volume(buf: FloatArray): Float {
        var s = 0.0
        for (v in buf) s += v * v
        return sqrt(s / buf.size).toFloat()
    }

    fun detectar(buf: FloatArray, limiar: Float = 0.15f): Double {
        val tauMax = (taxa / minHz).toInt()
        val tauMin = (taxa / maxHz).toInt().coerceAtLeast(2)
        val janela = buf.size - tauMax
        if (janela <= 0) return -1.0
        if (dif.size != tauMax + 1) dif = FloatArray(tauMax + 1)
        // Função diferença
        for (tau in 1..tauMax) {
            var soma = 0f
            for (i in 0 until janela) {
                val d = buf[i] - buf[i + tau]
                soma += d * d
            }
            dif[tau] = soma
        }
        // Diferença média normalizada acumulada
        dif[0] = 1f
        var acumulado = 0f
        for (tau in 1..tauMax) {
            acumulado += dif[tau]
            dif[tau] = if (acumulado == 0f) 1f else dif[tau] * tau / acumulado
        }
        // Primeiro mínimo abaixo do limiar
        var tau = tauMin
        var achou = -1
        while (tau < tauMax) {
            if (dif[tau] < limiar) {
                while (tau + 1 < tauMax && dif[tau + 1] < dif[tau]) tau++
                achou = tau
                break
            }
            tau++
        }
        if (achou < 0) return -1.0
        // Interpolação parabólica
        val x0 = if (achou < 1) achou else achou - 1
        val x2 = if (achou + 1 < tauMax) achou + 1 else achou
        val melhor = if (x0 == achou || x2 == achou) {
            achou.toDouble()
        } else {
            val s0 = dif[x0]; val s1 = dif[achou]; val s2 = dif[x2]
            val den = 2 * (2 * s1 - s2 - s0)
            if (den == 0f) achou.toDouble() else achou + (s2 - s0) / den.toDouble()
        }
        return taxa / melhor
    }
}
