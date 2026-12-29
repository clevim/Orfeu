package app.orfeu.learn

import app.orfeu.tuner.frequencia
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Os sons dos exercícios, feitos na hora (sem arquivo de áudio): clique do metrônomo, corda pinçada
 * (Karplus-Strong: um ruído curto que passa por um atraso com filtro e vira o som de uma corda),
 * batida abafada, acorde dedilhado e as levadas. Só contas: nada aqui toca o Android (o [Tocador] toca).
 * Tudo sai em PCM de 16 bits mono a [TAXA] amostras por segundo, sem passar do teto (sem estourar).
 */
object Som {
    const val TAXA = 22050

    /** Teto do volume (0..1 da escala de 16 bits): sobra folga para não estourar no alto-falante. */
    const val PICO = 0.85f

    /** Corda pinçada de [segundos] na nota [midi]. [forca] 0..1; [brilho] 0..1 (menos brilho = som mais macio). */
    fun corda(midi: Int, segundos: Double, forca: Float = 1f, brilho: Float = 0.5f, rnd: Random = Random(midi)): FloatArray {
        val n = (TAXA * segundos).roundToInt().coerceAtLeast(1)
        val freq = frequencia(midi)
        // o filtro de média soma meia amostra de atraso: tira-se aqui para a nota sair afinada
        val atraso = (TAXA / freq - 0.5).roundToInt().coerceAtLeast(2)
        val linha = FloatArray(atraso) { (rnd.nextFloat() * 2f - 1f) * forca }
        // um filtro leve no ruído inicial: menos brilho, ataque mais macio
        for (k in 1 until atraso) linha[k] = linha[k] * brilho + linha[k - 1] * (1f - brilho)
        val saida = FloatArray(n)
        // cordas graves soam mais tempo; as agudas apagam antes
        val decai = (0.996 - (freq - 80.0) / 40_000.0).coerceIn(0.985, 0.998).toFloat()
        var i = 0
        for (k in 0 until n) {
            val prox = (i + 1) % atraso
            val v = linha[i]
            saida[k] = v
            linha[i] = (v + linha[prox]) * 0.5f * decai
            i = prox
        }
        // ponta suave no fim (sem estalo)
        val fim = minOf(n, TAXA / 50)
        for (k in 0 until fim) saida[n - 1 - k] *= k.toFloat() / fim
        return saida
    }

    /** Clique do metrônomo: um "tic" curto de madeira; o do primeiro tempo ([acento]) é mais agudo e forte. */
    fun clique(acento: Boolean): FloatArray {
        val n = TAXA * 30 / 1000
        val f = if (acento) 1760.0 else 1175.0
        val vol = if (acento) 0.9f else 0.6f
        return FloatArray(n) { k ->
            val t = k.toDouble() / TAXA
            (sin(2 * PI * f * t) * exp(-t * 180) * vol).toFloat()
        }
    }

    /** Batida abafada ("tchá"): ruído curto e grave, sem nota. */
    fun abafado(rnd: Random = Random(7)): FloatArray {
        val n = TAXA * 60 / 1000
        var antes = 0f
        return FloatArray(n) { k ->
            val bruto = rnd.nextFloat() * 2f - 1f
            antes = antes * 0.75f + bruto * 0.25f
            antes * exp(-k.toDouble() / n * 5).toFloat() * 0.9f
        }
    }

    /** Soma [som] em [alvo] a partir de [inicio], com [ganho]; o que passar do fim do alvo fica de fora. */
    fun misturar(alvo: FloatArray, som: FloatArray, inicio: Int, ganho: Float = 1f) {
        if (inicio >= alvo.size) return
        val de = maxOf(0, -inicio)
        val ate = minOf(som.size, alvo.size - inicio)
        for (k in de until ate) alvo[inicio + k] += som[k] * ganho
    }

