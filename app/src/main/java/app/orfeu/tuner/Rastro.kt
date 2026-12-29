package app.orfeu.tuner

import kotlin.math.abs

/**
 * O rastro do ponteiro: os últimos desvios (cents) que a tela desenhou, do mais velho para o mais novo, para ver se a
 * nota está firme ou ainda andando (como o "histórico" dos afinadores bons). Uma leitura a cada ~21 ms enquanto a
 * corda soa: 140 pontos são uns 3 segundos de som. [Float.NaN] marca um corte (a corda parou, trocou de corda ou de nota).
 * Puro e sem Android: o teste anda ponto a ponto.
 */
class Rastro(val capacidade: Int = CAPACIDADE) {
    private val pontos = FloatArray(capacidade) { Float.NaN }
    private var inicio = 0
    private var tamanho = 0

    /** Quantos pontos (com os cortes) estão guardados. */
    val quantos: Int get() = tamanho

    fun limpar() {
        inicio = 0
        tamanho = 0
    }

    /** Um desvio novo (limitado a ±50, a escala da roseta). */
    fun anotar(cents: Double) = guardar(cents.toFloat().coerceIn(-50f, 50f))

    /** Corte: a corda parou de soar. Dois cortes seguidos viram um só (e não começa com corte). */
    fun cortar() {
        if (tamanho == 0 || ultimo().isNaN()) return
        guardar(Float.NaN)
    }

    /** Cópia, do mais velho para o mais novo (a tela desenha a partir dela). */
    fun copia(): FloatArray = FloatArray(tamanho) { pontos[(inicio + it) % capacidade] }

    private fun ultimo(): Float = pontos[(inicio + tamanho - 1) % capacidade]

    private fun guardar(v: Float) {
        if (tamanho < capacidade) {
            pontos[(inicio + tamanho) % capacidade] = v
            tamanho++
        } else {
            pontos[inicio] = v
            inicio = (inicio + 1) % capacidade
        }
    }

    companion object {
        const val CAPACIDADE = 140
    }
}

/** Como a nota anda no rastro: [FIRME], [SUBINDO] (indo para o agudo), [DESCENDO] (para o grave) ou [POUCO] (pouco som). */
enum class Tendencia { POUCO, FIRME, SUBINDO, DESCENDO, BALANCA }

/**
 * Tendência dos últimos pontos seguidos (depois do último corte): compara a média dos ~0,25 s mais novos com a dos
 * ~0,25 s de antes. Anda mais de [ANDOU] cents: subindo ou descendo. Parado, mas espalhado por mais de [ESPALHA]
 * cents: balança (a corda ainda não assentou, ou o celular está longe). Senão, firme.
 */
fun tendencia(pontos: FloatArray): Tendencia {
    // o último pedaço sem corte (se a corda acabou de parar, o de antes do corte)
    var fim = pontos.size
    while (fim > 0 && pontos[fim - 1].isNaN()) fim--
    var de = fim
    while (de > 0 && !pontos[de - 1].isNaN()) de--
    if (fim - de < 2 * JANELA) return Tendencia.POUCO
    val novo = media(pontos, fim - JANELA, fim)
    val velho = media(pontos, fim - 2 * JANELA, fim - JANELA)
    val anda = novo - velho
    if (abs(anda) > ANDOU) return if (anda > 0) Tendencia.SUBINDO else Tendencia.DESCENDO
    var menor = Float.MAX_VALUE
    var maior = -Float.MAX_VALUE
    for (i in fim - 2 * JANELA until fim) {
        if (pontos[i] < menor) menor = pontos[i]
        if (pontos[i] > maior) maior = pontos[i]
    }
    return if (maior - menor > ESPALHA) Tendencia.BALANCA else Tendencia.FIRME
}

private fun media(p: FloatArray, de: Int, ate: Int): Float {
    var s = 0f
    for (i in de until ate) s += p[i]
    return s / (ate - de)
}

/** Pontos de cada metade da comparação (~0,25 s). */
private const val JANELA = 12
/** Mais que isso entre as duas metades: a nota está andando (a tarraxa girando). */
private const val ANDOU = 2.5f
/** Mais que isso de espalhamento, parada: balança. */
private const val ESPALHA = 6f

/** Duas palavras para a tela e o leitor de tela ("nota firme"). */
fun Tendencia.texto(): String = when (this) {
    Tendencia.POUCO -> "esperando som"
    Tendencia.FIRME -> "nota firme"
    Tendencia.SUBINDO -> "nota subindo"
    Tendencia.DESCENDO -> "nota descendo"
    Tendencia.BALANCA -> "nota balançando"
}
