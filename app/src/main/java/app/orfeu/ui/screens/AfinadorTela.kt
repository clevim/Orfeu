package app.orfeu.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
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
import app.orfeu.tuner.centsTexto
import app.orfeu.tuner.notaFalada
import app.orfeu.tuner.notaVisivel
import app.orfeu.ui.components.BotaoCartao
import app.orfeu.ui.components.BotaoOuro
import app.orfeu.ui.components.Icones
import app.orfeu.ui.components.Titulo
import app.orfeu.ui.components.animacoesLigadas
import app.orfeu.ui.components.toqueVivo
import app.orfeu.ui.components.zeroLimpo
import app.orfeu.ui.components.ALVO_MIN
import app.orfeu.ui.components.spAte
import app.orfeu.ui.theme.Cores
import app.orfeu.ui.theme.LocalCores
import app.orfeu.ui.theme.BORDA
import app.orfeu.ui.theme.BORDA_SELECAO
import app.orfeu.ui.theme.RAIO_BOTAO
import app.orfeu.ui.theme.RAIO_CARTAO
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// =============================================================================================
// Afinador: medidor de ponteiro (como os afinadores de pedal), nota grande no centro,
// recado claro embaixo e uma fileira de botões, um por corda.
// =============================================================================================

/** Quanto o arco do medidor abre (graus). -50 cents fica na ponta esquerda, +50 na direita. */
private const val ABERTURA = 200f

