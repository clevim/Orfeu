package app.orfeu.music

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Impressão de uma linha cantada: as palavras e os trios de letras, guardados como números (hash), em ordem
 * crescente. Serve para comparar a letra da cifra com a letra com tempo (LRC) sem guardar o texto do LRC:
 * no aparelho ficam só os tempos e estas impressões.
 */
class Impressao(val palavras: IntArray, val trios: IntArray) {
    val vazia: Boolean get() = palavras.isEmpty()

    /** Duas linhas juntas (quando uma linha de um lado vale duas do outro). */
    operator fun plus(o: Impressao): Impressao = when {
        o.vazia -> this
        vazia -> o
        else -> Impressao((palavras + o.palavras).also { it.sort() }, (trios + o.trios).also { it.sort() })
    }

    /** Quantas letras tinha a linha (aproximado, pelos trios): mede o tamanho da frase para dividir o tempo. */
    val tamanho: Int get() = trios.size

    companion object {
        val VAZIA = Impressao(IntArray(0), IntArray(0))

        /** Marcas de repetição e de parte que aparecem no meio da letra e não são cantadas. */
        private val FORA = setOf("bis", "refrao", "repete", "repetir", "vezes")

        /** Jeitos de escrever a mesma palavra cantada (a cifra e o LRC nem sempre escrevem igual). */
        private val IGUAIS = mapOf(
            "para" to "pra", "esta" to "ta", "estou" to "to", "estava" to "tava", "estao" to "tao",
            "voce" to "ce", "voces" to "ces", "oh" to "o", "ooh" to "o", "oo" to "o",
        )

        /** "Chão de giz (2x)" vira ["chao", "de", "giz"]: minúsculas, sem acento, sem pontuação, sem "2x"/"bis". */
        fun palavrasDe(texto: String): List<String> {
            val nfd = Normalizer.normalize(texto.lowercase(), Normalizer.Form.NFD)
            val sb = StringBuilder(nfd.length)
            for (ch in nfd) {
                when {
                    Character.getType(ch) == Character.NON_SPACING_MARK.toInt() -> Unit
                    ch in 'a'..'z' || ch in '0'..'9' -> sb.append(ch)
                    ch == '\'' || ch == '’' -> Unit
                    else -> sb.append(' ')
                }
            }
            return sb.split(' ').filter { it.isNotEmpty() && !repeticao(it) && it !in FORA }.map { IGUAIS[it] ?: it }
        }

        /** "2x", "x2", "3x": marca de repetição. */
        private fun repeticao(p: String): Boolean {
            if (p.length < 2) return false
            val x = when {
                p.last() == 'x' -> p.dropLast(1)
                p.first() == 'x' -> p.drop(1)
                else -> return false
            }
            return x.isNotEmpty() && x.all { it in '0'..'9' }
        }

        fun de(texto: String): Impressao {
            val ps = palavrasDe(texto)
            if (ps.isEmpty()) return VAZIA
            val junto = " " + ps.joinToString(" ") + " "
            val trios = IntArray(max(0, junto.length - 2)) { junto.substring(it, it + 3).hashCode() }
            trios.sort()
            val pal = IntArray(ps.size) { ps[it].hashCode() }
            pal.sort()
            return Impressao(pal, trios)
        }

        /** Semelhança de Dice entre duas listas ordenadas (com repetição): 0 nada em comum, 1 iguais. */
        fun dice(a: IntArray, b: IntArray): Float {
            if (a.isEmpty() || b.isEmpty()) return 0f
            var i = 0
            var j = 0
            var comum = 0
            while (i < a.size && j < b.size) {
                when {
                    a[i] == b[j] -> { comum++; i++; j++ }
                    a[i] < b[j] -> i++
                    else -> j++
                }
            }
            return 2f * comum / (a.size + b.size)
        }

        /** Metade pelas palavras iguais, metade pelos trios de letras (tolera uma letra trocada, "pra"/"para"...). */
        fun semelhanca(a: Impressao, b: Impressao): Float = 0.5f * dice(a.palavras, b.palavras) + 0.5f * dice(a.trios, b.trios)
    }
}

