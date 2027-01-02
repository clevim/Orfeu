package app.orfeu.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.orfeu.ui.theme.LocalCores
import app.orfeu.ui.theme.Tipo
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin

// =============================================================================================
// O player do YouTube dentro do Orfeu, pelas regras do YouTube
// (developers.google.com/youtube/terms/required-minimum-functionality e developer-policies):
//  - o player tem no mínimo 200 × 200 px CSS; a página do androidyoutubeplayer usa width=device-width, então
//    1 px do player = 1 dp;
//  - nada do Orfeu desenhado por cima do player (nem "carregando", nem faixa, nem botão, nem borda);
//  - não toca com o player escondido, fora da tela ou com o app no fundo (player em segundo plano).
// =============================================================================================

/** O menor lado que o player pode ter: 200 px CSS (= 200 dp). */
val PLAYER_MIN: Dp = 200.dp

/**
 * Altura (dp) do player numa [largura] (dp): 16:9 arredondado para cima, nunca menos de 200.
 * 360 dp → 203; 320 dp → 200 (e não 180); 411 dp → 232.
 */
fun alturaDoPlayer(largura: Float): Float = maxOf(PLAYER_MIN.value, ceil(largura * 9f / 16f - 0.001f))

/** Quanto do retângulo [topo]..[base] × [esq]..[dir] está dentro do visível [vTopo]..[vBase] × [vEsq]..[vDir] (0 a 1). */
fun fracaoVisivel(
    topo: Float, base: Float, esq: Float, dir: Float,
    vTopo: Float, vBase: Float, vEsq: Float, vDir: Float,
): Float {
    val area = (base - topo) * (dir - esq)
    if (area <= 0f) return 0f
    val h = (minOf(base, vBase) - maxOf(topo, vTopo)).coerceAtLeast(0f)
    val w = (minOf(dir, vDir) - maxOf(esq, vEsq)).coerceAtLeast(0f)
    return (h * w / area).coerceIn(0f, 1f)
}

/** O player só pode tocar com mais da metade dele à vista (a regra do YouTube para começar a tocar sozinho). */
fun playerPodeTocar(fracao: Float): Boolean = fracao > 0.5f

/** "1:12", "12:05", "1:02:03" (segundos do vídeo). */
fun textoTempoVideo(segundos: Float): String {
    val s = segundos.coerceAtLeast(0f).toInt()
    val h = s / 3600
    val m = (s % 3600) / 60
    val r = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, r) else "%d:%02d".format(m, r)
}

/**
 * Dá ao player a largura que chega e a altura de [alturaDoPlayer]. Com [mostrar] < 1 o player continua medido no
 * tamanho inteiro (o WebView não é redimensionado a cada quadro) e só a parte de cima, [mostrar] da altura, ocupa
 * lugar; use com clipToBounds e só com o vídeo pausado (escondido = pausado).
 */
fun Modifier.tamanhoDoPlayer(mostrar: Float = 1f): Modifier = layout { m, cs ->
    val w = if (cs.hasBoundedWidth) cs.maxWidth else PLAYER_MIN.roundToPx()
    val hDp = alturaDoPlayer(w / density)
    val h = ceil(hDp * density).toInt()
    val p = m.measure(Constraints.fixed(w, h))
    val ocupa = (h * mostrar.coerceIn(0f, 1f)).roundToInt()
    layout(w, ocupa) { p.place(0, 0) }
}

/**
 * Avisa [aoMudar] com quanto do elemento está à vista agora (0 a 1), medido no que os pais deixam aparecer
 * (a página que rola corta o que saiu da tela). Chamado quando o elemento anda, inclusive ao rolar a página.
 */
fun Modifier.vigiarVisibilidade(aoMudar: (Float) -> Unit): Modifier = onGloballyPositioned { c ->
    val w = c.size.width.toFloat()
    val h = c.size.height.toFloat()
    if (w <= 0f || h <= 0f || !c.isAttached) {
        aoMudar(0f)
        return@onGloballyPositioned
    }
    val vis = c.boundsInWindow()
    aoMudar(((vis.width * vis.height) / (w * h)).coerceIn(0f, 1f))
}

/**
 * A linha logo embaixo do player (fora dele): "Preparando o vídeo…" com três cordas vibrando. Sem [texto], a linha
 * continua ali, vazia e com a mesma altura (a tela não pula quando o vídeo fica pronto). [possiveis]: todas as
 * frases que podem aparecer (a altura é a da maior).
 */
@Composable
fun LinhaDoPlayer(texto: String?, possiveis: List<String>, modifier: Modifier = Modifier) {
    val c = LocalCores.current
    val anima = animacoesLigadas()
    val fase = if (anima && texto != null) {
        rememberInfiniteTransition(label = "linhaPlayer").animateFloat(0f, 6.2832f, infiniteRepeatable(tween(260, easing = LinearEasing)), label = "fase").value
    } else 0f
    val estilo = TextStyle(fontSize = spAte(17f, 1.3f), lineHeight = spAte(22f, 1.3f))
    Row(
        modifier.then(
            if (texto != null) Modifier.semantics { contentDescription = texto; liveRegion = LiveRegionMode.Polite }
            else Modifier.clearAndSetSemantics { },
        ),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val bronze = c.bronze
        Canvas(Modifier.size(22.dp, 18.dp).alpha(if (texto != null) 1f else 0f)) {
            val esp = size.width / 4f
            for (i in 0 until 3) {
                val x = esp * (i + 1)
                val dx = if (anima) sin(fase + i * 1.3f) * esp * 0.25f else 0f
                drawLine(bronze, Offset(x, 0f), Offset(x + dx, size.height / 2f), 2.dp.toPx(), StrokeCap.Round)
                drawLine(bronze, Offset(x + dx, size.height / 2f), Offset(x, size.height), 2.dp.toPx(), StrokeCap.Round)
            }
        }
        TextoEstavel(
            texto.orEmpty(), possiveis, style = Tipo.apoio.merge(estilo), color = c.apoio, maxLinhas = 2,
            modifier = Modifier.weight(1f).clearAndSetSemantics { },
        )
    }
}
