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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.ui.unit.Constraints
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.State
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
import app.orfeu.tuner.Analisador
import app.orfeu.tuner.Estado
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.INSTRUMENTOS_VISIVEIS
import app.orfeu.tuner.instrumentoValido
import app.orfeu.tuner.Instrumento
import app.orfeu.tuner.Leitura
import app.orfeu.tuner.Microfone
import app.orfeu.tuner.Tendencia
import app.orfeu.tuner.centsTexto
import app.orfeu.tuner.frequencia
import app.orfeu.tuner.hzFalado
import app.orfeu.tuner.hzTexto
import app.orfeu.tuner.letraDaNota
import app.orfeu.tuner.nomeDaNota
import app.orfeu.tuner.oitavaDe
import app.orfeu.tuner.tendencia
import app.orfeu.tuner.texto
import app.orfeu.tuner.faixaDoDesvio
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
import app.orfeu.ui.components.tamanhoIcone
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
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.fillMaxHeight
import app.orfeu.ui.theme.AtkinsonMono
import app.orfeu.ui.theme.MARGEM
import app.orfeu.ui.theme.RAIO_CHIP
import app.orfeu.ui.theme.RAIO_TARRAXA
import app.orfeu.ui.theme.Tipo
import app.orfeu.ui.theme.ilha
import kotlinx.coroutines.launch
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
    val pontos by vm.rastroPontos.collectAsState()
    // "Remover animações" do Android: tudo fica parado no estado final.
    val semAnimacao = !animacoesLigadas()

    val instIdx = instrumentoValido(l.instrumento)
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
    // Modo livre: qualquer nota, de qualquer instrumento (sem cordas). A nota é a mais perto do que soa.
    val livre = l.livre
    val notaLivre = if (livre && l.notaLivre >= 0) nomeDaNota(l.notaLivre) else null

    // Corda que acabou de afinar: a faixa verde engrossa um instante, a nota cresce um pouco e o celular vibra
    // (não ao voltar para a tela).
    var festaVista by remember { mutableIntStateOf(l.festa) }
    val brilho = remember { Animatable(0f) }
    // "Afinou": a corda daquela tarraxa vibra uma vez (400 ms) e, 600 ms depois, a próxima tarraxa pulsa em bronze
    // para sugerir a próxima corda. Sem animações: só o ✓ aparece (o resto fica parado).
    val vibra = remember { Animatable(1f) }
    var cordaVibra by remember { mutableIntStateOf(-1) }
    val pulso = remember { Animatable(0f) }
    var cordaPulsa by remember { mutableIntStateOf(-1) }
    // "Afinou": um anel verde sai da nota até a borda da boca do violão, uma vez (discreto, sem confete)
    val onda = remember { Animatable(1f) }
    val leituraAgora by rememberUpdatedState(l)
    LaunchedEffect(l.festa) {
        val f = l.festa
        if (f == festaVista) return@LaunchedEffect
        festaVista = f
        if (f <= 0) return@LaunchedEffect
        vibrar(ctx, longo = l.estado == Estado.TUDO)
        if (!semAnimacao) {
            cordaVibra = l.corda
            launch {
                vibra.snapTo(0f)
                vibra.animateTo(1f, tween(400, easing = LinearEasing))
            }
            if (l.estado != Estado.TUDO && !l.livre) {
                launch {
                    delay(1000)
                    val agora = leituraAgora
                    val prox = agora.corda.takeIf { it !in agora.afinadas && agora.estado != Estado.TUDO } ?: return@launch
                    cordaPulsa = prox
                    repeat(2) {
                        pulso.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
                        pulso.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
                    }
                    cordaPulsa = -1
                }
            }
            launch {
                onda.snapTo(0f)
                onda.animateTo(1f, tween(if (l.estado == Estado.TUDO) 1100 else 800, easing = LinearEasing))
            }
            brilho.snapTo(0f)
            brilho.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
            brilho.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
        }
    }

    val cor by animateColorAsState(c.corDoEstado(l.estado), if (semAnimacao) snap() else tween(300), label = "cor")
    val todas = acesas >= n
    val tocando = l.tocandoNota in 0 until n
    val notaTocando = if (livre) notaLivre ?: cd.nome else af.cordas.getOrElse(l.tocandoNota) { cd }.nome
    // Quanto falta, em palavras ("bem", "um pouco", "só um pouquinho"), com uma folga para a frase não piscar
    // quando o desvio fica perto de um limite.
    val faixaAntes = remember { IntArray(1) { -1 } }
    val faixa = faixaDoDesvio(l.cents, faixaAntes[0]).also { faixaAntes[0] = it }
    // Ouvindo há muito tempo sem nenhum som claro: talvez o celular esteja longe ou o microfone abafado.
    var semSom by remember { mutableStateOf(false) }
    val esperando = permitido && mic == Microfone.LIGADO && l.estado == Estado.OUVINDO && !l.soando && l.tocandoNota !in 0 until n
    LaunchedEffect(esperando, l.festa, corda, instIdx, livre) {
        semSom = false
        if (!esperando) return@LaunchedEffect
        delay(12_000)
        semSom = true
    }
    val (frase, sub) = if (livre) recadoLivre(l.estado, notaLivre, faixa, tocando, semSom)
        else recadoDasCordas(l.estado, faixa, tocando, semSom, auto, inst.emPares, cd, notaTocando, todas)
    // Todos os recados que podem aparecer aqui (mesmo instrumento, corda e modo): o bloco do recado reserva a altura
    // do maior deles, e o que vem embaixo (hertz, tarraxas, botões) não pula quando a frase troca.
    val possiveis = remember(livre, instIdx, afIdx, corda, auto) {
        if (livre) recadosLivresPossiveis() else recadosDasCordasPossiveis(auto, inst.emPares, cd, af.cordas)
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
    // Trocou o instrumento ou a afinação: o "Desfazer" não traz nada de volta (era de outras cordas), então sai.
    LaunchedEffect(instIdx, afIdx) { desfazerVez = 0 }
    val grande = LocalDensity.current.fontScale > 1.3f

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = MARGEM, vertical = if (grande) 8.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(if (grande) 10.dp else 16.dp),
    ) {
        // ---- Topo: título, instrumento e afinação (o "Lá 440 Hz" fica só nos Ajustes)
        val tamTitulo = spAte(28f, 1.4f)
        Text(
            "Afinar", style = Tipo.titulo28.copy(fontSize = tamTitulo, lineHeight = tamTitulo * 1.2f), color = c.texto,
            modifier = Modifier.semantics { heading() },
        )
        if (livre) {
            // Modo livre: no lugar dos instrumentos, uma linha que diz o modo e volta para as cordas.
            LinhaInstrumento("Qualquer nota (modo livre)", acao = "Voltar", rotuloAcao = "Voltar para as cordas do ${inst.nome.lowercase()}") {
                vm.modoLivre(false)
            }
        } else if (grande) {
            // Letra grande: instrumento e afinação numa linha só, e a escolha abre numa folha (sobra lugar para a roseta).
            LinhaInstrumento(inst.nome + if (inst.afinacoes.size > 1) " · ${af.nome}" else "") { trocarAberto = true }
        } else {
            SeletorInstrumento(instIdx) { vm.escolher(it, vm.afinacaoGuardada(it)) }
            if (inst.afinacoes.size > 1) {
                // Um seletor só ("Cebolão em Mi ▾") no lugar de uma fileira de botões por afinação.
                SeletorAfinacao(inst.afinacoes.map { it.nome }, afIdx) { vm.escolher(instIdx, it) }
            }
        }

        // Sem o microfone, o pedido vem antes da roseta: o botão "Permitir o microfone" aparece sem rolar
        // (em 320 × 600 dp com letra 2.0 ele ficava lá embaixo, depois da roseta).
        if (!permitido) {
            CartaoMicrofone(negadoDeVez = negado && negadoDeVez, aoPermitir = { pedir.launch(Manifest.permission.RECORD_AUDIO) }, aoAjustes = { abrirAjustesDoApp(ctx) })
        }

        // ---- Roseta: a escala de cents é o anel de tesselas e a nota fica dentro da boca do violão
        val (notaRoseta, rotuloRoseta) = when {
            !livre -> cd.nome to if (inst.emPares) "${cd.numero.replace('ª', 'º')} par" else "${cd.numero} corda"
            l.notaLivre >= 0 -> nomeDaNota(l.notaLivre) to "${letraDaNota(l.notaLivre).replace('#', '♯')} · oitava ${oitavaDe(l.notaLivre)}"
            else -> "—" to "qualquer nota"
        }
        Roseta(
            l, notaRoseta, rotuloRoseta, cor,
            ativo = ouvindo && !tocando, brilho = brilho.value, onda = onda.value, semAnimacao = semAnimacao,
        )

        // ---- Recado (ou o pedido do microfone)
        when {
            !permitido -> {}
            mic == Microfone.FALHOU -> CartaoAviso(
                Icones.Microfone, "O microfone não respondeu",
                "Feche outros apps que estejam usando o microfone (chamada, gravador) e tente de novo.",
            ) { BotaoOuro("Tentar de novo", Modifier.fillMaxWidth()) { vm.iniciar() } }
            else -> Recado(
                l.estado, frase, sub, cor, ouvindo = ouvindo && !tocando && l.estado == Estado.OUVINDO,
                tocando = tocando && l.estado == Estado.OUVINDO, semAnimacao, possiveis,
            )
        }

        // ---- Analisador: a frequência ouvida, a da corda e o rastro do ponteiro nos últimos segundos
        if (permitido && mic != Microfone.FALHOU) {
            val alvos = when {
                livre -> if (l.notaLivre >= 0) listOf(frequencia(l.notaLivre, ajustes.la)) else emptyList()
                else -> cd.alvos.map { frequencia(it, ajustes.la) }
            }
            PainelHz(l, pontos, alvos, ajustes.la, cor, semAnimacao)
        }

        // ---- Cordas: quantas faltam e a cabeça do instrumento com as tarraxas onde elas estão de verdade
        if (!livre) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Progresso(n, if (tudo) (0 until n).toSet() else l.afinadas, acesas, inst.emPares)
            CabecaInstrumento(
                af, inst.emPares, l, corda, semAnimacao,
                cordaVibra = if (vibra.value < 1f) cordaVibra else -1, vibra = vibra.value,
                cordaPulsa = cordaPulsa, pulso = pulso.value,
            ) { vm.escolherCorda(it) }
        }

        // ---- Ações
        val notaOuvir = if (livre) notaLivre else cd.nome
        val recomecar: () -> Unit = { vm.recomecar(); desfazerVez++ }
        // Um embaixo do outro, com 16 dp entre eles: lado a lado o "Recomeçar" quebrava no meio da palavra e
        // ficava fácil tocar no errado.
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (notaOuvir != null) {
                val ouvirTexto = if (tocando && (livre || l.tocandoNota == corda)) "Tocando…" else "Tocar a nota ${notaVisivel(notaOuvir)}"
                val ouvirDesc = "Tocar a nota ${notaFalada(notaOuvir)} pelo alto-falante, para afinar de ouvido"
                // "Tocando…" e "Tocar a nota Sol♯" ocupam a mesma altura (com letra grande o segundo quebra em duas linhas)
                Acao(
                    Icones.Som, ouvirTexto, ouvirDesc, Modifier.fillMaxWidth(),
                    reservar = listOf("Tocando…", "Tocar a nota ${notaVisivel(notaOuvir)}"),
                ) { vm.tocarNota(if (livre) 0 else corda) }
            }
            if (!livre) {
                Acao(Icones.Recomecar, "Recomeçar", "Recomeçar a afinação de todas as cordas", Modifier.fillMaxWidth(), onClick = recomecar)
                Acao(
                    Icones.Nota, "Afinar outro instrumento", "Modo livre: afinar qualquer nota, de qualquer instrumento",
                    Modifier.fillMaxWidth(),
                ) { vm.modoLivre(true) }
            }
        }
        if (desfazerVez > 0) {
            AvisoDesfazer("Afinação recomeçada.") { vm.desfazerRecomecar(); desfazerVez = 0 }
        }
        Text(
            when {
                livre -> "Bom para bandolim, baixo ou violino: toque uma nota de cada vez. O Orfeu mostra a nota mais perto, os hertz e quanto falta."
                auto -> "O Orfeu reconhece a corda sozinho. Para escolher uma, toque na tarraxa dela."
                inst.emPares -> "O Orfeu passa sozinho para o próximo par. Para escolher um, toque na tarraxa dele."
                else -> "Escolha a corda na tarraxa dela e toque só essa corda."
            },
            // até 150%: com a letra no dobro a dica ocupava a tela toda
            style = Tipo.apoio.copy(fontSize = spAte(16f, 1.5f), lineHeight = spAte(22f, 1.5f)), color = c.apoio,
        )
    }

    if (trocarAberto) {
        FolhaInstrumento(instIdx, afIdx, fechar = { trocarAberto = false }, aoLivre = { vm.modoLivre(true) }) { i, a -> vm.escolher(i, if (a < 0) vm.afinacaoGuardada(i) else a) }
    }
}