/** Uma linha da letra com tempo (LRC): quando começa e a impressão do que se canta (vazia = pausa/instrumental). */
data class TempoDeLinha(val tempoMs: Long, val impressao: Impressao)

/** Um ponto da linha do tempo: em [tempoMs] a música está na linha [linha] da cifra (índice em [Alinhamento.linhas]). */
data class Marca(val tempoMs: Long, val linha: Int)

/**
 * Onde a música está na cifra num instante.
 * [linha]: a linha tocando agora (-1 antes da primeira); [proxima]: a que vem depois (-1 no fim);
 * [fracao]: quanto do caminho entre as duas já passou (0 a 1), para rolar suave quadro a quadro;
 * [faltaMs]: quanto falta para a próxima (-1 no fim); [continua]: a próxima vem mais abaixo na cifra
 * (false = volta ao refrão ou pula: não rolar suave, ir direto).
 */
data class Posicao(val linha: Int, val proxima: Int, val fracao: Float, val faltaMs: Long, val continua: Boolean)

/**
 * Resultado do alinhamento da cifra com a letra com tempo.
 * [linhas] são as linhas de [Cifra.montar] com colunas 0 (sem quebrar pela tela); o índice é o mesmo para qualquer tom.
 * [marcas]: a linha do tempo em ordem de tempo (pode voltar a uma linha já passada: refrão cantado de novo).
 * [tempos]: para cada linha, a primeira vez que ela toca (-1 se nunca); a linha de acordes em cima da letra tem o
 * tempo da letra; partes e espaços, o da próxima que toca. Serve para "tocar na linha e ir para ela".
 */
class Alinhamento(
    val linhas: List<LinhaCifra>,
    val marcas: List<Marca>,
    val tempos: LongArray,
    /** Linhas cantadas da cifra que acharam par no LRC. */
    val casadas: Int,
    /** Linhas cantadas da cifra (sem acordes, partes, tablatura e avisos como "Capotraste na 2ª casa"). */
    val cantadas: Int,
    /** Linhas cantadas do LRC que acharam par na cifra. */
    val casadasLrc: Int = 0,
    val cantadasLrc: Int = 0,
) {
    /** Parte das linhas cantadas da cifra que acharam par (0 a 1). */
    val taxa: Float get() = if (cantadas == 0) 0f else casadas.toFloat() / cantadas

    /** Parte das linhas cantadas do LRC que acharam par (0 a 1). */
    val taxaLrc: Float get() = if (cantadasLrc == 0) 0f else casadasLrc.toFloat() / cantadasLrc

    /** Dá para seguir a música com isto? Abaixo de [Alinhador.MINIMO] vai para o plano B (no tempo da gravação). */
    val usar: Boolean get() = cantadas > 0 && casadas >= 2 && taxa >= Alinhador.MINIMO

    /**
     * Onde a música está em [tempoMs] (tempo do vídeo). [adiantarMs] puxa a linha antes da hora
     * (a proposta usa 500 ms, para o acorde aparecer antes de cantar).
     */
    fun posicao(tempoMs: Long, adiantarMs: Long = 0): Posicao {
        if (marcas.isEmpty()) return Posicao(-1, -1, 0f, -1, false)
        val t = tempoMs + adiantarMs
        var lo = 0
        var hi = marcas.size - 1
        var achou = -1
        while (lo <= hi) {
            val m = (lo + hi) ushr 1
            if (marcas[m].tempoMs <= t) { achou = m; lo = m + 1 } else hi = m - 1
        }
        if (achou < 0) {
            val p = marcas[0]
            val fr = if (p.tempoMs <= 0) 0f else (t.coerceAtLeast(0).toFloat() / p.tempoMs).coerceIn(0f, 1f)
            return Posicao(-1, p.linha, fr, p.tempoMs - t, true)
        }
        val a = marcas[achou]
        val b = marcas.getOrNull(achou + 1) ?: return Posicao(a.linha, -1, 0f, -1, false)
        val vao = b.tempoMs - a.tempoMs
        val fr = if (vao <= 0) 1f else ((t - a.tempoMs).toFloat() / vao).coerceIn(0f, 1f)
        return Posicao(a.linha, b.linha, fr, b.tempoMs - t, b.linha > a.linha)
    }
}

