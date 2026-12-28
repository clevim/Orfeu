package app.orfeu.tuner

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Detector de nota pelo algoritmo YIN (de Cheveigné e Kawahara, 2002).
 * Recebe um bloco de amostras e devolve a frequência em Hz, ou -1 se não houver nota clara.
 *
 * Nas cordas graves, quando a fundamental chega fraca (microfone de celular), o YIN pode
 * achar a nota uma oitava acima; quem escolhe a corda ([avaliar]) já considera esse caso.
 */
class Detector(private val taxa: Int = 44100, private val minHz: Double = 60.0, private val maxHz: Double = 1100.0) {
    private var dif = FloatArray(0)

    /** Clareza da última nota achada: perto de 0 é limpa, perto do limiar é duvidosa. */
    var clareza = 1f
        private set

    fun volume(buf: FloatArray, de: Int = 0, ate: Int = buf.size): Float {
        if (ate <= de) return 0f
        var s = 0.0
        for (i in de until ate) s += buf[i] * buf[i]
        return sqrt(s / (ate - de)).toFloat()
    }

    fun detectar(buf: FloatArray, limiar: Float = 0.15f): Double {
        val tauMax = (taxa / minHz).toInt()
        val tauMin = (taxa / maxHz).toInt().coerceAtLeast(2)
        val janela = buf.size - tauMax
        if (janela <= 0 || tauMin + 2 >= tauMax) return -1.0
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
        if (achou < 0) {
            clareza = 1f
            return -1.0
        }
        clareza = dif[achou]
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
        if (melhor <= 0.0) return -1.0
        return taxa / melhor
    }
}

/**
 * Filtro contínuo para o som do microfone, antes do detector: tira o deslocamento (DC) e o
 * chiado agudo (passa-baixa Butterworth de 2ª ordem). Com ruído, o erro médio do detector
 * cai de ~9 para ~2 cents nos testes. Guarda estado entre blocos: use um por gravação.
 */
class Filtro(taxa: Int = 44100, corte: Double = 1100.0) {
    private val b0: Double
    private val b1: Double
    private val b2: Double
    private val a1: Double
    private val a2: Double
    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0
    private var dcX = 0.0
    private var dcY = 0.0

    init {
        val w = 2 * PI * corte / taxa
        val alfa = sin(w) / (2 * 0.7071)
        val cw = cos(w)
        val a0 = 1 + alfa
        b0 = (1 - cw) / 2 / a0
        b1 = (1 - cw) / a0
        b2 = b0
        a1 = -2 * cw / a0
        a2 = (1 - alfa) / a0
    }

    fun aplicar(v: Float): Float {
        // bloqueio de DC: passa-alta de 1ª ordem por volta de 35 Hz
        val semDc = v - dcX + 0.995 * dcY
        dcX = v.toDouble(); dcY = semDc
        val y = b0 * semDc + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        x2 = x1; x1 = semDc
        y2 = y1; y1 = y
        return y.toFloat()
    }

    /** Filtra um bloco inteiro, no lugar. */
    fun aplicar(buf: FloatArray, n: Int = buf.size) {
        for (i in 0 until n) buf[i] = aplicar(buf[i])
    }
}

/**
 * Passa-alta Butterworth de 2ª ordem, rodado "do repouso" sobre um trecho inteiro (estado zerado a cada chamada).
 * Tira o ronco do ambiente, que no microfone de celular chega mais forte que a fundamental fraca da corda grave;
 * o período continua nos harmônicos. Como o filtro "toca" um pouco ao começar, quem usa passa a janela com meia
 * janela a mais antes dela ([Ouvido]) e só lê a parte final, já assentada.
 */
class PassaAlta(taxa: Int, val corte: Double) {
    private val b0: Double
    private val b1: Double
    private val b2: Double
    private val a1: Double
    private val a2: Double

    init {
        val w = 2 * PI * corte / taxa
        val alfa = sin(w) / (2 * 0.7071)
        val cw = cos(w)
        val a0 = 1 + alfa
        b0 = (1 + cw) / 2 / a0
        b1 = -(1 + cw) / a0
        b2 = b0
        a1 = -2 * cw / a0
        a2 = (1 - alfa) / a0
    }

    /** Filtra as [n] primeiras amostras de [buf], no lugar, partindo do repouso. */
    fun aplicarDoRepouso(buf: FloatArray, n: Int = buf.size) {
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        for (i in 0 until n) {
            val x = buf[i].toDouble()
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x
            y2 = y1; y1 = y
            buf[i] = y.toFloat()
        }
    }
}

/** FFT complexa de raiz 2, no lugar (Cooley-Tukey iterativa). [tam] precisa ser potência de 2. */
class Fft(val tam: Int) {
    private val cosT = DoubleArray(tam / 2) { cos(2 * PI * it / tam) }
    private val senT = DoubleArray(tam / 2) { sin(2 * PI * it / tam) }
    private val bits: Int

    init {
        require(tam >= 2 && tam and (tam - 1) == 0) { "tamanho da FFT precisa ser potência de 2" }
        var b = 0
        while (1 shl b < tam) b++
        bits = b
    }