// ---------------------------------------------------------------------------------------------
// Roseta: anel de tesselas (escala de −50 a +50 cents no arco de cima) em volta da boca do violão

/** Tesselas da escala (arco de cima). A do meio (10) é o ponto certo. Cada uma vale 5 cents. */
private const val TESSELAS = 21

/** Casas do tabuleiro de marchetaria da metade de baixo (só enfeite, como a roseta de Torres). */
private const val CASAS_TABULEIRO = 30

/** Índice contínuo da tessela para um desvio em cents: −50 → 0, 0 → 10, +50 → 20. */
internal fun indiceTessela(cents: Float): Float = (cents.coerceIn(-50f, 50f) / 5f) + (TESSELAS - 1) / 2f

/** Ângulo (graus, 0 = direita, sentido horário) do meio da tessela de índice contínuo [i]. 180° = esquerda. */
private fun anguloTessela(i: Float): Float = 180f + (i + 0.5f) * 180f / TESSELAS

@Composable
private fun Roseta(l: Leitura, nota: String, rotulo: String, cor: Color, ativo: Boolean, brilho: Float, onda: Float, semAnimacao: Boolean) {
    val c = LocalCores.current
    // No claro a roseta fica num creme escurecido (antes era uma ilha preta no meio da tela clara).
    val k = c.roseta()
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
    val presenca by animateFloatAsState(if (medindo) 1f else 0.45f, if (semAnimacao) snap() else tween(400), label = "presenca")
    // Enquanto ouve sem som: o ponteiro "respira" de leve no meio (±1 tessela, 1,2 s), para mostrar que está ligado.
    var respiro = 0f
    if (ativo && !medindo && !semAnimacao) {
        val inf = rememberInfiniteTransition(label = "respiro")
        respiro = inf.animateFloat(-1f, 1f, infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "r").value
    }
    // Aproximação: as tesselas entre o ponteiro e o alvo clareiam uma por uma (120 ms por tessela).
    val meio = (TESSELAS - 1) / 2
    val idxPonteiro = indiceTessela(cents).roundToInt().coerceIn(0, TESSELAS - 1)
    val entre = if (medindo && !noPonto) abs(idxPonteiro - meio) - 1 else 0
    val clareadas by animateFloatAsState(
        entre.coerceAtLeast(0).toFloat(),
        if (semAnimacao) snap() else tween(120 * maxOf(1, entre), easing = LinearEasing), label = "clareadas",
    )

    val descricao = when {
        l.livre && l.notaLivre < 0 -> "Afinador livre: esperando uma nota"
        !medindo -> "Afinador: ${notaFalada(nota)}, $rotulo, esperando o som"
        noPonto -> "Afinador: ${notaFalada(nota)} afinado"
        else -> {
            val d = abs(l.cents).roundToInt()
            "Afinador: ${notaFalada(nota)}, $d ${if (d == 1) "cent" else "cents"} ${if (l.cents < 0) "abaixo" else "acima"} do ponto"
        }
    }
    val medidor = rememberTextMeasurer()
    val tessela = k.tessela
    val clara = lerp(k.tessela, k.apoio, 0.32f)
    val verde = k.verde
    val corPonteiro = lerp(k.tessela, cor, presenca)

    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = descricao }, horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            // Tamanho fixo em dp (não cresce com a letra): a roseta é a peça principal e já é grande.
            val diam = minOf(maxWidth * 0.66f, 250.dp).coerceAtLeast(190.dp).coerceAtMost(maxWidth)
            Box(Modifier.size(diam)) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    val centro = Offset(size.width / 2f, size.height / 2f)
                    fun ponto(a: Float, raio: Float): Offset {
                        val rad = a * PI.toFloat() / 180f
                        return Offset(centro.x + cos(rad) * raio, centro.y + sin(rad) * raio)
                    }
                    val px = 1.dp.toPx()
                    // ilha escura no tema claro (no escuro é da cor do fundo e não aparece)
                    if (c.claro) drawCircle(k.fundo, r, centro)
                    // filete de fora
                    drawCircle(k.filete, r - 2 * px, centro, style = Stroke(1.2f * px))
                    val rFora = r - 8 * px
                    val rDentro = r * 0.69f
                    val vaoGraus = 1.3f
                    // escala de cents: 21 tesselas no arco de cima
                    for (i in 0 until TESSELAS) {
                        val a0 = 180f + i * 180f / TESSELAS + vaoGraus / 2
                        val varre = 180f / TESSELAS - vaoGraus
                        val distancia = abs(i - meio)
                        val noCaminho = medindo && !noPonto && i != idxPonteiro && distancia >= 1 &&
                            ((idxPonteiro < meio && i in (idxPonteiro + 1) until meio) || (idxPonteiro > meio && i in (meio + 1) until idxPonteiro)) &&
                            (abs(idxPonteiro - i) <= clareadas + 0.5f)
                        val corT = when {
                            i == meio -> lerp(k.fundo, verde, acende)
                            i == idxPonteiro && medindo -> corPonteiro
                            noCaminho -> clara
                            else -> tessela
                        }
                        val fora = if (i == meio) rFora + 4 * px * (1f + brilho) else rFora
                        drawSetor(corT, centro, rDentro, fora, a0, varre)
                        if (i == meio) {
                            // a tessela-alvo leva contorno verde (é a única com moldura): mais grossa no instante em que afina
                            drawSetor(verde, centro, rDentro, fora, a0, varre, Stroke((2f + 1.5f * brilho) * px))
                        }
                    }
                    // marcas de 10 em 10 cents, por dentro do anel
                    for (i in 0 until TESSELAS step 5) {
                        val a = anguloTessela(i.toFloat())
                        drawLine(k.apoio, ponto(a, rDentro - 4 * px), ponto(a, rDentro - 10 * px), strokeWidth = 1.5f * px)
                    }
                    // metade de baixo: tabuleiro de marchetaria (decorativo, sem informação)
                    val rMeio = (rDentro + rFora) / 2f
                    for (i in 0 until CASAS_TABULEIRO) {
                        val a0 = i * 180f / CASAS_TABULEIRO
                        val varre = 180f / CASAS_TABULEIRO
                        drawSetor(if (i % 2 == 0) k.sup2 else k.sup, centro, rDentro, rMeio, a0, varre)
                        drawSetor(if (i % 2 == 0) k.sup else k.sup2, centro, rMeio, rFora, a0, varre)
                    }
                    // ponteiro: um ponto do lado de fora do anel, com contorno de Ébano, que anda liso (a tessela marca a casa)
                    if (medindo || ativo) {
                        val a = anguloTessela(indiceTessela(cents) + respiro)
                        val cabeca = ponto(a, r - 3 * px)
                        drawCircle(k.fundo, radius = 7.5f * px, center = cabeca)
                        drawCircle(corPonteiro, radius = 5.5f * px, center = cabeca)
                    }
                    // filete de bronze e boca do violão
                    drawCircle(k.bronze, rDentro - 3 * px, centro, style = Stroke(1f * px))
                    drawCircle(k.boca, rDentro - 6 * px, centro)
                    // o anel do "afinou", de dentro para a borda da boca, sumindo
                    if (onda < 1f) {
                        val e = FastOutSlowInEasing.transform(onda)
                        val rBoca = rDentro - 6 * px
                        drawCircle(verde.copy(alpha = 0.55f * (1f - onda)), rBoca * (0.55f + 0.42f * e), centro, style = Stroke((4f - 2.5f * e) * px))
                    }
                }
                // Nota dentro da boca. Tamanho fixo (não cresce com a letra do celular): já é a maior coisa da tela.
                val raioBoca = diam / 2 * 0.69f - 6.dp
                val escala = 1f + 0.05f * brilho
                // Trocou de corda (ou de nota no modo livre): a nota nova sobe um pouco enquanto aparece, e a velha
                // some. Mostra que a troca aconteceu, sem piscar.
                AnimatedContent(
                    targetState = nota to rotulo,
                    modifier = Modifier.align(Alignment.Center).graphicsLayer { scaleX = escala; scaleY = escala },
                    transitionSpec = {
                        if (semAnimacao) EnterTransition.None togetherWith ExitTransition.None
                        else (fadeIn(tween(220, delayMillis = 60)) + slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it / 8 }) togetherWith
                            fadeOut(tween(140))
                    },
                    contentAlignment = Alignment.Center,
                    label = "nota",
                ) { (nota, rotulo) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val tamNota = (raioBoca.value * (if (nota.length > 3) 0.62f else 0.86f)).coerceIn(40f, 72f)
                    Text(
                        notaVisivel(nota),
                        style = Tipo.notaAfinador.copy(
                            fontSize = with(dens) { tamNota.dp.toSp() }, lineHeight = with(dens) { (tamNota * 1.08f).dp.toSp() },
                        ),
                        color = if (noPonto) k.verde else k.texto, textAlign = TextAlign.Center, maxLines = 1,
                    )
                    // O rótulo cabe na boca: "A♯ · oitava 4" do modo livre diminui um pouco na roseta pequena (320 dp)
                    val tamRotulo = with(dens) {
                        val base = minOf(16.sp.toDp(), 19.dp).toSp()
                        val largura = medidor.measure(rotulo, Tipo.apoio.copy(fontSize = base)).size.width.toDp()
                        val cabe = raioBoca * 2 * 0.8f
                        if (largura <= cabe) base else (base.value * (cabe / largura)).coerceAtLeast(13.dp.toSp().value).sp
                    }
                    Text(
                        rotulo, style = Tipo.apoio.copy(fontSize = tamRotulo, lineHeight = tamRotulo * 1.25f), color = k.apoio,
                        textAlign = TextAlign.Center, maxLines = 1,
                    )
                }
                }
            }
        }
        // "‹ GRAVE · −12 · AGUDO ›" embaixo da roseta: o desvio em número, só quando há nota. O lado em que a corda
        // está acende na cor do recado (não depende só da cor: o número tem o sinal e o recado diz o que fazer).
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            val estilo = Tipo.cota.copy(fontSize = spAte(14f, 1.3f), lineHeight = spAte(18f, 1.3f))
            val estiloNumero = Tipo.cota.copy(fontSize = spAte(20f, 1.3f), lineHeight = spAte(24f, 1.3f), fontWeight = FontWeight.Bold)
            val lado = if (!medindo || noPonto || l.estado == Estado.QUASE) 0 else if (l.cents < 0) -1 else 1
            Text("‹ GRAVE", style = estilo, color = if (lado < 0) cor else c.apoio, maxLines = 1)
            Text(
                zeroLimpo(if (medindo) centsTexto(l.cents).replace('-', '−') else ""), style = estiloNumero,
                color = if (medindo) cor else c.texto,
                textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
            )
            Text("AGUDO ›", style = estilo, color = if (lado > 0) cor else c.apoio, maxLines = 1)
        }
    }
}