/** Faixa verde do "afinado", em cents para cada lado (a mesma margem do AfinadorVM). */
private const val FAIXA = 5f

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AfinadorTela(ajustes: Ajustes, vm: AfinadorVM = viewModel()) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val ciclo = LocalLifecycleOwner.current
    fun temPermissao() = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    var permitido by remember { mutableStateOf(temPermissao()) }
    var negado by rememberSaveable { mutableStateOf(false) }
    /** Negado de vez ("não perguntar de novo"): o pedido não abre mais; só pelos ajustes do celular. */
    var negadoDeVez by rememberSaveable { mutableStateOf(false) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        permitido = ok
        if (ok) {
            negado = false
            negadoDeVez = false
            vm.iniciar()
        } else {
            negado = true
            val act = ctx.atividade()
            negadoDeVez = act != null && !ActivityCompat.shouldShowRequestPermissionRationale(act, Manifest.permission.RECORD_AUDIO)
        }
    }
    LaunchedEffect(ajustes.la, ajustes.voz, ajustes.automatico) { vm.configurar(ajustes.la, ajustes.voz, ajustes.automatico) }
    // Microfone só enquanto a tela está visível: para ao sair da aba e quando o app vai para o fundo.
    // Ao voltar (inclusive dos ajustes do celular), confere a permissão de novo.
    DisposableEffect(ciclo) {
        val obs = LifecycleEventObserver { _, ev ->
            when (ev) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                    val p = temPermissao()
                    permitido = p
                    if (p) {
                        negado = false
                        negadoDeVez = false
                        vm.iniciar()
                    }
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
    // Tela acesa enquanto afina (as duas mãos estão no instrumento). Fica em Midia.kt.
    ManterTelaAcesa()
    val l by vm.leitura.collectAsState()
    val mic by vm.mic.collectAsState()
    // "Remover animações" do Android: tudo fica parado no estado final.
    val semAnimacao = !animacoesLigadas()

    val instIdx = l.instrumento.coerceIn(0, INSTRUMENTOS.size - 1)
    val inst = INSTRUMENTOS[instIdx]
    val afIdx = l.afinacao.coerceIn(0, inst.afinacoes.size - 1)
    val af = inst.afinacoes[afIdx]
    val n = af.cordas.size
    val corda = l.corda.coerceIn(0, n - 1)
    val cd = af.cordas[corda]
    val tudo = l.estado == Estado.TUDO
    val acesas = if (tudo) n else l.afinadas.count { it < n }
    // Na viola o afinador não acha o par sozinho (os pares repetem notas): vai no manual, que avança sozinho.
    val auto = ajustes.automatico && !inst.emPares

    // Corda que acabou de afinar: a faixa verde engrossa um instante, a nota cresce um pouco e o celular vibra
    // (não ao voltar para a tela).
    var festaVista by remember { mutableIntStateOf(l.festa) }
    val brilho = remember { Animatable(0f) }
    LaunchedEffect(l.festa) {
        val f = l.festa
        if (f == festaVista) return@LaunchedEffect
        festaVista = f
        if (f <= 0) return@LaunchedEffect
        vibrar(ctx, longo = l.estado == Estado.TUDO)
        if (!semAnimacao) {
            brilho.snapTo(0f)
            brilho.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
            brilho.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
        }
    }

    val cor by animateColorAsState(c.corDoEstado(l.estado), if (semAnimacao) snap() else tween(300), label = "cor")
    val todas = acesas >= n
    val tocando = l.tocandoNota in 0 until n
    val (frase, sub) = when (l.estado) {
        Estado.OUVINDO -> when {
            tocando -> "Ouça a nota" to "Tocando ${notaEscrita(af.cordas[l.tocandoNota].nome)}. Compare com a sua corda."
            auto -> "Toque uma corda" to "Deixe a corda soar. O Orfeu acha qual é."
            inst.emPares -> "Toque o ${cd.numero.replace('ª', 'º')} par" to "Afine as duas cordas do par, uma de cada vez."
            else -> "Toque a ${cd.numero} corda" to "Toque o ${notaEscrita(cd.nome)} e deixe soar."
        }
        Estado.GRAVE -> "Aperte a corda um pouco" to "O ${notaEscrita(cd.nome)} está baixo. Gire a tarraxa devagar."
        Estado.AGUDO -> "Solte a corda um pouco" to "O ${notaEscrita(cd.nome)} passou do ponto. Volte um pouquinho."
        Estado.QUASE -> "Quase lá…" to "Segure assim e deixe a corda soar."
        Estado.AFINADO -> "Afinado!" to when {
            todas -> "Todas as cordas estão afinadas."
            auto -> "Muito bem. Agora toque a próxima corda."
            inst.emPares -> "Muito bem. Já vou para o próximo par."
            else -> "Muito bem. Já vou para a próxima corda."
        }
        Estado.TUDO -> "Tudo afinado!" to "Pronto para tocar. Bom som!"
    }
    val ouvindo = permitido && mic == Microfone.LIGADO
    var trocarAberto by remember { mutableStateOf(false) }
    // "Recomeçar" mostra "Desfazer" por 5 s (tocar sem querer não apaga as cordas já afinadas).
    var desfazerVez by remember { mutableIntStateOf(0) }
    LaunchedEffect(desfazerVez) {
        if (desfazerVez == 0) return@LaunchedEffect
        delay(5000)
        desfazerVez = 0
    }
    val grande = LocalDensity.current.fontScale > 1.3f

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = if (grande) 8.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (grande) 8.dp else 16.dp),
    ) {
        // ---- Topo: título, instrumento e afinação (o "Lá 440 Hz" fica só nos Ajustes)
        Titulo("Afinar")
        if (LocalDensity.current.fontScale > 1.3f) {
            // Letra grande: instrumento e afinação numa linha só, e a escolha abre numa folha (sobra lugar para o medidor).
            LinhaInstrumento(inst.nome + if (inst.afinacoes.size > 1) " · ${af.nome}" else "") { trocarAberto = true }
        } else {
            SeletorInstrumento(instIdx) { vm.escolher(it, 0) }
            if (inst.afinacoes.size > 1) {
                // Um seletor só ("Cebolão em Mi ▾") no lugar de uma fileira de botões por afinação.
                SeletorAfinacao(inst.afinacoes.map { it.nome }, afIdx) { vm.escolher(instIdx, it) }
            }
        }

        // ---- Medidor
        Medidor(l, cd.nome, if (inst.emPares) "${cd.numero.replace('ª', 'º')} par" else "${cd.numero} corda", cor, ativo = ouvindo && !tocando, brilho.value, semAnimacao)

        // ---- Recado (ou o pedido do microfone)
        when {
            !permitido -> CartaoMicrofone(negadoDeVez = negado && negadoDeVez, aoPermitir = { pedir.launch(Manifest.permission.RECORD_AUDIO) }, aoAjustes = { abrirAjustesDoApp(ctx) })
            mic == Microfone.FALHOU -> CartaoAviso(
                Icones.Microfone, "O microfone não respondeu",
                "Feche outros apps que estejam usando o microfone (chamada, gravador) e tente de novo.",
            ) { BotaoOuro("Tentar de novo", Modifier.fillMaxWidth()) { vm.iniciar() } }
            else -> Recado(l.estado, frase, sub, cor, ouvindo = ouvindo && !tocando && l.estado == Estado.OUVINDO, tocando = tocando && l.estado == Estado.OUVINDO, semAnimacao)
        }

        // ---- Cordas
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    if (inst.emPares) "Pares de cordas" else "Cordas", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.texto,
                    modifier = Modifier.semantics { heading() },
                )
                Text(zeroLimpo("$acesas de $n afinadas"), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (todas) c.afinado else c.ouro)
            }
            Progresso(n, if (tudo) (0 until n).toSet() else l.afinadas)
            GradeCordas(af, inst.emPares, l, corda, semAnimacao) { vm.escolherCorda(it) }
        }

        // ---- Ações
        val ouvirTexto = if (l.tocandoNota == corda) "Tocando…" else "Tocar a nota ${notaVisivel(cd.nome)}"
        val ouvirDesc = "Tocar a nota ${notaFalada(cd.nome)} pelo alto-falante, para afinar de ouvido"
        val recomecar: () -> Unit = { vm.recomecar(); desfazerVez++ }
        // Um embaixo do outro, com 16 dp entre eles: lado a lado o "Recomeçar" quebrava no meio da palavra e
        // ficava fácil tocar no errado.
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Acao(Icones.Som, ouvirTexto, ouvirDesc, Modifier.fillMaxWidth()) { vm.tocarNota(corda) }
            Acao(Icones.Recomecar, "Recomeçar", "Recomeçar a afinação de todas as cordas", Modifier.fillMaxWidth(), onClick = recomecar)
        }
        if (desfazerVez > 0) {
            AvisoDesfazer("Afinação recomeçada.") { vm.desfazerRecomecar(); desfazerVez = 0 }
        }
        Text(
            when {
                auto -> "O Orfeu reconhece a corda sozinho. Para escolher uma, toque no botão dela."
                inst.emPares -> "O Orfeu passa sozinho para o próximo par. Para escolher um, toque no botão dele."
                else -> "Escolha a corda no botão dela e toque só essa corda."
            },
            fontSize = 16.sp, lineHeight = 22.sp, color = c.apoio,
        )
    }

    if (trocarAberto) {
        FolhaInstrumento(instIdx, afIdx, fechar = { trocarAberto = false }) { i, a -> vm.escolher(i, a) }
    }
}

