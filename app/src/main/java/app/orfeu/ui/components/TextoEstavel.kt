package app.orfeu.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

// =============================================================================================
// Texto que muda sem empurrar a tela.
//
// Quando uma frase troca enquanto a pessoa olha ("Estou ouvindo" → "Quase: confira a 2ª corda..."), o número de
// linhas muda e tudo o que vem embaixo pula. O jeito (o mesmo do afinador): listar todas as frases que podem
// aparecer ali, medir a maior na largura e na letra de agora e reservar essa altura; a frase nova troca no lugar
// (esmaece). Números que mudam (contadores, porcentagem) usam algarismos de largura fixa ([numerosFixos]).
// =============================================================================================

/** A maior das medidas de [possiveis] (0 sem nenhum). */
fun <T> maiorReserva(possiveis: List<T>, medir: (T) -> Int): Int = possiveis.maxOfOrNull(medir) ?: 0

/** Algarismos de largura fixa (Atkinson e Literata têm "tnum"): "19%" e "20%" ocupam o mesmo lugar. */
fun TextStyle.numerosFixos(): TextStyle = copy(fontFeatureSettings = "tnum")

/**
 * [textos] e, para cada um com algarismos, o mesmo com todos eles trocados por 0: o zero sai em outra fonte
 * ([zeroLimpo]) um pouco mais alta, e "página 100" ficava 1 ou 2 dp mais alta que a reserva medida com "888".
 */
fun comZeros(textos: List<String>): List<String> =
    textos.flatMap { t -> if (t.any { it.isDigit() }) listOf(t, t.map { if (it.isDigit()) '0' else it }.joinToString("")) else listOf(t) }.distinct()

/** Um pedaço de texto de um estado possível: o texto, o estilo em que aparece e até quantas linhas. */
data class PecaTexto(val texto: AnnotatedString, val estilo: TextStyle, val maxLinhas: Int = Int.MAX_VALUE) {
    /** Com o zero trocado como na tela ([zeroLimpo]): a medida bate com o que aparece. */
    constructor(texto: String, estilo: TextStyle, maxLinhas: Int = Int.MAX_VALUE) : this(zeroLimpo(texto), estilo, maxLinhas)
}

/** Altura (px) do texto mais alto de [pecas] na [largura] (px), cada um com o seu estilo. */
fun alturaDoMaiorTexto(medidor: TextMeasurer, pecas: List<PecaTexto>, largura: Int, densidade: Density? = null): Int =
    maiorReserva(pecas) { p -> medirPeca(medidor, p, largura, densidade).height }

/** Altura (px) do texto mais alto de [textos], todos no [estilo], na [largura] (px). */
fun alturaDoMaiorTexto(medidor: TextMeasurer, textos: List<String>, estilo: TextStyle, largura: Int, maxLinhas: Int = Int.MAX_VALUE): Int =
    alturaDoMaiorTexto(medidor, textos.map { PecaTexto(it, estilo, maxLinhas) }, largura)

/**
 * A altura (px) do maior entre os [estados]: cada estado é uma pilha de pedaços (frase, explicação...) com [vao]
 * px entre eles; pedaços vazios não contam (nem o vão deles).
 */
fun alturaDoMaiorBloco(medidor: TextMeasurer, estados: List<List<PecaTexto>>, largura: Int, vao: Int = 0, densidade: Density? = null): Int =
    maiorReserva(estados) { pecas ->
        val visiveis = pecas.filter { it.texto.isNotEmpty() }
        visiveis.sumOf { medirPeca(medidor, it, largura, densidade).height } + vao * (visiveis.size - 1).coerceAtLeast(0)
    }

/** Largura (px) do mais largo de [pecas] numa linha só (o que não pode andar de lado, como "9 de 16" → "10 de 16"). */
fun larguraDoMaiorTexto(medidor: TextMeasurer, pecas: List<PecaTexto>, densidade: Density? = null): Int =
    maiorReserva(pecas) { p -> medirPeca(medidor, p, Constraints.Infinity, densidade).width }

private fun medirPeca(medidor: TextMeasurer, p: PecaTexto, largura: Int, densidade: Density?): IntSize {
    if (p.texto.isEmpty()) return IntSize.Zero
    val limite = if (largura == Constraints.Infinity) Constraints() else Constraints(maxWidth = largura.coerceAtLeast(1))
    val r = if (densidade != null) {
        medidor.measure(p.texto, p.estilo, TextOverflow.Clip, softWrap = largura != Constraints.Infinity, maxLines = p.maxLinhas, constraints = limite, density = densidade)
    } else {
        medidor.measure(p.texto, p.estilo, TextOverflow.Clip, softWrap = largura != Constraints.Infinity, maxLines = p.maxLinhas, constraints = limite)
    }
    return r.size
}

/** Guarda a última conta de reserva (não mede de novo a cada passada de layout). */
private class CacheReserva {
    var chave: Any? = null
    var altura = 0
    var largura = 0
}

