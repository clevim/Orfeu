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
// Medalhão 3D: o símbolo do Orfeu como uma moeda que balança devagar, com um brilho passando
// ---------------------------------------------------------------------------------------------

/**
 * Símbolo do Orfeu (violão na coroa de louros) como medalhão em 3D: balança ±18° no eixo vertical,
 * uma faixa de luz atravessa o ouro e a sombra embaixo encolhe com o giro.
 * Ocupa [tamanho] de altura e 80% disso de largura. É decorativo (o leitor de tela pula),
 * a menos que se passe [descricao].
 */
@Composable
fun Medalhao3D(tamanho: Dp, modifier: Modifier = Modifier, girando: Boolean = true, descricao: String? = null) {
    val c = LocalCores.current
    val anima = girando && animacoesLigadas()
    val pintura = painterResource(if (c.claro) R.drawable.simbolo_azul else R.drawable.simbolo_ouro)
    var angulo: State<Float>? = null
    var luz: State<Float>? = null
    if (anima) {
        val inf = rememberInfiniteTransition(label = "medalhao")
        angulo = inf.animateFloat(-18f, 18f, infiniteRepeatable(tween(3000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "giro")
        // a luz passa uma vez a cada 4,5 s e descansa um pouco fora da moeda
        luz = inf.animateFloat(-0.7f, 1.9f, infiniteRepeatable(tween(4500, easing = LinearEasing)), label = "luz")
    }
    val brilho = if (c.claro) Color.White.copy(alpha = 0.55f) else Color(0xFFFFF4D6).copy(alpha = 0.6f)
    val sombra = if (c.claro) Color(0xFF0F172E).copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.45f)
    val sem = if (descricao != null) Modifier.semantics { contentDescription = descricao } else Modifier.clearAndSetSemantics { }
    Column(modifier.then(sem).width(tamanho * 0.8f).height(tamanho), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().weight(1f)
                .graphicsLayer {
                    rotationY = angulo?.value ?: 0f
                    cameraDistance = 14f * density
                    // camada própria: o brilho só pinta onde o símbolo tem tinta
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    val p = luz?.value ?: return@drawWithContent
                    val w = size.width
                    val x = p * w
                    drawRect(
                        Brush.linearGradient(
                            listOf(Color.Transparent, brilho, Color.Transparent),
                            start = Offset(x - w * 0.35f, 0f), end = Offset(x + w * 0.05f, size.height * 0.9f),
                        ),
                        blendMode = BlendMode.SrcAtop,
                    )
                },
        ) {
            Image(pintura, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        Canvas(Modifier.fillMaxWidth().height(tamanho * 0.09f)) {
            val a = (angulo?.value ?: 0f) * PI.toFloat() / 180f
            val largura = size.width * 0.62f * (0.78f + 0.22f * cos(a * 2.5f))
            val centro = Offset(size.width / 2, size.height * 0.5f)
            drawOval(
                Brush.radialGradient(listOf(sombra, Color.Transparent), center = centro, radius = largura / 2),
                topLeft = Offset(centro.x - largura / 2, 0f), size = Size(largura, size.height),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Violão 3D: modelo de pontos 3D calculado uma vez; por quadro só gira e projeta
// ---------------------------------------------------------------------------------------------

/** Pontos do violão. Unidades: o violão inteiro mede ~1 de comprimento, y para cima, z para quem olha. */
private class ModeloViolao {
    // contorno do corpo (no plano XY), em sentido anti-horário visto de frente
    val n = 44
    val cx = FloatArray(n)
    val cy = FloatArray(n)
    val nx = FloatArray(n) // normal para fora (lateral), já normalizada
    val ny = FloatArray(n)
    val meiaEsp = 0.05f // metade da espessura do corpo

    // boca (círculo) e roseta
    val bocaY = -0.175f
    val bocaR = 0.045f
    val rosetaR = 0.06f
    val circ = 20
    val ux = FloatArray(circ) { cos(2 * PI * it / circ).toFloat() }
    val uy = FloatArray(circ) { sin(2 * PI * it / circ).toFloat() }

    // braço e cabeça (caixas)
    val bracoY0 = -0.08f
    val bracoY1 = 0.30f
    val pestanaY = 0.30f
    val cavaleteY = -0.38f

    init {
        // perfil: meia largura = elipse × modulação (bojo grande embaixo, cintura, bojo menor em cima)
        val yb = -0.5f
        val comp = 0.48f
        val metade = n / 2
        val xs = FloatArray(metade + 1)
        val ys = FloatArray(metade + 1)
        for (k in 0..metade) {
            // t vai de 0 (base) a 1 (junção com o braço), mais pontos nas pontas arredondadas
            val t = (1 - cos(PI * k / metade).toFloat()) / 2
            val e = 2 * sqrt((t * (1 - t)).coerceAtLeast(0f))
            val s = suave(0.3f, 0.85f, t)
            val m = 0.18f - 0.05f * exp(-((t - 0.58f) / 0.1f).let { it * it }) - 0.022f * s
            xs[k] = e * m
            ys[k] = yb + comp * t
        }
        // lado direito subindo (base → topo), depois o esquerdo descendo
        var i = 0
        for (k in 0 until metade) { cx[i] = xs[k]; cy[i] = ys[k]; i++ }
        for (k in metade downTo 1) { cx[i] = -xs[k]; cy[i] = ys[k]; i++ }
        for (j in 0 until n) {
            val a = (j + 1) % n
            val dx = cx[a] - cx[j]
            val dy = cy[a] - cy[j]
            val l = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-6f)
            // anti-horário: a normal para fora é (dy, -dx)
            nx[j] = dy / l
            ny[j] = -dx / l
        }
    }

    private fun suave(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }
}

/** Gira (eixo Y, depois uma leve inclinação no X) e projeta em perspectiva. */
private class Projecao {
    var cosY = 1f; var sinY = 0f
    var cosX = 1f; var sinX = 0f
    var escala = 1f; var ox = 0f; var oy = 0f
    val dist = 3.2f

    // último ponto girado (antes da projeção) e projetado
    var rx = 0f; var ry = 0f; var rz = 0f
    var px = 0f; var py = 0f

    fun girar(x: Float, y: Float, z: Float) {
        val x1 = x * cosY + z * sinY
        val z1 = -x * sinY + z * cosY
        ry = y * cosX - z1 * sinX
        rz = y * sinX + z1 * cosX
        rx = x1
    }

    fun projetar(x: Float, y: Float, z: Float) {
        girar(x, y, z)
        val p = dist / (dist - rz)
        px = ox + rx * p * escala
        py = oy - ry * p * escala
    }

    // última normal girada
    var qx = 0f; var qy = 0f; var qz = 0f

    /** Gira a normal [n] (do modelo). */
    fun normal(nx: Float, ny: Float, nz: Float) {
        val x1 = nx * cosY + nz * sinY
        val z1 = -nx * sinY + nz * cosY
        qy = ny * cosX - z1 * sinX
        qz = ny * sinX + z1 * cosX
        qx = x1
    }

    /** A face com centro (cx, cy, cz) no modelo e normal (nx, ny, nz) está virada para quem olha? Deixa a normal girada em q. */
    fun virada(cx: Float, cy: Float, cz: Float, nx: Float, ny: Float, nz: Float): Boolean {
        girar(cx, cy, cz)
        val x = rx; val y = ry; val z = rz
        normal(nx, ny, nz)
        return qx * (0f - x) + qy * (0f - y) + qz * (dist - z) > 0f
    }

    /** Quanto a última normal girada aponta para a luz, de 0 a 1. */
    fun luz(): Float = (qx * LX + qy * LY + qz * LZ).coerceIn(0f, 1f)
}

// direção da luz: de cima, à esquerda, de frente
private const val LX = -0.45f
private const val LY = 0.55f
private const val LZ = 0.70f

/**
 * Violão desenhado em 3D de verdade (corpo com cintura, laterais, tampo com boca e roseta, braço com trastes,
 * cabeça com tarraxas e cordas douradas), girando devagar no eixo vertical, com luz e sombra conforme o ângulo.
 * Ocupa [tamanho] de altura e 62% disso de largura.
 * @param rotacao ângulo fixo em graus; null = gira sozinho (uma volta a cada 10 s).
 */
@Composable
fun Violao3D(tamanho: Dp, modifier: Modifier = Modifier, rotacao: Float? = null, descricao: String? = null) {
    val c = LocalCores.current
    val modelo = remember { ModeloViolao() }
    val proj = remember { Projecao() }
    val caminho = remember { Path() }
    val anima = rotacao == null && animacoesLigadas()
    var giro: State<Float>? = null
    if (anima) {
        val inf = rememberInfiniteTransition(label = "violao")
        giro = inf.animateFloat(0f, 360f, infiniteRepeatable(tween(10000, easing = LinearEasing)), label = "giro")
    }
    val madeiraClara = c.madeira1
    val madeiraEscura = c.madeira2
    val braco = c.braco
    val ouro = c.ouro
    val ouroClaro = c.ouroClaro
    val boca = Color(0xFF080C18)
    val sombraChao = if (c.claro) Color(0xFF0F172E).copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.45f)
    val sem = if (descricao != null) Modifier.semantics { contentDescription = descricao } else Modifier.clearAndSetSemantics { }
    Canvas(modifier.then(sem).width(tamanho * 0.62f).height(tamanho)) {
        val graus = giro?.value ?: rotacao ?: 28f
        val a = graus * PI.toFloat() / 180f
        proj.cosY = cos(a); proj.sinY = sin(a)
        val inclina = 0.14f // um pouco de cima, para ver a espessura
        proj.cosX = cos(inclina); proj.sinX = sin(inclina)
        proj.escala = size.height * 0.86f
        proj.ox = size.width / 2
        proj.oy = size.height * 0.48f
        desenharViolao(modelo, proj, caminho, madeiraClara, madeiraEscura, braco, ouro, ouroClaro, boca, sombraChao)
    }
}

private fun DrawScope.desenharViolao(
    m: ModeloViolao,
    p: Projecao,
    path: Path,
    madeiraClara: Color,
    madeiraEscura: Color,
    corBraco: Color,
    ouro: Color,
    ouroClaro: Color,
    corBoca: Color,
    sombraChao: Color,
) {
    val e = m.meiaEsp
    // sombra no chão: largura segue a largura aparente do corpo
    var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
    for (i in 0 until m.n step 2) {
        p.projetar(m.cx[i], m.cy[i], 0f)
        if (p.px < minX) minX = p.px
        if (p.px > maxX) maxX = p.px
    }
    val larg = (maxX - minX).coerceAtLeast(size.width * 0.2f) * 1.1f
    val cs = Offset(size.width / 2, size.height * 0.955f)
    drawOval(
        Brush.radialGradient(listOf(sombraChao, Color.Transparent), center = cs, radius = larg / 2),
        topLeft = Offset(cs.x - larg / 2, cs.y - size.height * 0.03f), size = Size(larg, size.height * 0.06f),
    )

    // a frente está virada para quem olha?
    val frente = p.virada(0f, -0.25f, e, 0f, 0f, 1f)

    // de costas, o braço fica atrás do corpo: desenha antes
    if (!frente) desenharBracoECabeca(m, p, path, madeiraEscura, corBraco, ouro, frente)

    // laterais do corpo (só as viradas para quem olha)
    for (i in 0 until m.n) {
        val j = (i + 1) % m.n
        val mx = (m.cx[i] + m.cx[j]) / 2
        val my = (m.cy[i] + m.cy[j]) / 2
        if (!p.virada(mx, my, 0f, m.nx[i], m.ny[i], 0f)) continue
        val l = p.luz()
        path.reset()
        p.projetar(m.cx[i], m.cy[i], e); path.moveTo(p.px, p.py)
        p.projetar(m.cx[j], m.cy[j], e); path.lineTo(p.px, p.py)
        p.projetar(m.cx[j], m.cy[j], -e); path.lineTo(p.px, p.py)
        p.projetar(m.cx[i], m.cy[i], -e); path.lineTo(p.px, p.py)
        path.close()
        val cor = lerp(madeiraEscura, madeiraClara, 0.15f + 0.85f * l)
        drawPath(path, cor)
        // sem frestas entre os gomos
        drawPath(path, cor, style = Stroke(1f))
    }

    // face visível do corpo (tampo ou fundo)
    val z = if (frente) e else -e
    path.reset()
    for (i in 0 until m.n) {
        p.projetar(m.cx[i], m.cy[i], z)
        if (i == 0) path.moveTo(p.px, p.py) else path.lineTo(p.px, p.py)
    }
    path.close()
    p.normal(0f, 0f, if (frente) 1f else -1f)
    val lf = p.luz()
    // o tampo puxa um pouco para o ouro (madeira clara); o fundo fica mais escuro
    val corFace = if (frente) lerp(lerp(madeiraEscura, madeiraClara, 0.45f + 0.55f * lf), ouro, 0.18f * lf) else lerp(madeiraEscura, madeiraClara, 0.2f + 0.6f * lf)
    drawPath(path, corFace)
    // reflexo suave no bojo de baixo
    p.projetar(-0.05f, -0.33f, z)
    val reflexo = Offset(p.px, p.py)
    drawPath(path, Brush.radialGradient(listOf(ouroClaro.copy(alpha = 0.16f * lf), Color.Transparent), center = reflexo, radius = p.escala * 0.18f))
    // filete dourado na borda
    drawPath(path, ouro.copy(alpha = 0.85f), style = Stroke((p.escala * 0.006f).coerceAtLeast(1.5f)))

    if (frente) {
        // roseta e boca
        circulo(m, p, path, 0f, m.bocaY, z, m.rosetaR)
        drawPath(path, ouro.copy(alpha = 0.9f), style = Stroke((p.escala * 0.007f).coerceAtLeast(1.5f)))
        circulo(m, p, path, 0f, m.bocaY, z, m.bocaR)
        drawPath(path, corBoca)
        // cavalete
        path.reset()
        p.projetar(-0.065f, m.cavaleteY - 0.014f, z); path.moveTo(p.px, p.py)
        p.projetar(0.065f, m.cavaleteY - 0.014f, z); path.lineTo(p.px, p.py)
        p.projetar(0.065f, m.cavaleteY + 0.014f, z); path.lineTo(p.px, p.py)
        p.projetar(-0.065f, m.cavaleteY + 0.014f, z); path.lineTo(p.px, p.py)
        path.close()
        drawPath(path, corBraco)
        drawPath(path, ouro.copy(alpha = 0.5f), style = Stroke(1.2f))
        desenharBracoECabeca(m, p, path, madeiraEscura, corBraco, ouro, frente)
        // cordas: do cavalete à pestana e até as tarraxas
        val zc = 0.064f
        for (k in 0 until 6) {
            val f = k / 5f - 0.5f
            p.projetar(f * 0.07f, m.cavaleteY, z + 0.004f); val x0 = p.px; val y0 = p.py
            p.projetar(f * 0.036f, m.pestanaY, zc); val x1 = p.px; val y1 = p.py
            val lado = if (k < 3) -1f else 1f
            val alturaPino = m.pestanaY + 0.045f + (if (k < 3) 2 - k else k - 3) * 0.045f
            p.projetar(lado * 0.022f, alturaPino, 0.05f); val x2 = p.px; val y2 = p.py
            val w = (p.escala * (0.0042f - 0.0004f * k)).coerceAtLeast(1f)
            drawLine(ouro, Offset(x0, y0), Offset(x1, y1), strokeWidth = w, cap = StrokeCap.Round)
            drawLine(ouro.copy(alpha = 0.8f), Offset(x1, y1), Offset(x2, y2), strokeWidth = w * 0.8f, cap = StrokeCap.Round)
        }
    }
}

private fun circulo(m: ModeloViolao, p: Projecao, path: Path, x: Float, y: Float, z: Float, r: Float) {
    path.reset()
    for (k in 0 until m.circ) {
        p.projetar(x + m.ux[k] * r, y + m.uy[k] * r, z)
        if (k == 0) path.moveTo(p.px, p.py) else path.lineTo(p.px, p.py)
    }
    path.close()
}

/** Desenha uma caixa (braço ou cabeça): só as faces viradas para quem olha. */
private fun DrawScope.caixa(
    p: Projecao,
    path: Path,
    x0: Float, x1: Float, xt0: Float, xt1: Float, // largura embaixo e em cima (a cabeça afina)
    y0: Float, y1: Float,
    z0: Float, z1: Float,
    corFrente: Color,
    corLados: Color,
    clara: Color,
) {
    // faces: frente (z1), fundo (z0), esquerda, direita, topo
    fun face(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float, nx: Float, ny: Float, nz: Float, cor: Color) {
        if (!p.virada((ax + cx) / 2, (ay + cy) / 2, (az + cz) / 2, nx, ny, nz)) return
        val l = p.luz()
        path.reset()
        p.projetar(ax, ay, az); path.moveTo(p.px, p.py)
        p.projetar(bx, by, bz); path.lineTo(p.px, p.py)
        p.projetar(cx, cy, cz); path.lineTo(p.px, p.py)
        p.projetar(dx, dy, dz); path.lineTo(p.px, p.py)
        path.close()
        val c2 = lerp(cor, clara, 0.35f * l)
        drawPath(path, c2)
        drawPath(path, c2, style = Stroke(1f))
    }
    face(x0, y0, z1, x1, y0, z1, xt1, y1, z1, xt0, y1, z1, 0f, 0f, 1f, corFrente)
    face(x1, y0, z0, x0, y0, z0, xt0, y1, z0, xt1, y1, z0, 0f, 0f, -1f, corLados)
    face(x0, y0, z0, x0, y0, z1, xt0, y1, z1, xt0, y1, z0, -1f, 0f, 0f, corLados)
    face(x1, y0, z1, x1, y0, z0, xt1, y1, z0, xt1, y1, z1, 1f, 0f, 0f, corLados)
    face(xt0, y1, z1, xt1, y1, z1, xt1, y1, z0, xt0, y1, z0, 0f, 1f, 0f, corLados)
}

private fun DrawScope.desenharBracoECabeca(
    m: ModeloViolao,
    p: Projecao,
    path: Path,
    madeiraEscura: Color,
    corBraco: Color,
    ouro: Color,
    frente: Boolean,
) {
    val clara = lerp(corBraco, ouro, 0.25f)
    // braço (escala de frente, mais escura)
    caixa(p, path, -0.026f, 0.026f, -0.021f, 0.021f, m.bracoY0, m.bracoY1, 0.014f, 0.058f, madeiraEscura, corBraco, clara)
    // cabeça, um pouco mais larga
    caixa(p, path, -0.04f, 0.04f, -0.045f, 0.045f, m.bracoY1, 0.475f, 0.024f, 0.05f, corBraco, corBraco, clara)
    if (frente) {
        // pestana e trastes
        p.projetar(-0.022f, m.pestanaY, 0.06f); val a = Offset(p.px, p.py)
        p.projetar(0.022f, m.pestanaY, 0.06f); val b = Offset(p.px, p.py)
        drawLine(Color(0xFFF0E6CF), a, b, strokeWidth = (p.escala * 0.007f).coerceAtLeast(1.5f))
        val escala = m.pestanaY - m.cavaleteY
        for (k in 1..12) {
            val y = m.pestanaY - escala * (1 - Math.pow(2.0, -k / 12.0).toFloat())
            if (y < m.bracoY0 + 0.06f) break
            val w = 0.021f + (0.026f - 0.021f) * (m.pestanaY - y) / (m.pestanaY - m.bracoY0)
            p.projetar(-w, y, 0.059f); val f0 = Offset(p.px, p.py)
            p.projetar(w, y, 0.059f); val f1 = Offset(p.px, p.py)
            drawLine(ouro.copy(alpha = 0.55f), f0, f1, strokeWidth = (p.escala * 0.003f).coerceAtLeast(1f))
        }
    }
    // tarraxas: três de cada lado, saindo da cabeça
    for (k in 0 until 3) {
        val y = m.pestanaY + 0.045f + k * 0.045f
        for (lado in floatArrayOf(-1f, 1f)) {
            p.projetar(lado * 0.044f, y, 0.037f); val base = Offset(p.px, p.py)
            p.projetar(lado * 0.072f, y, 0.037f); val ponta = Offset(p.px, p.py)
            drawLine(ouro, base, ponta, strokeWidth = (p.escala * 0.008f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
            drawCircle(ouro, radius = (p.escala * 0.011f).coerceAtLeast(2f), center = ponta)
        }
    }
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
    Notinha(0.08f, 0.05f, 1, 15f, 0.020f, false),
    Notinha(0.24f, 0.55f, 2, 11f, 0.015f, true),
    Notinha(0.40f, 0.30f, 1, 13f, 0.025f, false),
    Notinha(0.58f, 0.80f, 1, 16f, 0.018f, true),
    Notinha(0.72f, 0.15f, 2, 12f, 0.022f, false),
    Notinha(0.88f, 0.65f, 1, 14f, 0.016f, false),
    Notinha(0.50f, 0.95f, 2, 10f, 0.020f, false),
)

/**
 * Notinhas douradas subindo devagar ao fundo, bem discretas (7 notas, transparência baixa).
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
        tempo = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(26000, easing = LinearEasing)), label = "t")
    }
    val cor = c.ouro
    val forca = if (c.claro) 0.16f else 0.13f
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