    /** Para PCM de 16 bits: se o pico passar de [PICO], abaixa tudo por igual (nunca corta a onda). */
    fun paraPcm(f: FloatArray, pico: Float = PICO): ShortArray {
        var maior = 0f
        for (v in f) maior = maxOf(maior, abs(v))
        val ganho = if (maior > pico) pico / maior else 1f
        return ShortArray(f.size) { k -> (f[k] * ganho * Short.MAX_VALUE).roundToInt().coerceIn(-Short.MAX_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort() }
    }

    /** Uma nota de corda solta por [segundos] (ouvido, afinador de ouvido). */
    fun nota(midi: Int, segundos: Double = 1.6): ShortArray = paraPcm(corda(midi, segundos, brilho = 0.6f))

    /** Várias notas juntas (um par da viola: as duas cordas). */
    fun notas(midis: List<Int>, segundos: Double = 1.6): ShortArray {
        val f = FloatArray((TAXA * segundos).roundToInt())
        midis.forEachIndexed { i, m -> misturar(f, corda(m, segundos, brilho = 0.6f, rnd = Random(m * 31 + i)), 0, 0.8f) }
        return paraPcm(f)
    }

    /** Duas notas, uma depois da outra ("subiu ou desceu?"), com um respiro no meio. */
    fun duasNotas(a: Int, b: Int, segundos: Double = 1.1): ShortArray {
        val cada = (TAXA * segundos).roundToInt()
        val vao = TAXA / 5
        val f = FloatArray(cada * 2 + vao)
        misturar(f, corda(a, segundos, brilho = 0.6f), 0)
        misturar(f, corda(b, segundos, brilho = 0.6f), cada + vao)
        return paraPcm(f)
    }

    /**
     * O acorde dedilhado, da corda mais grave para a mais aguda ([notas] em MIDI), uma corda a cada [passoMs],
     * e as cordas ficam soando juntas no fim.
     */
    fun acorde(notas: List<Int>, passoMs: Int = 170, segundos: Double = 2.6): ShortArray {
        val passo = TAXA * passoMs / 1000
        val total = (TAXA * segundos).roundToInt() + passo * notas.size
        val f = FloatArray(total)
        notas.forEachIndexed { i, m -> misturar(f, corda(m, segundos, forca = 0.9f, rnd = Random(m * 17 + i)), i * passo, 0.7f) }
        return paraPcm(f)
    }

    /**
     * Um compasso da [levada] (ou só do metrônomo, se [levada] for null) a [bpm], pronto para tocar em laço.
     * [notas] são as cordas do acorde usado nas batidas (grave → agudo); [comClique] põe o clique em cada tempo;
     * [comGolpes] põe o som das batidas. O tamanho é sempre fatias × [Andamento.amostrasPorFatia] (o laço não escorrega).
     */
    fun compasso(levada: Levada?, bpm: Int, notas: List<Int>, comClique: Boolean, comGolpes: Boolean, tempos: Int = 4): ShortArray {
        val subdiv = levada?.subdiv ?: 1
        val nTempos = levada?.tempos ?: tempos
        val porFatia = Andamento.amostrasPorFatia(bpm, subdiv, TAXA)
        val fatias = nTempos * subdiv
        val f = FloatArray(porFatia * fatias)
        // o som de cada fatia dura no máximo um tempo (não embola com o próximo)
        val dur = minOf(0.9, 60.0 / Andamento.limitar(bpm) * 1.2)
        val cordas = notas.ifEmpty { listOf(43, 47, 50, 55, 59, 67) }
        val espalha = TAXA * 12 / 1000
        if (comGolpes && levada != null) {
            levada.golpes.forEachIndexed { i, g ->
                val ini = i * porFatia
                when (g) {
                    Golpe.BAIXO -> cordas.forEachIndexed { k, m -> misturar(f, corda(m, dur, 0.8f, 0.55f, Random(m + i * 13)), ini + k * espalha, 0.45f) }
                    // para cima: só as cordas mais finas, da fina para a grossa, mais leve
                    Golpe.CIMA -> cordas.takeLast(minOf(4, cordas.size)).reversed().forEachIndexed { k, m ->
                        misturar(f, corda(m, dur, 0.6f, 0.7f, Random(m + i * 29)), ini + k * espalha, 0.35f)
                    }
                    Golpe.ABAFA -> misturar(f, abafado(Random(i)), ini, 0.8f)
                    Golpe.POLEGAR -> misturar(f, corda(cordas.first(), dur * 1.2, 1f, 0.45f, Random(i * 3)), ini, 0.8f)
                    Golpe.DEDOS -> cordas.takeLast(minOf(3, cordas.size)).forEach { m -> misturar(f, corda(m, dur, 0.7f, 0.6f, Random(m * 5 + i)), ini, 0.4f) }
                    Golpe.PAUSA -> Unit
                }
            }
        }
        if (comClique) for (t in 0 until nTempos) misturar(f, clique(t == 0), t * subdiv * porFatia, if (comGolpes && levada != null) 0.5f else 1f)
        return paraPcm(f)
    }
}