/**
 * Cores da roseta. No escuro, as do tema. No claro, um disco de creme escurecido: as tesselas apagadas são enfeite
 * (contraste baixo de propósito, como no escuro); o ponteiro, a tessela-alvo verde, o grave/agudo, o bronze e as
 * marcas ficam a 3:1 ou mais sobre o disco e sobre as tesselas; a nota (texto) a 10:1 sobre a boca.
 */
internal fun Cores.roseta(): Cores = when {
    !claro -> this
    contraste -> copy(
        fundo = Color(0xFFEDE3D1), tessela = Color(0xFFD8CBB3), folhaApagada = Color(0xFFD8CBB3),
        barra = Color(0xFFE2D6C0), cartao = Color(0xFFE2D6C0), sup2 = Color(0xFFD6C8AE), boca = Color(0xFFD9C9AB),
    )
    else -> copy(
        fundo = Color(0xFFE6D9C2), tessela = Color(0xFFD3C4A9), folhaApagada = Color(0xFFD3C4A9),
        barra = Color(0xFFDCCDB2), cartao = Color(0xFFDCCDB2), sup2 = Color(0xFFCFBEA0), boca = Color(0xFFD2BF9F),
    )
}

/** Um setor de anel (tessela) entre [r0] e [r1], começando em [a0] graus e varrendo [varre] graus. */
private fun DrawScope.drawSetor(cor: Color, centro: Offset, r0: Float, r1: Float, a0: Float, varre: Float, estilo: Stroke? = null) {
    val p = Path()
    val fora = Rect(centro.x - r1, centro.y - r1, centro.x + r1, centro.y + r1)
    val dentro = Rect(centro.x - r0, centro.y - r0, centro.x + r0, centro.y + r0)
    p.arcTo(fora, a0, varre, true)
    p.arcTo(dentro, a0 + varre, -varre, false)
    p.close()
    if (estilo != null) drawPath(p, cor, style = estilo) else drawPath(p, cor)
}

// ---------------------------------------------------------------------------------------------
// Recado: o que fazer agora, com seta e texto (nunca só a cor)

@Composable
private fun Recado(
    estado: Estado, frase: String, sub: String, cor: Color, ouvindo: Boolean, tocando: Boolean, semAnimacao: Boolean,
    possiveis: List<RecadoPossivel>,
) {
    val c = LocalCores.current
    val icone = when (estado) {
        Estado.GRAVE -> SetaCima
        Estado.AGUDO -> SetaBaixo
        Estado.AFINADO, Estado.TUDO -> Visto
        Estado.QUASE -> null
        Estado.OUVINDO -> if (tocando) Icones.Som else Icones.Microfone
    }
    val corIcone = if (estado == Estado.OUVINDO) c.apoio else cor
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
            contentDescription = "$frase. $sub"
        },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // A seta fica num círculo de contorno (sem fundo nem brilho), à esquerda da frase.
        SeloDoRecado(estado, icone, corIcone, semAnimacao)
        // A frase cresce só até 130%: a nota da roseta continua sendo a maior coisa da tela.
        val tam = spAte(22f, 1.3f)
        val estFrase = Tipo.instrucao.copy(fontSize = tam, lineHeight = tam * 1.25f)
        val tamSub = spAte(17f, 1.2f)
        val estSub = Tipo.apoio.copy(fontSize = tamSub, lineHeight = tamSub * 1.35f)
        BoxWithConstraints(Modifier.weight(1f)) {
            // A altura do maior recado possível nesta largura e nesta letra (medido, não chutado): trocar de frase
            // (grave, agudo, quase, sem som...) não muda a altura do bloco. Antes cada troca empurrava o resto da
            // tela 50 a 140 dp para cima ou para baixo, várias vezes por segundo enquanto a corda soava.
            val medidor = rememberTextMeasurer()
            val dens = LocalDensity.current
            val largura = constraints.maxWidth
            val reserva = remember(possiveis, largura, estFrase, estSub, dens) {
                with(dens) {
                    val vao = 2.dp.roundToPx()
                    val linhaOuvindo = 2.dp.roundToPx() + maxOf(8.dp.roundToPx(), medidor.measure("ouvindo…", Tipo.apoio).size.height)
                    reservaDoRecado(possiveis) { p ->
                        val cabe = Constraints(maxWidth = largura)
                        medidor.measure(p.frase, estFrase, constraints = cabe).size.height + vao +
                            medidor.measure(p.sub, estSub, constraints = cabe).size.height +
                            (if (p.comOuvindo) vao + linhaOuvindo else 0)
                    }.toDp()
                }
            }
            // A frase nova aparece no lugar da velha (esmaece), sem mexer na altura.
            Crossfade(
                targetState = Triple(frase, sub, ouvindo),
                modifier = Modifier.fillMaxWidth().heightIn(min = reserva),
                animationSpec = if (semAnimacao) snap() else tween(160),
                label = "recado",
            ) { (f, sb, ouv) ->
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(f, style = estFrase, color = if (estado == Estado.OUVINDO) c.texto else cor)
                    Text(sb, style = estSub, color = c.apoio)
                    if (ouv) Ouvindo(semAnimacao)
                }
            }
        }
    }
}

/** Um recado que pode aparecer na tela ([comOuvindo]: com a linha "ouvindo…" embaixo). */
internal data class RecadoPossivel(val frase: String, val sub: String, val comOuvindo: Boolean)

/** A altura a reservar para o recado: a do maior entre os [possiveis], medida por [medir] (px). */
internal fun reservaDoRecado(possiveis: List<RecadoPossivel>, medir: (RecadoPossivel) -> Int): Int =
    possiveis.maxOfOrNull(medir) ?: 0

/**
 * O recado das cordas: o que fazer agora e, embaixo, quanto falta ou o que esperar. [nota] e [notaTocando] sem "#"
 * (viram "Sol sustenido (Sol♯)" aqui). A tela e a reserva de altura ([recadosDasCordasPossiveis]) usam esta conta.
 */
