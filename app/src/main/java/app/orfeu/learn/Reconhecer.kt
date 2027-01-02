package app.orfeu.learn

import app.orfeu.music.Acordes
import app.orfeu.music.Forma
import app.orfeu.tuner.Fft
import app.orfeu.tuner.Filtro
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

// =============================================================================================
// "Toque o acorde que eu pedir": reconhecer pelo microfone se o acorde tocado é o pedido.
//
// Como (sem rede e sem modelo pesado, tudo em contas):
// 1. [OuvidoDeAcorde] acha o toque (o som sobe de repente, como no afinador) e junta o som que sustenta depois
//    dele: de 60 ms a ~0,95 s, janelas de ~0,34 s (16384 amostras a 48 kHz) com janela de Hann, somando os
//    espectros. Antes do toque, guarda o espectro do ambiente (ronco de 50/60 Hz e os harmônicos dele,
//    geladeira, ventilador) e tira o dobro dele do espectro do acorde.
// 2. [Reconhecer.notas]: passa o espectro para uma escala de semitons (3 faixas por semitom, de Dó2 a Dó8) e
//    explica o que ouviu como uma soma de notas de corda (cada nota com os harmônicos caindo 0,6 por harmônico),
//    por mínimos quadrados não negativos (o "NNLS chroma" de Mauch e Dixon, 2010). É o que separa a nota de
//    verdade dos harmônicos dela: o 3º harmônico do Mi soa como um Si e enganava o cromagrama simples.
// 3. [Reconhecer.croma]: soma as notas em 12 classes (Dó, Dó♯... Si), sem importar a oitava: inversão, baixo
//    trocado, Sol agudo do ukulele e as cordas oitavadas da viola contam igual.
// 4. [Reconhecer.julgar]: "certo" quando cada nota do acorde pedido está no cromagrama (pelo menos 8% da mais
//    forte) e quase nada soa fora dele (no máximo 30%, a sobra que os harmônicos deixam), como a medida do
//    resto fora do acorde do "chord-detector" de Stark e Plumbley. Para dizer com que acorde parece, compara o
//    cromagrama comprimido (^0,6) com modelos (maior, menor, 7, m7, 7M, sus2, sus4, 6, m6, diminuto, aumentado,
//    meio-diminuto nas 12 notas). Com pouca confiança (som fraco, ruído, nenhum modelo bate), não julga: pede
//    para tocar de novo.
// =============================================================================================

/** O que saiu do julgamento. */
enum class Resultado { CERTO, QUASE, NAO_OUVI }

/**
 * Um julgamento: [parece] é a cifra do acorde que soou, quando dá para dizer (ex.: "Dm"); [faltam] e [sobram]
 * são classes de nota (0 = Dó ... 11 = Si) que faltaram ou sobraram em relação ao pedido, da mais importante
 * para a menos. [nota] é quanto o som bate com o pedido (0 a 1) e [outro] quanto bate com o melhor concorrente.
 */
data class Julgamento(
    val resultado: Resultado,
    val parece: String? = null,
    val faltam: List<Int> = emptyList(),
    val sobram: List<Int> = emptyList(),
    val nota: Double = 0.0,
    val outro: Double = 0.0,
)

/**
 * O som de um toque, pronto para julgar: o espectro médio (já sem o ambiente) de [quadros] janelas de [n] amostras
 * a [taxa], o nível (RMS) e quanto ele passou do ambiente. O cromagrama é calculado na primeira vez que se pede.
 */
class Escutado(val espectro: FloatArray, val taxa: Int, val n: Int, val nivel: Float, val sobreRuido: Float, val quadros: Int) {
    /** O espectro na escala de semitons ([Reconhecer.semitons]). */
    val semitons: DoubleArray by lazy { Reconhecer.semitons(espectro, taxa, n) }
    val croma: DoubleArray by lazy { Reconhecer.croma(Reconhecer.notas(semitons)) }
}