// ---------------------------------------------------------------------------------------------
// Medidor de ponteiro

@Composable
private fun Medidor(l: Leitura, nota: String, rotulo: String, cor: Color, ativo: Boolean, brilho: Float, semAnimacao: Boolean) {
    val c = LocalCores.current
    val dens = LocalDensity.current
    val medindo = l.estado != Estado.OUVINDO
    val alvo = if (medindo) l.cents.toFloat().coerceIn(-50f, 50f) else 0f
    // ponteiro com mola: chega rápido, balança um pouquinho e assenta
    val cents by animateFloatAsState(
        alvo,
        if (semAnimacao) snap() else spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "ponteiro",
    )
    val noPonto = l.estado == Estado.AFINADO || l.estado == Estado.TUDO
    val acende by animateFloatAsState(if (noPonto) 1f else if (l.estado == Estado.QUASE) 0.55f else 0f, if (semAnimacao) snap() else tween(300), label = "acende")
    val presenca by animateFloatAsState(if (medindo) 1f else 0.4f, if (semAnimacao) snap() else tween(400), label = "presenca")
    // Enquanto ouve sem som: o ponteiro "respira" de leve no meio, para mostrar que está ligado.
    var respiro = 0f
    if (ativo && !medindo && !semAnimacao) {
        val inf = rememberInfiniteTransition(label = "respiro")
        respiro = inf.animateFloat(-1.2f, 1.2f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "r").value
    }

    val descricao = when {
        !medindo -> "Medidor: ${notaFalada(nota)}, $rotulo, esperando o som"
        noPonto -> "Medidor: ${notaFalada(nota)} afinado"
        else -> {
            val d = abs(l.cents).roundToInt()
            "Medidor: ${notaFalada(nota)}, $d ${if (d == 1) "cent" else "cents"} ${if (l.cents < 0) "abaixo" else "acima"} do ponto"
        }
    }
    val trilho = c.corda
    val marca = c.apoio
    val verde = c.afinado
    // faixa verde opaca (sem transparência): fora do ponto, um verde misturado ao fundo
    val verdeApagado = lerp(c.fundo, c.afinado, 0.55f)
    val fundo = c.fundo

    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = descricao }, horizontalAlignment = Alignment.CenterHorizontally) {
        // Altura justa para o arco (16 dp em cima, o arco desce 10° abaixo do centro, mais a faixa grossa):
        // nada de espaço vazio embaixo, para o recado caber na primeira tela com letra grande.
        BoxWithConstraints(Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(maxWidth * 0.42f * 1.174f + 20.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val r = w * 0.42f
                val cx = w / 2
                val cy = r + 12.dp.toPx()
                val inicio = 270f - ABERTURA / 2
                fun ang(ct: Float) = 270f + ct / 50f * (ABERTURA / 2)
                fun ponto(a: Float, raio: Float): Offset {
                    val rad = a * PI.toFloat() / 180f
                    return Offset(cx + cos(rad) * raio, cy + sin(rad) * raio)
                }
                val grosso = 8.dp.toPx()
                val arco = Size(r * 2, r * 2)
                val canto = Offset(cx - r, cy - r)
                // trilho
                drawArc(trilho, inicio, ABERTURA, false, canto, arco, style = Stroke(grosso, cap = StrokeCap.Round))
                // faixa do afinado: sem halo; ao afinar ela engrossa de 8 para 12 dp por um instante (brilho)
                val faixaIni = ang(-FAIXA)
                val faixaTam = ang(FAIXA) - faixaIni
                drawArc(lerp(verdeApagado, verde, acende), faixaIni, faixaTam, false, canto, arco, style = Stroke(grosso * (1f + 0.5f * brilho), cap = StrokeCap.Butt))
                // marcas: a cada 5 cents; maiores a cada 10; o meio, a maior
                for (k in -10..10) {
                    val ct = k * 5f
                    val a = ang(ct)
                    val meio = k == 0
                    val maior = k % 2 == 0
                    val de = r - grosso / 2 - 6.dp.toPx()
                    val ate = de - (if (meio) 16.dp else if (maior) 11.dp else 6.dp).toPx()
                    val corMarca = if (meio) verde else marca.copy(alpha = if (maior) 0.75f else 0.4f)
                    drawLine(corMarca, ponto(a, de), ponto(a, ate), strokeWidth = (if (meio) 2.5f else if (maior) 2f else 1.5f).dp.toPx(), cap = StrokeCap.Round)
                }
                // ponteiro: agulha fina do miolo até passar do trilho, com uma cabeça redonda sobre o trilho
                val a = ang(cents + respiro)
                val corAgulha = cor.copy(alpha = presenca)
                drawLine(corAgulha, ponto(a, r * 0.66f), ponto(a, r + grosso), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                val cabeca = ponto(a, r)
                drawCircle(fundo, radius = 10.dp.toPx(), center = cabeca)
                drawCircle(corAgulha, radius = 7.dp.toPx(), center = cabeca)
            }
            // Nota no miolo do arco. Já é enorme: o tamanho fica fixo (não cresce com a letra do celular).
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val r = maxWidth * 0.42f
                val tamNota = (r.value * (if (nota.length > 3) 0.4f else 0.5f)).coerceIn(40f, 80f)
                val escala = 1f + 0.05f * brilho
                // offset (e não padding): assim a coluna não é espremida pela altura do medidor e nada corta
                Column(
                    Modifier.align(Alignment.TopCenter).offset(y = 12.dp + r * 0.38f).graphicsLayer { scaleX = escala; scaleY = escala },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        notaVisivel(nota), fontSize = with(dens) { tamNota.dp.toSp() }, lineHeight = with(dens) { (tamNota * 1.1f).dp.toSp() },
                        fontWeight = FontWeight.Bold, color = if (noPonto) c.afinado else c.texto, textAlign = TextAlign.Center, maxLines = 1,
                    )
                    // quantos cents fora, pequeno, só quando há nota ("−12"); o nome da corda fica fora do arco
                    val tamCents = with(dens) { minOf(16.sp.toDp(), 20.dp) }
                    Text(
                        zeroLimpo(if (medindo) centsTexto(l.cents).replace('-', '−') else " "), fontSize = with(dens) { tamCents.toSp() },
                        lineHeight = with(dens) { (tamCents * 1.2f).toSp() }, fontWeight = FontWeight.Bold, color = c.apoio, textAlign = TextAlign.Center, maxLines = 1,
                    )
                }
            }
        }
        }
        // "Grave · 3º par · Agudo" embaixo do arco: o ponteiro não passa por cima do nome da corda.
        Row(Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Grave", fontSize = spAte(15f, 1.3f), lineHeight = spAte(18f, 1.3f), fontWeight = FontWeight.Bold, color = c.apoio, maxLines = 1)
            Text(
                rotulo, fontSize = spAte(17f, 1.3f), lineHeight = spAte(20f, 1.3f), fontWeight = FontWeight.Bold, color = c.texto,
                textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
            )
            Text("Agudo", fontSize = spAte(15f, 1.3f), lineHeight = spAte(18f, 1.3f), fontWeight = FontWeight.Bold, color = c.apoio, maxLines = 1)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Recado: o que fazer agora, com seta e cor (nunca só a cor)

@Composable
private fun Recado(estado: Estado, frase: String, sub: String, cor: Color, ouvindo: Boolean, tocando: Boolean, semAnimacao: Boolean) {
    val c = LocalCores.current
    val icone = when (estado) {
        Estado.GRAVE -> SetaCima
        Estado.AGUDO -> SetaBaixo
        Estado.AFINADO, Estado.TUDO -> Visto
        Estado.QUASE -> null
        Estado.OUVINDO -> if (tocando) Icones.Som else Icones.Microfone
    }
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
            contentDescription = "$frase. $sub"
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (LocalDensity.current.fontScale > 1.3f) 2.dp else 6.dp),
    ) {
        val selo: @Composable () -> Unit = {
            if (icone != null) {
                Box(Modifier.size(36.dp).background(cor.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(icone, contentDescription = null, tint = cor, modifier = Modifier.size(24.dp))
                }
            }
        }
        // A seta fica sempre em cima da frase (grave e agudo iguais). A frase cresce só até 130%: a nota do
        // medidor continua sendo a maior coisa da tela.
        selo()
        Text(
            frase, fontSize = spAte(26f, 1.3f), lineHeight = spAte(31f, 1.3f), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            color = if (estado == Estado.OUVINDO) c.texto else cor,
        )
        Text(sub, fontSize = spAte(18f, 1.2f), lineHeight = spAte(23f, 1.2f), color = c.apoio, textAlign = TextAlign.Center)
        if (ouvindo) Ouvindo(semAnimacao)
    }
}