internal fun recadoDasCordas(
    estado: Estado, faixa: Int, tocando: Boolean, semSom: Boolean, auto: Boolean, emPares: Boolean, cd: app.orfeu.tuner.Corda,
    notaTocando: String, todas: Boolean,
): Pair<String, String> {
    val par = "${cd.numero.replace('ª', 'º')} par"
    return when (estado) {
        Estado.OUVINDO -> when {
            tocando -> "Ouça a nota" to "Tocando ${notaEscrita(notaTocando)}. Compare com a sua corda."
            semSom -> (if (auto) "Toque uma corda" else if (emPares) "Toque o $par" else "Toque a ${cd.numero} corda") to
                "Não ouvi a corda ainda. Chegue o celular mais perto e toque com mais força."
            auto -> "Toque uma corda" to "Deixe a corda soar. O Orfeu acha qual é."
            // O Orfeu aceita qualquer uma das duas cordas do par (a fina ou a grossa): a pessoa afina as duas.
            emPares && cd.outra != null -> "Toque o $par" to "Afine a fina e a grossa do par, uma de cada vez. O Orfeu reconhece as duas."
            emPares -> "Toque o $par" to "Afine as duas cordas do par, uma de cada vez (as duas têm a mesma nota)."
            else -> "Toque a ${cd.numero} corda" to "Toque o ${notaEscrita(cd.nome)} e deixe soar."
        }
        Estado.GRAVE, Estado.AGUDO -> recadoDeAjuste(estado == Estado.GRAVE, faixa, notaEscrita(cd.nome))
        Estado.QUASE -> "Quase lá…" to "No ponto. Segure assim e deixe a corda soar."
        Estado.AFINADO -> "Afinado!" to when {
            todas -> "Todas as cordas estão afinadas."
            auto -> "Muito bem. Agora toque a próxima corda."
            emPares -> "Muito bem. Já vou para o próximo par."
            else -> "Muito bem. Já vou para a próxima corda."
        }
        Estado.TUDO -> "Tudo afinado!" to "Pronto para tocar. Bom som!"
    }
}

/** Todos os recados que podem aparecer para a corda [cd] (cada estado, faixa, sem som, tocando a nota de cada corda). */
internal fun recadosDasCordasPossiveis(auto: Boolean, emPares: Boolean, cd: app.orfeu.tuner.Corda, cordas: List<app.orfeu.tuner.Corda>): List<RecadoPossivel> {
    val r = LinkedHashSet<RecadoPossivel>()
    for (e in Estado.entries) for (faixa in 0..2) for (semSom in listOf(false, true)) for (todas in listOf(false, true)) {
        r += recadoDasCordas(e, faixa, false, semSom, auto, emPares, cd, cd.nome, todas).let { (f, s) -> RecadoPossivel(f, s, e == Estado.OUVINDO) }
        for (outra in cordas) {
            r += recadoDasCordas(e, faixa, true, semSom, auto, emPares, cd, outra.nome, todas).let { (f, s) -> RecadoPossivel(f, s, false) }
        }
    }
    return r.toList()
}

/** Todos os recados do modo livre (qualquer nota: as doze, e ainda sem nota). */
internal fun recadosLivresPossiveis(): List<RecadoPossivel> {
    val r = LinkedHashSet<RecadoPossivel>()
    val notas = listOf<String?>(null) + (0 until 12).map { nomeDaNota(60 + it) }
    for (e in Estado.entries) for (faixa in 0..2) for (semSom in listOf(false, true)) for (tocando in listOf(false, true)) for (n in notas) {
        val (f, s) = recadoLivre(e, n, faixa, tocando, semSom)
        r += RecadoPossivel(f, s, e == Estado.OUVINDO && !tocando)
    }
    return r.toList()
}

/**
 * O selo redondo do recado.
 * - Aperte / Solte: a seta empurra de leve para o lado de girar (2 dp, devagar).
 * - Quase lá: o contorno vai se fechando no tempo que o Orfeu espera para confirmar (o mesmo do AfinadorVM),
 *   então "segure assim" tem um fim que se vê.
 * - Afinado: o ✓ se desenha uma vez.
 * Sem animações do Android: tudo parado no estado final.
 */
