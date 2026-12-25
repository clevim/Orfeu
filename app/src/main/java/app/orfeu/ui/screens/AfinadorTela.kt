package app.orfeu.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import app.orfeu.ui.components.animacoesLigadas
import app.orfeu.ui.theme.ilha
import kotlinx.coroutines.delay
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import app.orfeu.data.Ajustes
import app.orfeu.tuner.Afinacao
import app.orfeu.tuner.AfinadorVM
import app.orfeu.tuner.Estado
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.Leitura
import app.orfeu.tuner.Microfone
import app.orfeu.ui.components.BotaoCartao
import app.orfeu.ui.components.BotaoOuro
import app.orfeu.ui.components.Chip
import app.orfeu.ui.components.Titulo
import app.orfeu.ui.theme.Cinzel
import app.orfeu.ui.theme.Cores
import app.orfeu.ui.theme.LocalCores
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val FAISCA = Color(0xFFF0D78C)
/** No tema claro, a faísca clara sumia no creme: um ouro mais fundo. */
private val FAISCA_CLARO = Color(0xFFB08A2E)

@Composable
fun AfinadorTela(ajustes: Ajustes, vm: AfinadorVM = viewModel()) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val ciclo = LocalLifecycleOwner.current
    fun temPermissao() = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    var permitido by remember { mutableStateOf(temPermissao()) }
    var negado by rememberSaveable { mutableStateOf(false) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        permitido = ok
        negado = !ok
    }
    LaunchedEffect(ajustes.la, ajustes.voz, ajustes.automatico) { vm.configurar(ajustes.la, ajustes.voz, ajustes.automatico) }
    // Microfone só enquanto a tela está visível: para ao sair da aba e quando o app vai para o fundo
    DisposableEffect(ciclo, permitido) {
        val obs = LifecycleEventObserver { _, ev ->
            when (ev) {
                Lifecycle.Event.ON_START -> {
                    val p = temPermissao()
                    if (p != permitido) permitido = p else if (p) vm.iniciar()
                }
                Lifecycle.Event.ON_STOP -> vm.parar()
                else -> {}
            }
        }
        ciclo.lifecycle.addObserver(obs)
        onDispose {
            ciclo.lifecycle.removeObserver(obs)
            vm.parar()
        }
    }
    val l by vm.leitura.collectAsState()
    val mic by vm.mic.collectAsState()
    // "Remover animações" do Android (escala de animação ou de transição em 0): tudo fica parado no estado final
    val semAnimacao = !animacoesLigadas()

    val instIdx = l.instrumento.coerceIn(0, INSTRUMENTOS.size - 1)
    val inst = INSTRUMENTOS[instIdx]
    val afIdx = l.afinacao.coerceIn(0, inst.afinacoes.size - 1)
    val af = inst.afinacoes[afIdx]
    val n = af.cordas.size
    val corda = l.corda.coerceIn(0, n - 1)
    val cd = af.cordas[corda]
    val acesas = if (l.estado == Estado.TUDO) n else l.afinadas.count { it < n }

    // Festa: faíscas e vibração só quando uma corda acaba de afinar (não ao voltar para a tela)
    var festaVista by remember { mutableIntStateOf(l.festa) }
    var festaCorda by remember { mutableIntStateOf(-1) }
    val faiscas = remember { Animatable(1f) }
    LaunchedEffect(l.festa) {
        val f = l.festa
        if (f == festaVista) return@LaunchedEffect
        festaVista = f
        if (f <= 0) return@LaunchedEffect
        festaCorda = l.corda
        vibrar(ctx, longo = l.estado == Estado.TUDO)
        if (!semAnimacao) {
            faiscas.snapTo(0f)
            faiscas.animateTo(1f, tween(1500, easing = LinearEasing))
        }
    }

    val corAlvo = c.corDoEstado(l.estado)
    val cor by animateColorAsState(corAlvo, if (semAnimacao) snap<Color>() else tween<Color>(400), label = "cor")
    val todas = acesas >= n
    val (frase, sub) = when (l.estado) {
        Estado.OUVINDO -> when {
            l.tocandoNota >= 0 -> "Ouça a nota" to "Tocando ${af.cordas[l.tocandoNota.coerceIn(0, n - 1)].nome}. Compare com a sua corda."
            ajustes.automatico -> "Toque a corda" to "Toque uma corda e deixe soar. Estou ouvindo."
            else -> "Toque a corda" to "Toque a ${cd.numero} corda (${cd.nome}) e deixe soar."
        }
        Estado.GRAVE -> "Aperte um pouco" to "A corda ${cd.nome} está grave. Gire a tarraxa devagar."
        Estado.AGUDO -> "Afrouxe um pouco" to "A corda ${cd.nome} passou do ponto. Volte um pouquinho."
        Estado.QUASE -> "Quase lá…" to "Segure assim e deixe a corda soar."
        Estado.AFINADO -> "Afinado!" to when {
            todas -> "Todas as cordas estão afinadas."
            ajustes.automatico -> "Muito bem. Agora toque a próxima corda."
            else -> "Muito bem. Já vou para a próxima corda."
        }
        Estado.TUDO -> "Tudo afinado!" to "Pronto para tocar. Bom som!"
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp)) {
            Titulo("Afinar")
            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                INSTRUMENTOS.forEachIndexed { i, ins -> Chip(ins.nome, i == instIdx) { vm.escolher(i, 0) } }
            }
            if (inst.afinacoes.size > 1) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    inst.afinacoes.forEachIndexed { i, a -> Chip(a.nome, i == afIdx) { vm.escolher(instIdx, i) } }
                }
            }
        }

        // No tema claro, a mão vira uma "ilha escura": sobre a madeira clara as cordas não apareciam.
        val ci = c.ilha()
        val corIlha by animateColorAsState(ci.corDoEstado(l.estado), if (semAnimacao) snap<Color>() else tween<Color>(400), label = "corIlha")
        CompositionLocalProvider(LocalCores provides ci) {
            Mao(af, inst.emPares, l, corda, if (c.claro) corIlha else cor, semAnimacao, faiscas, festaCorda, ilha = c.claro) { vm.escolherCorda(it) }
        }

        when {
            !permitido -> CartaoAviso(
                "Para afinar, o Orfeu precisa ouvir o instrumento pelo microfone. Nada é gravado nem enviado. " +
                    "Sem o microfone, você ainda pode tocar a nota e afinar de ouvido.",
            ) {
                BotaoOuro("Deixar o Orfeu ouvir", Modifier.fillMaxWidth()) { pedir.launch(Manifest.permission.RECORD_AUDIO) }
                if (negado) BotaoCartao("Abrir os ajustes do celular", Modifier.fillMaxWidth()) { abrirAjustesDoApp(ctx) }
            }
            mic == Microfone.FALHOU -> CartaoAviso(
                "Não consegui usar o microfone. Feche outros apps que estejam usando o microfone (chamada, gravador) e tente de novo.",
            ) {
                BotaoOuro("Tentar de novo", Modifier.fillMaxWidth()) { vm.iniciar() }
            }
            else -> {
                Status(l, cor, frase, sub, semAnimacao)
                Regua(l, cor, semAnimacao)
                Coroa(af, l, corda, acesas, cor, semAnimacao, faiscas, ouvindo = mic == Microfone.LIGADO)
                Text(
                    "$acesas de $n cordas afinadas", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.ouro,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        // um botão por linha: com letra grande, lado a lado as palavras quebravam no meio
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val tocando = l.tocandoNota == corda
            BotaoCartao(if (tocando) "Tocando a nota ${cd.nome}…" else "Ouvir a nota ${cd.nome}", Modifier.fillMaxWidth()) { vm.tocarNota(corda) }
            BotaoCartao("Recomeçar a afinação", Modifier.fillMaxWidth()) { vm.recomecar() }
        }
        Text(
            if (ajustes.automatico) "O Orfeu acha a corda sozinho. Para escolher, toque na tarraxa." else "Toque na tarraxa da corda que vai afinar.",
            fontSize = 16.sp, color = c.apoio, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Mão do instrumento: cabeça de madeira, tarraxas (botões), cordas que vibram

private const val LARG = 342f
private const val ALT = 250f
private const val PESTANA = 180f

private class Geo(val esq: Boolean, val x: Float, val y: Float, val pino: Float)

private fun geo(i: Int, n: Int): Geo {
    val metade = (n + 1) / 2
    val esq = i < metade
    // a corda mais grave fica perto da pestana, como na maioria dos violões 3+3
    val pos = if (esq) metade - 1 - i else i - metade
    val k = if (esq) metade else n - metade
    val y = if (k <= 1) 94f else {
        val vao = if (k >= 3) 116f else 66f
        94f - vao / 2 + pos * vao / (k - 1)
    }
    return Geo(esq, if (esq) 46f else 296f, y, if (esq) 124f else 218f)
}

@Composable
private fun Mao(
    af: Afinacao,
    emPares: Boolean,
    l: Leitura,
    corda: Int,
    cor: Color,
    semAnimacao: Boolean,
    faiscas: Animatable<Float, AnimationVector1D>,
    festaCorda: Int,
    ilha: Boolean = false,
    aoEscolher: (Int) -> Unit,
) {
    val c = LocalCores.current
    val n = af.cordas.size
    val dens = LocalDensity.current
    val inf = rememberInfiniteTransition(label = "mao")
    val fase = inf.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(120, easing = LinearEasing)), label = "fase")
    val brilho = inf.animateFloat(0.28f, 0.62f, infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "brilho")
    val pulso = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "pulso")
    val amp = animateFloatAsState(
        if (l.soando && !semAnimacao) 1f else 0f,
        if (semAnimacao) snap<Float>() else tween<Float>(if (l.soando) 120 else 700),
        label = "amp",
    )
    val parado = l.estado == Estado.AFINADO || l.estado == Estado.TUDO

    val fundoIlha = if (ilha) {
        Modifier.padding(horizontal = 12.dp).clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(listOf(c.barra, c.fundo))).padding(top = 4.dp)
    } else Modifier
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 6.dp).then(fundoIlha), contentAlignment = Alignment.TopCenter) {
        val largura = if (maxWidth < 380.dp) maxWidth else 380.dp
        val k = largura.value / LARG
        // Leve inclinação em perspectiva: a cabeça do instrumento "deita" para trás, como na mão de quem toca.
        // É fixa (não custa nada por quadro) e o toque nas tarraxas segue a mesma inclinação.
        Box(
            Modifier.width(largura).height((ALT * k).dp).graphicsLayer {
                rotationX = 8f
                cameraDistance = 12f * density
                transformOrigin = TransformOrigin(0.5f, 1f)
            },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val u = size.width / LARG
                fun o(x: Float, y: Float) = Offset(x * u, y * u)
                // sombra da cabeça na "mesa": dá profundidade à inclinação
                for (q in 0..2) {
                    val e = (q + 1) * 5f
                    drawRoundRect(
                        Color.Black.copy(alpha = 0.16f - q * 0.04f), o(111f - e * 0.4f + 6f, 8f + 12f - e * 0.2f),
                        Size((120 + e * 0.8f) * u, (174 + e * 0.6f) * u), CornerRadius((36 + e) * u),
                    )
                }
                // brilho do estado atrás da cabeça
                val b = if (semAnimacao) 0.45f else brilho.value
                drawCircle(Brush.radialGradient(listOf(cor.copy(alpha = b), Color.Transparent), center = o(171f, 94f), radius = 118 * u), radius = 118 * u, center = o(171f, 94f))
                // cabeça, braço, pestana e primeiro traste
                drawRoundRect(Brush.verticalGradient(listOf(c.madeira1, c.madeira2), startY = 8 * u, endY = 182 * u), o(111f, 8f), Size(120 * u, 174 * u), CornerRadius(36 * u))
                drawRoundRect(c.ouro.copy(alpha = 0.45f), o(111f, 8f), Size(120 * u, 174 * u), CornerRadius(36 * u), style = Stroke(2 * u))
                drawRect(c.braco, o(125f, PESTANA), Size(92 * u, (ALT - PESTANA) * u))
                drawRect(Color(0xFFB9A27A), o(125f, 218f), Size(92 * u, 3 * u))
                // halos das tarraxas (atrás dos botões)
                for (i in 0 until n) {
                    val g = geo(i, n)
                    val centro = o(g.x, g.y)
                    val ok = i in l.afinadas || l.estado == Estado.TUDO
                    if (i == corda) {
                        drawCircle(Brush.radialGradient(listOf(cor.copy(alpha = 0.6f), Color.Transparent), center = centro, radius = 50 * u), radius = 50 * u, center = centro)
                        if (!semAnimacao && !parado) {
                            val p = pulso.value
                            drawCircle(cor.copy(alpha = (1 - p) * 0.8f), radius = (29 + 20 * p) * u, center = centro, style = Stroke(3 * u))
                        }
                    } else if (ok) {
                        drawCircle(c.ouro.copy(alpha = 0.25f), radius = 34 * u, center = centro)
                    }
                    if (l.tocandoNota == i && !semAnimacao) {
                        // ondas de som saindo da tarraxa enquanto a nota toca
                        for (q in 0..1) {
                            val p = (pulso.value * 2 + q * 0.5f) % 1f
                            drawCircle(c.ouro.copy(alpha = (1 - p) * 0.7f), radius = (30 + 26 * p) * u, center = centro, style = Stroke(2.5f * u))
                        }
                    }
                }
                // eixos e pinos
                for (i in 0 until n) {
                    val g = geo(i, n)
                    drawRoundRect(Color(0xFFC9A85A), o(if (g.esq) 72f else 218f, g.y - 3), Size(52 * u, 6 * u), CornerRadius(3 * u))
                    drawCircle(Color(0xFFE0C47E), radius = 6.5f * u, center = o(g.pino, g.y))
                    drawCircle(c.madeira2, radius = 2.5f * u, center = o(g.pino, g.y))
                }
                drawRoundRect(Color(0xFFF0E6CF), o(123f, PESTANA - 3), Size(96 * u, 6 * u), CornerRadius(2 * u))
                // cordas: do pino até a pestana e descendo pelo braço
                val esp = 78f / (n - 1)
                for (i in 0 until n) {
                    val g = geo(i, n)
                    val atual = i == corda
                    val ok = i in l.afinadas || l.estado == Estado.TUDO
                    val corC = if (atual) cor else if (ok) c.ouro else c.corda
                    val xn = 132f + i * esp
                    // as graves são mais grossas
                    val grossura = (2.6f - 1.2f * i / (n - 1).coerceAtLeast(1)) * (if (atual) 1.25f else 1f)
                    val linhas = if (emPares) floatArrayOf(-2.2f, 2.2f) else floatArrayOf(0f)
                    for (dx in linhas) {
                        val w = (if (emPares) grossura * 0.75f else grossura) * u
                        if (atual) drawLine(cor.copy(alpha = 0.3f), o(g.pino, g.y), o(xn + dx, PESTANA), strokeWidth = w * 3)
                        drawLine(corC, o(g.pino, g.y), o(xn + dx, PESTANA), strokeWidth = w)
                        val a = if (atual) amp.value else 0f
                        if (a > 0.01f) {
                            cordaVibrando(xn + dx, a * 4.5f, fase.value, corC, cor, w, u)
                        } else {
                            if (atual) drawLine(cor.copy(alpha = 0.3f), o(xn + dx, PESTANA), o(xn + dx, ALT), strokeWidth = w * 3)
                            drawLine(corC, o(xn + dx, PESTANA), o(xn + dx, ALT), strokeWidth = w)
                        }
                    }
                }
            }
            Text(
                "ORFEU", fontFamily = Cinzel, fontWeight = FontWeight.Bold, color = c.ouro,
                fontSize = with(dens) { (13 * k).dp.toSp() }, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().offset(y = (20 * k).dp).clearAndSetSemantics { },
            )
            for (i in 0 until n) {
                val g = geo(i, n)
                val atual = i == corda
                val ok = i in l.afinadas || l.estado == Estado.TUDO
                val cd = af.cordas[i]
                val tam = 56 * k
                val fundo = if (atual) cor else if (ok) c.tarraxaOk else c.cartao
                val tinta = if (atual) c.sobreEstado() else c.texto
                Box(
                    Modifier.offset(x = ((g.x - 28) * k).dp, y = ((g.y - 28) * k).dp).size(tam.dp)
                        .background(fundo, CircleShape)
                        .border(3.dp, if (atual) cor else if (ok) c.ouro else c.linha, CircleShape)
                        .clickable(role = Role.Button, onClickLabel = "afinar esta corda") { aoEscolher(i) }
                        .semantics {
                            contentDescription = "${if (emPares) "Par" else "Corda"} ${cd.numero.trimEnd('ª')}, ${notaFalada(cd.nome)}"
                            stateDescription = when {
                                ok && atual -> "afinada, escolhida"
                                ok -> "afinada"
                                atual -> "escolhida"
                                else -> "falta afinar"
                            }
                            selected = atual
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clearAndSetSemantics { }) {
                        Text(cd.numero, fontSize = with(dens) { (12 * k).dp.toSp() }, fontWeight = FontWeight.Bold, color = tinta, lineHeight = with(dens) { (13 * k).dp.toSp() })
                        Text(cd.nome, fontSize = with(dens) { ((if (cd.nome.length > 3) 15 else 17) * k).dp.toSp() }, fontWeight = FontWeight.Bold, color = tinta, lineHeight = with(dens) { (18 * k).dp.toSp() })
                    }
                }
            }
            // selos de "afinada" e faíscas por cima das tarraxas
            Canvas(Modifier.fillMaxSize()) {
                val u = size.width / LARG
                for (i in 0 until n) {
                    val ok = i in l.afinadas || l.estado == Estado.TUDO
                    if (!ok) continue
                    val g = geo(i, n)
                    val centro = Offset((g.x + if (g.esq) -22f else 22f) * u, (g.y - 22f) * u)
                    drawCircle(c.ouro, radius = 10 * u, center = centro)
                    visto(centro, 10 * u, c.sobreOuro)
                }
                val t = faiscas.value
                if (t < 1f && festaCorda in 0 until n) {
                    val g = geo(festaCorda, n)
                    explosao(Offset(g.x * u, g.y * u), t, l.festa, 16, 28 * u, 46 * u, u)
                }
            }
        }
    }
}