/**
 * Casa as linhas cantadas da cifra com as linhas do LRC, como se alinha legenda: programação dinâmica em ordem,
 * com semelhança por palavras e trios de letras. Aceita:
 * - quebras diferentes: até 3 linhas de um lado valendo até 3 do outro ("Eu esperava você começar a" + "falar");
 * - linhas a mais no LRC (repetições, "oh oh") e na cifra (estrofe que a gravação não canta);
 * - voltar ao refrão: a cifra escreve uma vez, a gravação canta duas (um salto para trás custa pouco).
 * Linhas sem par ganham tempo pelos vizinhos (introdução, solo, acordes soltos no meio).
 */
object Alinhador {
    /** Abaixo disso (parte das linhas cantadas da cifra com par), não usar. */
    const val MINIMO = 0.6f

    /** Semelhança mínima para contar como par. */
    const val CASA = 0.5f

    private const val LIMIAR = 0.42f
    private const val PULA_LRC = 0.1f
    private const val PULA_CIFRA = 0.15f
    private const val PULA_CIFRA_MAX = 0.9f
    private const val SALTO = 0.6f
    private const val BLOCO = 0.1f
    private const val MAX_BLOCO = 3
    private const val VAO_PADRAO = 4_000L

    /** Linhas da cifra usadas no alinhamento (as mesmas de [Cifra.montar] sem quebrar; o tom não muda nada). */
    fun linhasDaCifra(texto: String): List<LinhaCifra> = Cifra.montar(texto, 0, false, 0)

    fun alinhar(textoCifra: String, lrc: List<TempoDeLinha>, duracaoMs: Long = 0): Alinhamento =
        alinhar(linhasDaCifra(textoCifra), lrc, duracaoMs)

    /** Primeiras palavras de linhas que são aviso, não letra ("Capotraste na 2ª casa", "Afinação: ..."). */
    private val AVISOS = setOf("capotraste", "capo", "afinacao", "composicao", "tom", "intro", "introducao", "solo", "obs", "observacao")

    /** A linha de letra é um aviso da cifra, não algo cantado? */
    fun ehAviso(texto: String): Boolean {
        val p = Impressao.palavrasDe(texto)
        if (p.isEmpty()) return true
        val primeira = p.first()
        if (primeira == "capotraste" || primeira == "afinacao" || primeira == "composicao") return true
        // "Intro: ...", "Obs: ..." (rótulo com dois-pontos logo no começo)
        val dp = texto.indexOf(':')
        return dp in 1..16 && primeira in AVISOS && Impressao.palavrasDe(texto.substring(0, dp)).size == 1
    }