@Composable
private fun SeloDoRecado(estado: Estado, icone: ImageVector?, cor: Color, semAnimacao: Boolean) {
    val c = LocalCores.current
    val quase = estado == Estado.QUASE
    val afinado = estado == Estado.AFINADO || estado == Estado.TUDO
    val segurar = remember { Animatable(if (quase) 1f else 0f) }
    LaunchedEffect(quase) {
        if (!quase) { segurar.snapTo(0f); return@LaunchedEffect }
        if (semAnimacao) { segurar.snapTo(1f); return@LaunchedEffect }
        segurar.snapTo(0f)
        segurar.animateTo(1f, tween(ESPERA_AFINADO_MS, easing = LinearEasing))
    }
    val traco = remember { Animatable(if (afinado) 1f else 0f) }
    LaunchedEffect(afinado) {
        if (!afinado) { traco.snapTo(0f); return@LaunchedEffect }
        if (semAnimacao || traco.value >= 1f) { traco.snapTo(1f); return@LaunchedEffect }
        traco.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
    }
    var empurra = 0f
    if (!semAnimacao && (estado == Estado.GRAVE || estado == Estado.AGUDO)) {
        val inf = rememberInfiniteTransition(label = "empurra")
        empurra = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "e").value
    }
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val px = 1.dp.toPx()
            val r = size.minDimension / 2f - 1.5f * px
            when {
                quase -> {
                    drawCircle(cor.copy(alpha = 0.3f), r, style = Stroke(2f * px))
                    drawArc(cor, -90f, 360f * segurar.value, false, Offset(center.x - r, center.y - r), Size(2 * r, 2 * r), style = Stroke(3f * px, cap = StrokeCap.Round))
                }
                afinado -> {
                    drawCircle(cor, r, style = Stroke(2f * px))
                    // ✓ desenhado aos poucos (o mesmo traço do ícone Visto: 20,6 → 9,17 → 4,12 numa caixa de 24)
                    val k = size.minDimension / 24f
                    val p = Path().apply { moveTo(6.5f * k, 12.5f * k); lineTo(10f * k, 16f * k); lineTo(17.5f * k, 8f * k) }
                    val medida = PathMeasure().apply { setPath(p, false) }
                    val parte = Path()
                    medida.getSegment(0f, medida.length * traco.value, parte, true)
                    drawPath(parte, cor, style = Stroke(2.5f * px, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
                }
                else -> drawCircle(cor, r, style = Stroke(2f * px))
            }
        }
        if (icone != null && !quase && !afinado) {
            val lado = if (estado == Estado.GRAVE) -1f else 1f
            Icon(
                icone, contentDescription = null, tint = cor,
                modifier = Modifier.size(24.dp).graphicsLayer { translationY = lado * empurra * 2.dp.toPx() },
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Analisador: quantos hertz soam, quantos a corda pede e o rastro do ponteiro

/** Altura do rastro (não cresce com a letra: é desenho). */
private val ALTURA_RASTRO = 64.dp

/**
 * Painel da bancada com dois mostradores ("OUVINDO 110,2 Hz" e "ALVO 110,0 Hz") e, embaixo, o rastro do ponteiro:
 * os últimos ~3 segundos de desvio, na mesma escala da roseta (grave à esquerda, agudo à direita, faixa verde no
 * meio), o mais novo em cima. Uma linha que desce reta pela faixa verde é nota firme no ponto; torta é nota ainda
 * andando. Embaixo, em palavras: firme, subindo, descendo ou balançando (o leitor de tela lê o mesmo).
 * [alvos]: frequências certas da corda (duas nos pares oitavados da viola), usadas enquanto não há som.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PainelHz(l: Leitura, pontos: FloatArray, alvos: List<Double>, la: Int, cor: Color, semAnimacao: Boolean) {
    val c = LocalCores.current
    val medindo = l.estado != Estado.OUVINDO && l.hz > 0
    val ouvidoHz = if (medindo) l.hz else 0.0
    val alvoTexto = when {
        medindo && l.alvoHz > 0 -> hzTexto(l.alvoHz)
        alvos.isEmpty() -> "— Hz"
        else -> alvos.joinToString(" ou ") { hzTexto(it) }
    }
    val alvoFalado = when {
        medindo && l.alvoHz > 0 -> hzFalado(l.alvoHz)
        alvos.isEmpty() -> "a nota que você tocar"
        else -> alvos.joinToString(" ou ") { hzFalado(it) }
    }
    val tend = tendencia(pontos)
    val descricao = buildString {
        append(if (medindo) "Frequência ouvida: ${hzFalado(ouvidoHz)}${if (!l.soando) ", a última" else ""}. " else "Ainda sem som. ")
        append("Alvo: $alvoFalado. ")
        if (tend != Tendencia.POUCO) append("Nos últimos segundos: ${tend.texto()}. ")
        if (la != 440) append("Lá de referência: $la hertz.")
    }
    val forma = RoundedCornerShape(RAIO_CARTAO)
    Column(
        Modifier.fillMaxWidth().background(c.sup, forma).border(BORDA, c.filete, forma)
            .clearAndSetSemantics { contentDescription = descricao }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val estCota = Tipo.cota.copy(fontSize = spAte(13f, 1.4f), lineHeight = spAte(17f, 1.4f))
        val estValor = Tipo.numero.copy(fontSize = spAte(22f, 1.3f), lineHeight = spAte(28f, 1.3f))
        // O arranjo (lado a lado ou um embaixo do outro) e as larguras saem dos MAIORES textos possíveis, não dos de
        // agora: antes o "ALVO" descia para a linha de baixo quando os hertz ouvidos apareciam ("— Hz" → "108,6 Hz")
        // e voltava quando sumiam, e o painel crescia e encolhia ~37 a 105 dp a cada toque.
        val medidor = rememberTextMeasurer()
        val dens = LocalDensity.current
        val alvosTexto = if (alvos.isEmpty()) "— Hz" else alvos.joinToString(" ou ") { hzTexto(it) }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val largura = constraints.maxWidth
            val arranjo = remember(largura, estCota, estValor, alvosTexto, dens) {
                with(dens) { arranjoDoPainel(medidor, estCota, estValor, alvosTexto, largura, 18.dp.roundToPx()) }
            }
            val ouvindoTexto: @Composable (Modifier) -> Unit = { m ->
                Column(m) {
                    Text("OUVINDO", style = estCota, color = c.apoio, maxLines = 1)
                    // depois que a corda para, o último valor fica (mais apagado) para dar tempo de ler
                    Text(
                        zeroLimpo(if (medindo) hzTexto(ouvidoHz) else "— Hz"), style = estValor,
                        color = if (medindo && l.soando) cor else c.apoio, maxLines = 1, softWrap = false,
                    )
                }
            }
            val alvoTextoUi: @Composable (Modifier) -> Unit = { m ->
                Column(m) {
                    Text("ALVO", style = estCota, color = c.apoio, maxLines = 1)
                    // reserva as linhas do maior alvo ("110,0 Hz ou 220,0 Hz" na viola): ao medir vira um só valor
                    Text(zeroLimpo(alvoTexto), style = estValor, color = c.texto, modifier = Modifier.heightIn(min = with(dens) { arranjo.alturaAlvo.toDp() }))
                }
            }
            if (arranjo.ladoALado) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    ouvindoTexto(Modifier.width(with(dens) { arranjo.larguraOuvindo.toDp() }))
                    alvoTextoUi(Modifier.weight(1f))
                }
            } else {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ouvindoTexto(Modifier.fillMaxWidth())
                    alvoTextoUi(Modifier.fillMaxWidth())
                }
            }
        }
        RastroDesenho(pontos, cor, l.soando, semAnimacao, Modifier.fillMaxWidth().height(ALTURA_RASTRO))
        // "NOTA FIRME" / "NOTA BALANÇANDO" e "LÁ = 442 HZ": numa linha só se o maior dos textos couber ao lado
        val tendTexto: @Composable () -> Unit = {
            Text(
                zeroLimpo(tend.texto().uppercase()), style = estCota, maxLines = 1,
                color = if (tend == Tendencia.FIRME && medindo && abs(l.cents) <= FAIXA) c.verde else c.apoio,
            )
        }
        if (la == 440) tendTexto()
        else BoxWithConstraints(Modifier.fillMaxWidth()) {
            val largura = constraints.maxWidth
            val juntos = remember(largura, estCota, la) {
                val maior = Tendencia.entries.maxOf { medidor.measure(it.texto().uppercase(), estCota).size.width }
                maior + medidor.measure("LÁ = $la HZ", estCota).size.width + with(dens) { 12.dp.roundToPx() } <= largura
            }
            if (juntos) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                tendTexto()
                Text("LÁ = $la HZ", style = estCota, color = c.bronze, maxLines = 1)
            } else Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                tendTexto()
                Text("LÁ = $la HZ", style = estCota, color = c.bronze, maxLines = 1)
            }
        }
    }
}

/** Como o painel de hertz se arruma: lado a lado ou empilhado, a largura da coluna "OUVINDO" e a altura do alvo (px). */
internal data class ArranjoPainel(val ladoALado: Boolean, val larguraOuvindo: Int, val alturaAlvo: Int)

/**
 * Decide o arranjo do painel pelos maiores textos possíveis: o maior valor ouvido ("888,8 Hz", a fonte é de largura
 * fixa), o maior alvo desta corda ([alvosTexto], ou um valor só) e os rótulos. Nada disso muda enquanto a corda soa.
 */
private fun arranjoDoPainel(
    medidor: androidx.compose.ui.text.TextMeasurer, estCota: TextStyle, estValor: TextStyle, alvosTexto: String, largura: Int, vao: Int,
): ArranjoPainel {
    val maiorOuvido = listOf("888,8 Hz", "— Hz").maxOf { medidor.measure(it, estValor).size.width }
    val larguraOuvindo = maxOf(maiorOuvido, medidor.measure("OUVINDO", estCota).size.width)
    val alvos = listOf(alvosTexto, "888,8 Hz")
    val maiorAlvo = maxOf(alvos.maxOf { medidor.measure(it, estValor).size.width }, medidor.measure("ALVO", estCota).size.width)
    val lado = larguraOuvindo + vao + maiorAlvo <= largura
    val larguraAlvo = if (lado) largura - larguraOuvindo - vao else largura
    val alturaAlvo = alvos.maxOf { medidor.measure(it, estValor, constraints = Constraints(maxWidth = larguraAlvo.coerceAtLeast(1))).size.height }
    return ArranjoPainel(lado, larguraOuvindo, alturaAlvo)
}

/**
 * O rastro do ponteiro: −50 a +50 cents na largura (como a roseta), o tempo descendo (o mais novo em cima). A linha
 * apaga aos poucos com a idade; o ponto mais novo é um pingo na cor do recado. Só redesenha quando chega leitura nova
 * (nada roda sozinho).
 */
@Composable
private fun RastroDesenho(pontos: FloatArray, cor: Color, soando: Boolean, semAnimacao: Boolean, modifier: Modifier) {
    val c = LocalCores.current
    // a cor da linha muda devagar (grave/agudo/afinado) e o pingo some de leve quando a corda para
    val pingo by animateFloatAsState(if (soando) 1f else 0f, if (semAnimacao) snap() else tween(300), label = "pingo")
    Canvas(modifier.clip(RoundedCornerShape(6.dp))) {
        val px = 1.dp.toPx()
        val w = size.width
        val h = size.height
        fun x(cents: Float) = w / 2f + cents.coerceIn(-50f, 50f) / 50f * (w / 2f - 4 * px)
        drawRect(c.fundo)
        // faixa verde do "afinado" (±5 cents) e o meio
        val x0 = x(-FAIXA)
        val x1 = x(FAIXA)
        drawRect(c.verde.copy(alpha = 0.16f), Offset(x0, 0f), Size(x1 - x0, h))
        drawLine(c.verde.copy(alpha = 0.7f), Offset(w / 2f, 0f), Offset(w / 2f, h), 1.5f * px)
        // marcas de 25 em 25 cents
        for (m in listOf(-25f, 25f)) drawLine(c.filete, Offset(x(m), 0f), Offset(x(m), h), 1f * px)
        val n = pontos.size
        if (n == 0) return@Canvas
        val cap = app.orfeu.tuner.Rastro.CAPACIDADE
        val passo = h / (cap - 1)
        // de cima (o mais novo, i = n-1) para baixo
        fun y(i: Int) = 7f * px + (n - 1 - i) * (passo - 7f * px / (cap - 1))
        for (i in 1 until n) {
            val a = pontos[i - 1]
            val b = pontos[i]
            if (a.isNaN() || b.isNaN()) continue
            val idade = (n - 1 - i).toFloat() / cap
            drawLine(cor.copy(alpha = (1f - idade) * 0.9f + 0.1f), Offset(x(a), y(i - 1)), Offset(x(b), y(i)), 2.5f * px, cap = StrokeCap.Round)
        }
        val ultimo = pontos[n - 1]
        if (!ultimo.isNaN() && pingo > 0.01f) {
            drawCircle(c.fundo, 6f * px * pingo, Offset(x(ultimo), 7f * px))
            drawCircle(cor, 4.5f * px * pingo, Offset(x(ultimo), 7f * px))
        }
    }
}

/** Recado do modo livre: a mesma ideia do das cordas, mas pela nota (pode ser qualquer instrumento). */
internal fun recadoLivre(estado: Estado, nota: String?, faixa: Int, tocando: Boolean, semSom: Boolean): Pair<String, String> {
    val escrita = nota?.let { if (it.contains('#')) "${notaFalada(it)} (${notaVisivel(it)})" else it }
    return when (estado) {
        Estado.OUVINDO -> when {
            tocando && escrita != null -> "Ouça a nota" to "Tocando $escrita. Compare com o seu instrumento."
            semSom -> "Toque uma nota" to "Não ouvi nada ainda. Chegue o celular mais perto e toque com mais força."
            else -> "Toque uma nota" to "Uma nota de cada vez, e deixe soar. O Orfeu acha a nota mais perto."
        }
        Estado.GRAVE, Estado.AGUDO -> recadoDeAjuste(estado == Estado.GRAVE, faixa, escrita ?: "som")
        Estado.QUASE -> "Quase lá…" to "No ponto. Segure assim e deixe soar."
        Estado.AFINADO, Estado.TUDO -> "Afinado!" to (if (escrita != null) "O $escrita está no ponto. Toque a próxima nota." else "No ponto. Toque a próxima nota.")
    }
}

/** Quanto tempo no ponto até confirmar o "afinado" (o mesmo do [Analisador]). */
private const val ESPERA_AFINADO_MS = Analisador.ESPERA_MS.toInt()

/** "ouvindo…" discreto, com um pontinho que pulsa. */
@Composable
private fun Ouvindo(semAnimacao: Boolean) {
    val c = LocalCores.current
    var a = 1f
    if (!semAnimacao) {
        val inf = rememberInfiniteTransition(label = "ouvindo")
        a = inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a").value
    }
    Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(8.dp).graphicsLayer { alpha = a }.background(c.bronze, CircleShape))
        Text("ouvindo…", style = Tipo.apoio, color = c.apoio)
    }
}

// ---------------------------------------------------------------------------------------------
// Cordas: "1 DE 6 AFINADAS" e a cabeça do instrumento com as tarraxas

/**
 * "1 DE 6 AFINADAS" em cota e um segmento por corda, na ordem das cordas: acende o segmento da corda que afinou
 * (não "os primeiros N"). Troca no mesmo quadro que o número (sem animação de cor).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Progresso(n: Int, afinadas: Set<Int>, acesas: Int, emPares: Boolean) {
    val c = LocalCores.current
    val todas = acesas >= n
    val texto = if (emPares) "$acesas de $n pares afinados" else "$acesas de $n afinadas"
    FlowRow(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            heading()
            contentDescription = (if (emPares) "Pares de cordas: " else "Cordas: ") + texto
        },
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            zeroLimpo(texto.uppercase()), style = Tipo.cota.copy(fontSize = spAte(14f, 1.4f), lineHeight = spAte(18f, 1.4f)),
            color = if (todas) c.verde else c.apoio, modifier = Modifier.align(Alignment.CenterVertically),
        )
        Row(Modifier.align(Alignment.CenterVertically).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (i in 0 until n) {
                Box(Modifier.width(18.dp).height(4.dp).background(if (i in afinadas) c.verde else c.filete))
            }
        }
    }
}

/**
 * A cabeça do instrumento vista de frente, com as tarraxas onde elas estão de verdade (a pessoa toca no botão
 * que fica do lado da mão). Do lado esquerdo, de cima para baixo, as cordas graves que chegam mais para dentro;
 * a mais grossa fica embaixo, perto da pestana. Violão 3 + 3, viola caipira 3 + 2 (um botão por par), cavaquinho e
 * ukulele 2 + 2 (no ukulele a 4ª, Sol, fica embaixo à esquerda e a 3ª, Dó, em cima, como no braço).
 */
@Composable
private fun CabecaInstrumento(
    af: Afinacao,
    emPares: Boolean,
    l: Leitura,
    atual: Int,
    semAnimacao: Boolean,
    cordaVibra: Int,
    vibra: Float,
    cordaPulsa: Int,
    pulso: Float,
    aoEscolher: (Int) -> Unit,
) {
    val c = LocalCores.current
    val n = af.cordas.size
    val linhas = (n + 1) / 2
    // esquerda de cima para baixo: L-1 .. 0 ; direita de cima para baixo: L .. n-1 (alinhadas embaixo, perto da pestana)
    val esquerda = (linhas - 1 downTo 0).toList()
    val direita = (linhas until n).toList()
    val medidor = rememberTextMeasurer()
    val dens = LocalDensity.current
    val estNota = Tipo.botao.copy(fontSize = spAte(20f, 1.3f), lineHeight = spAte(24f, 1.3f))
    val estNum = Tipo.rotulo.copy(fontFamily = AtkinsonMono, fontSize = spAte(14f, 1.3f), lineHeight = spAte(17f, 1.3f))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val vao = 8.dp
        val larguraCabeca = (maxWidth * 0.24f).coerceIn(60.dp, 88.dp)
        val lado = (maxWidth - larguraCabeca - vao * 2) / 2
        // Cabe "Sol♯ 3ª" numa linha? Senão o número desce para baixo da nota (letra grande em 320 dp).
        val maiorNota = af.cordas.maxOf { medidor.measure(notaVisivel(it.nome), estNota).size.width }
        val maiorNum = af.cordas.maxOf { medidor.measure(numeroDaCorda(it.numero, emPares), estNum).size.width }
        val altNota = medidor.measure("Mi", estNota).size.height
        val altNum = medidor.measure("1ª", estNum).size.height
        val (emLinha, altura) = with(dens) {
            val precisa = (maiorNota + maiorNum).toDp() + 6.dp + 20.dp + 16.dp // vão, ✓ e margens
            val linha = precisa <= lado
            val h = if (linha) maxOf(altNota, altNum).toDp() + 18.dp else (altNota + altNum).toDp() + 16.dp
            linha to maxOf(h, ALVO_MIN)
        }
        val topo = 14.dp
        val pe = 16.dp
        val alturaTudo = topo + altura * linhas + vao * (linhas - 1) + pe
        Box(Modifier.fillMaxWidth().height(alturaTudo)) {
            // desenho da cabeça, no meio, um pouco mais larga que o espaço entre as colunas (os eixos chegam nos botões)
            CabecaDesenho(
                Modifier.align(Alignment.TopCenter).width(larguraCabeca + vao * 2).fillMaxHeight(),
                esquerda, direita, linhas, atual, l, topo, altura, vao, pe, cordaVibra, vibra, semAnimacao,
            )
            Column(Modifier.align(Alignment.TopStart).width(lado).padding(top = topo), verticalArrangement = Arrangement.spacedBy(vao)) {
                esquerda.forEach { i ->
                    Tarraxa(af, i, emPares, l, i == atual && l.estado != Estado.TUDO, emLinha, estNota, estNum, semAnimacao, if (i == cordaPulsa) pulso else 0f, Modifier.fillMaxWidth().height(altura)) { aoEscolher(i) }
                }
            }
            Column(
                Modifier.align(Alignment.TopEnd).width(lado).padding(top = topo + (altura + vao) * (linhas - direita.size)),
                verticalArrangement = Arrangement.spacedBy(vao),
            ) {
                direita.forEach { i ->
                    Tarraxa(af, i, emPares, l, i == atual && l.estado != Estado.TUDO, emLinha, estNota, estNum, semAnimacao, if (i == cordaPulsa) pulso else 0f, Modifier.fillMaxWidth().height(altura)) { aoEscolher(i) }
                }
            }
        }
    }
}