object Reconhecer {
    /** Faixa do espectro em semitons (MIDI): de Dó2 (65 Hz) a Mi7 (2637 Hz). */
    const val BAIXO = 36
    const val ALTO = 100
    /** Faixas por semitom. */
    const val RES = 3
    /**
     * Notas que o dicionário procura: de Ré2 a Mi5, as que os desenhos de quem começa tocam nos três instrumentos
     * (Mi2 do violão até a 5ª casa da 1ª corda do ukulele). Com notas mais agudas no dicionário, os harmônicos
     * altos das cordas graves viravam notas que ninguém tocou.
     */
    const val NOTA_MIN = 38
    const val NOTA_MAX = 76
    /** Queda de cada harmônico no molde da nota (0,6: o 2º tem 60% do 1º, o 3º 36%...). */
    @Volatile var QUEDA = 0.6
    const val HARMONICOS = 8
    private const val ITERACOES = 300

    /** Cada nota do pedido precisa ter pelo menos isto da nota mais forte do cromagrama. */
    @Volatile var PRESENCA = 0.08
    /** No máximo esta parte do som pode estar em notas fora do acorde pedido (harmônicos sempre deixam um pouco). */
    @Volatile var FORA = 0.30
    /**
     * Depois de explicado pelas notas do desenho pedido, no máximo esta parte do som (pelo cromagrama) pode
     * sobrar em notas fora do acorde.
     */
    @Volatile var SOBRA_DESENHO = 0.14
    /** Uma nota fora do acorde que sobrou depois do desenho conta como "sobrou" a partir disto (a mais forte vale 1). */
    const val SOBRA_NOTA = 0.12
    /** Com mais que isto fora do acorde e nenhum modelo batendo, é barulho: não julga. */
    const val FORA_BARULHO = 0.6
    /** Compressão do cromagrama só para dizer com que acorde o som parece (a nota dobrada não apaga as outras). */
    const val GAMA = 0.6
    /** Para dizer "parece X", o X precisa bater pelo menos isto melhor que o pedido. */
    const val FOLGA = 0.02
    /** Abaixo disto, nenhum modelo bate de verdade. */
    const val PARECENCA_MINIMA = 0.8
    /** Uma nota fora do acorde conta como "sobrou" a partir disto (a mais forte vale 1). */
    const val SOBRA = 0.35
    /** Quanto acima do ambiente o som precisa estar (RMS). */
    const val SOBRE_RUIDO_MINIMO = 3f
    /** Nível mínimo (RMS de -70 dBFS). */
    const val NIVEL_MINIMO = 0.0003f

    private val nBins = (ALTO - BAIXO) * RES
    private val nNotas = NOTA_MAX - NOTA_MIN + 1

    private var dicQueda = -1.0
    private var dic: Array<DoubleArray> = emptyArray()
    private var dicGram: Array<DoubleArray> = emptyArray()

    /** O dicionário ([nota][faixa]) e o AᵀA dele, refeitos só quando a [QUEDA] muda. */
    @Synchronized
    private fun moldes(): Pair<Array<DoubleArray>, Array<DoubleArray>> {
        if (dicQueda != QUEDA) {
            dic = montarDicionario(QUEDA)
            val d = dic
            dicGram = Array(nNotas) { a -> DoubleArray(nNotas) { b -> var s = 0.0; for (i in 0 until nBins) s += d[a][i] * d[b][i]; s } }
            dicQueda = QUEDA
        }
        return dic to dicGram
    }

    private fun montarDicionario(queda: Double): Array<DoubleArray> =
        Array(nNotas) { j ->
            val col = DoubleArray(nBins)
            val m = NOTA_MIN + j
            for (h in 1..HARMONICOS) {
                val pos = (m + 12 * ln(h.toDouble()) / ln(2.0) - BAIXO) * RES
                val i = floor(pos).toInt()
                val fr = pos - i
                val a = queda.pow(h - 1)
                if (i in 0 until nBins) col[i] += a * (1 - fr)
                if (i + 1 in 0 until nBins) col[i + 1] += a * fr
            }
            col
        }