    fun alinhar(linhas: List<LinhaCifra>, lrc: List<TempoDeLinha>, duracaoMs: Long = 0): Alinhamento {
        val ordenado = lrc.sortedBy { it.tempoMs }
        // Lado do LRC: só as linhas cantadas; o fim de cada uma é o começo da próxima (cantada ou pausa).
        val lIdx = ordenado.indices.filter { !ordenado[it].impressao.vazia }
        val n = lIdx.size
        val lImp = lIdx.map { ordenado[it].impressao }
        val lIni = LongArray(n) { ordenado[lIdx[it]].tempoMs }
        val lFim = LongArray(n) { k ->
            val prox = ordenado.getOrNull(lIdx[k] + 1)?.tempoMs
            when {
                prox != null && prox > lIni[k] -> prox
                else -> lIni[k] + VAO_PADRAO
            }
        }
        // Lado da cifra: linhas de letra que não são aviso.
        val cRow = linhas.indices.filter { linhas[it].tipo == TipoLinha.LETRA && !ehAviso(linhas[it].texto) }
        val cImp = cRow.map { Impressao.de(linhas[it].texto) }
        val m = cRow.size

        val ancoras = mutableListOf<Marca>()
        val casadasC = HashSet<Int>()
        var casadasL = 0
        if (n > 0 && m > 0) {
            val blocos = programar(lImp, cImp)
            for (bl in blocos) {
                if (bl.sim < CASA) continue
                casadasL += bl.a
                val lrcIni = bl.i0
                // Tempo de cada linha da cifra do bloco: pela posição das letras, dentro do trecho do LRC.
                val tamL = IntArray(bl.a) { max(1, lImp[lrcIni + it].tamanho) }
                val totL = tamL.sum()
                val tamC = IntArray(bl.b) { max(1, cImp[bl.j0 + it].tamanho) }
                val totC = tamC.sum()
                var antes = 0
                for (k in 0 until bl.b) {
                    val x = antes.toDouble() / totC * totL
                    var acum = 0
                    var t = lIni[lrcIni]
                    // começa quase junto com uma linha do LRC: fica com o tempo dela (as quebras só diferem ali)
                    var ini0 = 0
                    var encaixe = -1
                    for (q in 0 until bl.a) {
                        if (abs(x - ini0) <= 0.2 * tamL[q]) { encaixe = q; break }
                        ini0 += tamL[q]
                    }
                    if (encaixe >= 0) {
                        t = lIni[lrcIni + encaixe]
                    } else for (q in 0 until bl.a) {
                        val fim = acum + tamL[q]
                        if (x < fim || q == bl.a - 1) {
                            val dentro = ((x - acum) / tamL[q]).coerceIn(0.0, 1.0)
                            val ini = lIni[lrcIni + q]
                            val ate = if (q + 1 < bl.a) lIni[lrcIni + q + 1] else lFim[lrcIni + q]
                            t = ini + ((ate - ini) * dentro).toLong()
                            break
                        }
                        acum = fim
                    }
                    casadasC += bl.j0 + k
                    ancoras += Marca(t, cRow[bl.j0 + k])
                    antes += tamC[k]
                }
            }
        }
        val marcas = linhaDoTempo(linhas, ancoras, duracaoMs)
        return Alinhamento(linhas, marcas, primeirosTempos(linhas, marcas), casadasC.size, m, casadasL, n)
    }

    /** Um trecho casado: LRC [i0, i0+a) com cifra [j0, j0+b), e a semelhança. */
    private class Bloco(val i0: Int, val a: Int, val j0: Int, val b: Int, val sim: Float)

    private const val NADA = Float.NEGATIVE_INFINITY

    /**
     * Programação dinâmica. dp[i][k]: melhor pontuação com as i primeiras linhas do LRC lidas e a última linha
     * da cifra usada k-1 (k = 0: nenhuma ainda). Cada passo lê uma linha do LRC sem par (custo pequeno) ou um
     * bloco (a linhas do LRC, b da cifra). Antes do bloco a cifra pode seguir (grátis), pular linhas (custo por
     * linha, com teto) ou saltar para trás/para dentro (custo fixo: o refrão de novo).
     */
    private fun programar(lImp: List<Impressao>, cImp: List<Impressao>): List<Bloco> {
        val n = lImp.size
        val m = cImp.size
        val dp = Array(n + 1) { FloatArray(m + 1) { NADA } }
        // volta: 0 = linha do LRC sem par; senão a*10+b e de onde veio (coluna)
        val tipo = Array(n + 1) { IntArray(m + 1) }
        val de = Array(n + 1) { IntArray(m + 1) }
        // melhor[i][e]: melhor dp[i][k] - custo para seguir até a coluna e (o bloco começa na linha e da cifra)
        val melhor = Array(n + 1) { FloatArray(m + 1) { NADA } }
        val melhorDe = Array(n + 1) { IntArray(m + 1) }
        // impressões dos trechos (até MAX_BLOCO linhas)
        val lJ = Array(n) { i -> Array(MAX_BLOCO) { a -> if (i + a < n) (0..a).fold(Impressao.VAZIA) { s, q -> s + lImp[i + q] } else Impressao.VAZIA } }
        val cJ = Array(m) { j -> Array(MAX_BLOCO) { b -> if (j + b < m) (0..b).fold(Impressao.VAZIA) { s, q -> s + cImp[j + q] } else Impressao.VAZIA } }

        fun calcularMelhor(i: Int) {
            val linha = dp[i]
            for (e in 0..m) {
                var v = NADA
                var arg = -1
                for (k in 0..m) {
                    val base = linha[k]
                    if (base == NADA) continue
                    val custo = when {
                        k == e -> 0f
                        k < e -> min(PULA_CIFRA * (e - k), PULA_CIFRA_MAX)
                        else -> SALTO
                    }
                    if (base - custo > v) { v = base - custo; arg = k }
                }
                melhor[i][e] = v
                melhorDe[i][e] = arg
            }
        }

        dp[0][0] = 0f
        calcularMelhor(0)
        for (i in 1..n) {
            for (k in 0..m) {
                val v = dp[i - 1][k]
                if (v != NADA && v - PULA_LRC > dp[i][k]) { dp[i][k] = v - PULA_LRC; tipo[i][k] = 0; de[i][k] = k }
            }
            for (a in 1..min(MAX_BLOCO, i)) {
                val i0 = i - a
                val lj = lJ[i0][a - 1]
                for (j in 0 until m) {
                    for (b in 1..min(MAX_BLOCO, j + 1)) {
                        val j0 = j - b + 1
                        val base = melhor[i0][j0]
                        if (base == NADA) continue
                        val s = Impressao.semelhanca(lj, cJ[j0][b - 1])
                        // o ganho conta as linhas da cifra cobertas: uma linha a mais do LRC ("oh oh") não compra pontos
                        val ganho = b * (s - LIMIAR) / (1f - LIMIAR) - BLOCO * (a + b - 2)
                        val total = base + ganho
                        if (total > dp[i][j + 1]) {
                            dp[i][j + 1] = total
                            tipo[i][j + 1] = a * 10 + b
                            de[i][j + 1] = melhorDe[i0][j0]
                        }
                    }
                }
            }
            calcularMelhor(i)
        }
        // caminho de volta, a partir da melhor coluna no fim
        var k = (0..m).maxByOrNull { dp[n][it] } ?: 0
        var i = n
        val out = ArrayList<Bloco>()
        while (i > 0) {
            val t = tipo[i][k]
            if (t == 0) { k = de[i][k]; i--; continue }
            val a = t / 10
            val b = t % 10
            val j = k - 1
            val j0 = j - b + 1
            out += Bloco(i - a, a, j0, b, Impressao.semelhanca(lJ[i - a][a - 1], cJ[j0][b - 1]))
            k = de[i][k]
            i -= a
        }
        out.reverse()
        return out
    }