private fun numeroDaCorda(numero: String, emPares: Boolean) = if (emPares) numero.replace('ª', 'º') else numero

/**
 * Cabeça em traço técnico: contorno, duas fendas, a pestana de níquel embaixo, os eixos das tarraxas e as cordas
 * subindo da pestana até o eixo de cada uma. A corda escolhida e o eixo dela ficam em bronze; a que acabou de
 * afinar vibra uma vez ([vibra] de 0 a 1).
 */
@Composable
private fun CabecaDesenho(
    modifier: Modifier,
    esquerda: List<Int>,
    direita: List<Int>,
    linhas: Int,
    atual: Int,
    l: Leitura,
    topo: Dp,
    altura: Dp,
    vao: Dp,
    pe: Dp,
    cordaVibra: Int,
    vibra: Float,
    semAnimacao: Boolean,
) {
    val c = LocalCores.current
    // A corda escolhida vibra enquanto o som chega, mais ou menos conforme a força do som (o nível do microfone):
    // mostra que o Orfeu está ouvindo aquela corda. Só redesenha este desenho (a fase é lida dentro do Canvas).
    val soando = l.soando && !semAnimacao && l.estado != Estado.TUDO
    val amplitude by animateFloatAsState(if (soando) 0.25f + 0.75f * l.nivel else 0f, if (semAnimacao) snap() else tween(200), label = "amp")
    val fase: State<Float>? = if (soando || amplitude > 0.01f) {
        val inf = rememberInfiniteTransition(label = "corda")
        inf.animateFloat(0f, 1f, infiniteRepeatable(tween(96, easing = LinearEasing)), label = "fase")
    } else {
        null
    }
    Canvas(modifier.clearAndSetSemantics { }) {
        val px = 1.dp.toPx()
        val v = vao.toPx()
        val w = size.width - 2 * v
        val x0 = v
        val alturaPe = pe.toPx()
        val baseY = size.height - alturaPe * 0.55f
        fun centroLinha(k: Int) = topo.toPx() + k * (altura.toPx() + v) + altura.toPx() / 2
        // corpo da cabeça: contorno de filete, um tom acima do fundo
        drawRect(c.sup, Offset(x0, 0f), Size(w, baseY))
        drawRect(c.filete, Offset(x0, 0f), Size(w, baseY), style = Stroke(1.5f * px))
        // fendas
        val larguraFenda = w * 0.17f
        val fendaE = x0 + w * 0.22f
        val fendaD = x0 + w * 0.78f - larguraFenda
        val fendaTopo = topo.toPx() * 0.6f
        val fendaFim = centroLinha(linhas - 1) + altura.toPx() * 0.35f
        for (fx in listOf(fendaE, fendaD)) {
            drawRect(c.fundo, Offset(fx, fendaTopo), Size(larguraFenda, fendaFim - fendaTopo))
            drawRect(c.filete, Offset(fx, fendaTopo), Size(larguraFenda, fendaFim - fendaTopo), style = Stroke(1f * px))
        }
        // eixos das tarraxas: do botão até a fenda
        fun eixo(k: Int, i: Int, daEsquerda: Boolean) {
            val y = centroLinha(k)
            val ativo = i == atual && l.estado != Estado.TUDO
            val cor = if (ativo) c.bronze else c.niquel
            val grosso = (if (ativo) 2.5f else 1.5f) * px
            if (daEsquerda) drawLine(cor, Offset(0f, y), Offset(fendaE + larguraFenda * 0.8f, y), grosso)
            else drawLine(cor, Offset(fendaD + larguraFenda * 0.2f, y), Offset(size.width, y), grosso)
        }
        esquerda.forEachIndexed { k, i -> eixo(k, i, true) }
        direita.forEachIndexed { k, i -> eixo(k + (linhas - direita.size), i, false) }
        // cordas: da pestana sobem até o eixo de cada uma, dentro da fenda
        val todas = (esquerda.reversed() + direita) // da mais grave (esquerda, embaixo) para a mais aguda
        todas.forEach { i ->
            val daEsquerda = i in esquerda
            val k = if (daEsquerda) esquerda.indexOf(i) else direita.indexOf(i) + (linhas - direita.size)
            val y = centroLinha(k)
            val noLado = if (daEsquerda) esquerda.size else direita.size
            val pos = if (daEsquerda) esquerda.size - 1 - esquerda.indexOf(i) else direita.indexOf(i)
            val dentroFenda = if (daEsquerda) fendaE + larguraFenda * (0.22f + 0.56f * pos / maxOf(1, noLado - 1))
            else fendaD + larguraFenda * (0.22f + 0.56f * pos / maxOf(1, noLado - 1))
            val ativo = i == atual && l.estado != Estado.TUDO
            val ok = i in l.afinadas || l.estado == Estado.TUDO
            val cor = when {
                ativo -> c.bronze
                ok -> c.verde
                else -> c.niquel
            }
            val grosso = (if (ativo) 2f else 1.25f) * px
            // a corda sobe reta da pestana até o eixo dela
            val eixoY = y
            if (i == cordaVibra && vibra < 1f) {
                // vibra uma vez: oscilação de 110 ms que some sozinha (a mesma do carregamento)
                val t = vibra * 0.4f
                val amp = 3.5f * px * kotlin.math.exp(-10f * vibra) * sin(2f * PI.toFloat() * t / 0.11f)
                val caminho = Path()
                val passos = 16
                for (s in 0..passos) {
                    val f = s / passos.toFloat()
                    val py = baseY + (eixoY - baseY) * f
                    val d = amp * sin(PI.toFloat() * f)
                    if (s == 0) caminho.moveTo(dentroFenda + d, py) else caminho.lineTo(dentroFenda + d, py)
                }
                drawPath(caminho, cor, style = Stroke(grosso))
            } else if (ativo && fase != null && amplitude > 0.01f) {
                // onda parada: o meio da corda balança, as pontas (pestana e eixo) ficam presas
                val amp = 2.5f * px * amplitude * sin(2f * PI.toFloat() * fase.value)
                val caminho = Path()
                val passos = 12
                for (s in 0..passos) {
                    val f = s / passos.toFloat()
                    val py = baseY + (eixoY - baseY) * f
                    val d = amp * sin(PI.toFloat() * f)
                    if (s == 0) caminho.moveTo(dentroFenda + d, py) else caminho.lineTo(dentroFenda + d, py)
                }
                drawPath(caminho, cor, style = Stroke(grosso))
            } else {
                drawLine(cor, Offset(dentroFenda, baseY), Offset(dentroFenda, eixoY), grosso)
            }
            drawCircle(cor, 2f * px, Offset(dentroFenda, y))
        }
        // pestana (níquel), um pouco mais larga que a cabeça
        drawRect(c.niquel, Offset(x0 - 3 * px, baseY), Size(w + 6 * px, 5 * px))
    }
}