/** Corda vibrando abaixo da pestana: um rastro (envelope) e a corda em si, em onda parada. */
private fun DrawScope.cordaVibrando(x: Float, amplitude: Float, fase: Float, corCorda: Color, corEstado: Color, w: Float, u: Float) {
    val passos = 16
    val envelope = Path()
    for (s in 0..passos) {
        val y = PESTANA + (ALT - PESTANA) * s / passos
        val d = amplitude * sin((PI / 2 * s / passos).toFloat())
        if (s == 0) envelope.moveTo((x - d) * u, y * u) else envelope.lineTo((x - d) * u, y * u)
    }
    for (s in passos downTo 0) {
        val y = PESTANA + (ALT - PESTANA) * s / passos
        val d = amplitude * sin((PI / 2 * s / passos).toFloat())
        envelope.lineTo((x + d) * u, y * u)
    }
    envelope.close()
    drawPath(envelope, corEstado.copy(alpha = 0.25f))
    val corda = Path()
    val agora = cos(fase)
    for (s in 0..passos) {
        val y = PESTANA + (ALT - PESTANA) * s / passos
        val d = amplitude * sin((PI / 2 * s / passos).toFloat()) * agora
        if (s == 0) corda.moveTo((x + d) * u, y * u) else corda.lineTo((x + d) * u, y * u)
    }
    drawPath(corda, corCorda, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Sinal de visto desenhado (não depende da fonte ter o caractere). */
private fun DrawScope.visto(centro: Offset, r: Float, cor: Color, grossura: Float = r * 0.28f) {
    val p = Path().apply {
        moveTo(centro.x - r * 0.45f, centro.y + r * 0.02f)
        lineTo(centro.x - r * 0.1f, centro.y + r * 0.38f)
        lineTo(centro.x + r * 0.5f, centro.y - r * 0.35f)
    }
    drawPath(p, cor, style = Stroke(grossura, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Faíscas douradas saindo de um ponto, com um pouco de gravidade. t vai de 0 a 1. */
private fun DrawScope.explosao(centro: Offset, t: Float, semente: Int, quantas: Int, inicio: Float, alcance: Float, u: Float, cor: Color = FAISCA) {
    val r = Random(semente * 31 + quantas)
    // anel que se abre
    if (t < 0.5f) {
        val tt = t / 0.5f
        drawCircle(cor.copy(alpha = (1 - tt) * 0.8f), radius = inicio + alcance * 0.6f * tt, center = centro, style = Stroke(3 * u * (1 - tt) + u))
    }
    repeat(quantas) {
        val ang = r.nextFloat() * 2 * PI.toFloat()
        val vel = 0.55f + r.nextFloat() * 0.6f
        val atraso = r.nextFloat() * 0.18f
        val tam = 2.5f + r.nextFloat() * 3.5f
        val tt = ((t - atraso) / (1 - atraso)).coerceIn(0f, 1f)
        if (tt <= 0f || tt >= 1f) return@repeat
        val sai = 1 - (1 - tt) * (1 - tt)
        val p = Offset(
            centro.x + cos(ang) * (inicio + alcance * vel * sai),
            centro.y + sin(ang) * (inicio + alcance * vel * sai) + 30 * u * tt * tt,
        )
        val alfa = (1 - tt).coerceIn(0f, 1f)
        estrela(p, tam * u * (1 - 0.4f * tt), cor.copy(alpha = alfa))
    }
}

/** Estrelinha de quatro pontas. */
private fun DrawScope.estrela(p: Offset, r: Float, cor: Color) {
    val e = Path().apply {
        moveTo(p.x, p.y - r * 1.6f)
        lineTo(p.x + r * 0.35f, p.y - r * 0.35f)
        lineTo(p.x + r * 1.6f, p.y)
        lineTo(p.x + r * 0.35f, p.y + r * 0.35f)
        lineTo(p.x, p.y + r * 1.6f)
        lineTo(p.x - r * 0.35f, p.y + r * 0.35f)
        lineTo(p.x - r * 1.6f, p.y)
        lineTo(p.x - r * 0.35f, p.y - r * 0.35f)
        close()
    }
    drawPath(e, cor)
    drawCircle(cor.copy(alpha = cor.alpha * 0.35f), radius = r * 1.2f, center = p)
}

// ---------------------------------------------------------------------------------------------
// Seta e frase

@Composable
private fun Status(l: Leitura, cor: Color, frase: String, sub: String, semAnimacao: Boolean) {
    val c = LocalCores.current
    val inf = rememberInfiniteTransition(label = "status")
    val balanco = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "seta")
    // a frase dá um pulinho quando muda de estado
    val pulo = remember { Animatable(1f) }
    LaunchedEffect(l.estado) {
        if (!semAnimacao) {
            pulo.snapTo(1.1f)
            pulo.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            modifier = Modifier.heightIn(min = 52.dp).graphicsLayer { scaleX = pulo.value; scaleY = pulo.value },
        ) {
            val desenho = l.estado
            if (desenho != Estado.OUVINDO && desenho != Estado.QUASE) {
                Canvas(
                    Modifier.size(34.dp).graphicsLayer {
                        if (!semAnimacao) {
                            val d = balanco.value * 7.dp.toPx()
                            translationY = when (desenho) { Estado.GRAVE -> -d; Estado.AGUDO -> d; else -> 0f }
                        }
                    },
                ) {
                    val w = size.width
                    when (desenho) {
                        Estado.GRAVE -> drawPath(Path().apply { moveTo(w / 2, w * 0.12f); lineTo(w * 0.92f, w * 0.82f); lineTo(w * 0.08f, w * 0.82f); close() }, cor)
                        Estado.AGUDO -> drawPath(Path().apply { moveTo(w / 2, w * 0.88f); lineTo(w * 0.92f, w * 0.18f); lineTo(w * 0.08f, w * 0.18f); close() }, cor)
                        else -> {
                            drawCircle(cor, radius = w / 2)
                            visto(Offset(w / 2, w / 2), w * 0.42f, c.sobreEstado(), w * 0.12f)
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
            }
            Text(frase, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = cor, textAlign = TextAlign.Center, lineHeight = 34.sp, modifier = Modifier.weight(1f, fill = false))
        }
        Text(sub, fontSize = 18.sp, color = c.apoio, textAlign = TextAlign.Center, lineHeight = 24.sp)
    }
}

// ---------------------------------------------------------------------------------------------
// Régua com marcador

@Composable
private fun Regua(l: Leitura, cor: Color, semAnimacao: Boolean) {
    val c = LocalCores.current
    val ativo = l.estado != Estado.OUVINDO
    val alvo = l.cents.toFloat().coerceIn(-50f, 50f)
    val pos = animateFloatAsState(
        if (ativo) alvo else 0f,
        if (semAnimacao) snap<Float>() else spring<Float>(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow),
        label = "regua",
    )
    val vis = animateFloatAsState(if (ativo) 1f else 0f, if (semAnimacao) snap<Float>() else tween<Float>(300), label = "marcador")
    val descricao = when (l.estado) {
        Estado.OUVINDO -> "Ponteiro parado, esperando o som"
        Estado.GRAVE -> if (alvo < -25) "Ponteiro bem para o lado grave" else "Ponteiro um pouco para o lado grave"
        Estado.AGUDO -> if (alvo > 25) "Ponteiro bem para o lado agudo" else "Ponteiro um pouco para o lado agudo"
        else -> "Ponteiro no ponto"
    }
    Column(
        Modifier.widthIn(max = 340.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp).clearAndSetSemantics { contentDescription = descricao },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().height(34.dp)) {
            val meio = size.width / 2
            val cy = size.height / 2
            val raio = 14.dp.toPx()
            val util = meio - raio
            // trilho: azul no grave, verde no ponto, laranja no agudo
            drawRoundRect(
                Brush.horizontalGradient(listOf(c.grave.copy(alpha = 0.55f), c.linha, c.linha, c.agudo.copy(alpha = 0.55f))),
                Offset(0f, cy - 4.dp.toPx()), Size(size.width, 8.dp.toPx()), CornerRadius(4.dp.toPx()),
            )
            val zona = util * 5f / 50f
            drawRoundRect(c.afinado.copy(alpha = 0.55f), Offset(meio - zona, cy - 6.dp.toPx()), Size(zona * 2, 12.dp.toPx()), CornerRadius(6.dp.toPx()))
            for (k in -4..4) {
                if (k == 0) continue
                val x = meio + util * k / 5f
                drawLine(c.apoio.copy(alpha = 0.6f), Offset(x, cy - 9.dp.toPx()), Offset(x, cy + 9.dp.toPx()), strokeWidth = 1.5.dp.toPx())
            }
            drawRect(c.ouro, Offset(meio - 2.dp.toPx(), 0f), Size(4.dp.toPx(), size.height))
            val a = vis.value
            if (a > 0.01f) {
                val x = meio + pos.value / 50f * util
                val centro = Offset(x, cy)
                drawCircle(cor.copy(alpha = 0.3f * a), radius = raio * 1.5f, center = centro)
                drawCircle(cor.copy(alpha = a), radius = raio, center = centro)
                drawCircle(c.texto.copy(alpha = a), radius = raio, center = centro, style = Stroke(3.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("grave", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.grave)
            Text("no ponto", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
            Text("agudo", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.agudo)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Coroa de louros com a nota no meio

@Composable
private fun Coroa(
    af: Afinacao,
    l: Leitura,
    corda: Int,
    acesas: Int,
    cor: Color,
    semAnimacao: Boolean,
    faiscas: Animatable<Float, AnimationVector1D>,
    ouvindo: Boolean,
) {
    val c = LocalCores.current
    val dens = LocalDensity.current
    val n = af.cordas.size
    val cd = af.cordas[corda]
    val inf = rememberInfiniteTransition(label = "coroa")
    val respira = inf.animateFloat(1f, 1.08f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "respira")
    val onda = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "onda")
    val giro = inf.animateFloat(0f, 360f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "giro")
    val folhas = animateFloatAsState(acesas.toFloat(), if (semAnimacao) snap<Float>() else tween<Float>(700, easing = FastOutSlowInEasing), label = "folhas")
    val estado = l.estado
    val festa = l.festa
    val faisca = if (c.claro) FAISCA_CLARO else FAISCA

    // Medalhão vira em 3D quando uma corda afina: mostra o visto do outro lado e volta para a nota.
    val virada = remember { Animatable(0f) }
    var festaVista by remember { mutableIntStateOf(festa) }
    LaunchedEffect(festa) {
        if (festa == festaVista) return@LaunchedEffect
        festaVista = festa
        if (festa <= 0 || semAnimacao) return@LaunchedEffect
        virada.snapTo(0f)
        virada.animateTo(180f, tween(520, easing = FastOutSlowInEasing))
        delay(if (estado == Estado.TUDO) 1400 else 750)
        virada.animateTo(360f, tween(520, easing = FastOutSlowInEasing))
        virada.snapTo(0f)
    }

    // A coroa encolhe junto com a tela (exibição grande / celular estreito); o desenho foi feito para 270 dp.
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 2.dp), contentAlignment = Alignment.TopCenter) {
        val k = ((maxWidth - 16.dp) / 270.dp).coerceIn(0.6f, 1f)
        Box(
            Modifier.size(width = (270 * k).dp, height = (220 * k).dp)
                .clearAndSetSemantics { contentDescription = "Nota ${notaFalada(cd.nome)}, ${cd.numero} corda. $acesas de $n cordas afinadas." },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val u = size.width / 270f
                val centro = Offset(135 * u, 106 * u)
                val noPonto = estado == Estado.AFINADO || estado == Estado.TUDO
                // raios dourados girando quando está tudo afinado
                if (estado == Estado.TUDO) {
                    rotate(if (semAnimacao) 0f else giro.value, centro) {
                        for (q in 0 until 12) {
                            val a = (q * 30f) * PI.toFloat() / 180f
                            val p1 = Offset(centro.x + cos(a) * 70 * u, centro.y + sin(a) * 70 * u)
                            val p2 = Offset(centro.x + cos(a) * 128 * u, centro.y + sin(a) * 128 * u)
                            drawLine(Brush.linearGradient(listOf(c.ouro.copy(alpha = 0.55f), Color.Transparent), p1, p2), p1, p2, strokeWidth = 7 * u, cap = StrokeCap.Round)
                        }
                    }
                }
                // halo da cor do estado
                val esc = if (noPonto && !semAnimacao) respira.value else 1f
                val forca = when (estado) { Estado.OUVINDO -> 0.25f; Estado.QUASE -> 0.4f; else -> 0.5f }
                drawCircle(Brush.radialGradient(listOf(cor.copy(alpha = forca), Color.Transparent), center = centro, radius = 92 * u * esc), radius = 92 * u * esc, center = centro)
                // ondas de "estou ouvindo"
                if (estado == Estado.OUVINDO && ouvindo && !semAnimacao) {
                    for (q in 0..1) {
                        val p = (onda.value + q * 0.5f) % 1f
                        drawCircle(c.ouvindo.copy(alpha = (1 - p) * 0.5f), radius = (68 + 30 * p) * u, center = centro, style = Stroke(2 * u))
                    }
                }
                // ramos
                val arco = Size(208 * u, 208 * u)
                val canto = Offset(centro.x - 104 * u, centro.y - 104 * u)
                drawArc(c.ouro.copy(alpha = 0.5f), 98f, 122f, false, canto, arco, style = Stroke(2.2f * u, cap = StrokeCap.Round))
                drawArc(c.ouro.copy(alpha = 0.5f), 82f, -122f, false, canto, arco, style = Stroke(2.2f * u, cap = StrokeCap.Round))
                // folhas: uma de cada lado por corda, acendem de baixo para cima
                val acesasAgora = folhas.value
                for (lado in 0..1) {
                    for (i in 0 until n) {
                        val passo = if (n > 1) 115f / (n - 1) else 0f
                        val ang = if (lado == 0) 102f + i * passo else 78f - i * passo
                        val r = ang * PI.toFloat() / 180f
                        val p = Offset(centro.x + 104 * u * cos(r), centro.y + 104 * u * sin(r))
                        // quanto desta folha está acesa (a nova acende aos poucos e cresce)
                        val luz = (acesasAgora - i).coerceIn(0f, 1f)
                        val cresce = 1f + 0.35f * sin((luz * PI).toFloat())
                        rotate(ang + (if (lado == 0) 112f else 68f), p) {
                            val fw = 9 * u * cresce
                            val fh = 17 * u * cresce
                            if (luz > 0f) drawOval(c.ouro.copy(alpha = 0.35f * luz), Offset(p.x - fw * 1.5f, p.y - fh * 1.3f), Size(fw * 3f, fh * 2.6f))
                            drawOval(lerp(c.folhaApagada, c.ouro, luz), Offset(p.x - fw, p.y - fh), Size(fw * 2, fh * 2))
                            drawLine(lerp(c.linha, c.madeira2, luz).copy(alpha = 0.7f), Offset(p.x, p.y - fh * 0.8f), Offset(p.x, p.y + fh * 0.8f), strokeWidth = 1.2f * u)
                        }
                    }
                }
                drawCircle(c.ouro, radius = 4.5f * u, center = Offset(centro.x, centro.y + 104 * u))
                // sombra do medalhão: fica mais estreita enquanto ele está de lado
                val lado = kotlin.math.abs(cos(virada.value * PI.toFloat() / 180f))
                drawOval(
                    Color.Black.copy(alpha = if (c.claro) 0.10f else 0.28f),
                    Offset(centro.x - 64 * u * (0.35f + 0.65f * lado), centro.y + 58 * u), Size(128 * u * (0.35f + 0.65f * lado), 22 * u),
                )
            }
            // medalhão com a nota (frente) e o visto (verso), numa camada que gira em 3D
            Box(
                Modifier.offset(x = (67 * k).dp, y = (38 * k).dp).size((136 * k).dp)
                    .graphicsLayer {
                        rotationY = virada.value
                        cameraDistance = 10f * density
                    },
                contentAlignment = Alignment.Center,
            ) {
                val angulo = virada.value % 360f
                val verso = angulo > 90f && angulo < 270f
                Canvas(Modifier.fillMaxSize()) {
                    val u = size.width / 136f
                    val centro = Offset(68 * u, 68 * u)
                    if (verso) {
                        // verso dourado com o visto (desenhado espelhado para não ficar ao contrário)
                        drawCircle(c.ouro, radius = 68 * u, center = centro)
                        drawCircle(c.sobreOuro.copy(alpha = 0.35f), radius = 58 * u, center = centro, style = Stroke(1.5f * u))
                        scale(-1f, 1f, centro) { visto(centro, 38 * u, c.sobreOuro, 9 * u) }
                    } else {
                        drawCircle(c.barra, radius = 68 * u, center = centro)
                        drawCircle(c.ouro.copy(alpha = 0.5f), radius = 61 * u, center = centro, style = Stroke(1.2f * u))
                        drawCircle(cor, radius = 68 * u, center = centro, style = Stroke(4.5f * u))
                    }
                    // borda da moeda: um aro mais escuro aparece quando ela está de lado
                    val s = kotlin.math.abs(sin(virada.value * PI.toFloat() / 180f))
                    if (s > 0.05f) drawCircle(c.madeira2.copy(alpha = 0.5f * s), radius = 67 * u, center = centro, style = Stroke(5 * u * s))
                }
                if (!verso) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.offset(y = (-4 * k).dp)) {
                        Text(
                            cd.nome, fontWeight = FontWeight.Bold, color = c.texto, textAlign = TextAlign.Center,
                            fontSize = with(dens) { ((if (cd.nome.length > 3) 40 else 48) * k).dp.toSp() }, lineHeight = with(dens) { (52 * k).dp.toSp() },
                        )
                        Text(
                            "${cd.numero} corda · ${cd.letra}", color = c.apoio, textAlign = TextAlign.Center,
                            fontSize = with(dens) { (15 * k).dp.toSp() }, lineHeight = with(dens) { (18 * k).dp.toSp() },
                        )
                    }
                }
            }
            // faíscas da festa por cima de tudo
            Canvas(Modifier.fillMaxSize()) {
                val u = size.width / 270f
                val centro = Offset(135 * u, 106 * u)
                val t = faiscas.value
                if (t < 1f) explosao(centro, t, festa, if (estado == Estado.TUDO) 34 else 20, 70 * u, if (estado == Estado.TUDO) 70 * u else 48 * u, u, faisca)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------

@Composable
private fun CartaoAviso(texto: String, botoes: @Composable () -> Unit) {
    val c = LocalCores.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)
            .background(c.cartao, RoundedCornerShape(20.dp)).border(1.dp, c.linha, RoundedCornerShape(20.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(texto, fontSize = 19.sp, lineHeight = 26.sp, color = c.texto, textAlign = TextAlign.Center)
        botoes()
    }
}

private fun abrirAjustesDoApp(ctx: Context) {
    val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try { ctx.startActivity(i) } catch (_: Exception) { }
}

/** Vibração curta ao afinar uma corda; duas batidas quando termina tudo. */
private fun vibrar(ctx: Context, longo: Boolean) {
    val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        ctx.getSystemService(Vibrator::class.java)
    }
    if (v == null || !v.hasVibrator()) return
    try {
        if (longo) v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 120, 90, 220), -1))
        else v.vibrate(VibrationEffect.createOneShot(140, VibrationEffect.DEFAULT_AMPLITUDE))
    } catch (_: Exception) { }
}

/** Texto sobre a cor do estado: escuro no tema escuro, branco no claro. */
private fun Cores.sobreEstado(): Color = if (claro) Color.White else Color(0xFF0F172E)

/** Cor de cada estado do afinador no conjunto de cores [this]. */
private fun Cores.corDoEstado(e: Estado): Color = when (e) {
    Estado.OUVINDO -> ouvindo
    Estado.GRAVE -> grave
    Estado.AGUDO -> agudo
    Estado.QUASE, Estado.AFINADO, Estado.TUDO -> afinado
}

/** Nome da nota como se fala: "Sol#" vira "Sol sustenido" (o leitor de tela lia "Sol cerquilha"). */
private fun notaFalada(nome: String): String = nome.replace("#", " sustenido").replace(Regex("(?<=[a-zà-ú])b$"), " bemol")