/**
 * Reserva para o [conteudo] a altura do maior dos [estados] (medidos na largura que chega, menos [descontar]) e,
 * com [reservarLargura], a largura do mais largo numa linha. O conteúdo fica em [alinhar] dentro do espaço.
 * Um Layout simples (aceita medidas intrínsecas, ao contrário do BoxWithConstraints).
 */
@Composable
fun ReservaDeTexto(
    estados: List<List<PecaTexto>>,
    modifier: Modifier = Modifier,
    vao: Dp = 0.dp,
    descontar: Dp = 0.dp,
    reservarLargura: Boolean = false,
    alinhar: Alignment = Alignment.TopStart,
    conteudo: @Composable () -> Unit,
) {
    val medidor = rememberTextMeasurer()
    val cache = remember { CacheReserva() }
    Layout(conteudo, modifier) { ms, cs ->
        val largura = if (cs.hasBoundedWidth) (cs.maxWidth - descontar.roundToPx()).coerceAtLeast(1) else Constraints.Infinity
        val vaoPx = vao.roundToPx()
        val chave = listOf(estados, largura, vaoPx, density, fontScale, reservarLargura)
        if (cache.chave != chave) {
            cache.altura = alturaDoMaiorBloco(medidor, estados, largura, vaoPx, this)
            cache.largura = if (reservarLargura) {
                estados.maxOfOrNull { e -> e.maxOfOrNull { p -> medirPeca(medidor, p, Constraints.Infinity, this).width } ?: 0 } ?: 0
            } else 0
            cache.chave = chave
        }
        val ps = ms.map { it.measure(cs.copy(minWidth = 0, minHeight = 0)) }
        val w = maxOf(ps.maxOfOrNull { it.width } ?: 0, cache.largura, cs.minWidth).coerceAtMost(cs.maxWidth)
        val h = maxOf(ps.maxOfOrNull { it.height } ?: 0, cache.altura, cs.minHeight).coerceAtMost(cs.maxHeight)
        layout(w, h) {
            ps.forEach { p -> p.placeRelative(alinhar.align(IntSize(p.width, p.height), IntSize(w, h), layoutDirection)) }
        }
    }
}

/**
 * Um texto que troca no lugar: a altura (e, com [reservarLargura], a largura) é a do maior de [possiveis] (o
 * [texto] de agora entra na conta). Com [esmaecer], a frase nova aparece por cima da velha em 160 ms
 * (sem animação quando o celular pede); números que mudam a toda hora não esmaecem.
 */
@Composable
fun TextoEstavel(
    texto: String,
    possiveis: List<String>,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    maxLinhas: Int = Int.MAX_VALUE,
    esmaecer: Boolean = true,
    reservarLargura: Boolean = false,
    alinhar: Alignment = Alignment.TopStart,
    textModifier: Modifier = Modifier,
) {
    val estados = remember(possiveis, texto, style, maxLinhas) { comZeros(possiveis + texto).map { listOf(PecaTexto(it, style, maxLinhas)) } }
    val anima = animacoesLigadas()
    ReservaDeTexto(estados, modifier, reservarLargura = reservarLargura, alinhar = alinhar) {
        val mostrar: @Composable (String) -> Unit = { t ->
            Text(
                zeroLimpo(t), style = style, color = color, textAlign = textAlign, maxLines = maxLinhas,
                overflow = if (maxLinhas == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis, modifier = textModifier,
            )
        }
        if (esmaecer) {
            Crossfade(texto, animationSpec = if (anima) tween(160) else snap(), label = "textoEstavel") { t -> mostrar(t) }
        } else {
            mostrar(texto)
        }
    }
}

/**
 * Para blocos que não são só texto (um aviso que vira botão, a linha de ações que troca): compõe as [variantes]
 * todas, reserva a altura da maior e mostra só a [atual]. As outras não são desenhadas nem tocadas (sem posição
 * na tela) e saem do leitor de tela. Use com poucas variantes, sem efeitos dentro delas.
 * Não aceita medidas intrínsecas (como todo SubcomposeLayout).
 */
@Composable
fun AlturaDoMaior(variantes: Int, atual: Int, modifier: Modifier = Modifier, alinhar: Alignment = Alignment.TopStart, conteudo: @Composable (Int) -> Unit) {
    SubcomposeLayout(modifier) { cs ->
        val livre = cs.copy(minWidth = 0, minHeight = 0)
        val medidas = (0 until variantes).map { i ->
            subcompose(i) {
                Box(if (i == atual) Modifier else Modifier.clearAndSetSemantics { }) { conteudo(i) }
            }.map { it.measure(livre) }
        }
        val h = maxOf(medidas.maxOfOrNull { m -> m.maxOfOrNull { it.height } ?: 0 } ?: 0, cs.minHeight).coerceAtMost(cs.maxHeight)
        val atuais = medidas.getOrNull(atual).orEmpty()
        val w = maxOf(atuais.maxOfOrNull { it.width } ?: 0, cs.minWidth).coerceAtMost(cs.maxWidth)
        layout(w, h) {
            atuais.forEach { p -> p.placeRelative(alinhar.align(IntSize(p.width, p.height), IntSize(w, h), layoutDirection)) }
        }
    }
}