/** Uma tarraxa: "Ré 4ª". A da corda escolhida é bronze cheio; a afinada tem contorno verde e ✓. */
@Composable
private fun Tarraxa(
    af: Afinacao,
    i: Int,
    emPares: Boolean,
    l: Leitura,
    atual: Boolean,
    emLinha: Boolean,
    estNota: TextStyle,
    estNum: TextStyle,
    semAnimacao: Boolean,
    pulso: Float,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val c = LocalCores.current
    val cd = af.cordas[i]
    val ok = i in l.afinadas || l.estado == Estado.TUDO
    val visto by animateFloatAsState(if (ok) 1f else 0f, if (semAnimacao) snap() else spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), label = "visto$i")
    val fundo by animateColorAsState(if (atual) c.bronze else c.sup, if (semAnimacao) snap() else tween(220), label = "f$i")
    val corBorda by animateColorAsState(if (atual) c.bronze else if (ok) c.verde else c.filete, if (semAnimacao) snap() else tween(220), label = "b$i")
    // a próxima tarraxa pulsa em bronze depois de afinar uma corda
    val borda = if (pulso > 0f) lerp(corBorda, c.bronze, pulso) else corBorda
    val largura = (if (atual || ok) BORDA_SELECAO else BORDA) + 1.5.dp * pulso
    val tinta = if (atual) c.sobreBronze else c.texto
    val tintaNum = if (atual) c.sobreBronze else c.apoio
    val forma = RoundedCornerShape(RAIO_TARRAXA)
    Box(
        modifier.toqueVivo().clip(forma).background(fundo)
            .border(largura, borda, forma)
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
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        val numero = numeroDaCorda(cd.numero, emPares)
        // "Sol♯" (o símbolo de verdade, não "#"); o leitor de tela lê "Sol sustenido".
        if (emLinha) {
            Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(notaVisivel(cd.nome), style = estNota, color = tinta, maxLines = 1, softWrap = false)
                Text(numero, style = estNum, color = tintaNum, maxLines = 1, softWrap = false)
            }
        } else {
            Column(Modifier.align(Alignment.CenterStart)) {
                Text(notaVisivel(cd.nome), style = estNota, color = tinta, maxLines = 1, softWrap = false)
                Text(numero, style = estNum, color = tintaNum, maxLines = 1, softWrap = false)
            }
        }
        if (visto > 0.01f) {
            Icon(
                Visto, contentDescription = null, tint = if (atual) c.sobreBronze else c.verde,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = 2.dp).size(16.dp)
                    .graphicsLayer { scaleX = visto; scaleY = visto; alpha = visto.coerceIn(0f, 1f) },
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Botões de ação e cartões

@Composable
private fun Acao(icone: ImageVector, texto: String, descricao: String, modifier: Modifier, reservar: List<String> = emptyList(), onClick: () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(RAIO_BOTAO)
    // até 150%: com a letra no dobro "Tocar a nota Sol♯" quebrava em duas linhas enormes
    val tam = spAte(19f, 1.5f)
    val estilo = Tipo.botao.copy(fontSize = tam, lineHeight = tam * 1.25f)
    val medidor = rememberTextMeasurer()
    val dens = LocalDensity.current
    BoxWithConstraints(modifier) {
    // a altura do maior dos textos que este botão mostra ([reservar]): trocar o texto não muda a altura do botão
    val larguraTexto = constraints.maxWidth - with(dens) { (24.dp + tamanhoIcone(22.dp) + 8.dp).roundToPx() }
    val alturaTexto = remember(reservar, larguraTexto, estilo, dens) {
        with(dens) {
            (reservar.maxOfOrNull { medidor.measure(it, estilo, constraints = Constraints(maxWidth = larguraTexto.coerceAtLeast(1))).size.height } ?: 0).toDp()
        }
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).toqueVivo().clip(forma).border(BORDA, c.filete, forma)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = descricao; role = Role.Button }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icone, contentDescription = null, tint = c.bronze, modifier = Modifier.size(tamanhoIcone(22.dp)))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.heightIn(min = alturaTexto), contentAlignment = Alignment.Center) {
            Text(texto, style = estilo, color = c.texto, textAlign = TextAlign.Center)
        }
    }
    }
}

@Composable
private fun CartaoMicrofone(negadoDeVez: Boolean, aoPermitir: () -> Unit, aoAjustes: () -> Unit) {
    // O botão vem logo abaixo do título; as explicações vêm depois (antes era preciso rolar para achar o botão).
    CartaoAviso(
        Icones.Microfone, "Deixe o Orfeu ouvir",
        "Para saber se a corda está afinada, o Orfeu escuta pelo microfone. Nada é gravado nem enviado.",
        botoesPrimeiro = true,
    ) {
        val c = LocalCores.current
        if (negadoDeVez) {
            BotaoOuro("Abrir os ajustes do celular", Modifier.fillMaxWidth(), onClick = aoAjustes)
            Text(
                "O celular bloqueou o microfone para o Orfeu. Abra os ajustes, toque em Permissões e ligue o Microfone.",
                style = Tipo.corpo.copy(fontSize = spAte(17f, 1.5f), lineHeight = spAte(24f, 1.5f)), color = c.texto,
            )
        } else {
            BotaoOuro("Permitir o microfone", Modifier.fillMaxWidth(), onClick = aoPermitir)
            // Avisa antes: a pergunta do Android fala em "gravar áudio" e assustava.
            Text(
                "O celular vai perguntar se pode \u201cgravar áudio\u201d. Pode permitir: o Orfeu só escuta.",
                style = Tipo.corpoForte.copy(fontSize = spAte(17f, 1.5f), lineHeight = spAte(24f, 1.5f)), color = c.texto,
            )
        }
        Text("Sem o microfone, toque em “Tocar a nota” e afine de ouvido.", style = Tipo.apoio.copy(fontSize = spAte(16f, 1.5f), lineHeight = spAte(22f, 1.5f)), color = c.apoio)
    }
}

@Composable
private fun CartaoAviso(icone: ImageVector, titulo: String, texto: String, botoesPrimeiro: Boolean = false, botoes: @Composable () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(RAIO_CARTAO)
    Column(
        Modifier.fillMaxWidth().background(c.sup, forma).border(BORDA, c.filete, forma).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val selo: @Composable () -> Unit = {
            Box(Modifier.size(44.dp).border(BORDA, c.bronze, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icone, contentDescription = null, tint = c.bronze, modifier = Modifier.size(24.dp))
            }
        }
        val tam = spAte(22f, 1.3f)
        val estiloTitulo = Tipo.instrucao.copy(fontSize = tam, lineHeight = tam * 1.25f)
        if (LocalDensity.current.fontScale > 1.3f) {
            // letra grande: o título ocupa a largura toda, com o selo em cima (sem selo quando o botão vem logo
            // abaixo do título: assim ele aparece sem rolar)
            if (!botoesPrimeiro) selo()
            Text(titulo, style = estiloTitulo, color = c.texto, modifier = Modifier.semantics { heading() })
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                selo()
                Text(titulo, style = estiloTitulo, color = c.texto, modifier = Modifier.weight(1f).semantics { heading() })
            }
        }
        if (botoesPrimeiro) botoes()
        Text(texto, style = Tipo.corpo.copy(fontSize = spAte(17f, 1.5f), lineHeight = spAte(24f, 1.5f)), color = c.apoio)
        if (!botoesPrimeiro) botoes()
    }
}

// ---------------------------------------------------------------------------------------------
// Ícones só desta tela (traço técnico da Bancada: pontas retas e cantos vivos)

