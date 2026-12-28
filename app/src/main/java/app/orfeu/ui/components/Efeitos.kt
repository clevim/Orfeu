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
import androidx.compose.ui.graphics.takeOrElse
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
import app.orfeu.ui.theme.Tipo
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
 * Faz o conteúdo aparecer uma vez: fade de 220 ms subindo 8 dp (sem crescer).
 * Em listas, use em cascata: `EntradaSuave(atraso = indice * PASSO_CASCATA) { ... }` (o atraso para em 150 ms).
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
        delay(atraso.coerceIn(0, ATRASO_MAX_CASCATA).toLong())
        p.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        vista = true
    }
    Box(
        modifier.graphicsLayer {
            val v = p.value
            if (v < 1f) {
                alpha = v
                translationY = (1 - v) * 8.dp.toPx()
            }
        },
    ) { conteudo() }
}

/** Atraso entre um item e o próximo numa lista que entra em cascata (ms). */
const val PASSO_CASCATA = 30

/** Teto do atraso da cascata: o 6º item em diante entra junto (ms). */
const val ATRASO_MAX_CASCATA = 150

/**
 * Ao pressionar, o elemento afunda de leve (escala 0,98) e volta com uma mola firme, sem balançar.
 * Passe [fonte] quando o elemento já tem um InteractionSource (Button, clickable); sem ele,
 * o toque é só observado (não interfere no clique nem na rolagem: se o dedo arrasta, desfaz).
 * Coloque antes do clip/background no Modifier, para afundar o cartão inteiro.
 */
fun Modifier.toqueVivo(fonte: InteractionSource? = null): Modifier = composed {
    if (!animacoesLigadas()) return@composed Modifier
    var apertado by remember { mutableStateOf(false) }
    val doBotao = fonte?.collectIsPressedAsState()
    val ativo = doBotao?.value ?: apertado
    val v by animateFloatAsState(
        if (ativo) 1f else 0f,
        if (ativo) tween(90) else spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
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
            val s = 1f - 0.02f * v
            scaleX = s
            scaleY = s
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Carregando
// ---------------------------------------------------------------------------------------------

/**
 * Indicador de carregamento do Orfeu: cinco cordas douradas sólidas vibrando em sequência (como um dedilhado)
 * e o texto embaixo. Sem halo nem brilho. O leitor de tela lê o texto como "carregando".
 * @param compacto cordas menores e texto ao lado (para caber numa linha ou numa página).
 * @param corTexto cor do texto (ex.: claro sobre o quadro escuro do vídeo); padrão c.apoio.
 */
@Composable
fun CarregandoOrfeu(texto: String, modifier: Modifier = Modifier, compacto: Boolean = false, corTexto: Color = Color.Unspecified) {
    val c = LocalCores.current
    val anima = animacoesLigadas()
    var ciclo: State<Float>? = null
    var fase: State<Float>? = null
    if (anima) {
        val inf = rememberInfiniteTransition(label = "carregando")
        ciclo = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1700, easing = LinearEasing)), label = "ciclo")
        fase = inf.animateFloat(0f, 2 * PI.toFloat(), infiniteRepeatable(tween(220, easing = LinearEasing)), label = "fase")
    }
    // Cordas de bronze entre pestana e rastilho de níquel (Bancada).
    val ouro = c.bronze
    val trilho = c.niquel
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
            drawLine(trilho, Offset(esp * 0.5f, topo), Offset(size.width - esp * 0.5f, topo), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Butt)
            drawLine(trilho, Offset(esp * 0.5f, fundo), Offset(size.width - esp * 0.5f, fundo), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Butt)
            val t = ciclo?.value ?: -1f
            val f = fase?.value ?: 0f
            for (i in 0 until n) {
                val x = esp * (i + 1)
                // cada corda é tocada um pouco depois da anterior e vai parando
                val d = if (t < 0f) 0f else ((t - i * 0.11f + 1f) % 1f)
                val amp = if (t < 0f) 0f else exp(-d * 5f) * esp * 0.42f
                val w = (2.6f - i * 0.3f).dp.toPx()
                if (amp < 0.3f) {
                    drawLine(ouro, Offset(x, topo), Offset(x, fundo), strokeWidth = w, cap = StrokeCap.Butt)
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
                drawPath(caminho, ouro, style = Stroke(w, cap = StrokeCap.Butt))
            }
        }
    }
    if (compacto) {
        Row(modifier.then(sem), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            cordas()
            // Ao lado das cordas, a frase cresce só até 130% (no dobro, "Preparando o vídeo…" enchia o quadro).
            Text(texto, style = Tipo.corpo, fontSize = spAte(19f, 1.3f), lineHeight = spAte(24f, 1.3f), color = corTexto.takeOrElse { c.apoio }, modifier = Modifier.weight(1f, fill = false))
        }
    } else {
        Column(modifier.then(sem).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            cordas()
            Spacer(Modifier.height(12.dp))
            Text(texto, style = Tipo.corpo, color = corTexto.takeOrElse { c.apoio }, textAlign = TextAlign.Center)
        }
    }
}