    /**
     * Espectro de amplitude [mag] (raias de 0 a n/2 de uma FFT de [n] pontos a [taxa]) na escala de semitons:
     * [RES] faixas por semitom de [BAIXO] a [ALTO], cada uma lida no centro dela (interpolação entre raias).
     */
    fun semitons(mag: FloatArray, taxa: Int, n: Int): DoubleArray {
        val out = DoubleArray(nBins)
        val hzPorRaia = taxa.toDouble() / n
        for (b in 0 until nBins) {
            val hz = 440.0 * 2.0.pow((BAIXO + b.toDouble() / RES - 69) / 12.0)
            val x = hz / hzPorRaia
            val k = floor(x).toInt()
            if (k < 0 || k + 1 >= mag.size) continue
            val fr = x - k
            out[b] = mag[k] * (1 - fr) + mag[k + 1] * fr
        }
        return out
    }

    /** Quanto de cada nota ([NOTA_MIN]..[NOTA_MAX]) explica o espectro em semitons [y] (mínimos quadrados não negativos). */
    fun notas(y: DoubleArray): DoubleArray {
        val (d, g) = moldes()
        val aty = DoubleArray(nNotas) { j -> var s = 0.0; for (i in 0 until nBins) s += d[j][i] * y[i]; max(s, 0.0) }
        val x = DoubleArray(nNotas) { aty[it] / (g[it][it] + 1e-12) * 0.1 + 1e-9 }
        val gx = DoubleArray(nNotas)
        repeat(ITERACOES) {
            for (a in 0 until nNotas) { var s = 0.0; val ga = g[a]; for (b in 0 until nNotas) s += ga[b] * x[b]; gx[a] = s }
            for (a in 0 until nNotas) x[a] *= aty[a] / (gx[a] + 1e-12)
        }
        return x
    }

    /** As notas somadas em 12 classes (0 = Dó ... 11 = Si). */
    fun croma(notas: DoubleArray): DoubleArray {
        val c = DoubleArray(12)
        for (j in notas.indices) c[Math.floorMod(NOTA_MIN + j, 12)] += notas[j]
        return c
    }

    /** Do espectro de amplitude ao cromagrama. */
    fun cromaDoEspectro(mag: FloatArray, taxa: Int, n: Int): DoubleArray = croma(notas(semitons(mag, taxa, n)))

    /**
     * O que sobra do som depois de explicado pelas notas do desenho pedido ([notasDoDesenho], MIDI, as duas de
     * cada par da viola), como cromagrama. Cada nota do desenho entra com os [HARMONICOS] primeiros harmônicos,
     * cada um com a força que precisar (mínimos quadrados não negativos): assim o 3º harmônico forte de uma
     * corda grave (o Lá que o Ré solto faz soar) fica por conta dela, e o que sobra são notas que o desenho não
     * tem (a corda na casa errada, a sétima a mais, o outro acorde).
     */
    fun sobraForaDoDesenho(y: DoubleArray, notasDoDesenho: List<Int>): DoubleArray {
        val notasU = notasDoDesenho.distinct().sorted()
        val cols = ArrayList<DoubleArray>()
        for (m in notasU) for (h in 1..HARMONICOS) {
            val pos = (m + 12 * ln(h.toDouble()) / ln(2.0) - BAIXO) * RES
            val i = floor(pos).toInt()
            val fr = pos - i
            if (i < 0 || i + 1 >= nBins) continue
            val c = DoubleArray(nBins)
            c[i] = 1 - fr
            c[i + 1] = fr
            cols += c
        }
        if (cols.isEmpty()) return croma(notas(y))
        val k = cols.size
        val g = Array(k) { a -> DoubleArray(k) { b -> var s = 0.0; val ca = cols[a]; val cb = cols[b]; for (i in 0 until nBins) s += ca[i] * cb[i]; s } }
        val bty = DoubleArray(k) { a -> var s = 0.0; val ca = cols[a]; for (i in 0 until nBins) s += ca[i] * y[i]; max(s, 0.0) }
        val x = DoubleArray(k) { bty[it] / (g[it][it] + 1e-12) * 0.5 + 1e-9 }
        val gx = DoubleArray(k)
        repeat(ITERACOES_DESENHO) {
            for (a in 0 until k) { var s = 0.0; val ga = g[a]; for (b in 0 until k) s += ga[b] * x[b]; gx[a] = s }
            for (a in 0 until k) x[a] *= bty[a] / (gx[a] + 1e-12)
        }
        val resto = DoubleArray(nBins) { y[it] }
        for (a in 0 until k) { val ca = cols[a]; for (i in 0 until nBins) resto[i] -= ca[i] * x[a] }
        for (i in 0 until nBins) if (resto[i] < 0) resto[i] = 0.0
        return croma(notas(resto))
    }