private fun icone(nome: String, vararg caminhos: String): ImageVector {
    val b = ImageVector.Builder(name = nome, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    for (d in caminhos) {
        b.addPath(
            PathParser().parsePathString(d).toNodes(), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2.25f,
            strokeLineCap = StrokeCap.Butt, strokeLineJoin = StrokeJoin.Miter,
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

/** O que fazer agora, com quanto falta: "Aperte só um pouquinho" / "Falta bem pouco para o Lá." */
internal fun recadoDeAjuste(grave: Boolean, faixa: Int, nota: String): Pair<String, String> = if (grave) {
    when (faixa) {
        0 -> "Aperte só um pouquinho" to "Falta bem pouco para o $nota."
        1 -> "Aperte um pouco" to "O $nota está um pouco baixo. Gire a tarraxa devagar."
        else -> "Aperte a corda" to "O $nota está bem baixo. Gire a tarraxa devagar."
    }
} else {
    when (faixa) {
        0 -> "Solte só um pouquinho" to "Passou só um pouquinho do $nota."
        1 -> "Solte um pouco" to "O $nota passou do ponto. Volte devagar."
        else -> "Solte a corda" to "O $nota está bem alto. Volte devagar."
    }
}

/** "Sol#" vira "Sol sustenido (Sol♯)" nas frases (o "#" sozinho não dizia nada para quem não lê cifra). */
private fun notaEscrita(nome: String): String = if (nome.contains('#')) "${notaFalada(nome)} (${notaVisivel(nome)})" else nome

/** Título pequeno de cada grupo da folha ("INSTRUMENTO", "AFINAÇÃO"), em cota. */
@Composable
private fun RotuloGrupo(texto: String) {
    Text(
        texto.uppercase(), style = Tipo.cota.copy(fontSize = spAte(14f, 1.4f), lineHeight = spAte(18f, 1.4f)), color = LocalCores.current.apoio,
        modifier = Modifier.semantics { heading() },
    )
}

/** "Cebolão em Mi ▾" embaixo dos instrumentos: tocar abre a lista das afinações. */
@Composable
private fun SeletorAfinacao(nomes: List<String>, atual: Int, escolher: (Int) -> Unit) {
    val c = LocalCores.current
    var aberto by remember { mutableStateOf(false) }
    val forma = RoundedCornerShape(RAIO_BOTAO)
    Box {
        Row(
            Modifier.fillMaxWidth().heightIn(min = ALVO_MIN).toqueVivo().clip(forma).background(c.sup)
                .border(BORDA, c.filete, forma)
                .clickable(role = Role.Button, onClickLabel = "Escolher a afinação") { aberto = true }
                .semantics { contentDescription = "Afinação: ${nomes.getOrElse(atual) { "" }}" }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // com a letra maior o rótulo sai (o nome da afinação não cabia numa linha); o leitor de tela diz "Afinação"
            if (LocalDensity.current.fontScale <= 1.15f) {
                Text("AFINAÇÃO", style = Tipo.cota, color = c.apoio, maxLines = 1, modifier = Modifier.padding(end = 12.dp))
            }
            Text(nomes.getOrElse(atual) { "" }, style = Tipo.corpoForte, color = c.texto, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = c.bronze, modifier = Modifier.size(28.dp))
        }
        DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }, containerColor = c.sup) {
            nomes.forEachIndexed { i, nome ->
                DropdownMenuItem(
                    text = {
                        Text(nome, style = if (i == atual) Tipo.corpoForte else Tipo.corpo, color = if (i == atual) c.bronze else c.texto)
                    },
                    onClick = { aberto = false; escolher(i) },
                    modifier = Modifier.heightIn(min = ALVO_MIN),
                    trailingIcon = if (i == atual) { { Icon(Visto, contentDescription = "escolhida", tint = c.bronze) } } else null,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Escolha do instrumento e da afinação

/** Nome curto, só para caber na tela estreita (o leitor de tela lê sempre o nome inteiro). */
private fun curto(ins: Instrumento): String = when (ins.id) {
    "viola" -> "Viola"
    "cavaco" -> "Cavaco"
    else -> ins.nome
}

/**
 * Violão | Viola caipira | Ukulele (os instrumentos ligados, [INSTRUMENTOS_VISIVEIS]) em chips (pílula). Cada chip tem a
 * largura do nome; se não couberem, os nomes encurtam aos poucos ("Viola", depois "Cavaco"). O escolhido é bronze cheio
 * e leva ✓ (não depende só da cor).
 */
@Composable
private fun SeletorInstrumento(atual: Int, escolher: (Int) -> Unit) {
    val c = LocalCores.current
    val medidor = rememberTextMeasurer()
    val tam = spAte(17f, 1.3f)
    val estilo = Tipo.botao.copy(fontSize = tam, lineHeight = tam * 1.2f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val vao = 8.dp
        val dens = LocalDensity.current
        val folga = 18.dp
        val visto = 19.dp
        val visiveis = INSTRUMENTOS_VISIVEIS
        fun larguras(nomes: List<String>) = nomes.mapIndexed { k, nome ->
            with(dens) { medidor.measure(nome, estilo).size.width.toDp() } + folga + if (visiveis.getOrNull(k) == atual) visto else 0.dp
        }
        // Primeiro os nomes inteiros; depois "Viola" (o "Cavaquinho" fica inteiro, igual ao resto do app);
        // por último também "Cavaco".
        val inteiros = visiveis.map { INSTRUMENTOS[it].nome }
        val curtos = visiveis.map { curto(INSTRUMENTOS[it]) }
        val opcoes = listOf(inteiros, visiveis.map { i -> if (INSTRUMENTOS[i].id == "viola") "Viola" else INSTRUMENTOS[i].nome }, curtos)
        val nomes = opcoes.firstOrNull { larguras(it).fold(0.dp) { a, b -> a + b } + vao * (visiveis.size - 1).coerceAtLeast(0) <= maxWidth } ?: curtos
        val pesos = larguras(nomes)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(vao)) {
            visiveis.forEachIndexed { k, i ->
                val ins = INSTRUMENTOS[i]
                val ativo = i == atual
                val forma = RoundedCornerShape(RAIO_CHIP)
                Row(
                    Modifier.weight(pesos.getOrElse(k) { 1.dp }.value.coerceAtLeast(1f)).heightIn(min = ALVO_MIN).toqueVivo().clip(forma)
                        .background(if (ativo) c.bronze else Color.Transparent)
                        .border(BORDA, if (ativo) c.bronze else c.filete, forma)
                        .selectable(selected = ativo, role = Role.RadioButton) { escolher(i) }
                        .semantics { contentDescription = "Instrumento: ${ins.nome}" }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (ativo) {
                        Icon(Visto, contentDescription = null, tint = c.sobreBronze, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                    }
                    Text(
                        nomes.getOrElse(k) { ins.nome }, style = estilo,
                        color = if (ativo) c.sobreBronze else c.texto, maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** Letra grande: "Viola caipira · Cebolão em Mi" numa linha, com "Trocar" ao lado (abre a folha de escolha). */
@Composable
private fun LinhaInstrumento(texto: String, acao: String = "Trocar", rotuloAcao: String = "Trocar o instrumento", trocar: () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(RAIO_BOTAO)
    val tam = spAte(17f, 1.3f)
    Row(
        Modifier.fillMaxWidth().heightIn(min = ALVO_MIN).clip(forma).background(c.sup).border(BORDA, c.filete, forma)
            .clickable(role = Role.Button, onClickLabel = rotuloAcao, onClick = trocar)
            .semantics(mergeDescendants = true) { contentDescription = "$texto. $rotuloAcao" }
            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, style = Tipo.corpoForte.copy(fontSize = tam, lineHeight = tam * 1.25f), color = c.texto, modifier = Modifier.weight(1f))
        Text(
            acao, style = Tipo.botao.copy(fontSize = tam), color = c.bronze, maxLines = 1, softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

/** Folha que sobe por baixo com os instrumentos e, na viola, as afinações (uma opção por linha). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolhaInstrumento(inst: Int, afin: Int, fechar: () -> Unit, aoLivre: () -> Unit, escolher: (Int, Int) -> Unit) {
    val c = LocalCores.current
    val estado = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = fechar, sheetState = estado, containerColor = c.sup, contentColor = c.texto) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = MARGEM).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RotuloGrupo("Instrumento")
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                INSTRUMENTOS_VISIVEIS.forEach { i -> OpcaoFolha(INSTRUMENTOS[i].nome, i == inst) { escolher(i, -1); if (INSTRUMENTOS[i].afinacoes.size == 1) fechar() } }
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
            RotuloGrupo("Outro instrumento")
            OpcaoFolha("Qualquer nota (modo livre)", false) { aoLivre(); fechar() }
            Spacer(Modifier.height(4.dp))
            BotaoOuro("Pronto", Modifier.fillMaxWidth(), onClick = fechar)
        }
    }
}

@Composable
private fun OpcaoFolha(texto: String, ativo: Boolean, onClick: () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(RAIO_BOTAO)
    val tam = spAte(18f, 1.4f)
    Row(
        Modifier.fillMaxWidth().heightIn(min = ALVO_MIN).toqueVivo().clip(forma).background(if (ativo) c.sup2 else c.sup)
            .border(if (ativo) BORDA_SELECAO else BORDA, if (ativo) c.bronze else c.filete, forma)
            .selectable(selected = ativo, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, style = Tipo.corpoForte.copy(fontSize = tam, lineHeight = tam * 1.25f), color = if (ativo) c.bronze else c.texto, modifier = Modifier.weight(1f))
        if (ativo) Icon(Visto, contentDescription = null, tint = c.bronze, modifier = Modifier.size(22.dp))
    }
}

/** "Afinação recomeçada. Desfazer" por 5 s depois do "Recomeçar". */
@Composable
private fun AvisoDesfazer(texto: String, desfazer: () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(RAIO_BOTAO)
    val tam = spAte(16f, 1.3f)
    Row(
        Modifier.fillMaxWidth().background(c.sup, forma).border(BORDA, c.filete, forma)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, style = Tipo.apoio.copy(fontSize = tam, lineHeight = tam * 1.3f), color = c.texto, modifier = Modifier.weight(1f))
        TextButton(onClick = desfazer, modifier = Modifier.heightIn(min = ALVO_MIN)) {
            Text("Desfazer", style = Tipo.botao.copy(fontSize = tam), color = c.bronze, maxLines = 1, softWrap = false)
        }
    }
}