    /** As linhas que a rolagem visita: letra (sem avisos e sem as linhas vazias da quebra), acordes soltos (sem letra embaixo) e o começo de cada tablatura. */
    fun passos(linhas: List<LinhaCifra>): List<Int> = linhas.indices.filter { r ->
        val l = linhas[r]
        when (l.tipo) {
            TipoLinha.LETRA -> !ehAviso(l.texto)
            TipoLinha.ACORDES -> linhas.getOrNull(r + 1)?.tipo != TipoLinha.LETRA
            TipoLinha.TAB -> linhas.getOrNull(r - 1)?.tipo != TipoLinha.TAB
            else -> false
        }
    }

    /**
     * Monta a linha do tempo: as âncoras (linhas casadas, na ordem do LRC) e, entre duas âncoras que descem na
     * cifra, as linhas do meio com tempo repartido por igual. Antes da primeira: de 0 até ela. Depois da
     * última: no passo médio da música, sem passar de [duracaoMs] (quando veio).
     */
    private fun linhaDoTempo(linhas: List<LinhaCifra>, ancoras: List<Marca>, duracaoMs: Long): List<Marca> {
        if (ancoras.isEmpty()) return emptyList()
        val passos = passos(linhas)
        val out = ArrayList<Marca>()
        fun entre(deLinha: Int, ateLinha: Int): List<Int> = passos.filter { it in (deLinha + 1) until ateLinha }
        fun poe(t: Long, r: Int) {
            val tt = max(t, out.lastOrNull()?.tempoMs ?: 0L)
            if (out.lastOrNull()?.linha == r) return
            out += Marca(tt, r)
        }
        val primeira = ancoras[0]
        val antes = entre(-1, primeira.linha)
        antes.forEachIndexed { q, r -> poe(primeira.tempoMs * q / antes.size, r) }
        for (x in ancoras.indices) {
            val a = ancoras[x]
            poe(a.tempoMs, a.linha)
            val b = ancoras.getOrNull(x + 1) ?: break
            if (b.linha > a.linha) {
                val meio = entre(a.linha, b.linha)
                meio.forEachIndexed { q, r -> poe(a.tempoMs + (b.tempoMs - a.tempoMs) * (q + 1) / (meio.size + 1), r) }
            }
        }
        val ultima = ancoras.last()
        val depois = entre(ultima.linha, linhas.size)
        if (depois.isNotEmpty()) {
            val vaos = ancoras.zipWithNext { p, q -> q.tempoMs - p.tempoMs }.filter { it > 0 }.sorted()
            val vao = if (vaos.isEmpty()) VAO_PADRAO else vaos[vaos.size / 2]
            var passo = vao
            if (duracaoMs > ultima.tempoMs && ultima.tempoMs + vao * depois.size > duracaoMs) {
                passo = (duracaoMs - ultima.tempoMs) / (depois.size + 1)
            }
            depois.forEachIndexed { q, r -> poe(ultima.tempoMs + passo * (q + 1), r) }
        }
        return out
    }