    private const val ITERACOES_DESENHO = 150

    // ---------------- Modelos e julgamento ----------------

    /** Tipos comparados (intervalos a partir da raiz) e o sufixo da cifra de cada um. */
    private val TIPOS: List<Pair<String, IntArray>> = listOf(
        "" to intArrayOf(0, 4, 7), "m" to intArrayOf(0, 3, 7), "7" to intArrayOf(0, 4, 7, 10), "m7" to intArrayOf(0, 3, 7, 10),
        "7M" to intArrayOf(0, 4, 7, 11), "sus4" to intArrayOf(0, 5, 7), "sus2" to intArrayOf(0, 2, 7), "6" to intArrayOf(0, 4, 7, 9),
        "m6" to intArrayOf(0, 3, 7, 9), "dim" to intArrayOf(0, 3, 6), "aug" to intArrayOf(0, 4, 8), "m7(b5)" to intArrayOf(0, 3, 6, 10),
    )

    /** Tipos que têm nome falado simples (os outros entram na conta, mas o app não diz "parece Si diminuto"). */
    private val NOMEAVEIS = setOf("", "m", "7", "m7", "7M", "sus4", "sus2")

    private class Modelo(val cifra: String, val notas: Int /* máscara de 12 bits */, val nomeavel: Boolean)

    private val MODELOS: List<Modelo> by lazy {
        val l = ArrayList<Modelo>()
        for (r in 0 until 12) for ((suf, iv) in TIPOS) {
            var mask = 0
            for (i in iv) mask = mask or (1 shl ((r + i) % 12))
            l += Modelo(Acordes.NOTAS[r] + suf, mask, suf in NOMEAVEIS)
        }
        l
    }

    /** Classes de nota do acorde pela cifra ("D", "Am", "G7", "Bb", "D/F#" — o baixo não entra), ou null. */
    fun classes(acorde: String): Set<Int>? {
        val a = Acordes.analisar(acorde) ?: return null
        return a.intervalos.map { (a.raiz + it) % 12 }.toSet()
    }

    /** As notas (MIDI) que o desenho faz soar nas [cordas] da afinação: cada corda tocada e, na viola, as duas do par. */
    fun notasDoDesenho(forma: Forma, cordas: List<app.orfeu.tuner.Corda>): List<Int> =
        forma.casas.take(cordas.size).withIndex().filter { it.value >= 0 }.flatMap { (i, casa) -> cordas[i].alvos.map { it + casa } }

    private fun mascara(s: Set<Int>): Int = s.fold(0) { m, pc -> m or (1 shl pc) }

    private fun cosseno(v: DoubleArray, mask: Int): Double {
        var dot = 0.0
        var n = 0
        var vv = 0.0
        for (i in 0 until 12) {
            vv += v[i] * v[i]
            if (mask and (1 shl i) != 0) { dot += v[i]; n++ }
        }
        if (vv <= 0 || n == 0) return 0.0
        return dot / (sqrt(vv) * sqrt(n.toDouble()))
    }

    /** Cromagrama normalizado (a mais forte vale 1) e comprimido com [GAMA]. */
    fun comprimido(croma: DoubleArray, gama: Double = GAMA): DoubleArray {
        val mx = croma.maxOrNull() ?: 0.0
        if (mx <= 0) return DoubleArray(12)
        return DoubleArray(12) { (max(croma[it], 0.0) / mx).pow(gama) }
    }

