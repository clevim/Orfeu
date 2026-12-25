package app.orfeu.ui.components

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orfeu.R
import app.orfeu.ui.theme.LocalCores
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

// =============================================================================================
// Efeitos do Orfeu: animações e "3D" leves, feitos só com Canvas e graphicsLayer.
// Tudo aqui respeita o "Remover animações" do Android: com ele ligado, mostra o estado final parado.
// =============================================================================================

/** Lê o ajuste do Android uma vez por segundo, no máximo (a leitura é barata, mas há muitas telas). */
private object Animacoes {
    private var lidoEm = 0L
    private var ligadas = true

    fun ler(ctx: Context): Boolean {
        val agora = SystemClock.uptimeMillis()
        if (lidoEm != 0L && agora - lidoEm < 1000) return ligadas
        ligadas = try {
            val r = ctx.contentResolver
            Settings.Global.getFloat(r, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f &&
                Settings.Global.getFloat(r, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f) > 0f
        } catch (_: Exception) {
            true
        }
        lidoEm = agora
        return ligadas
    }
}

/**
 * false quando a pessoa ligou "Remover animações" (escala de animação ou de transição em 0) no Android.
 * Lido ao abrir cada tela; não muda no meio de uma tela aberta.
 */
@Composable
fun animacoesLigadas(): Boolean {
    val ctx = LocalContext.current
    return remember(ctx) { Animacoes.ler(ctx) }
}

// ---------------------------------------------------------------------------------------------
// Símbolo do Orfeu (estático)
// ---------------------------------------------------------------------------------------------

/**
 * Símbolo do Orfeu (violão na coroa de louros), parado e sem brilho: ouro no tema escuro, azul no claro.
 * Ocupa [altura] de altura e ~72% disso de largura. É decorativo (o leitor de tela pula),
 * a menos que se passe [descricao].
 */
@Composable
fun SimboloOrfeu(altura: Dp, modifier: Modifier = Modifier, descricao: String? = null) {
    val c = LocalCores.current
    val sem = if (descricao != null) Modifier.semantics { contentDescription = descricao } else Modifier.clearAndSetSemantics { }
    Image(
        painterResource(if (c.claro) R.drawable.simbolo_azul else R.drawable.simbolo_ouro),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.then(sem).height(altura).width(altura * 0.72f),
    )
}

// ---------------------------------------------------------------------------------------------
// Entrada suave e toque vivo
// ---------------------------------------------------------------------------------------------

/**
 * Faz o conteúdo aparecer uma vez com fade, subindo 12 dp e crescendo de leve.
 * Em listas, use em cascata: `EntradaSuave(atraso = indice * 60) { ... }` (o atraso para em 480 ms).
 * Numa LazyColumn, o item não anima de novo ao voltar à tela (o estado é guardado).
 */
@Composable
fun EntradaSuave(atraso: Int = 0, modifier: Modifier = Modifier, conteudo: @Composable () -> Unit) {
    val anima = animacoesLigadas()
    var vista by rememberSaveable { mutableStateOf(!anima) }
    val p = remember { Animatable(if (vista) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (vista) {
            p.snapTo(1f)
            return@LaunchedEffect
        }
        delay(atraso.coerceIn(0, 480).toLong())
        p.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        vista = true
    }
    Box(
        modifier.graphicsLayer {
            val v = p.value
            if (v < 1f) {
                alpha = v
                translationY = (1 - v) * 12.dp.toPx()
                val s = 0.97f + 0.03f * v
                scaleX = s
                scaleY = s
            }
        },
    ) { conteudo() }
}

/**
 * Ao pressionar, o elemento afunda um pouco (escala 0,97) e inclina ~3° em 3D, voltando com mola.
 * Passe [fonte] quando o elemento já tem um InteractionSource (Button, clickable); sem ele,
 * o toque é só observado (não interfere no clique nem na rolagem: se o dedo arrasta, desfaz).
 * Coloque antes do clip/background no Modifier, para inclinar o cartão inteiro.
 */
fun Modifier.toqueVivo(fonte: InteractionSource? = null): Modifier = composed {
    if (!animacoesLigadas()) return@composed Modifier
    var apertado by remember { mutableStateOf(false) }
    val doBotao = fonte?.collectIsPressedAsState()
    val ativo = doBotao?.value ?: apertado
    val v by animateFloatAsState(
        if (ativo) 1f else 0f,
        if (ativo) tween(90) else spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
        label = "toque",
    )
    val observar = if (fonte == null) {
        Modifier.pointerInput(Unit) {
            val folga = viewConfiguration.touchSlop
            awaitEachGesture {
                val baixo = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                apertado = true
                try {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val mudou = ev.changes.firstOrNull { it.id == baixo.id } ?: break
                        if (!mudou.pressed) break
                        val d = mudou.position - baixo.position
                        if (abs(d.x) > folga || abs(d.y) > folga) break
                    }
                } finally {
                    apertado = false
                }
            }
        }
    } else Modifier
    observar.graphicsLayer {
        if (v != 0f) {
            val s = 1f - 0.03f * v
            scaleX = s
            scaleY = s
            rotationX = 3f * v
            cameraDistance = 16f * density
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Notas flutuando ao fundo
// ---------------------------------------------------------------------------------------------

private class Notinha(val x: Float, val fase: Float, val voltas: Int, val tam: Float, val balanco: Float, val dupla: Boolean)

private val NOTINHAS = listOf(
    Notinha(0.12f, 0.10f, 1, 12f, 0.015f, false),
    Notinha(0.46f, 0.60f, 1, 11f, 0.012f, true),
    Notinha(0.84f, 0.35f, 1, 12f, 0.014f, false),
)

/**
 * Três notinhas douradas subindo bem devagar ao fundo, quase imperceptíveis (só um respiro, não um enfeite).
 * Coloque atrás do conteúdo, com o tamanho da área: `Box { NotasFlutuando(Modifier.matchParentSize()); ... }`.
 * Com "Remover animações", ficam paradas.
 */
@Composable
fun NotasFlutuando(modifier: Modifier = Modifier) {
    val c = LocalCores.current
    val anima = animacoesLigadas()
    var tempo: State<Float>? = null
    if (anima) {
        val inf = rememberInfiniteTransition(label = "notas")
        tempo = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(48000, easing = LinearEasing)), label = "t")
    }
    val cor = c.ouro
    val forca = if (c.claro) 0.08f else 0.07f
    val caminho = remember { Path() }
    Canvas(modifier.clearAndSetSemantics { }) {
        val t = tempo?.value ?: 0f
        for (nt in NOTINHAS) {
            val y01 = (nt.fase + t * nt.voltas) % 1f
            // some nas pontas: aparece embaixo e apaga em cima
            val alfa = forca * suaveEntre(y01)
            if (alfa <= 0.003f) continue
            val x = (nt.x + sin(2 * PI.toFloat() * (t * nt.voltas * 2 + nt.fase)) * nt.balanco) * size.width
            val y = size.height * (1.05f - 1.1f * y01)
            notinha(caminho, Offset(x, y), nt.tam.dp.toPx(), nt.dupla, cor.copy(alpha = alfa))
        }
    }
}

private fun suaveEntre(y: Float): Float = when {
    y < 0.15f -> y / 0.15f
    y > 0.75f -> ((1f - y) / 0.25f).coerceAtLeast(0f)
    else -> 1f
}

/** Colcheia (♪) ou duas colcheias ligadas (♫), desenhadas. [h] = altura da haste. */
private fun DrawScope.notinha(path: Path, base: Offset, h: Float, dupla: Boolean, cor: Color) {
    val r = h * 0.28f
    fun cabeca(cx: Float, cy: Float) {
        rotate(-22f, Offset(cx, cy)) {
            drawOval(cor, Offset(cx - r * 1.25f, cy - r * 0.9f), Size(r * 2.5f, r * 1.8f))
        }
    }
    val w = (h * 0.09f).coerceAtLeast(1f)
    val xh = base.x + r * 1.05f
    cabeca(base.x, base.y)
    drawLine(cor, Offset(xh, base.y - r * 0.3f), Offset(xh, base.y - h), strokeWidth = w)
    if (dupla) {
        val dx = h * 0.75f
        val dy = -h * 0.18f
        cabeca(base.x + dx, base.y + dy)
        drawLine(cor, Offset(xh + dx, base.y + dy - r * 0.3f), Offset(xh + dx, base.y + dy - h), strokeWidth = w)
        path.reset()
        path.moveTo(xh, base.y - h)
        path.lineTo(xh + dx, base.y + dy - h)
        path.lineTo(xh + dx, base.y + dy - h + w * 2.6f)
        path.lineTo(xh, base.y - h + w * 2.6f)
        path.close()
        drawPath(path, cor)
    } else {
        path.reset()
        path.moveTo(xh, base.y - h)
        path.cubicTo(xh + h * 0.12f, base.y - h * 0.72f, xh + h * 0.5f, base.y - h * 0.7f, xh + h * 0.32f, base.y - h * 0.32f)
        path.cubicTo(xh + h * 0.38f, base.y - h * 0.6f, xh + h * 0.1f, base.y - h * 0.62f, xh, base.y - h * 0.75f)
        path.close()
        drawPath(path, cor)
    }
}

// ---------------------------------------------------------------------------------------------
// Carregando
// ---------------------------------------------------------------------------------------------

/**
 * Indicador de carregamento do Orfeu: cinco cordas douradas vibrando em sequência (como um dedilhado)
 * e o texto embaixo. O leitor de tela lê o texto como "carregando".
 * @param compacto cordas menores e texto ao lado (para caber numa linha ou numa página).
 */
@Composable
fun CarregandoOrfeu(texto: String, modifier: Modifier = Modifier, compacto: Boolean = false) {
    val c = LocalCores.current
    val anima = animacoesLigadas()
    var ciclo: State<Float>? = null
    var fase: State<Float>? = null
    if (anima) {
        val inf = rememberInfiniteTransition(label = "carregando")
        ciclo = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1700, easing = LinearEasing)), label = "ciclo")
        fase = inf.animateFloat(0f, 2 * PI.toFloat(), infiniteRepeatable(tween(150, easing = LinearEasing)), label = "fase")
    }
    val ouro = c.ouro
    val trilho = c.linha
    val caminho = remember { Path() }
    val sem = Modifier.semantics(mergeDescendants = true) {
        contentDescription = texto
        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
    }
    val cordas: @Composable () -> Unit = {
        val alt = if (compacto) 40.dp else 64.dp
        Canvas(Modifier.size(width = alt * 1.1f, height = alt)) {
            val n = 5
            val esp = size.width / (n + 1)
            val topo = size.height * 0.1f
            val fundo = size.height * 0.9f
            // pestana e rastilho
            drawLine(trilho, Offset(esp * 0.5f, topo), Offset(size.width - esp * 0.5f, topo), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            drawLine(trilho, Offset(esp * 0.5f, fundo), Offset(size.width - esp * 0.5f, fundo), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            val t = ciclo?.value ?: -1f
            val f = fase?.value ?: 0f
            for (i in 0 until n) {
                val x = esp * (i + 1)
                // cada corda é tocada um pouco depois da anterior e vai parando
                val d = if (t < 0f) 0f else ((t - i * 0.11f + 1f) % 1f)
                val amp = if (t < 0f) 0f else exp(-d * 5f) * esp * 0.42f
                val w = (2.6f - i * 0.3f).dp.toPx()
                if (amp < 0.3f) {
                    drawLine(ouro, Offset(x, topo), Offset(x, fundo), strokeWidth = w, cap = StrokeCap.Round)
                    continue
                }
                caminho.reset()
                val passos = 12
                val agora = cos(f + i)
                for (s in 0..passos) {
                    val y = topo + (fundo - topo) * s / passos
                    val dx = amp * sin(PI.toFloat() * s / passos) * agora
                    if (s == 0) caminho.moveTo(x + dx, y) else caminho.lineTo(x + dx, y)
                }
                drawPath(caminho, ouro.copy(alpha = 0.25f), style = Stroke(w * 3f, cap = StrokeCap.Round))
                drawPath(caminho, ouro, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
    }
    if (compacto) {
        Row(modifier.then(sem), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            cordas()
            Text(texto, fontSize = 19.sp, color = c.apoio)
        }
    } else {
        Column(modifier.then(sem).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            cordas()
            Spacer(Modifier.height(12.dp))
            Text(texto, fontSize = 19.sp, color = c.apoio, textAlign = TextAlign.Center)
        }
    }
}