    private fun primeirosTempos(linhas: List<LinhaCifra>, marcas: List<Marca>): LongArray {
        val t = LongArray(linhas.size) { -1L }
        for (mk in marcas) if (t[mk.linha] < 0) t[mk.linha] = mk.tempoMs
        // acordes em cima da letra: o tempo da letra
        for (r in linhas.indices) {
            if (t[r] < 0 && linhas[r].tipo == TipoLinha.ACORDES && linhas.getOrNull(r + 1)?.tipo == TipoLinha.LETRA) t[r] = t[r + 1]
        }
        // partes, espaços e avisos: o da próxima linha que tem tempo
        var prox = -1L
        for (r in linhas.indices.reversed()) {
            if (t[r] >= 0) prox = t[r] else if (linhas[r].tipo != TipoLinha.LETRA || ehAviso(linhas[r].texto)) t[r] = prox
        }
        return t
    }
}

// =============================================================================================
// A cifra no tempo do vídeo (etapas 3 e 4): o que não depende da tela, para ter teste.
// =============================================================================================

/**
 * O tempo do vídeo entre duas chegadas do player. O player do YouTube manda o segundo a cada ~100 ms
 * (onCurrentSecond); entre uma chegada e outra o tempo anda pelo relógio do celular, para a cifra descer suave
 * quadro a quadro. Nunca passa [FOLGA_MS] à frente da última chegada (se o player engasgar, a cifra espera).
 */
class RelogioDoVideo {
    var segundo = -1f
        private set
    private var chegouEm = 0L

    /** O vídeo está tocando de verdade (PLAYING): só assim o tempo anda entre as chegadas. */
    var andando = false

    /** O player mandou [seg] no instante [agoraNanos] (System.nanoTime ou o relógio do quadro). */
    fun chegou(seg: Float, agoraNanos: Long) {
        segundo = seg
        chegouEm = agoraNanos
    }

    /** -1 enquanto o player não mandou nenhum tempo. */
    fun tempoMs(agoraNanos: Long): Long {
        if (segundo < 0f) return -1
        val base = (segundo * 1000f).toLong()
        if (!andando) return base
        val passou = ((agoraNanos - chegouEm) / 1_000_000L).coerceIn(0L, FOLGA_MS)
        return base + passou
    }

    companion object {
        const val FOLGA_MS = 400L
    }
}

/**
 * Onde pôr a rolagem para que a altura [y] (dentro da cifra) fique na linha de leitura. A cifra acende a linha
 * que está em `rolagem + min(rolagem, 30% da tela)`: no começo a linha de leitura desce do topo até 30% da
 * tela; esta é a conta ao contrário.
 */
fun rolagemParaLeitura(y: Float, janela: Float): Float =
    if (janela <= 0f) y.coerceAtLeast(0f) else if (y <= 0.6f * janela) (y / 2f).coerceAtLeast(0f) else y - 0.3f * janela

/**
 * A altura da cifra que deve estar na linha de leitura agora (letra com tempo). [pecaDaLinha]: a peça da tela de
 * cada linha de [Alinhamento.linhas]; [topo]: onde a peça começa. Entre a linha atual e a próxima (descendo), a
 * altura anda pela fração do tempo: a cifra desce suave. Quando a próxima volta (refrão) ou pula, fica na atual
 * até a hora dela (e aí salta direto).
 */