    /**
     * Julga o toque [e] contra o acorde pedido [alvo] (cifra), tocado no desenho de notas [notasDoDesenho] (MIDI,
     * as duas de cada par da viola; null se não houver desenho). "Certo" quando todas as notas do acorde estão
     * lá ([PRESENCA]) e, depois de explicado pelas notas do desenho, quase nada sobra fora do acorde
     * ([SOBRA_DESENHO]). Sem desenho, vale a medida mais grossa: a parte do cromagrama fora do acorde ([FORA]).
     */
    fun julgar(e: Escutado, alvo: String, notasDoDesenho: List<Int>? = null): Julgamento {
        val pedidas = classes(alvo) ?: return Julgamento(Resultado.NAO_OUVI)
        if (e.quadros < 1 || e.nivel < NIVEL_MINIMO || e.sobreRuido < SOBRE_RUIDO_MINIMO) return Julgamento(Resultado.NAO_OUVI)
        val sobra = notasDoDesenho?.takeIf { it.isNotEmpty() }?.let { sobraForaDoDesenho(e.semitons, it) }
        return julgar(e.croma, pedidas, sobra)
    }

    /**
     * O mesmo, direto do cromagrama, das notas pedidas e (se houver) do cromagrama do que sobrou depois do
     * desenho ([sobraForaDoDesenho]).
     */
    fun julgar(croma: DoubleArray, pedidas: Set<Int>, sobra: DoubleArray? = null): Julgamento {
        val total = croma.sum()
        val mx = croma.maxOrNull() ?: 0.0
        if (mx <= 0.0 || total <= 0.0 || croma.any { it.isNaN() } || pedidas.isEmpty()) return Julgamento(Resultado.NAO_OUVI)
        val v = DoubleArray(12) { max(croma[it], 0.0) / mx }
        val presenca = pedidas.minOf { v[it] }
        var foraSoma = 0.0
        for (i in 0 until 12) if (i !in pedidas) foraSoma += max(croma[i], 0.0)
        val fora = foraSoma / total
        // o que sobra fora do acorde depois de explicado pelo desenho (ou, sem desenho, o que está fora no cromagrama)
        val foraDoDesenho = sobra?.takeIf { s -> s.none { it.isNaN() } }?.let { s ->
            var f = 0.0
            for (i in 0 until 12) if (i !in pedidas) f += max(s[i], 0.0)
            f / total
        }
        val passa = if (foraDoDesenho != null) foraDoDesenho <= SOBRA_DESENHO else fora <= FORA
        // com que acorde parece (cromagrama comprimido contra os modelos)
        val vc = comprimido(croma)
        val mAlvo = mascara(pedidas)
        val nota = cosseno(vc, mAlvo)
        var outro = 0.0
        var outroModelo: Modelo? = null
        for (md in MODELOS) {
            if (md.notas == mAlvo) continue
            val s = cosseno(vc, md.notas)
            if (s > outro) { outro = s; outroModelo = md }
        }
        if (presenca >= PRESENCA && passa) return Julgamento(Resultado.CERTO, nota = nota, outro = outro)
        if (fora > FORA_BARULHO || maxOf(nota, outro) < PARECENCA_MINIMA) return Julgamento(Resultado.NAO_OUVI, nota = nota, outro = outro)
        val faltam = pedidas.filter { v[it] < PRESENCA }.sortedBy { v[it] }
        // o que sobrou: pelo que o desenho não explica, se houver; senão pelo cromagrama
        val sobram = if (sobra != null) {
            val ms = max(sobra.maxOrNull() ?: 0.0, 1e-12)
            (0 until 12).filter { it !in pedidas && sobra[it] / mx >= SOBRA_NOTA && sobra[it] / ms >= 0.5 }.sortedByDescending { sobra[it] }
        } else {
            (0 until 12).filter { it !in pedidas && v[it] >= SOBRA }.sortedByDescending { v[it] }
        }
        val parece = outroModelo?.takeIf { it.nomeavel && outro - nota >= FOLGA }?.cifra
        if (parece == null && faltam.isEmpty() && sobram.isEmpty()) return Julgamento(Resultado.NAO_OUVI, nota = nota, outro = outro)
        return Julgamento(Resultado.QUASE, parece, faltam, sobram, nota, outro)
    }
}

// ---------------------------------------------------------------------------------------------
// Frases: o que a tela mostra e a voz diz
// ---------------------------------------------------------------------------------------------