/** "ouvindo…" discreto, com um pontinho que pulsa. */
@Composable
private fun Ouvindo(semAnimacao: Boolean) {
    val c = LocalCores.current
    var a = 1f
    if (!semAnimacao) {
        val inf = rememberInfiniteTransition(label = "ouvindo")
        a = inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a").value
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(8.dp).graphicsLayer { alpha = a }.background(c.ouro, CircleShape))
        Text("ouvindo…", fontSize = 15.sp, color = c.apoio)
    }
}

// ---------------------------------------------------------------------------------------------
// Cordas: progresso e grade de botões

/**
 * Uma barra por corda, na ordem dos botões: acende a barra da corda que afinou (não "as primeiras N").
 * Troca no mesmo quadro que o contador "3 de 6" (sem animação de cor: uma barra apagada ao lado do número
 * já trocado parecia erro). A comemoração fica no medidor e no visto do botão.
 */
@Composable
private fun Progresso(n: Int, afinadas: Set<Int>) {
    val c = LocalCores.current
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0 until n) {
            val cor = if (i in afinadas) c.afinado else c.linha
            Box(Modifier.weight(1f).height(8.dp).background(cor, RoundedCornerShape(4.dp)))
        }
    }
}

@Composable
private fun GradeCordas(af: Afinacao, emPares: Boolean, l: Leitura, atual: Int, semAnimacao: Boolean, aoEscolher: (Int) -> Unit) {
    val n = af.cordas.size
    val fs = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val vao = 8.dp
        // largura mínima que cabe "Sol#" na letra atual sem quebrar; no mínimo 56 dp
        val minimo = maxOf(56.dp, 52.dp * fs + 6.dp)
        val porLinha = ((maxWidth + vao) / (minimo + vao)).toInt().coerceIn(1, n)
        val linhas = ceil(n / porLinha.toFloat()).toInt()
        val colunas = ceil(n / linhas.toFloat()).toInt()
        Column(verticalArrangement = Arrangement.spacedBy(vao)) {
            for (lin in 0 until linhas) {
                Row(horizontalArrangement = Arrangement.spacedBy(vao)) {
                    for (col in 0 until colunas) {
                        val i = lin * colunas + col
                        if (i < n) {
                            // em "tudo afinado" nenhuma corda fica marcada como a atual: todas verdes
                            BotaoCorda(af, i, emPares, l, i == atual && l.estado != Estado.TUDO, semAnimacao, Modifier.weight(1f)) { aoEscolher(i) }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BotaoCorda(af: Afinacao, i: Int, emPares: Boolean, l: Leitura, atual: Boolean, semAnimacao: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalCores.current
    val cd = af.cordas[i]
    val ok = i in l.afinadas || l.estado == Estado.TUDO
    val visto by animateFloatAsState(if (ok) 1f else 0f, if (semAnimacao) snap() else spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), label = "visto$i")
    val fundo by animateColorAsState(if (atual) c.ouro else c.cartao, if (semAnimacao) snap() else tween(220), label = "f$i")
    val borda by animateColorAsState(if (atual) c.ouro else if (ok) c.afinado else c.linha, if (semAnimacao) snap() else tween(220), label = "b$i")
    val tinta = if (atual) c.sobreOuro else c.texto
    val forma = RoundedCornerShape(RAIO_BOTAO)
    Column(
        modifier.heightIn(min = 68.dp).toqueVivo().clip(forma).background(fundo)
            .border(if (atual || ok) BORDA_SELECAO else BORDA, borda, forma)
            .clickable(role = Role.Button, onClickLabel = "afinar esta corda", onClick = onClick)
            .semantics {
                contentDescription = "${if (emPares) "Par" else "Corda"} ${cd.numero.trimEnd('ª')}, ${notaFalada(cd.nome)}, ${notaFalada(cd.letra).replace("#", " sustenido")}"
                stateDescription = when {
                    ok && atual -> "afinada, escolhida"
                    ok -> "afinada"
                    atual -> "escolhida"
                    else -> "falta afinar"
                }
                selected = atual
                role = Role.Button
            }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            // Viola: "3º par" (como no medidor); violão e cavaquinho: "3ª" corda.
            Text(if (emPares) cd.numero.replace('ª', 'º') else cd.numero, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = if (atual) c.sobreOuro else c.apoio)
            if (visto > 0.01f) {
                Icon(
                    Visto, contentDescription = null, tint = if (atual) c.sobreOuro else c.afinado,
                    modifier = Modifier.size(18.dp).graphicsLayer { scaleX = visto; scaleY = visto; alpha = visto.coerceIn(0f, 1f) },
                )
            }
        }
        // "Sol♯" (o símbolo de verdade, não "#"); o leitor de tela lê "Sol sustenido". Embaixo, pequena, a cifra da nota.
        Text(notaVisivel(cd.nome), fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = tinta, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
        Text(
            notaVisivel(cd.letra), fontSize = spAte(13f, 1.2f), lineHeight = spAte(16f, 1.2f), fontWeight = FontWeight.Bold,
            color = if (atual) c.sobreOuro else c.apoio, maxLines = 1, softWrap = false,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Botões de ação e cartões

@Composable
private fun Acao(icone: ImageVector, texto: String, descricao: String, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(RAIO_BOTAO)
    Row(
        modifier.heightIn(min = 56.dp).toqueVivo().clip(forma).background(c.cartao).border(BORDA, c.linha, forma)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = descricao; role = Role.Button }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icone, contentDescription = null, tint = c.ouro, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(texto, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.texto, textAlign = TextAlign.Center)
    }
}

@Composable
private fun CartaoMicrofone(negadoDeVez: Boolean, aoPermitir: () -> Unit, aoAjustes: () -> Unit) {
    CartaoAviso(
        Icones.Microfone, "Deixe o Orfeu ouvir",
        "Para saber se a corda está afinada, o Orfeu escuta pelo microfone. Nada é gravado nem enviado.",
    ) {
        val c = LocalCores.current
        if (negadoDeVez) {
            Text(
                "O celular bloqueou o microfone para o Orfeu. Abra os ajustes, toque em Permissões e ligue o Microfone.",
                fontSize = 17.sp, lineHeight = 24.sp, color = c.texto,
            )
            BotaoOuro("Abrir os ajustes do celular", Modifier.fillMaxWidth(), onClick = aoAjustes)
        } else {
            // Avisa antes: a pergunta do Android fala em "gravar áudio" e assustava.
            Text(
                "O celular vai perguntar se pode \u201cgravar áudio\u201d. Pode permitir: o Orfeu só escuta.",
                fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = c.texto,
            )
            BotaoOuro("Permitir o microfone", Modifier.fillMaxWidth(), onClick = aoPermitir)
        }
        Text("Sem o microfone, toque em “Tocar a nota” e afine de ouvido.", fontSize = 16.sp, lineHeight = 22.sp, color = c.apoio)
    }
}

@Composable
private fun CartaoAviso(icone: ImageVector, titulo: String, texto: String, botoes: @Composable () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(RAIO_CARTAO)
    Column(
        Modifier.fillMaxWidth().background(c.cartao, forma).border(BORDA, c.linha, forma).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val selo: @Composable () -> Unit = {
            Box(Modifier.size(44.dp).background(c.ouro.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(icone, contentDescription = null, tint = c.ouro, modifier = Modifier.size(24.dp))
            }
        }
        if (LocalDensity.current.fontScale > 1.3f) {
            // letra grande: o título ocupa a largura toda, com o selo em cima
            selo()
            Text(titulo, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, color = c.texto, modifier = Modifier.semantics { heading() })
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                selo()
                Text(titulo, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, color = c.texto, modifier = Modifier.weight(1f).semantics { heading() })
            }
        }
        Text(texto, fontSize = 17.sp, lineHeight = 24.sp, color = c.apoio)
        botoes()
    }
}

// ---------------------------------------------------------------------------------------------
// Ícones só desta tela (mesmo traço do Lucide)

private fun icone(nome: String, vararg caminhos: String): ImageVector {
    val b = ImageVector.Builder(name = nome, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    for (d in caminhos) {
        b.addPath(
            PathParser().parsePathString(d).toNodes(), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2.5f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
    }
    return b.build()
}

private val SetaCima = icone("cima", "M5 12l7-7 7 7", "M12 19V5")
private val SetaBaixo = icone("baixo", "M12 5v14", "M19 12l-7 7-7-7")
private val Visto = icone("visto", "M20 6L9 17l-5-5")

// ---------------------------------------------------------------------------------------------
// Utilidades

/** A Activity por trás do contexto do Compose (para saber se a permissão foi negada de vez). */
private fun Context.atividade(): Activity? {
    var x: Context? = this
    while (x is ContextWrapper) {
        if (x is Activity) return x
        x = x.baseContext
    }
    return null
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

/** Cor de cada estado do afinador. */
private fun Cores.corDoEstado(e: Estado): Color = when (e) {
    Estado.OUVINDO -> ouvindo
    Estado.GRAVE -> grave
    Estado.AGUDO -> agudo
    Estado.QUASE, Estado.AFINADO, Estado.TUDO -> afinado
}

/** "Sol#" vira "Sol sustenido (Sol♯)" nas frases (o "#" sozinho não dizia nada para quem não lê cifra). */
private fun notaEscrita(nome: String): String = if (nome.contains('#')) "${notaFalada(nome)} (${notaVisivel(nome)})" else nome

/** Título pequeno de cada grupo do topo ("Instrumento", "Afinação"). */
@Composable
private fun RotuloGrupo(texto: String) {
    Text(texto, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = LocalCores.current.texto, modifier = Modifier.semantics { heading() })
}

/** "Cebolão em Mi ▾" embaixo do título "Afinação": tocar abre a lista das afinações. */
@Composable
private fun SeletorAfinacao(nomes: List<String>, atual: Int, escolher: (Int) -> Unit) {
    val c = LocalCores.current
    var aberto by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().heightIn(min = ALVO_MIN).toqueVivo().clip(RoundedCornerShape(RAIO_BOTAO)).background(c.cartao)
                .border(BORDA, c.linha, RoundedCornerShape(RAIO_BOTAO))
                .clickable(role = Role.Button, onClickLabel = "Escolher a afinação") { aberto = true }
                .semantics { contentDescription = "Afinação: ${nomes.getOrElse(atual) { "" }}" }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                nomes.getOrElse(atual) { "" }, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold,
                color = c.texto, modifier = Modifier.weight(1f),
            )
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = c.ouro, modifier = Modifier.size(28.dp))
        }
        DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }, containerColor = c.barra) {
            nomes.forEachIndexed { i, nome ->
                DropdownMenuItem(
                    text = {
                        Text(
                            nome, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = if (i == atual) FontWeight.Bold else FontWeight.Normal,
                            color = if (i == atual) c.ouro else c.texto,
                        )
                    },
                    onClick = { aberto = false; escolher(i) },
                    modifier = Modifier.heightIn(min = ALVO_MIN),
                    trailingIcon = if (i == atual) { { Icon(Visto, contentDescription = "escolhida", tint = c.ouro) } } else null,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Escolha do instrumento e da afinação

/** Nomes curtos, só para caber na tela estreita (o leitor de tela lê sempre o nome inteiro). */
private val CURTOS = listOf("Violão", "Viola", "Cavaco")

/**
 * Violão | Viola caipira | Cavaquinho: três partes da mesma largura. Se algum nome não couber, todos aparecem
 * encurtados ("Viola", "Cavaco"). Escolhido: fundo de cartão, borda ouro de 2 dp e texto ouro.
 */
@Composable
private fun SeletorInstrumento(atual: Int, escolher: (Int) -> Unit) {
    val c = LocalCores.current
    val medidor = rememberTextMeasurer()
    val estilo = TextStyle(fontSize = spAte(17f, 1.3f), fontWeight = FontWeight.Bold)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val vao = 6.dp
        val parte = (maxWidth - vao * 2) / 3
        val folgaPx = with(LocalDensity.current) { (parte - 12.dp).toPx() }
        val cabeInteiro = INSTRUMENTOS.all { medidor.measure(it.nome, estilo).size.width <= folgaPx }
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(vao)) {
            INSTRUMENTOS.forEachIndexed { i, ins ->
                val ativo = i == atual
                val forma = RoundedCornerShape(RAIO_BOTAO)
                Box(
                    Modifier.weight(1f).heightIn(min = ALVO_MIN).toqueVivo().clip(forma).background(c.cartao)
                        .border(if (ativo) BORDA_SELECAO else BORDA, if (ativo) c.ouro else c.linha, forma)
                        .selectable(selected = ativo, role = Role.RadioButton) { escolher(i) }
                        .semantics { contentDescription = "Instrumento: ${ins.nome}" }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (cabeInteiro) ins.nome else CURTOS.getOrElse(i) { ins.nome }, style = estilo,
                        color = if (ativo) c.ouro else c.texto, maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** Letra grande: "Viola caipira · Cebolão em Mi" numa linha, com "Trocar" ao lado (abre a folha de escolha). */
@Composable
private fun LinhaInstrumento(texto: String, trocar: () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(RAIO_BOTAO)
    Row(
        Modifier.fillMaxWidth().heightIn(min = ALVO_MIN).clip(forma).background(c.cartao).border(BORDA, c.linha, forma)
            .clickable(role = Role.Button, onClickLabel = "Trocar o instrumento", onClick = trocar)
            .semantics(mergeDescendants = true) { contentDescription = "$texto. Trocar o instrumento" }
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, fontSize = spAte(17f, 1.3f), lineHeight = spAte(21f, 1.3f), fontWeight = FontWeight.Bold, color = c.texto, modifier = Modifier.weight(1f))
        Text(
            "Trocar", fontSize = spAte(17f, 1.3f), fontWeight = FontWeight.Bold, color = c.ouro, maxLines = 1, softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

/** Folha que sobe por baixo com os instrumentos e, na viola, as afinações (uma opção por linha). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolhaInstrumento(inst: Int, afin: Int, fechar: () -> Unit, escolher: (Int, Int) -> Unit) {
    val c = LocalCores.current
    val estado = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = fechar, sheetState = estado, containerColor = c.barra, contentColor = c.texto) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RotuloGrupo("Instrumento")
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                INSTRUMENTOS.forEachIndexed { i, ins -> OpcaoFolha(ins.nome, i == inst) { escolher(i, 0); if (INSTRUMENTOS[i].afinacoes.size == 1) fechar() } }
            }
            val atual = INSTRUMENTOS[inst.coerceIn(0, INSTRUMENTOS.size - 1)]
            if (atual.afinacoes.size > 1) {
                Spacer(Modifier.height(4.dp))
                RotuloGrupo("Afinação")
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    atual.afinacoes.forEachIndexed { k, a -> OpcaoFolha(a.nome, k == afin) { escolher(inst, k); fechar() } }
                }
            }
            Spacer(Modifier.height(4.dp))
            BotaoOuro("Pronto", Modifier.fillMaxWidth(), onClick = fechar)
        }
    }
}

@Composable
private fun OpcaoFolha(texto: String, ativo: Boolean, onClick: () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(RAIO_BOTAO)
    Row(
        Modifier.fillMaxWidth().heightIn(min = ALVO_MIN).toqueVivo().clip(forma).background(c.cartao)
            .border(if (ativo) BORDA_SELECAO else BORDA, if (ativo) c.ouro else c.linha, forma)
            .selectable(selected = ativo, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, fontSize = spAte(18f, 1.4f), lineHeight = spAte(23f, 1.4f), fontWeight = FontWeight.Bold, color = if (ativo) c.ouro else c.texto, modifier = Modifier.weight(1f))
        if (ativo) Icon(Visto, contentDescription = null, tint = c.ouro, modifier = Modifier.size(22.dp))
    }
}

/** "Afinação recomeçada. Desfazer" por 5 s depois do "Recomeçar". */
@Composable
private fun AvisoDesfazer(texto: String, desfazer: () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(RAIO_BOTAO)
    Row(
        Modifier.fillMaxWidth().background(c.cartao, forma).border(BORDA, c.linha, forma)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, fontSize = spAte(16f, 1.3f), lineHeight = spAte(21f, 1.3f), color = c.texto, modifier = Modifier.weight(1f))
        TextButton(onClick = desfazer, modifier = Modifier.heightIn(min = ALVO_MIN)) {
            Text("Desfazer", fontSize = spAte(16f, 1.3f), fontWeight = FontWeight.Bold, color = c.ouro, maxLines = 1, softWrap = false)
        }
    }
}
