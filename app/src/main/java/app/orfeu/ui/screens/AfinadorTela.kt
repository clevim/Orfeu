package app.orfeu.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import app.orfeu.data.Ajustes
import app.orfeu.tuner.AfinadorVM
import app.orfeu.tuner.Estado
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.ui.components.BotaoCartao
import app.orfeu.ui.components.BotaoOuro
import app.orfeu.ui.components.Chip
import app.orfeu.ui.components.Titulo
import app.orfeu.ui.theme.Cinzel
import app.orfeu.ui.theme.LocalCores
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun AfinadorTela(ajustes: Ajustes, vm: AfinadorVM = viewModel()) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val view = LocalView.current
    var permitido by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitido = it }
    var instIdx by remember { mutableIntStateOf(0) }
    var afIdx by remember { mutableIntStateOf(0) }
    val inst = INSTRUMENTOS[instIdx]
    val af = inst.afinacoes[afIdx.coerceAtMost(inst.afinacoes.size - 1)]
    vm.la = ajustes.la; vm.voz = ajustes.voz; vm.automatico = ajustes.automatico
    LaunchedEffect(instIdx, afIdx) { vm.escolher(inst, af) }
    DisposableEffect(permitido) {
        if (permitido) vm.iniciar()
        onDispose { vm.parar() }
    }
    val l by vm.leitura.collectAsState()
    val semAnimacao = remember {
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    LaunchedEffect(l.festa) { if (l.festa > 0) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }

    val corAlvo = when (l.estado) {
        Estado.OUVINDO -> c.ouvindo
        Estado.GRAVE -> c.grave
        Estado.AGUDO -> c.agudo
        Estado.AFINADO, Estado.TUDO -> c.afinado
    }
    val cor by animateColorAsState(corAlvo, tween(450), label = "cor")
    val (frase, sub) = when (l.estado) {
        Estado.OUVINDO -> "Toque a corda" to "Estou ouvindo pelo microfone."
        Estado.GRAVE -> "Aperte um pouco" to "Está grave. Gire a tarraxa devagar."
        Estado.AGUDO -> "Afrouxe um pouco" to "Passou do ponto. Volte um pouquinho."
        Estado.AFINADO -> "Afinado!" to "Muito bem. Vamos para a próxima."
        Estado.TUDO -> "Tudo afinado!" to "Pronto para tocar. Bom som!"
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 18.dp)) {
            Titulo("Afinar")
            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                INSTRUMENTOS.forEachIndexed { i, ins -> Chip(ins.nome, i == instIdx) { instIdx = i; afIdx = 0 } }
            }
            if (inst.afinacoes.size > 1) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    inst.afinacoes.forEachIndexed { i, a -> Chip(a.nome, i == afIdx) { afIdx = i } }
                }
            }
        }
        if (!permitido) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Para afinar, o Orfeu precisa ouvir o instrumento pelo microfone. Nada é gravado nem enviado.", fontSize = 20.sp, color = c.texto, textAlign = TextAlign.Center)
                BotaoOuro("Deixar o Orfeu ouvir", Modifier.fillMaxWidth()) { pedir.launch(Manifest.permission.RECORD_AUDIO) }
            }
            return@Column
        }

        // Mão do instrumento com tarraxas e cordas
        val inf = rememberInfiniteTransition(label = "inf")
        val vibra by inf.animateFloat(-2f, 2f, infiniteRepeatable(tween(45, easing = LinearEasing), RepeatMode.Reverse), label = "vibra")
        val pulso by inf.animateFloat(1f, 1.7f, infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "pulso")
        val halo by inf.animateFloat(1f, 1.06f, infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "halo")
        val brilho by inf.animateFloat(0.25f, 0.7f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "brilho")
        val n = af.cordas.size
        val metade = (n + 1) / 2
        val tocando = l.estado == Estado.GRAVE || l.estado == Estado.AGUDO
        Box(Modifier.padding(top = 8.dp).width(342.dp).height(210.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val u = size.width / 342f
                drawCircle(
                    Brush.radialGradient(listOf(cor.copy(alpha = if (semAnimacao) 0.4f else brilho), Color.Transparent), center = Offset(171 * u, 80 * u), radius = 90 * u),
                    radius = 90 * u, center = Offset(171 * u, 80 * u),
                )
                drawRoundRect(Brush.verticalGradient(listOf(c.madeira1, c.madeira2), startY = 6 * u, endY = 148 * u), Offset(111 * u, 6 * u), Size(120 * u, 142 * u), CornerRadius(36 * u))
                drawRoundRect(c.ouro.copy(alpha = 0.4f), Offset(111 * u, 6 * u), Size(120 * u, 142 * u), CornerRadius(36 * u), style = Stroke(2 * u))
                drawRect(c.braco, Offset(125 * u, 146 * u), Size(92 * u, 64 * u))
                drawRect(Color(0xFFB9A27A), Offset(125 * u, 180 * u), Size(92 * u, 3 * u))
                drawRoundRect(Color(0xFFF0E6CF), Offset(123 * u, 143 * u), Size(96 * u, 6 * u), CornerRadius(2 * u))
                // eixos das tarraxas
                for (i in 0 until n) {
                    val esq = i < metade
                    val pos = if (esq) metade - 1 - i else i - metade
                    val k = if (esq) metade else n - metade
                    val y = if (k < 2) 78f else 30f + pos * (96f / (k - 1))
                    val x0 = if (esq) 76f else 231f
                    drawRoundRect(Color(0xFFC9A85A), Offset(x0 * u, (y - 3) * u), Size(35 * u, 6 * u), CornerRadius(3 * u))
                }
                // cordas
                val esp = 78f / (n - 1)
                for (i in 0 until n) {
                    val atual = i == l.corda
                    val ok = i in l.afinadas || l.estado == Estado.TUDO
                    val corCorda = if (atual) cor else if (ok) c.ouro else c.corda
                    val dx = if (atual && tocando && !semAnimacao) vibra * u else 0f
                    val x = (132f + i * esp - if (inst.emPares) 3f else 0f) * u + dx
                    val w = (if (atual) 3f else 2f) * u
                    if (atual) drawLine(cor.copy(alpha = 0.35f), Offset(x, 26 * u), Offset(x, 210 * u), strokeWidth = w * 4)
                    drawLine(corCorda, Offset(x, 26 * u), Offset(x, 210 * u), strokeWidth = w)
                    if (inst.emPares) drawLine(corCorda, Offset(x + 5 * u, 26 * u), Offset(x + 5 * u, 210 * u), strokeWidth = 1 * u)
                }
            }
            Text("ORFEU", fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.ouro, modifier = Modifier.offset(x = 145.dp, y = 14.dp))
            for (i in 0 until n) {
                val esq = i < metade
                val pos = if (esq) metade - 1 - i else i - metade
                val k = if (esq) metade else n - metade
                val y = if (k < 2) 78 else 30 + pos * (96 / (k - 1))
                val x = if (esq) 50 else 292
                val atual = i == l.corda
                val ok = i in l.afinadas || l.estado == Estado.TUDO
                val corda = af.cordas[i]
                if (atual && l.estado != Estado.AFINADO && l.estado != Estado.TUDO && !semAnimacao) {
                    Box(
                        Modifier.offset(x = (x - 26).dp, y = (y - 26).dp).size(52.dp).scale(pulso)
                            .border(3.dp, cor.copy(alpha = (1.7f - pulso) / 0.7f), CircleShape),
                    )
                }
                Box(
                    Modifier.offset(x = (x - 26).dp, y = (y - 26).dp).size(52.dp)
                        .background(if (atual) cor else if (ok) c.tarraxaOk else c.cartao, CircleShape)
                        .border(3.dp, if (atual) cor else if (ok) c.ouro else c.linha, CircleShape)
                        .clickable(role = Role.Button) { vm.escolherCorda(i) }
                        .semantics { contentDescription = "Corda ${corda.numero}, ${corda.nome}" },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(corda.numero, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (atual) c.sobreOuroDe() else c.texto, lineHeight = 12.sp)
                        Text(corda.nome, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (atual) c.sobreOuroDe() else c.texto, lineHeight = 17.sp)
                    }
                }
                if (ok) {
                    Box(
                        Modifier.offset(x = (if (esq) x - 32 else x + 12).dp, y = (y - 26).dp).size(20.dp).background(c.ouro, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Text("✓", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.sobreOuro) }
                }
            }
        }

        // Coroa de louros, halo e nota
        val acesas = if (l.estado == Estado.TUDO) n else l.afinadas.size
        val faiscas = remember { Animatable(1f) }
        LaunchedEffect(l.festa) {
            if (l.festa > 0 && !semAnimacao) { faiscas.snapTo(0f); faiscas.animateTo(1f, tween(1600)) }
        }
        val semente = remember(l.festa) { Random(l.festa) }
        val pontos = remember(l.festa) { List(14) { Triple(0.15f + semente.nextFloat() * 0.7f, semente.nextFloat() * 0.3f, 0.6f + semente.nextFloat() * 0.6f) } }
        Box(Modifier.padding(top = 4.dp).width(260.dp).height(230.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val u = size.width / 260f
                val centro = Offset(130 * u, 110 * u)
                val escala = if (l.estado == Estado.AFINADO || l.estado == Estado.TUDO) halo else 1f
                drawCircle(Brush.radialGradient(listOf(cor.copy(alpha = 0.45f), Color.Transparent), center = centro, radius = 80 * u * escala), radius = 80 * u * escala, center = centro)
                for (lado in 0..1) {
                    for (i in 0 until n) {
                        val a = if (lado == 0) 100f + i * (115f / (n - 1)) else 80f - i * (115f / (n - 1))
                        val r = a * PI.toFloat() / 180f
                        val p = Offset(centro.x + 104 * u * cos(r), centro.y + 104 * u * sin(r))
                        val acesa = i < acesas
                        rotate(a + (if (lado == 0) 110f else 70f), p) {
                            if (acesa) drawOval(c.ouro.copy(alpha = 0.35f), Offset(p.x - 12 * u, p.y - 19 * u), Size(24 * u, 38 * u))
                            drawOval(if (acesa) c.ouro else c.folhaApagada, Offset(p.x - 8 * u, p.y - 15 * u), Size(16 * u, 30 * u))
                        }
                    }
                }
                drawCircle(c.barra, radius = 68 * u, center = centro)
                drawCircle(cor, radius = 68 * u, center = centro, style = Stroke(4 * u))
                val t = faiscas.value
                if (t < 1f) {
                    pontos.forEach { (fx, atraso, vel) ->
                        val tt = ((t - atraso) / (1 - atraso)).coerceIn(0f, 1f)
                        if (tt > 0f) {
                            val y = 150 * u - tt * 150 * u * vel
                            drawCircle(Color(0xFFF0D78C).copy(alpha = 1 - tt), radius = (4 - 2 * tt) * u, center = Offset(fx * size.width, y))
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.offset(y = (-10).dp)) {
                Text(af.cordas[l.corda.coerceAtMost(n - 1)].nome, fontSize = 50.sp, fontWeight = FontWeight.Bold, color = c.texto, lineHeight = 52.sp)
                Text("${af.cordas[l.corda.coerceAtMost(n - 1)].numero} corda · ${af.cordas[l.corda.coerceAtMost(n - 1)].letra}", fontSize = 15.sp, color = c.apoio)
            }
        }

        // Seta e frase
        val seta by inf.animateFloat(0f, 8f, infiniteRepeatable(tween(450, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "seta")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.padding(horizontal = 14.dp).height(44.dp)) {
            when (l.estado) {
                Estado.GRAVE -> Text("▲", fontSize = 28.sp, color = cor, modifier = Modifier.offset(y = if (semAnimacao) 0.dp else (-seta).dp))
                Estado.AGUDO -> Text("▼", fontSize = 28.sp, color = cor, modifier = Modifier.offset(y = if (semAnimacao) 0.dp else seta.dp))
                Estado.AFINADO, Estado.TUDO -> Text("✓", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = cor)
                Estado.OUVINDO -> {}
            }
            Spacer(Modifier.width(10.dp))
            Text(frase, fontSize = 29.sp, fontWeight = FontWeight.Bold, color = cor)
        }
        Text(sub, fontSize = 18.sp, color = c.apoio, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 20.dp))

        // Régua
        val alvoX by animateFloatAsState(l.cents.toFloat().coerceIn(-50f, 50f), tween(if (semAnimacao) 0 else 600), label = "regua")
        Box(Modifier.padding(top = 14.dp).width(280.dp).height(28.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                drawRoundRect(c.linha, Offset(0f, 11.dp.toPx()), Size(size.width, 6.dp.toPx()), CornerRadius(3.dp.toPx()))
                drawRect(c.ouro, Offset(size.width / 2 - 2.dp.toPx(), 0f), Size(4.dp.toPx(), size.height))
                if (l.estado != Estado.OUVINDO) {
                    val x = size.width / 2 + alvoX / 50f * (size.width / 2 - 13.dp.toPx())
                    drawCircle(cor, radius = 13.dp.toPx(), center = Offset(x, size.height / 2))
                    drawCircle(c.texto, radius = 13.dp.toPx(), center = Offset(x, size.height / 2), style = Stroke(3.dp.toPx()))
                }
            }
        }
        Row(Modifier.width(290.dp).padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("grave", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.grave)
            Text("no ponto", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
            Text("agudo", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.agudo)
        }
        Text("$acesas de $n cordas afinadas", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = c.ouro, modifier = Modifier.padding(top = 10.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotaoCartao("Ouvir a nota ${af.cordas[l.corda.coerceAtMost(n - 1)].nome}", Modifier.weight(1f)) { vm.tocarNota(l.corda.coerceAtMost(n - 1)) }
            BotaoCartao("Recomeçar", Modifier.weight(0.7f)) { vm.recomecar() }
        }
        Text(
            if (ajustes.automatico) "O Orfeu acha a corda sozinho. Para escolher, toque na tarraxa." else "Toque na tarraxa da corda que vai afinar.",
            fontSize = 16.sp, color = c.apoio, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}

/** Texto sobre a cor do estado: escuro no tema escuro, branco no claro. */
private fun app.orfeu.ui.theme.Cores.sobreOuroDe(): Color = if (claro) Color.White else Color(0xFF0F172E)