object FrasesDoAcorde {
    private val NOMES = listOf("Dó", "Dó♯", "Ré", "Ré♯", "Mi", "Fá", "Fá♯", "Sol", "Sol♯", "Lá", "Si♭", "Si")
    private val FALADAS = listOf("Dó", "Dó sustenido", "Ré", "Ré sustenido", "Mi", "Fá", "Fá sustenido", "Sol", "Sol sustenido", "Lá", "Si bemol", "Si")

    /** Nome da classe de nota na tela: "Fá♯". */
    fun nota(pc: Int): String = NOMES[Math.floorMod(pc, 12)]

    /** Nome da classe de nota para a voz: "Fá sustenido". */
    fun notaFalada(pc: Int): String = FALADAS[Math.floorMod(pc, 12)]

    /**
     * Qual corda conferir para a nota [pc]: a corda do desenho que toca essa nota (a mais aguda, se forem várias;
     * numa só é mais fácil de conferir) ou, para uma nota que sobrou, a corda cuja nota certa fica a um ou dois
     * semitons dela (a casa errada). Devolve o índice da corda no desenho, ou null se nenhuma.
     */
    fun cordaPara(pc: Int, forma: Forma?, cordas: List<Int>, sobrou: Boolean): Int? {
        val f = forma ?: return null
        val tocadas = f.casas.take(cordas.size).withIndex().filter { it.value >= 0 }.map { it.index to Math.floorMod(cordas[it.index] + it.value, 12) }
        if (!sobrou) return tocadas.lastOrNull { it.second == pc }?.first
        for (dist in 1..2) {
            tocadas.lastOrNull { abs(difClasse(it.second, pc)) == dist }?.let { return it.first }
        }
        return null
    }

    private fun difClasse(a: Int, b: Int): Int {
        var d = Math.floorMod(a - b, 12)
        if (d > 6) d -= 12
        return d
    }