    /** Transforma (re, im) no lugar. Com [inversa], sem dividir por [tam]. */
    fun transformar(re: FloatArray, im: FloatArray, inversa: Boolean = false) {
        // troca pela ordem de bits invertidos
        for (i in 0 until tam) {
            val j = Integer.reverse(i) ushr (32 - bits)
            if (j > i) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        val sinal = if (inversa) 1.0 else -1.0
        var len = 2
        while (len <= tam) {
            val meio = len / 2
            val passo = tam / len
            var ini = 0
            while (ini < tam) {
                for (k in 0 until meio) {
                    val c = cosT[k * passo]
                    val s = sinal * senT[k * passo]
                    val a = ini + k
                    val b = a + meio
                    val xr = re[b] * c - im[b] * s
                    val xi = re[b] * s + im[b] * c
                    re[b] = (re[a] - xr).toFloat()
                    im[b] = (im[a] - xi).toFloat()
                    re[a] = (re[a] + xr).toFloat()
                    im[a] = (im[a] + xi).toFloat()
                }
                ini += len
            }
            len *= 2
        }
    }
}

/**
 * Detector pelo método de McLeod (MPM, McLeod e Wyvill, 2005): função de diferença quadrada normalizada (NSDF)
 * da janela, calculada pela autocorrelação via FFT. O período é o primeiro "pico-chave" que chega perto
 * (90%) do maior; isso evita ler a nota uma oitava abaixo, e a normalização deixa a clareza igual com som
 * forte ou fraco. Devolve a frequência em Hz, ou -1 sem nota clara; [clareza] vai de 0 (ruído) a 1 (nota pura).
 */
class Mpm(private val taxa: Int, val janela: Int = 4096) {
    private val fft = Fft(janela * 2)
    private val re = FloatArray(janela * 2)
    private val im = FloatArray(janela * 2)
    private val nsdf = FloatArray(janela / 2 + 2)
    private val picos = IntArray(MAX_PICOS)

    var clareza = 0f
        private set

    /** Lê as [janela] amostras de [buf] a partir de [de], procurando nota entre [minHz] e [maxHz]. */
    fun detectar(buf: FloatArray, de: Int = 0, minHz: Double = 60.0, maxHz: Double = 1100.0, minClareza: Float = CLAREZA_MINIMA): Double {
        clareza = 0f
        val minLag = (taxa / maxHz).toInt().coerceAtLeast(2)
        val maxLag = (taxa / minHz).toInt().coerceAtMost(janela / 2)
        if (minLag + 2 >= maxLag) return -1.0
        // autocorrelação: |FFT|² e FFT inversa, com a janela completada com zeros até o dobro
        var quad = 0.0
        for (i in 0 until janela) {
            val v = buf[de + i]
            re[i] = v
            quad += v * v
        }
        if (quad <= 0.0) return -1.0
        re.fill(0f, janela)
        im.fill(0f)
        fft.transformar(re, im)
        for (i in re.indices) {
            re[i] = re[i] * re[i] + im[i] * im[i]
            im[i] = 0f
        }
        fft.transformar(re, im, inversa = true)
        val escala = re.size.toDouble()
        // m(τ) = soma de x[j]² + x[j+τ]², tirando as pontas uma a uma
        var m = 2 * quad
        for (lag in 0..maxLag + 1) {
            if (lag > 0) {
                val a = buf[de + lag - 1]
                val b = buf[de + janela - lag]
                m -= a * a + b * b
            }
            nsdf[lag] = if (m > 1e-12) (2 * re[lag] / escala / m).toFloat() else 0f
        }
        // picos-chave: o mais alto entre uma subida por zero e a descida seguinte, depois do lóbulo do lag 0
        var lag = 1
        while (lag < maxLag && nsdf[lag] > 0) lag++
        var maior = 0f
        var qtd = 0
        while (lag < maxLag && qtd < MAX_PICOS) {
            while (lag < maxLag && nsdf[lag] <= 0) lag++
            var melhor = -1
            while (lag < maxLag && nsdf[lag] > 0) {
                if (melhor < 0 || nsdf[lag] > nsdf[melhor]) melhor = lag
                lag++
            }
            if (melhor < minLag || melhor >= maxLag - 1) continue
            picos[qtd++] = melhor
            if (nsdf[melhor] > maior) maior = nsdf[melhor]
        }
        var escolhido = -1
        for (i in 0 until qtd) if (nsdf[picos[i]] >= LIMIAR_PICO * maior) { escolhido = picos[i]; break }
        if (escolhido <= 0) return -1.0
        // parábola pelo pico e os vizinhos
        val y0 = nsdf[escolhido - 1]
        val y1 = nsdf[escolhido]
        val y2 = nsdf[escolhido + 1]
        val curva = y0 - 2 * y1 + y2
        var periodo = escolhido.toDouble()
        var altura = y1
        if (curva < 0f) {
            val d = 0.5 * (y0 - y2) / curva
            periodo += d
            altura = (y1 - 0.25 * (y0 - y2) * d).toFloat().coerceAtMost(1f)
        }
        clareza = altura
        if (altura < minClareza) return -1.0
        val f = taxa / periodo
        return if (f in minHz..maxHz) f else -1.0
    }

    companion object {
        /** Abaixo disso não é nota (um acorde de várias notas fica perto daqui); corda grave longe do celular fica acima. */
        const val CLAREZA_MINIMA = 0.65f
        /** O pico escolhido é o primeiro que chega a 90% do maior. */
        const val LIMIAR_PICO = 0.9f
        private const val MAX_PICOS = 256
    }
}