fun alturaDaLetra(pos: Posicao, pecaDaLinha: IntArray, topo: (Int) -> Float): Float {
    val a = pecaDaLinha.getOrElse(pos.linha) { -1 }
    val yA = if (a >= 0) topo(a) else 0f
    val b = pecaDaLinha.getOrElse(pos.proxima) { -1 }
    if (b < 0 || !pos.continua) return yA
    val yB = topo(b)
    if (yB < yA) return yA
    return yA + (yB - yA) * pos.fracao.coerceIn(0f, 1f)
}

/**
 * Uma marca do "Acertar" (ou da troca de velocidade) no plano B: em [tempoMs] do vídeo a cifra estava em [px]
 * (rolagem). [peca] é a peça que a pessoa tocou como "a que está tocando agora" (-1: marca da velocidade).
 * Com a peça, a altura é medida de novo a cada vez (a letra maior ou o tom não desmancham a marca).
 */
data class MarcaNoTempo(val tempoMs: Long, val peca: Int, val px: Float)

/**
 * Plano B: sem letra com tempo, a cifra desce do começo ao fim no tempo da gravação (a altura da cifra pela
 * duração do vídeo) e para e volta junto com ele. O "Acertar" põe uma marca (tempo, linha): uma marca corrige
 * o atraso dali para a frente; duas marcas (com 3 s ou mais entre elas) corrigem também a velocidade. Trocar a
 * velocidade no −/+ usa a velocidade escolhida a partir do ponto em que a cifra está.
 */
object NoTempoDaGravacao {
    const val ENTRE_MARCAS_MS = 3_000L

    /** Quanto a cifra desce por ms do vídeo. [escolhida] > 0: a velocidade do −/+ (px/ms). */
    fun inclinacao(marcas: List<MarcaNoTempo>, px: (MarcaNoTempo) -> Float, duracaoMs: Long, fimPx: Float, escolhida: Float): Float {
        if (escolhida > 0f) return escolhida
        val deLinha = marcas.filter { it.peca >= 0 }
        if (deLinha.size >= 2) {
            val (a, b) = deLinha.takeLast(2).sortedBy { it.tempoMs }
            val dt = b.tempoMs - a.tempoMs
            val dp = px(b) - px(a)
            if (dt >= ENTRE_MARCAS_MS && dp > 0f) return dp / dt
        }
        return if (duracaoMs > 0 && fimPx > 0f) fimPx / duracaoMs else 0f
    }

    /** A rolagem em [tMs]: a reta que passa pela última marca (sem marca, pelo começo) com a [inclinacao]. */
    fun posicao(tMs: Long, marcas: List<MarcaNoTempo>, px: (MarcaNoTempo) -> Float, duracaoMs: Long, fimPx: Float, escolhida: Float, maximo: Float): Float {
        val k = inclinacao(marcas, px, duracaoMs, fimPx, escolhida)
        val base = marcas.lastOrNull()
        val t0 = base?.tempoMs ?: 0L
        val y0 = base?.let(px) ?: 0f
        return (y0 + (tMs - t0) * k).coerceIn(0f, maximo.coerceAtLeast(0f))
    }

    /** A marca nova entra no fim; ficam as duas últimas de linha e, depois delas, a última de velocidade. */
    fun juntar(marcas: List<MarcaNoTempo>, nova: MarcaNoTempo): List<MarcaNoTempo> {
        val todas = marcas + nova
        val ultimaLinha = todas.indexOfLast { it.peca >= 0 }
        val ultimaVel = todas.indexOfLast { it.peca < 0 }
        val linhas = todas.withIndex().filter { it.value.peca >= 0 }.takeLast(2).map { it.index }
        val fica = (linhas + listOfNotNull(ultimaVel.takeIf { it > ultimaLinha })).sorted()
        return fica.map { todas[it] }
    }

    /** O valor de [faixa] cujo [f] fica mais perto de [alvo] (a velocidade de 1 a 16 que mais se parece com a da gravação). */
    fun maisPerto(alvo: Float, faixa: IntRange, f: (Int) -> Float): Int = faixa.minByOrNull { kotlin.math.abs(f(it) - alvo) } ?: faixa.first
}