    /**
     * Texto da tela e texto da voz para o julgamento [j] do pedido [alvo], com o desenho [forma] nas cordas
     * [cordas] (MIDI, na ordem do desenho). [nomeCorda] dá, para o índice de uma corda do desenho, como chamá-la
     * na tela ("1ª corda", "1º par") e na voz ("primeira corda", "primeiro par").
     */
    fun frase(j: Julgamento, alvo: String, forma: Forma?, cordas: List<Int>, nomeCorda: (Int) -> Pair<String, String>): Pair<String, String> {
        val nome = Quiz.nomeFalado(alvo)
        return when (j.resultado) {
            Resultado.CERTO -> "Certo! Isso é $nome." to "Certo! Isso é $nome."
            Resultado.NAO_OUVI ->
                "Não ouvi direito. Toque de novo, mais perto do celular, e deixe as cordas soarem." to
                    "Não ouvi direito. Toque de novo, mais perto."
            Resultado.QUASE -> {
                val tela = ArrayList<String>()
                val voz = ArrayList<String>()
                j.parece?.let { val p = "Parece ${Quiz.nomeFalado(it)}"; tela += p; voz += p }
                val falta = j.faltam.firstOrNull()
                val sobra = j.sobram.firstOrNull()
                if (falta != null) {
                    val cd = cordaPara(falta, forma, cordas, sobrou = false)
                    if (cd != null) {
                        val (t, f) = nomeCorda(cd)
                        tela += "Confira a $t (a nota ${nota(falta)})"
                        voz += "Confira a $f, a nota ${notaFalada(falta)}"
                    } else {
                        tela += "Faltou a nota ${nota(falta)}"
                        voz += "Faltou a nota ${notaFalada(falta)}"
                    }
                } else if (sobra != null) {
                    val cd = cordaPara(sobra, forma, cordas, sobrou = true)
                    if (cd != null && forma != null) {
                        val certa = Math.floorMod(cordas[cd] + forma.casas[cd], 12)
                        val (t, f) = nomeCorda(cd)
                        tela += "Sobrou a nota ${nota(sobra)}. Confira a $t: ela deve soar ${nota(certa)}"
                        voz += "Confira a $f. Ela deve soar ${notaFalada(certa)}"
                    } else {
                        tela += "Sobrou a nota ${nota(sobra)}"
                        voz += "Sobrou a nota ${notaFalada(sobra)}"
                    }
                }
                val primeira = tela.firstOrNull()?.replaceFirstChar { it.lowercase() } ?: "confira o desenho"
                val texto = "Quase: " + (listOf(primeira) + tela.drop(1)).joinToString(". ") + "."
                val fala = "Quase. " + voz.ifEmpty { listOf("Confira o desenho") }.joinToString(". ") + "."
                texto to fala
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// O ouvido do exercício: acha o toque e junta o som que sustenta
// ---------------------------------------------------------------------------------------------

/**
 * Recebe o som do microfone em blocos (já em -1..1) e devolve um [Escutado] por toque. Puro (os testes passam o
 * som sintetizado). Um por gravação.
 * - Filtro do afinador (tira o contínuo e o ronco de 50/60 Hz), com o passa-baixa lá em cima (5 kHz).
 * - O toque: o nível de um pedaço de ~21 ms passa de 2,2× o de dois pedaços antes e de 4× o ambiente.
 * - Depois do toque: de 60 ms em diante, janelas de [n] amostras a cada n/4, até ~0,95 s ou até o som cair perto
 *   do ambiente; com um toque novo no meio, julga o que já juntou (se deu pelo menos duas janelas).
 * - O ambiente: nível (sobe devagar, desce na hora) e espectro médio das janelas sem toque.
 */
class OuvidoDeAcorde(val taxa: Int) {
    /** Tamanho da janela da FFT: ~0,34 s (16384 a 48 kHz e 44,1 kHz). */
    val n: Int = run {
        val alvo = (taxa * 0.33).toInt()
        var t = 2
        while (t < alvo) t *= 2
        t
    }
    private val fft = Fft(n)
    private val hann = FloatArray(n) { (0.5 - 0.5 * cos(2 * PI * it / (n - 1))).toFloat() }
    private val re = FloatArray(n)
    private val im = FloatArray(n)
    private val filtro = Filtro(taxa, 5000.0)

    /** Som guardado (~2,7 s), em anel. */
    private val cap = run { var t = 2; while (t < taxa * 2.6) t *= 2; t }
    private val anel = FloatArray(cap)
    private var total = 0L

    private val passo = 1024
    private var noPasso = 0
    private var somaPasso = 0.0
    private val niveis = FloatArray(3)
    private var passos = 0

    private var piso = -1f
    private val ruido = FloatArray(n / 2 + 1)
    private var ruidoQuadros = 0
    private var ultimoRuidoEm = 0L

    private var ataque = -1L
    private var ultimoAtaqueEm = -1_000_000_000L
    private val soma = FloatArray(n / 2 + 1)
    private var quadros = 0
    private var proximo = 0L
    private var somaNivel = 0.0
    private var nNivel = 0

    /** Nível do último pedaço (RMS), para a tela mostrar que está ouvindo. */
    var nivel: Float = 0f
        private set

    /** Há um toque sendo ouvido agora (a tela mostra "Ouvindo o acorde..."). */
    val ouvindoToque: Boolean get() = ataque >= 0

    /** Joga fora o que estava juntando (o app tocou ou falou: esse som não é da pessoa). Guarda o ambiente. */
    fun esvaziar() {
        ataque = -1
        quadros = 0
        passos = 0
        noPasso = 0
        somaPasso = 0.0
        niveis.fill(0f)
        ultimoRuidoEm = total
    }

    /**
     * O toque começou agora, no último bloco recebido (a voz do app foi cortada porque a pessoa tocou por cima dela:
     * a subida do som ficou na parte em que a escuta estava surda e não seria vista). Sem efeito se já junta um toque.
     */
    fun comecarAgora() {
        if (ataque < 0) comecar()
    }

    /** Recebe [k] amostras de [bloco]. Devolve o toque quando ele acaba de ser juntado; senão null. */
    fun ouvir(bloco: FloatArray, k: Int = bloco.size): Escutado? {
        var saida: Escutado? = null
        for (i in 0 until k) {
            val v = filtro.aplicar(bloco[i])
            anel[(total and (cap - 1).toLong()).toInt()] = v
            total++
            somaPasso += v * v
            if (++noPasso == passo) {
                val r = sqrt(somaPasso / passo).toFloat()
                noPasso = 0
                somaPasso = 0.0
                val e = fimDoPasso(r)
                if (e != null) saida = e
            }
            if (ataque >= 0 && total >= proximo && proximo + n <= total) {
                juntarQuadro(proximo)
                proximo += n / 4
                if (proximo + n > ataque + (taxa * FIM_S).toLong()) saida = fechar() ?: saida
            }
        }
        return saida
    }

    private fun fimDoPasso(r: Float): Escutado? {
        nivel = r
        passos++
        val antes = niveis[0] // dois pedaços antes
        niveis[0] = niveis[1]; niveis[1] = niveis[2]; niveis[2] = r
        var saida: Escutado? = null
        val historia = passos > 3
        val subiu = historia && r > antes * RAZAO_ATAQUE && r > max(piso, 1e-6f) * RAZAO_PISO && r > NIVEL_ATAQUE
        if (ataque >= 0) {
            somaNivel += r
            nNivel++
            val podeDeNovo = total - ultimoAtaqueEm > taxa * 0.3
            if (subiu && podeDeNovo) {
                // toque novo: julga o que juntou (se deu) e começa a juntar o novo
                saida = fechar()
                comecar()
            } else if (total - ataque > taxa * 0.35 && r < max(piso, 1e-6f) * 1.5f) {
                saida = fechar()
            }
        } else {
            if (subiu) comecar()
            else {
                // ambiente: só longe do último toque (a corda ainda soa por uns segundos)
                if (piso < 0 || r < piso) piso = r else if (total - ultimoAtaqueEm > taxa * 2.5) piso += (r - piso) * 0.02f
                if (total - ultimoAtaqueEm > taxa * 2.5 && total - ultimoRuidoEm >= n && total >= n && r < piso * 2f) {
                    guardarRuido(total - n)
                    ultimoRuidoEm = total
                }
            }
        }
        return saida
    }

    private fun comecar() {
        // o toque começou no começo deste pedaço (ou um pouco antes)
        ataque = total - passo
        ultimoAtaqueEm = total
        soma.fill(0f)
        quadros = 0
        somaNivel = 0.0
        nNivel = 0
        proximo = ataque + (taxa * INICIO_S).toLong()
    }

    private fun fechar(): Escutado? {
        val a = ataque
        ataque = -1
        if (a < 0 || quadros < 2) return null
        val mag = FloatArray(soma.size) { soma[it] / quadros }
        if (ruidoQuadros > 0) for (i in mag.indices) mag[i] = max(0f, mag[i] - 2f * ruido[i])
        val med = if (nNivel > 0) (somaNivel / nNivel).toFloat() else 0f
        return Escutado(mag, taxa, n, med, med / max(piso, 1e-6f), quadros)
    }

    private fun espectro(inicio: Long, destino: FloatArray, peso: Float, somar: Boolean) {
        for (i in 0 until n) {
            re[i] = anel[((inicio + i) and (cap - 1).toLong()).toInt()] * hann[i]
            im[i] = 0f
        }
        fft.transformar(re, im)
        for (i in destino.indices) {
            val m = sqrt(re[i] * re[i] + im[i] * im[i])
            destino[i] = if (somar) destino[i] + m * peso else destino[i] * (1 - peso) + m * peso
        }
    }

    private fun juntarQuadro(inicio: Long) {
        espectro(inicio, soma, 1f, true)
        quadros++
    }

    private fun guardarRuido(inicio: Long) {
        ruidoQuadros++
        espectro(inicio, ruido, if (ruidoQuadros == 1) 1f else 0.3f, false)
    }

    private companion object {
        const val INICIO_S = 0.06
        const val FIM_S = 0.95
        const val RAZAO_ATAQUE = 2.2f
        const val RAZAO_PISO = 4f
        /** -66 dBFS: abaixo disso não há toque. */
        const val NIVEL_ATAQUE = 0.0005f
    }
}
