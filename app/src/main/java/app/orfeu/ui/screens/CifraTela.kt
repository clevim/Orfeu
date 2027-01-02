package app.orfeu.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.orfeu.data.Ajustes
import app.orfeu.data.Fontes
import app.orfeu.data.Musica
import app.orfeu.data.Repertorio
import app.orfeu.data.Tamanhos
import app.orfeu.data.Versao
import app.orfeu.music.Acordes
import app.orfeu.music.Capotraste
import app.orfeu.music.Cifra
import app.orfeu.music.TipoLinha
import app.orfeu.music.LinhaCifra
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.INSTRUMENTOS_VISIVEIS
import app.orfeu.tuner.instrumentoValido
import app.orfeu.tuner.afinacaoDe
import app.orfeu.data.afinacaoIndiceDosAcordes
import app.orfeu.data.comAfinacao
import app.orfeu.data.indiceAfinacao
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import app.orfeu.ui.components.ALVO_MIN
import app.orfeu.ui.components.AcordeTocado
import app.orfeu.ui.components.BalaoDoAcorde
import app.orfeu.ui.components.MapaDeAcordes
import app.orfeu.ui.components.TextoDeAcordes
import app.orfeu.ui.components.ToqueAcordes
import androidx.activity.compose.BackHandler
import app.orfeu.ui.components.Ajustador
import app.orfeu.ui.components.BotaoCartao
import app.orfeu.ui.components.BotaoInicio
import app.orfeu.ui.components.BotaoOuro
import app.orfeu.ui.components.BotaoRedondo
import app.orfeu.ui.components.CaixaAviso
import app.orfeu.ui.components.PecaTexto
import app.orfeu.ui.components.AlturaDoMaior
import app.orfeu.ui.components.DockBotaoRolar
import app.orfeu.ui.components.ReservaDeTexto
import app.orfeu.ui.components.TextoEstavel
import app.orfeu.ui.components.CarregandoOrfeu
import app.orfeu.ui.components.DialogoRemover
import app.orfeu.ui.components.EntradaSuave
import app.orfeu.ui.components.FaixaAcordes
import app.orfeu.ui.components.Icones
import app.orfeu.ui.components.LinhaInterruptor
import app.orfeu.ui.components.TextoBotao
import app.orfeu.ui.components.Voltar
import app.orfeu.ui.components.animacoesLigadas
import app.orfeu.ui.components.juntarInfo
import app.orfeu.ui.components.letraGrande
import app.orfeu.ui.components.linhasPorMinuto
import app.orfeu.ui.components.rotuloTom
import app.orfeu.ui.components.spAte
import app.orfeu.ui.components.spCifra
import app.orfeu.ui.components.textoVelocidade
import app.orfeu.ui.components.toqueVivo
import app.orfeu.ui.components.zeroLimpo
import app.orfeu.ui.theme.Atkinson
import app.orfeu.ui.theme.AtkinsonMono
import app.orfeu.ui.theme.BORDA
import app.orfeu.ui.theme.BORDA_SELECAO
import app.orfeu.ui.theme.LocalCores
import app.orfeu.ui.theme.RAIO_BOTAO
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.animation.animateColorAsState
import app.orfeu.ui.components.Cota
import app.orfeu.ui.components.Filete
import app.orfeu.ui.theme.MARGEM
import app.orfeu.ui.theme.RAIO_CHIP
import app.orfeu.ui.theme.Tipo
import app.orfeu.ui.theme.Literata
import kotlin.math.roundToInt

/** Abaixo de tantas letras por linha a cifra quebra demais: aparece (uma vez) a dica de virar o celular. */
private const val COLUNAS_APERTADAS = 24

/** Toque na cifra só para a rolagem quando o dedo fica parado pelo menos este tempo (toque curto não para). */
private const val TOQUE_LONGO_MS = 300L

/** A rolagem sai do zero e chega à velocidade escolhida neste tempo (sem tranco no começo). */
private const val RAMPA_MS = 600f

/** Letras da cifra um pouco mais juntas (−0,02 em); acordes e letra iguais, para o acorde ficar sobre a sílaba. */
private val ESPACO_LETRA = (-0.02).em

/** Margem da cifra à esquerda (a barra da linha atual fica dentro dela). */
private val MARGEM_CIFRA = 16.dp

/** Espaço da régua à direita da cifra. */
private val MARGEM_REGUA = 28.dp

/**
 * Uma peça da cifra: um acorde com a letra de baixo (par), uma linha sozinha, um grupo de tablatura.
 * [marcavel]: pode ser a "linha atual" (tem letra: o que se canta; não as partes, os acordes soltos da introdução,
 * os espaços e a tablatura).
 */
internal class ItemCifra(val linhas: List<LinhaCifra>) {
    val marcavel: Boolean = linhas.any { it.tipo == TipoLinha.LETRA }
}

/**
 * Peças da cifra: cada acorde com a letra de baixo (e os pedaços em que o par quebrou para caber em [colunas])
 * vira uma peça só. Monta sem quebrar, junta os pares e quebra cada um com [Cifra.quebrar]: as linhas saem
 * iguais às de [Cifra.montar] com as mesmas colunas (há teste para isso).
 */
internal fun montarPecas(texto: String, transposicao: Int, bemol: Boolean, colunas: Int): List<ItemCifra> {
    val col = if (colunas <= 0) Int.MAX_VALUE else colunas.coerceAtLeast(8)
    val inteiras = Cifra.agrupar(Cifra.montar(texto, transposicao, bemol, 0))
    return juntarPares(inteiras).map { item ->
        val t = item.linhas.first().tipo
        when {
            t == TipoLinha.ACORDES && item.linhas.size == 2 -> ItemCifra(Cifra.quebrar(item.linhas[0].texto, item.linhas[1].texto, col))
            t == TipoLinha.ACORDES -> ItemCifra(Cifra.quebrar(item.linhas[0].texto, "", col))
            t == TipoLinha.LETRA -> ItemCifra(Cifra.quebrar("", item.linhas[0].texto, col))
            else -> item
        }
    }.filter { it.linhas.isNotEmpty() }
}

/** Junta cada linha de acordes com a letra logo embaixo dela; o resto fica como veio de [Cifra.agrupar]. */
internal fun juntarPares(blocos: List<List<LinhaCifra>>): List<ItemCifra> {
    val out = mutableListOf<ItemCifra>()
    var i = 0
    while (i < blocos.size) {
        val b = blocos[i]
        val prox = blocos.getOrNull(i + 1)
        if (b.first().tipo == TipoLinha.ACORDES && prox != null && prox.first().tipo == TipoLinha.LETRA) {
            out += ItemCifra(b + prox)
            i += 2
        } else {
            out += ItemCifra(b)
            i++
        }
    }
    return out
}

/**
 * "Rolar" parado no fim da música recomeça lá de cima? [fimEm] é onde a rolagem sozinha chegou ao fim (-1: não
 * chegou). Ao parar no fim a barra de cima volta e a cifra encolhe: o fim "anda" para baixo, e só comparar com o
 * máximo fazia o "Rolar" rolar o tamanho da barra e parar de novo.
 */
internal fun rolarDoComeco(valor: Int, maximo: Int, fimEm: Int): Boolean =
    maximo > 0 && (valor >= maximo || (fimEm >= 0 && valor >= fimEm))

/** Aviso curto em cima da barra de baixo ("Tom mudou para A. Desfazer"). [tipo] junta toques seguidos do mesmo assunto. */
internal class AvisoCifra(
    val texto: String,
    val ms: Long = 4000,
    val tipo: String = "",
    val acao: String? = null,
    val aoAcao: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CifraTela(
    url: String?,
    id: String?,
    ajustes: Ajustes,
    voltar: () -> Unit,
    ouvir: (Musica) -> Unit,
    inicio: () -> Unit = voltar,
    /** grava nos Ajustes (tamanho da letra, desenhos dos acordes, dica vista: valem para as próximas cifras) */
    mudarAjustes: ((Ajustes) -> Ajustes) -> Unit = {},
) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val densidade = LocalDensity.current
    val escopo = rememberCoroutineScope()
    val haptico = LocalHapticFeedback.current
    val anima = animacoesLigadas()
    // Versão aberta agora: "Trocar versão" no painel troca sem sair da tela.
    var alvoUrl by remember(url, id) { mutableStateOf(url) }
    var alvoId by remember(url, id) { mutableStateOf(id) }
    var versoes by remember(url, id) { mutableStateOf<List<Versao>>(emptyList()) }
    var musica by remember { mutableStateOf<Musica?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    var podeTentar by remember { mutableStateOf(true) }
    var tentativa by remember { mutableIntStateOf(0) }
    var transp by remember { mutableIntStateOf(0) }
    var capo by remember { mutableIntStateOf(0) }
    var fonte by remember { mutableIntStateOf(ajustes.fonte.coerceIn(0, Tamanhos.cifraSp.size - 1)) }
    // velocidade escolhida para esta música (0 = segue a dos Ajustes)
    var velMusica by remember { mutableIntStateOf(0) }
    var rolar by remember { mutableStateOf(false) }
    // Desenhos dos acordes, instrumento e afinação da viola ficam guardados nos Ajustes (valem para as próximas cifras).
    var verAcordes by remember(ajustes.verAcordes) { mutableStateOf(ajustes.verAcordes) }
    var instDiag by remember(ajustes.instrumentoAcordes) { mutableIntStateOf(instrumentoValido(ajustes.instrumentoAcordes)) }
    // afinação dos desenhos do instrumento escolhido (viola: Cebolão...; cavaquinho: Padrão ou Natural)
    var afinDiag by remember(ajustes.instrumentoAcordes, ajustes.afinacaoViola, ajustes.afinacaoCavaco, ajustes.afinacaoUkulele) { mutableIntStateOf(ajustes.afinacaoIndiceDosAcordes) }
    var confirmarTirar by remember { mutableStateOf(false) }
    val grande = letraGrande()
    // faixa de desenhos na tela compacta: fechada por padrão com a letra do celular a partir de 130%
    var faixaAberta by remember { mutableStateOf(densidade.fontScale < 1.3f) }
    // tela compacta (sem velocidade na barra): o painel mostra a velocidade
    var painelCompleto by remember { mutableStateOf(false) }
    // Letra, desenhos, salvar e vídeo ficam no painel de opções; o tom fica também na barra de baixo.
    var ajustesAbertos by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<AvisoCifra?>(null) }
    /** a rolagem parou por um toque longo na cifra (outro toque longo volta a rolar) */
    /** barra de cima aberta por um toque enquanto rola */
    var topoAberto by remember { mutableStateOf(false) }
    /** cada toque curto na cifra rolando conta de novo os 4 s da barra de cima */
    var toqueVez by remember { mutableIntStateOf(0) }
    /**
     * Onde a rolagem sozinha chegou ao fim (-1: não chegou). Ao parar, a barra de cima volta e o fim "anda" para
     * baixo (a cifra fica mais baixa); sem isto, "Rolar" no fim rolava só o tamanho da barra e parava de novo.
     */
    var fimEm by remember { mutableIntStateOf(-1) }
    var pausadoPorToque by remember { mutableStateOf(false) }
    var dicaVista by remember { mutableStateOf(ajustes.dicaVirarVista) }
    /** transposição de antes da série de toques no tom (o "Desfazer" volta para ela) */
    var tomDesfazer by remember { mutableIntStateOf(0) }
    /** direção da última troca de tom (os acordes rolam para cima quando o tom sobe) */
    var tomSubiu by remember { mutableStateOf(true) }
    /** o dedo está na régua: a rolagem sozinha espera */
    var arrastandoRegua by remember { mutableStateOf(false) }
    /** balão do acorde tocado na cifra (null: fechado) e onde estão os acordes na tela */
    var balao by remember { mutableStateOf<AcordeTocado?>(null) }
    val mapaAcordes = remember { MapaDeAcordes() }
    val alvoMinPx = with(densidade) { ALVO_MIN.toPx() }
    val folgaPx = with(densidade) { 6.dp.toPx() }
    val salvas by Repertorio.lista.collectAsState()
    val rolagem = rememberScrollState()
    val vel = (if (velMusica > 0) velMusica else ajustes.velocidade).coerceIn(Tamanhos.VEL_MIN, Tamanhos.VEL_MAX)

    // Tela sempre acesa enquanto a cifra está aberta (as mãos estão no instrumento). Fica em Midia.kt.
    ManterTelaAcesa()

    LaunchedEffect(alvoUrl, alvoId, tentativa) {
        erro = null
        val endereco = alvoUrl
        val salva = alvoId?.let { Repertorio.achar(it) } ?: endereco?.let { Repertorio.acharPorUrl(it) }
        // Cifra não salva: ao voltar do YouTube a tela abre de novo do zero. A última aberta (mesmo endereço)
        // guarda o id, o tom e a velocidade que a pessoa estava usando; sem isso o tom voltava ao original.
        val anterior = if (salva == null && endereco != null) Repertorio.ultima.value?.takeIf { it.url == endereco } else null
        val m: Musica? = when {
            salva != null && salva.texto.isNotEmpty() -> salva
            endereco != null -> try {
                val b = Fontes.baixar(endereco)
                versoes = Fontes.versoesVisiveis(b.versoes).filter { it.url != b.url && it.url != endereco }
                if (b.copiaGuardada) aviso = AvisoCifra(Fontes.AVISO_COPIA, 6000, "copia")
                salva?.copy(titulo = b.titulo, artista = b.artista, tom = b.tom, texto = b.texto)
                    ?: anterior?.copy(titulo = b.titulo, artista = b.artista, fonte = b.fonte, tom = b.tom, texto = b.texto)
                    ?: Musica(titulo = b.titulo, artista = b.artista, fonte = b.fonte, url = endereco, tom = b.tom, texto = b.texto)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                erro = Fontes.mensagemDeErro(e)
                podeTentar = true
                null
            }
            else -> {
                erro = "Esta cifra não está mais guardada no celular. Volte e abra de novo pela busca ou pelo repertório."
                podeTentar = false
                null
            }
        }
        if (m != null) {
            musica = m
            transp = Acordes.normalizarTransposicao(m.transposicao)
            capo = m.capotraste.coerceIn(0, Capotraste.MAX)
            velMusica = if (m.velocidade in Tamanhos.VEL_MIN..Tamanhos.VEL_MAX) m.velocidade else 0
            Repertorio.marcarUltima(ctx, m)
        }
    }

    // O aviso some sozinho depois do tempo dele.
    LaunchedEffect(aviso) {
        val a = aviso ?: return@LaunchedEffect
        delay(a.ms)
        if (aviso === a) aviso = null
    }

    fun salvaDe(m: Musica): Musica? = salvas.firstOrNull { it.id == m.id || (m.url.isNotEmpty() && it.url == m.url) }

    /** Se a música está no repertório, guarda nela o tom, o capotraste e a velocidade escolhidos agora. */
    fun lembrarEscolhas() {
        val m = musica ?: return
        val s = salvaDe(m) ?: return
        val t = transp
        val v = velMusica
        val k = capo
        escopo.launch {
            val atual = Repertorio.achar(s.id) ?: return@launch
            if (atual.transposicao != t || atual.velocidade != v || atual.capotraste != k) {
                Repertorio.salvar(atual.copy(transposicao = t, velocidade = v, capotraste = k))
            }
        }
    }

    fun tomDe(t: Int): String {
        val m = musica ?: return ""
        return if (m.tom.isNotEmpty()) Acordes.transpor(m.tom, t, Acordes.bemolPara(m.tom, t)) else ""
    }

    /** Muda o tom e mostra por 4 s "Tom mudou para X. Desfazer" (toques seguidos desfazem até o tom de antes). */
    fun mudarTom(d: Int) {
        if (aviso?.tipo != "tom") tomDesfazer = transp
        tomSubiu = d > 0
        transp = Acordes.normalizarTransposicao(transp + d)
        lembrarEscolhas()
        val novo = tomDe(transp)
        val texto = if (novo.isNotEmpty()) "Tom mudou para $novo." else "Tom mudou: ${Acordes.descreverTransposicao(transp)}."
        aviso = AvisoCifra(texto, 4000, "tom", "Desfazer") {
            tomSubiu = tomDesfazer > transp
            transp = tomDesfazer
            lembrarEscolhas()
            aviso = null
        }
    }

    fun mudarVelocidade(d: Int) {
        velMusica = (vel + d).coerceIn(Tamanhos.VEL_MIN, Tamanhos.VEL_MAX)
        lembrarEscolhas()
    }

    /** A+ / A−: muda na hora e grava nos Ajustes (antes voltava ao tamanho antigo na próxima cifra). */
    fun mudarFonte(d: Int) {
        val nova = (fonte + d).coerceIn(0, Tamanhos.cifraSp.size - 1)
        fonte = nova
        mudarAjustes { it.copy(fonte = nova) }
    }

    fun alternarRolagem() {
        pausadoPorToque = false
        if (aviso?.tipo == "rolagem") aviso = null
        val noFim = rolarDoComeco(rolagem.value, rolagem.maxValue, fimEm)
        fimEm = -1
        if (!rolar && noFim) {
            // Chegou no fim: começa de novo lá de cima.
            escopo.launch {
                rolagem.scrollTo(0)
                rolar = true
            }
        } else {
            rolar = !rolar
        }
    }

    /** Toque longo na cifra: para a rolagem (com aviso e vibração curta); outro toque longo volta a rolar. */
    /**
     * Toque curto na cifra em [p] (no conteúdo que rola). Num acorde: abre (ou troca) o balão dele, sem mostrar a
     * barra de cima e sem parar a rolagem. Fora de acorde com o balão aberto: só fecha o balão. Senão, rolando,
     * mostra a barra de cima por 4 s (a rolagem continua).
     */
    fun tocouNaCifra(p: Offset) {
        val achado = mapaAcordes.achar(p, alvoMinPx, folgaPx)
        if (achado != null) {
            balao = achado
            return
        }
        if (balao != null) {
            balao = null
            return
        }
        if (rolar) {
            topoAberto = true
            toqueVez++
        }
    }

    fun segurouNaCifra() {
        if (rolar) {
            rolar = false
            pausadoPorToque = true
            haptico.performHapticFeedback(HapticFeedbackType.LongPress)
            aviso = AvisoCifra("Rolagem parada. Toque em Rolar para continuar.", 3000, "rolagem")
        } else if (pausadoPorToque) {
            pausadoPorToque = false
            rolar = true
            if (aviso?.tipo == "rolagem") aviso = null
        }
    }

    // Rolagem suave, quadro a quadro. Quando o dedo mexe na cifra, a rolagem espera e depois continua dali.
    val tamSp = Tamanhos.cifraSp[fonte.coerceIn(0, Tamanhos.cifraSp.size - 1)]
    // Tamanho de verdade na tela: o dos Ajustes, com o aumento do celular só até 130% (ver spCifra).
    val tam = spCifra(tamSp)
    val pxPorSegundo = with(densidade) { (tam * 1.3f).toPx() } * linhasPorMinuto(vel) / 60f
    RolarCifra(rolar, rolagem, pxPorSegundo, rampa = anima, esperar = arrastandoRegua) {
        fimEm = rolagem.value
        rolar = false
    }

    val tomAtual = tomDe(transp)
    // null no tom original: o resto da tela já trata assim.
    val descTransp = if (transp == 0) null else Acordes.descreverTransposicao(transp)
    // Embaixo do nome: cantor · Tom G (o tom fica sempre à vista) e, quando há, o que mudou (tom e capotraste).
    val extra = juntarInfo(listOfNotNull(descTransp, if (capo > 0) Capotraste.descrever(capo) else null))
    // Com capotraste os acordes da cifra são os do desenho (A) e o som é outro (B): a barra diz "Soa em B".
    val textoTom = when {
        tomAtual.isEmpty() -> ""
        capo > 0 -> "Soa em $tomAtual"
        else -> "Tom $tomAtual"
    }
    // Tudo o que o tom pode virar com o −/+ (−11 a +11 meios tons): o cabeçalho, o número do dock e o painel
    // reservam o lugar do maior, e tocar no + não empurra a cifra nem os botões de baixo.
    val transps = (-11..11).map { Acordes.normalizarTransposicao(it) }.distinct()
    val tomValores = transps.map { t -> tomDe(t).ifEmpty { if (t == 0) "—" else (if (t > 0) "+$t" else "$t") } }.distinct()
    val cabecalhosPossiveis = transps.map { t ->
        val tm = tomDe(t)
        Triple(
            when { tm.isEmpty() -> ""; capo > 0 -> "Soa em $tm"; else -> "Tom $tm" },
            juntarInfo(listOfNotNull(if (t == 0) null else Acordes.descreverTransposicao(t), if (capo > 0) Capotraste.descrever(capo) else null)),
            t,
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    // Tela baixa ou letra grande: uma faixa só embaixo (Rolar e Opções; tom e velocidade no painel), cabeçalho
    // que some enquanto rola (fica só o Voltar) e desenhos recolhidos. Em 320 × 600 dp com letra 2.0 a cifra
    // tinha 3 linhas à vista; assim passa de 6.
    val compacta = densidade.fontScale >= 1.3f || maxHeight < 640.dp
    SideEffect { painelCompleto = compacta }
    Column(Modifier.fillMaxSize()) {
        val m = musica
        // Rolando, a barra de cima some inteira (a cifra ganha a tela); volta ao pausar ou num toque na cifra
        // (por 4 s, sem parar a rolagem).
        LaunchedEffect(topoAberto, rolar, toqueVez) {
            if (topoAberto && rolar) { delay(4000); topoAberto = false }
            if (!rolar) topoAberto = false
        }
        AnimatedVisibility(
            m == null || !rolar || topoAberto,
            enter = if (anima) expandVertically(tween(220)) + fadeIn(tween(220)) else EnterTransition.None,
            exit = if (anima) shrinkVertically(tween(220)) + fadeOut(tween(160)) else ExitTransition.None,
        ) {
            Cabecalho(
                m?.titulo, m?.artista.orEmpty().takeIf { m?.fonte != "pdf" && m?.fonte != "texto" }.orEmpty(), textoTom, extra, voltar, inicio,
                compacta = compacta, recolhido = false, anima = anima,
                // na tela compacta o tom só muda no painel (que cobre a cifra): não precisa reservar
                possiveis = if (compacta) emptyList() else cabecalhosPossiveis.map { it.first to it.second },
            )
        }
        when {
            erro != null -> EntradaSuave {
                CaixaAviso(erro.orEmpty(), Modifier.padding(18.dp)) {
                    if (podeTentar) BotaoOuro("Tentar de novo", Modifier.fillMaxWidth()) { tentativa++ }
                }
            }
            m == null -> Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                CarregandoOrfeu("Abrindo a cifra…")
            }
            else -> {
                val tomBase = remember(m.tom, m.texto) { m.tom.ifEmpty { Acordes.acordesDoTexto(m.texto, 0).firstOrNull().orEmpty() } }
                // Com capotraste, a cifra e os desenhos mostram a forma tocada (o som continua no tom escolhido).
                val transpForma = Acordes.normalizarTransposicao(transp - capo)
                val bemol = Acordes.bemolPara(tomBase, transpForma)
                val estiloLetra = TextStyle(fontFamily = AtkinsonMono, fontWeight = FontWeight.Medium, fontSize = tam, lineHeight = tam * 1.3f, letterSpacing = ESPACO_LETRA, color = c.texto)
                val estiloAcorde = TextStyle(
                    fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = tam, lineHeight = tam * 1.25f,
                    letterSpacing = ESPACO_LETRA, color = c.acorde,
                )
                val medidor = rememberTextMeasurer()
                val larguraLetra = remember(tam, medidor, densidade) {
                    (medidor.measure(AnnotatedString("M".repeat(20)), estiloAcorde).size.width / 20f).coerceAtLeast(1f)
                }
                // margem: 16 dp à esquerda e 28 dp à direita (lá fica a régua)
                val margemPx = with(densidade) { (MARGEM_CIFRA + MARGEM_REGUA).toPx() }
                val segurar by rememberUpdatedState<() -> Unit>({ segurouNaCifra() })
                val tocar by rememberUpdatedState<(Offset) -> Unit>({ p -> tocouNaCifra(p) })
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    // a cifra aparece com um fade curto ao abrir (uma vez; nada anima enquanto ela rola)
                    EntradaSuave(modifier = Modifier.fillMaxSize()) {
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            // Quantas letras cabem numa linha: o que passar disso desce junto com o acorde de cima.
                            val colunas = (((constraints.maxWidth - margemPx) / larguraLetra).toInt() - 1).coerceAtLeast(8)
                            // Acorde com a letra de baixo viram uma peça só, com os pedaços que quebraram na tela estreita
                            // (a "linha atual" marca a frase inteira). As linhas são as mesmas de Cifra.montar.
                            val itens = remember(m.texto, transpForma, bemol, colunas) { montarPecas(m.texto, transpForma, bemol, colunas) }
                            // Letra grande ou tela estreita: a dica de virar o celular aparece uma vez só, como aviso que some.
                            val apertada = colunas < COLUNAS_APERTADAS || fonte > Tamanhos.FONTE_NORMAL
                            LaunchedEffect(apertada) {
                                if (apertada && !dicaVista) {
                                    dicaVista = true
                                    mudarAjustes { it.copy(dicaVirarVista = true) }
                                    if (aviso == null) aviso = AvisoCifra("Vire o celular de lado para caber melhor.", 4000, "dica")
                                }
                            }
                            // Onde cada peça está dentro da cifra (para achar a linha atual sem recompor nada ao rolar).
                            val topos = remember(itens) { FloatArray(itens.size) }
                            val alturas = remember(itens) { FloatArray(itens.size) }
                            var versaoPosicoes by remember(itens) { mutableIntStateOf(0) }
                            val janela = constraints.maxHeight.toFloat()
                            // Linha de leitura: começa no topo e desce até 30% da tela nos primeiros passos da rolagem
                            // (sem pular de uma linha para outra logo no começo).
                            val atual by remember(itens, janela) {
                                derivedStateOf {
                                    versaoPosicoes
                                    val v = rolagem.value.toFloat()
                                    val leitura = v + minOf(v, janela * 0.3f)
                                    var achou = -1
                                    for (i in itens.indices) {
                                        if (!itens[i].marcavel) continue
                                        if (achou < 0) achou = i
                                        if (topos[i] <= leitura + 1f) achou = i else break
                                    }
                                    achou
                                }
                            }
                            // Lido só na hora de animar a troca de tom (no transitionSpec), nunca ao compor: lido aqui,
                            // cada peça que saía do topo recompunha a cifra inteira enquanto rolava (tranco na 10).
                            val primeiroVisivel = remember(itens) {
                                derivedStateOf {
                                    versaoPosicoes
                                    val v = rolagem.value.toFloat()
                                    itens.indices.firstOrNull { topos[it] + alturas[it] > v } ?: 0
                                }
                            }
                            val cedro = c.sup2
                            val bronze = c.bronze
                            val margemEsq = with(densidade) { MARGEM_CIFRA.toPx() }
                            Column(
                                Modifier.fillMaxSize().verticalScroll(rolagem)
                                    // o mapa dos acordes mede as linhas a partir daqui (o mesmo lugar em que o toque chega)
                                    .onPlaced { mapaAcordes.base = it }
                                    // Toque curto não para a rolagem (a mão encosta sem querer): só segurando 0,3 s.
                                    // Arrastar continua rolando a cifra com o dedo, sem parar a rolagem.
                                    .pointerInput(Unit) {
                                        awaitEachGesture {
                                            val baixo = awaitFirstDown(requireUnconsumed = false)
                                            var saiu = false
                                            val soltou = withTimeoutOrNull(TOQUE_LONGO_MS) {
                                                if (waitForUpOrCancellation() == null) saiu = true
                                                true
                                            }
                                            if (soltou == true && !saiu) tocar(baixo.position)
                                            if (soltou == null && !saiu) {
                                                val agora = currentEvent.changes.firstOrNull { it.id == baixo.id }
                                                val parado = agora == null || (agora.position - baixo.position).getDistance() < viewConfiguration.touchSlop
                                                if (parado) segurar()
                                            }
                                        }
                                    }
                                    .semantics {
                                        if (rolar) {
                                            onClick(label = "Parar a rolagem") {
                                                segurouNaCifra()
                                                true
                                            }
                                        }
                                    }
                                    .padding(end = MARGEM_REGUA, top = 10.dp),
                            ) {
                                itens.forEachIndexed { ii, item ->
                                    val l = item.linhas.first()
                                    Column(
                                        Modifier.fillMaxWidth()
                                            .onPlaced { co ->
                                                val y = co.positionInParent().y
                                                val h = co.size.height.toFloat()
                                                if (topos[ii] != y || alturas[ii] != h) {
                                                    topos[ii] = y
                                                    alturas[ii] = h
                                                    versaoPosicoes++
                                                }
                                            }
                                            .then(
                                                if (item.marcavel) {
                                                    Modifier.drawBehind {
                                                        // Linha atual: fundo Cedro e barra de bronze de 5 dp na esquerda (não depende só da cor).
                                                        if (atual == ii) {
                                                            val folga = 3.dp.toPx()
                                                            drawRect(cedro, Offset(0f, -folga), Size(size.width, size.height + folga * 2))
                                                            drawRect(bronze, Offset(0f, -folga), Size(5.dp.toPx(), size.height + folga * 2))
                                                        }
                                                    }
                                                } else Modifier,
                                            )
                                            .padding(start = MARGEM_CIFRA),
                                    ) {
                                        if (l.tipo == TipoLinha.TAB) {
                                            val tamTab = tam * 0.75f
                                            Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                                                Text(
                                                    item.linhas.joinToString("\n") { it.texto }, fontFamily = AtkinsonMono, fontSize = tamTab,
                                                    lineHeight = tamTab * 1.2f, color = c.texto, softWrap = false,
                                                )
                                            }
                                        } else item.linhas.forEachIndexed { k, linha ->
                                            when (linha.tipo) {
                                                TipoLinha.TAB -> {}
                                                // Troca de tom: cada linha de acordes "rola" como um contador mecânico (160 ms),
                                                // uma depois da outra (12 ms por linha visível, até 120 ms).
                                                TipoLinha.ACORDES -> {
                                                    val sozinha = item.linhas.getOrNull(k + 1)?.tipo != TipoLinha.LETRA
                                                    AnimatedContent(
                                                        linha.texto, Modifier.clipToBounds(), label = "acordes",
                                                        transitionSpec = {
                                                            if (!anima) {
                                                                EnterTransition.None togetherWith ExitTransition.None
                                                            } else {
                                                                val atraso = ((ii - primeiroVisivel.value).coerceIn(0, 10) * 12)
                                                                val d = if (tomSubiu) 1 else -1
                                                                (slideInVertically(tween(160, atraso)) { it * d } + fadeIn(tween(160, atraso))) togetherWith
                                                                    (slideOutVertically(tween(160, atraso)) { -it * d } + fadeOut(tween(120, atraso)))
                                                            }
                                                        },
                                                    ) { t ->
                                                        // só a linha atual (não a que está saindo na troca de tom) abre o balão
                                                        val toque = if (t == linha.texto) ToqueAcordes(mapaAcordes, "$ii:$k", larguraLetra) { balao = it } else null
                                                        LinhaDeAcordes(t, estiloAcorde, sozinha, toque)
                                                    }
                                                }
                                                // Nome da parte como cota de planta: INTRO, PRIMEIRA PARTE (sem colchetes).
                                                TipoLinha.SECAO -> Cota(linha.texto, Modifier.padding(top = 14.dp, bottom = 4.dp))
                                                TipoLinha.VAZIA -> Spacer(Modifier.height(with(densidade) { (tam * 0.6f).toDp() }))
                                                TipoLinha.LETRA -> Text(linha.texto, style = estiloLetra)
                                            }
                                        }
                                    }
                                }
                                FimDaMusica {
                                    fimEm = -1
                                    escopo.launch { if (anima) rolagem.animateScrollTo(0) else rolagem.scrollTo(0) }
                                }
                            }
                            // Régua do luthier à direita: mostra onde você está na música; arrastar nela rola a cifra.
                            Regua(
                                rolagem, Modifier.align(Alignment.TopEnd).fillMaxHeight(),
                                aoArrastar = { arrastandoRegua = it },
                            )
                            // Tom, capotraste ou tamanho mudaram: os acordes mudaram de nome ou de lugar, o balão fecha.
                            LaunchedEffect(itens, tam) { balao = null }
                            balao?.let { b ->
                                BalaoDoAcorde(
                                    b, rolagem, constraints.maxWidth, constraints.maxHeight, instDiag, afinDiag, capo,
                                    bemolSom = Acordes.bemolPara(tomBase, transp), preferirAcima = !rolar, ajustarRolagem = !rolar,
                                ) { balao = null }
                            }
                        }
                    }
                }
                // Avisos ("Vire o celular de lado", "Tom mudou", "Sem internet") entre a cifra e a barra de baixo:
                // empurram a cifra um pouco, mas não cobrem a letra.
                AvisoFlutuante(aviso, anima)
                val acordes = remember(m.texto, transpForma, bemol) { Acordes.acordesDoTexto(m.texto, transpForma, bemol) }
                // Desenhos dos acordes: só quando ligados no painel, numa faixa baixa que rola de lado.
                // Na tela compacta a faixa se recolhe numa linha (fechada por padrão com a letra grande).
                if (verAcordes && acordes.isNotEmpty()) {
                    if (compacta) {
                        LinhaRecolherDesenhos(faixaAberta) { faixaAberta = !faixaAberta }
                        AnimatedVisibility(
                            faixaAberta,
                            enter = if (anima) expandVertically(tween(200)) + fadeIn(tween(200)) else EnterTransition.None,
                            exit = if (anima) shrinkVertically(tween(180)) + fadeOut(tween(150)) else ExitTransition.None,
                        ) {
                            FaixaAcordes(acordes, instDiag, afinDiag, Modifier.background(c.barra).padding(horizontal = 8.dp, vertical = 4.dp), comTitulo = false)
                        }
                    } else {
                        FaixaAcordes(acordes, instDiag, afinDiag, Modifier.background(c.barra).padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
                // Dock perto do polegar, em duas faixas separadas por filete: TOM [−] G [+] e Opções; depois Rolar (bronze)
                // e VELOCIDADE [−] 2 [+] com a escada de trastes. Rolando: uma faixa só, "Pausar" e a velocidade
                // (o tom se troca parado; a velocidade se acerta enquanto a cifra desce). A faixa de baixo é a
                // mesma nos dois: ao começar a rolar só a de cima sai, e o Pausar e o −/+ ficam no mesmo lugar.
                val tom: @Composable () -> Unit = {
                    AjustadorCifra(
                        if (capo > 0) "Soa em" else "Tom", tomAtual.ifEmpty { if (transp == 0) "—" else (if (transp > 0) "+$transp" else "$transp") },
                        descricao = (if (tomAtual.isNotEmpty()) (if (capo > 0) "Soa em $tomAtual" else rotuloTom(tomAtual)) + (descTransp?.let { ", $it" } ?: "") else "Tom") +
                            (if (capo > 0) ", ${Capotraste.descrever(capo)}" else ""),
                        menos = "Baixar meio tom", mais = "Subir meio tom", corValor = c.bronze,
                        aoMenos = { mudarTom(-1) }, aoMais = { mudarTom(1) }, possiveis = tomValores,
                        embaixo = if (capo > 0) ({
                            Text(
                                "capotraste $capo", style = Tipo.apoio.copy(fontSize = spAte(13f, 1.15f), lineHeight = spAte(16f, 1.15f)),
                                color = c.apoio, maxLines = 1, softWrap = false,
                            )
                        }) else null,
                    )
                }
                val velocidade: @Composable () -> Unit = {
                    AjustadorCifra(
                        "Velocidade", "$vel", descricao = "Velocidade ${textoVelocidade(vel)}",
                        menos = "Mais devagar", mais = "Mais rápido",
                        podeMenos = vel > Tamanhos.VEL_MIN, podeMais = vel < Tamanhos.VEL_MAX,
                        aoMenos = { mudarVelocidade(-1) }, aoMais = { mudarVelocidade(1) },
                        possiveis = (Tamanhos.VEL_MIN..Tamanhos.VEL_MAX).map { "$it" },
                        embaixo = { EscadaDeTrastes(vel, anima) }, alvo = ALVO_DOCK,
                    )
                }
                val descRolar = if (rolar) "Pausar a rolagem" else "Rolar a cifra sozinha"
                // a largura do VELOCIDADE [−] 16 [+]: os dois botões, os vãos e a coluna do número (ou a escada)
                val larguraVelocidade = ALVO_DOCK * 2 + 8.dp +
                    maxOf(app.orfeu.ui.components.larguraMinimaDoValor((Tamanhos.VEL_MIN..Tamanhos.VEL_MAX).map { "$it" }), 60.dp)
                Column(
                    Modifier.fillMaxWidth().background(c.sup)
                        .drawBehind { drawLine(c.filete, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
                        // a altura anima presa embaixo: a faixa que fica (Rolar/Pausar) não sobe nem desce no meio
                        .then(if (anima) Modifier.animateContentSize(tween(220), alignment = Alignment.BottomCenter) else Modifier)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (compacta) {
                        // Uma faixa só. Parado: Rolar e Opções (o tom e a velocidade ficam no painel; o tom também no
                        // cabeçalho). Rolando: Pausar e a velocidade. Tudo preso embaixo: rolando, a faixa cresce para
                        // cima (o nome da velocidade), e o Pausar fica onde estava o Rolar, debaixo do dedo.
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            DockBotaoRolar(rolar, descRolar, Modifier.weight(1f)) { alternarRolagem() }
                            // parado, o Opções tem a largura da velocidade: o Rolar e o Pausar têm a mesma largura
                            if (rolar) velocidade() else BotaoOpcoes(Modifier.width(larguraVelocidade).padding(bottom = 4.dp)) { ajustesAbertos = true }
                        }
                    } else {
                        if (!rolar) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                tom()
                                BotaoOpcoes(Modifier.weight(1f)) { ajustesAbertos = true }
                            }
                            Filete()
                        }
                        // Rolar/Pausar e a velocidade afastados 14 dp: o polegar que procura o Pausar não muda a
                        // velocidade sem querer.
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            DockBotaoRolar(rolar, descRolar, Modifier.weight(1f)) { alternarRolagem() }
                            velocidade()
                        }
                    }
                }
            }
        }
    }
    }

    // Balão do acorde: rolando, some sozinho em 6 s (parado, fica até fechar); o painel de opções fecha o balão;
    // o voltar do celular fecha o balão antes de sair da cifra.
    LaunchedEffect(balao, rolar) {
        if (balao != null && rolar) {
            delay(6000)
            balao = null
        }
    }
    LaunchedEffect(ajustesAbertos) { if (ajustesAbertos) balao = null }
    BackHandler(enabled = balao != null) { balao = null }

    // Painel de opções: sobe por baixo e fecha tocando fora (ou com o voltar do celular).
    val mp = musica
    if (ajustesAbertos && mp != null) {
        val estadoPainel = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { ajustesAbertos = false }, sheetState = estadoPainel,
            containerColor = c.sup, contentColor = c.texto,
        ) {
            val salva = salvaDe(mp)
            val inst = INSTRUMENTOS[instDiag.coerceIn(0, INSTRUMENTOS.size - 1)]
            val afinacao = afinacaoDe(instDiag, afinDiag)
            val notas = afinacao.cordas.map { it.midi }
            // Capotraste sugerido: a casa que deixa menos acordes com pestana no instrumento dos desenhos.
            val tomBase = mp.tom.ifEmpty { Acordes.acordesDoTexto(mp.texto, 0).firstOrNull().orEmpty() }
            val soando = remember(mp.texto, transp, tomBase) { Acordes.acordesDoTexto(mp.texto, transp, Acordes.bemolPara(tomBase, transp)) }
            val sugerida = remember(soando, inst.id, notas) { Capotraste.sugerir(soando, inst.id, notas) }
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Opções da cifra", style = Tipo.titulo28.copy(fontSize = spAte(26f, 1.3f), lineHeight = spAte(31f, 1.3f)),
                    color = c.texto, modifier = Modifier.semantics { heading() },
                )
                // "Salvar no repertório" quebrava no meio da palavra a 130%: um botão por linha a partir daí.
                GradeBotoes(
                    if (LocalDensity.current.fontScale >= 1.25f) 1 else 2,
                    listOf(
                        { mod ->
                            BotaoCartao(
                                if (salva != null) "No repertório" else "Salvar no repertório", mod, altura = 54.dp, fonte = 17,
                                descricao = if (salva != null) "No repertório. Tocar para remover do repertório" else "Salvar no repertório",
                                icone = if (salva != null) Icones.EstrelaCheia else Icones.Estrela,
                            ) {
                                if (salva != null) {
                                    confirmarTirar = true
                                } else {
                                    val nova = mp.copy(transposicao = transp, velocidade = velMusica, capotraste = capo)
                                    escopo.launch { Repertorio.salvar(nova) }
                                }
                            }
                        },
                        { mod ->
                            BotaoCartao(
                                "Vídeo com a cifra", mod, altura = 54.dp, fonte = 17,
                                descricao = "Vídeo com a cifra: o vídeo do YouTube com a cifra embaixo", icone = Icones.Video,
                            ) {
                                rolar = false
                                ajustesAbertos = false
                                ouvir(mp.copy(transposicao = transp, velocidade = velMusica, capotraste = capo))
                            }
                        },
                    ),
                )
                // O nome do tom ("Sol", "Fá sustenido menor"), a linha "Meio tom acima" e o "Voltar ao tom original" ficam
                // sempre no lugar, com a altura do maior: antes o primeiro + fazia tudo embaixo (a velocidade) descer.
                val valorTom = { t: Int -> tomDe(t).let { tm -> if (tm.isNotEmpty()) rotuloTom(tm).removePrefix("Tom ") else (if (t == 0) "original" else Acordes.descreverTransposicao(t)) } }
                Ajustador(
                    "Tom", valorTom(transp),
                    descricao = if (tomAtual.isNotEmpty()) rotuloTom(tomAtual) + (descTransp?.let { ", $it" } ?: "") else "Tom",
                    menos = "Baixar meio tom", mais = "Subir meio tom", largo = true, aoMenos = { mudarTom(-1) }, aoMais = { mudarTom(1) },
                    possiveis = transps.map { valorTom(it) },
                )
                TextoEstavel(
                    descTransp?.replaceFirstChar { it.uppercase() }.orEmpty(),
                    transps.filter { it != 0 }.map { Acordes.descreverTransposicao(it).replaceFirstChar { ch -> ch.uppercase() } },
                    style = TextStyle(fontSize = 16.sp, lineHeight = 21.sp), color = c.apoio, modifier = Modifier.fillMaxWidth(),
                )
                // O −/+ do tom fica a pelo menos 16 dp do A−/A+ e do −/+ da velocidade (12 do espaço + 8 daqui).
                Spacer(Modifier.height(8.dp))
                if (painelCompleto) {
                    // Tela compacta: a velocidade sai da barra de baixo e fica aqui.
                    Ajustador(
                        "Velocidade", textoVelocidade(vel), descricao = "Velocidade ${textoVelocidade(vel)}",
                        menos = "Mais devagar", mais = "Mais rápido", podeMenos = vel > Tamanhos.VEL_MIN, podeMais = vel < Tamanhos.VEL_MAX,
                        largo = true, aoMenos = { mudarVelocidade(-1) }, aoMais = { mudarVelocidade(1) },
                        possiveis = (Tamanhos.VEL_MIN..Tamanhos.VEL_MAX).map { textoVelocidade(it) },
                    )
                    Spacer(Modifier.height(8.dp))
                }
                // Voltar ao original é secundário: um botão de texto, não o dourado principal. Fica sempre no lugar
                // (apagado no tom original), para o que vem embaixo não pular no primeiro toque do tom.
                TextButton(
                    onClick = { tomSubiu = transp < 0; transp = 0; lembrarEscolhas() },
                    enabled = transp != 0,
                    modifier = Modifier.fillMaxWidth().heightIn(min = ALVO_MIN),
                ) {
                    val cor = if (transp != 0) c.ouro else c.apoio.copy(alpha = 0.6f)
                    Icon(Icones.Recomecar, contentDescription = null, tint = cor, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Voltar ao tom original", fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = cor, textAlign = TextAlign.Center)
                }
                // O capotraste sugerido muda com o tom (num tom aparece, no outro some): a seção tem sempre a altura da
                // maior que o −/+ do tom pode mostrar. Antes, tocar no + fazia ela surgir e o painel inteiro pulava
                // (o "−" do tom saía de baixo do dedo e o "Tamanho do texto" descia ~170 dp).
                val secoes = remember(mp.texto, tomBase, inst.id, notas, capo, transp) {
                    val todas = transps.map { t ->
                        val so = if (t == transp) soando else Acordes.acordesDoTexto(mp.texto, t, Acordes.bemolPara(tomBase, t))
                        val sug = if (t == transp) sugerida else Capotraste.sugerir(so, inst.id, notas)
                        SecaoCapo(capo, sug, if (capo > 0) 0 else Capotraste.pestanas(so, 0, inst.id, notas), if (capo > 0) 0 else Capotraste.pestanas(so, sug, inst.id, notas), rotuloTom(tomDe(t)))
                    }
                    val atual = todas[transps.indexOf(transp).coerceAtLeast(0)]
                    listOf(atual) + (todas.distinct() - atual)
                }
                if (secoes.any { it.mostra }) {
                    AlturaDoMaior(secoes.size, 0, Modifier.fillMaxWidth()) { k ->
                        val s = secoes[k]
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            RotuloPainel("CAPOTRASTE")
                            when {
                                s.capo > 0 -> {
                                    Text(
                                        "Com o ${Capotraste.descrever(s.capo)}, a cifra e os desenhos mostram o jeito de tocar. " +
                                            "O som continua no ${s.rotuloTom.ifEmpty { "mesmo tom" }}.",
                                        fontSize = 16.sp, lineHeight = 21.sp, color = c.apoio,
                                    )
                                    BotaoCartao("Tirar o capotraste", Modifier.fillMaxWidth(), altura = 54.dp, fonte = 17) {
                                        capo = 0
                                        lembrarEscolhas()
                                    }
                                }
                                s.sugerida > 0 -> {
                                    Text(
                                        "Esta cifra tem ${s.antes} ${if (s.antes == 1) "acorde" else "acordes"} com pestana ${if (inst.id == "viola") "na" else "no"} ${inst.nome.lowercase()}. " +
                                            "Com o ${Capotraste.descrever(s.sugerida)}, ${if (s.depois == 0) "nenhum" else "só ${s.depois}"}.",
                                        fontSize = 16.sp, lineHeight = 21.sp, color = c.apoio,
                                    )
                                    BotaoCartao("Usar capotraste na ${s.sugerida}ª casa", Modifier.fillMaxWidth(), altura = 54.dp, fonte = 17) {
                                        capo = s.sugerida
                                        lembrarEscolhas()
                                    }
                                }
                                else -> Text(
                                    "Neste tom o capotraste não deixa os acordes mais fáceis ${if (inst.id == "viola") "na" else "no"} ${inst.nome.lowercase()}.",
                                    fontSize = 16.sp, lineHeight = 21.sp, color = c.apoio,
                                )
                            }
                        }
                    }
                }
                val nomeTam = Tamanhos.nomes[fonte.coerceIn(0, Tamanhos.nomes.size - 1)]
                Ajustador(
                    "Tamanho do texto", nomeTam, descricao = "Tamanho do texto da cifra: $nomeTam",
                    menos = "Texto menor", mais = "Texto maior", podeMenos = fonte > 0, podeMais = fonte < Tamanhos.cifraSp.size - 1,
                    sinalMenos = "A−", sinalMais = "A+", largo = true, aoMenos = { mudarFonte(-1) }, aoMais = { mudarFonte(1) },
                    possiveis = Tamanhos.nomes,
                )
                if (mp.texto.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    LinhaInterruptor("Desenhos dos acordes", verAcordes) {
                        verAcordes = it
                        mudarAjustes { a -> a.copy(verAcordes = it) }
                    }
                    if (verAcordes) {
                        SeletorInstrumentoCifra(instDiag) { i ->
                            instDiag = i
                            // cada instrumento volta com a afinação que tinha (a da viola não vale para o cavaquinho)
                            afinDiag = ajustes.indiceAfinacao(i)
                            mudarAjustes { a -> a.copy(instrumentoAcordes = i) }
                        }
                        if (inst.afinacoes.size > 1) {
                            BotaoBarra("Afinação: ${afinacao.nome} (tocar para trocar)", Modifier.fillMaxWidth(), altura = 52.dp, fonte = 15) {
                                val nova = (afinDiag + 1) % inst.afinacoes.size
                                val qual = instDiag
                                afinDiag = nova
                                mudarAjustes { a -> a.comAfinacao(qual, nova) }
                            }
                        }
                    }
                }
                // Outras versões da mesma música (simplificada, viola, cavaco...) sem sair da cifra.
                if (versoes.isNotEmpty()) {
                    RotuloPainel("TROCAR VERSÃO")
                    versoes.forEach { v ->
                        BotaoCartao(
                            juntarInfo(listOf(v.rotulo, Fontes.nome(v.fonte), v.detalhe)), Modifier.fillMaxWidth(), altura = 54.dp, fonte = 17,
                            descricao = "Abrir a versão ${v.rotulo} de ${Fontes.nome(v.fonte)}",
                        ) {
                            ajustesAbertos = false
                            rolar = false
                            musica = null
                            transp = 0
                            capo = 0
                            alvoId = null
                            alvoUrl = v.url
                            // a outra versão abre do começo (antes abria na altura em que esta estava)
                            fimEm = -1
                            escopo.launch { rolagem.scrollTo(0) }
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                // Um jeito claro de fechar (antes só tocando fora do painel).
                BotaoOuro("Pronto", Modifier.fillMaxWidth(), fonte = 19) {
                    escopo.launch { estadoPainel.hide() }.invokeOnCompletion { ajustesAbertos = false }
                }
            }
        }
    }

    if (confirmarTirar) {
        val m = musica
        val s = m?.let { salvaDe(it) }
        DialogoRemover(m?.titulo.orEmpty(), colada = m?.fonte == "texto", remover = {
            confirmarTirar = false
            if (s != null) escopo.launch { Repertorio.remover(s.id) }
        }, cancelar = { confirmarTirar = false })
    }
}

/**
 * Linha de acordes. "Intro:", "Solo:", "Final:" no começo saem como as partes e só os acordes na cor de acorde.
 * Numa linha [sozinha] (sem letra embaixo) o rótulo vira cota em cima dos acordes; com letra embaixo fica na
 * letra de largura fixa, na cor de apoio, para não tirar os acordes de cima das sílabas.
 */
@Composable
private fun LinhaDeAcordes(texto: String, estilo: TextStyle, sozinha: Boolean, toque: ToqueAcordes? = null) {
    val c = LocalCores.current
    val k = Cifra.rotuloDaLinha(texto)
    if (k == 0) {
        TextoDeAcordes(AnnotatedString(texto), estilo, toque)
        return
    }
    if (sozinha) {
        // "Intro: G C G" sem letra embaixo: INTRO vira cota (como as partes) e os acordes descem para a linha de baixo.
        Column {
            Cota(texto.take(k).trim().trimEnd(':'), Modifier.padding(top = 14.dp, bottom = 4.dp))
            TextoDeAcordes(AnnotatedString(texto.drop(k).trimStart()), estilo, toque)
        }
        return
    }
    val rotulo = buildAnnotatedString {
        withStyle(SpanStyle(color = c.apoio)) { append(texto.take(k)) }
        append(texto.drop(k))
    }
    TextoDeAcordes(rotulo, estilo, toque)
}

/** No fim da cifra: "Fim da música" e "Do começo" (volta lá para cima). */
@Composable
private fun FimDaMusica(doComeco: () -> Unit) {
    val c = LocalCores.current
    Column(
        Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.width(64.dp).height(1.dp).background(c.filete))
        Text("FIM DA MÚSICA", style = Tipo.cota.copy(fontSize = spAte(14f, 1.3f), lineHeight = spAte(18f, 1.3f)), color = c.apoio)
        BotaoCartao(
            "Do começo", Modifier.widthIn(min = 180.dp), altura = 54.dp, fonte = 17,
            descricao = "Voltar para o começo da cifra", icone = Icones.Recomecar, onClick = doComeco,
        )
    }
}

/**
 * Rola [rolagem] sozinha, quadro a quadro, enquanto [ativo]. Começa do zero e chega à velocidade em 600 ms
 * ([rampa]; sem ela, já começa na velocidade). Quando o dedo mexe na tela a rolagem espera e depois continua
 * dali. Mudar a velocidade não recomeça a rampa. Chegando no fim, chama [aoChegarNoFim].
 */
@Composable
private fun RolarCifra(ativo: Boolean, rolagem: ScrollState, pxPorSegundo: Float, rampa: Boolean, esperar: Boolean = false, aoChegarNoFim: () -> Unit) {
    val vel by rememberUpdatedState(pxPorSegundo)
    val espera by rememberUpdatedState(esperar)
    val fim by rememberUpdatedState(aoChegarNoFim)
    LaunchedEffect(ativo) {
        if (!ativo) return@LaunchedEffect
        val comeco = withFrameNanos { it }
        var antes = comeco
        while (isActive) {
            val agora = withFrameNanos { it }
            val dt = ((agora - antes) / 1_000_000_000f).coerceIn(0f, 0.1f)
            antes = agora
            if (rolagem.isScrollInProgress || espera) continue
            if (rolagem.value >= rolagem.maxValue) {
                fim()
                break
            }
            val t = ((agora - comeco) / 1_000_000f / RAMPA_MS).coerceIn(0f, 1f)
            val fator = if (rampa) t * t * (3f - 2f * t) else 1f
            try {
                rolagem.scrollBy(vel * fator * dt)
            } catch (e: CancellationException) {
                // o dedo do usuário tomou a rolagem: só seguimos se a tela ainda está rolando
                if (!isActive) throw e
            }
        }
    }
}

/**
 * Barra de cima: "← Voltar" e "Início" numa linha; embaixo o nome da música em Literata (até 2 linhas) e
 * "Cantor · **Tom G**" com o que mudou ([extra]: tom mudado, capotraste). Um filete separa da cifra.
 */
@Composable
private fun Cabecalho(
    titulo: String?,
    artista: String,
    tom: String,
    extra: String,
    voltar: () -> Unit,
    inicio: () -> Unit,
    /** tela baixa ou letra grande: título numa linha só */
    compacta: Boolean = false,
    /** rolando na tela compacta: só o Voltar (o resto volta ao pausar) */
    recolhido: Boolean = false,
    anima: Boolean = true,
    /** os (tom, extra) que o −/+ do tom pode mostrar: a linha de baixo reserva a altura da maior (até duas linhas) */
    possiveis: List<Pair<String, String>> = emptyList(),
) {
    val c = LocalCores.current
    Column(Modifier.fillMaxWidth().background(c.fundo)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 2.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Voltar("Voltar", Modifier.weight(1f, fill = false), maxEscala = if (recolhido) 1.15f else 1.3f, onClick = voltar)
            if (!recolhido) BotaoInicio(inicio, Modifier.padding(start = 8.dp))
        }
        AnimatedVisibility(
            titulo != null && !recolhido,
            enter = if (anima) expandVertically(tween(220)) + fadeIn(tween(220)) else EnterTransition.None,
            exit = if (anima) shrinkVertically(tween(200)) + fadeOut(tween(150)) else ExitTransition.None,
        ) {
        Column {
        if (titulo != null) {
            val tam = spAte(28f, 1.2f)
            Text(
                zeroLimpo(titulo), style = Tipo.titulo28.copy(fontSize = tam, lineHeight = tam * 1.15f), color = c.texto,
                maxLines = if (compacta) 1 else 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = MARGEM_CIFRA + 4.dp, end = 12.dp, top = 2.dp).semantics { heading() },
            )
            val sub = subDoCabecalho(artista, tom, extra, c.texto)
            val tamSub = spAte(16f, 1.3f)
            val estSub = Tipo.apoio.copy(fontSize = tamSub, lineHeight = tamSub * 1.3f)
            // Ao tocar no −/+ do tom aparece "· meio tom acima" e a linha virava duas: a cifra descia e subia.
            // A altura é a da maior linha possível (no máximo duas).
            val estados = remember(possiveis, artista, estSub, sub) {
                (possiveis.map { (t, x) -> subDoCabecalho(artista, t, x, c.texto) } + sub).filter { it.isNotEmpty() }.distinct().map { listOf(PecaTexto(it, estSub, 2)) }
            }
            if (estados.isNotEmpty()) {
                ReservaDeTexto(estados, Modifier.padding(start = MARGEM_CIFRA + 4.dp, end = 12.dp)) {
                    if (sub.isNotEmpty()) Text(sub, style = estSub, color = c.apoio, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        }
        }
        Spacer(Modifier.height(if (recolhido) 2.dp else if (compacta) 4.dp else 8.dp))
        Filete()
    }
}

/** O que a seção do capotraste do painel mostra num tom: com capotraste posto, a sugestão, ou nenhuma das duas. */
private data class SecaoCapo(val capo: Int, val sugerida: Int, val antes: Int, val depois: Int, val rotuloTom: String) {
    val mostra get() = capo > 0 || sugerida > 0
}

/** "Cantor · **Tom G** · meio tom acima" (o tom em negrito, sem quebrar no meio). */
private fun subDoCabecalho(artista: String, tom: String, extra: String, corTom: Color) = buildAnnotatedString {
    if (artista.isNotBlank()) append(artista.trim())
    if (tom.isNotEmpty()) {
        if (length > 0) append(" · ")
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = corTom)) { append(tom.replace(' ', '\u00A0')) }
    }
    if (extra.isNotEmpty()) {
        if (length > 0) append(" · ")
        append(extra)
    }
}

/** Linha da tela compacta que abre e fecha a faixa de desenhos dos acordes. */
@Composable
private fun LinhaRecolherDesenhos(aberta: Boolean, alternar: () -> Unit) {
    val c = LocalCores.current
    Row(
        Modifier.fillMaxWidth().background(c.barra).toqueVivo()
            .clickable(role = Role.Button, onClickLabel = if (aberta) "Esconder os desenhos" else "Mostrar os desenhos", onClick = alternar)
            .clearAndSetSemantics {
                contentDescription = if (aberta) "Desenhos dos acordes, abertos" else "Desenhos dos acordes, fechados"
                onClick(if (aberta) "Esconder os desenhos" else "Mostrar os desenhos") { alternar(); true }
            }
            .heightIn(min = ALVO_MIN).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "ACORDES", style = Tipo.cota.copy(fontSize = spAte(14f, 1.15f), lineHeight = spAte(17f, 1.15f)), color = c.apoio,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            if (aberta) "Esconder ▾" else "Mostrar ▴", style = Tipo.botao.copy(fontSize = spAte(16f, 1.3f), lineHeight = spAte(20f, 1.3f)),
            color = c.bronze, maxLines = 1, softWrap = false,
        )
    }
}

/**
 * Régua do luthier à direita da cifra: uma marca a cada 8 dp e uma maior a cada 40 dp, com um triângulo de bronze
 * que mostra onde você está na música. Arrastar nela rola a cifra junto, a partir de onde está (não pula: um
 * toque sem querer na beirada não leva para outro lugar). Para o leitor de tela é uma barra de posição.
 */
@Composable
private fun Regua(rolagem: ScrollState, modifier: Modifier = Modifier, aoArrastar: (Boolean) -> Unit) {
    val c = LocalCores.current
    val linha = c.filete
    val bronze = c.bronze
    val escopo = rememberCoroutineScope()
    val arrastar by rememberUpdatedState(aoArrastar)
    Canvas(
        modifier.width(MARGEM_REGUA + 4.dp)
            .pointerInput(rolagem) {
                detectVerticalDragGestures(
                    onDragStart = { arrastar(true) },
                    onDragEnd = { arrastar(false) },
                    onDragCancel = { arrastar(false) },
                ) { mudanca, dy ->
                    mudanca.consume()
                    val passo = if (size.height > 0) dy * rolagem.maxValue / size.height else 0f
                    rolagem.dispatchRawDelta(passo)
                }
            }
            .semantics {
                contentDescription = "Posição na música"
                val total = rolagem.maxValue.coerceAtLeast(1)
                progressBarRangeInfo = ProgressBarRangeInfo(rolagem.value / total.toFloat(), 0f..1f)
                setProgress { alvo ->
                    escopo.launch { rolagem.scrollTo((alvo.coerceIn(0f, 1f) * rolagem.maxValue).roundToInt()) }
                    true
                }
            },
    ) {
        val px = 1.dp.toPx()
        val passo = 8 * px
        val direita = size.width - 6 * px
        var y = 0f
        var k = 0
        while (y <= size.height) {
            val longa = k % 5 == 0
            drawLine(linha, Offset(direita - (if (longa) 10 else 5) * px, y + 0.5f * px), Offset(direita, y + 0.5f * px), strokeWidth = 1f * px)
            y += passo
            k++
        }
        // triângulo de bronze apontando para as marcas (desce junto com a música)
        val f = if (rolagem.maxValue > 0) rolagem.value / rolagem.maxValue.toFloat() else 0f
        val cy = (7 * px + f * (size.height - 14 * px))
        val ponta = direita - 12 * px
        val tri = Path().apply {
            moveTo(ponta, cy)
            lineTo(ponta - 10 * px, cy - 7 * px)
            lineTo(ponta - 10 * px, cy + 7 * px)
            close()
        }
        drawPath(tri, bronze)
    }
}

/**
 * Escada de trastes embaixo da velocidade: um traste por velocidade, com os espaços diminuindo como na escala do
 * violão. Os trastes até a velocidade escolhida ficam em bronze; o que acende muda de cor em 120 ms.
 */
@Composable
private fun EscadaDeTrastes(vel: Int, anima: Boolean) {
    val c = LocalCores.current
    val haptico = LocalHapticFeedback.current
    var antes by remember { mutableIntStateOf(vel) }
    LaunchedEffect(vel) {
        if (vel != antes) haptico.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        antes = vel
    }
    val total = Tamanhos.VEL_MAX
    val cores = (1..total).map { k ->
        animateColorAsState(if (k <= vel) c.bronze else c.filete, if (anima) tween(120) else snap(), label = "traste$k").value
    }
    Canvas(Modifier.padding(top = 3.dp).width(60.dp).height(10.dp).clearAndSetSemantics { }) {
        val px = 1.dp.toPx()
        // os vãos encolhem como numa escala de verdade, sem os últimos trastes se encostarem
        val (barra, xs) = app.orfeu.ui.components.trastesDaEscada(total, size.width, 3 * px, px)
        for (k in 0 until total) drawRect(cores[k], Offset(xs[k], 0f), Size(barra, size.height))
    }
}

/** Aviso curto que aparece em cima da barra de baixo e some sozinho; com [AvisoCifra.acao], um botão ("Desfazer"). */
@Composable
private fun AvisoFlutuante(aviso: AvisoCifra?, anima: Boolean, modifier: Modifier = Modifier) {
    val c = LocalCores.current
    // guarda o último para a saída animar com o texto ainda na tela
    var ultimo by remember { mutableStateOf(aviso) }
    if (aviso != null) ultimo = aviso
    AnimatedVisibility(
        aviso != null, modifier,
        enter = if (anima) fadeIn(tween(180)) + expandVertically(tween(180), expandFrom = Alignment.Bottom) else EnterTransition.None,
        exit = if (anima) fadeOut(tween(160)) + shrinkVertically(tween(180), shrinkTowards = Alignment.Bottom) else ExitTransition.None,
    ) {
        val a = ultimo ?: return@AnimatedVisibility
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp).fillMaxWidth()
                .background(c.sup2, RoundedCornerShape(RAIO_BOTAO)).border(BORDA, c.filete, RoundedCornerShape(RAIO_BOTAO))
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                .heightIn(min = 52.dp)
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(a.texto, style = Tipo.apoio.copy(fontSize = spAte(16f, 1.3f), lineHeight = spAte(21f, 1.3f)), color = c.texto, modifier = Modifier.weight(1f))
            val acao = a.acao
            if (acao != null) {
                TextButton(onClick = a.aoAcao, modifier = Modifier.heightIn(min = ALVO_MIN)) {
                    Text(acao, style = Tipo.botao.copy(fontSize = spAte(16f, 1.3f)), color = c.bronze, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/**
 * "TOM / [−] G [+]" do dock da cifra: o nome em cota em cima e o valor grande em mono entre os dois botões.
 * O valor novo entra de baixo (+) ou de cima (−), como um contador, em 160 ms (sem animação quando o celular
 * pede para reduzir). [embaixo]: algo pequeno debaixo do número (a escada de trastes da velocidade).
 */
@Composable
private fun AjustadorCifra(
    rotulo: String,
    valor: String,
    descricao: String,
    menos: String,
    mais: String,
    podeMenos: Boolean = true,
    podeMais: Boolean = true,
    corValor: Color = Color.Unspecified,
    aoMenos: () -> Unit,
    aoMais: () -> Unit,
    /** os valores que podem aparecer ("G", "F#m", "16"): a coluna do número tem a largura do maior e o + não anda de lado */
    possiveis: List<String> = emptyList(),
    embaixo: (@Composable () -> Unit)? = null,
    /** lado dos botões −/+ */
    alvo: Dp = ALVO_MIN,
) {
    val c = LocalCores.current
    val anima = animacoesLigadas()
    var subiu by remember { mutableStateOf(true) }
    val larguraValor = app.orfeu.ui.components.larguraMinimaDoValor(possiveis)
    Column {
        Text(
            rotulo.uppercase(), style = Tipo.cota.copy(fontSize = spAte(14f, 1.15f), lineHeight = spAte(17f, 1.15f)), color = c.apoio,
            maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 2.dp, bottom = 2.dp).clearAndSetSemantics { },
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            BotaoRedondo("−", menos, podeMenos, alvo) { subiu = false; aoMenos() }
            Column(
                Modifier.widthIn(min = larguraValor).clearAndSetSemantics { contentDescription = descricao },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AnimatedContent(
                    valor, Modifier.clipToBounds(), label = "valor",
                    transitionSpec = {
                        if (!anima) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            val d = if (subiu) 1 else -1
                            (slideInVertically(tween(160)) { it * d } + fadeIn(tween(160))) togetherWith
                                (slideOutVertically(tween(160)) { -it * d } + fadeOut(tween(120)))
                        }
                    },
                ) { v ->
                    val tam = spAte(if (v.length > 3) 24f else 30f, 1.15f)
                    Text(
                        zeroLimpo(v), style = Tipo.numeroGrande.copy(fontSize = tam, lineHeight = tam * 1.1f),
                        color = if (corValor == Color.Unspecified) c.texto else corValor, maxLines = 1, softWrap = false,
                    )
                }
                embaixo?.invoke()
            }
            BotaoRedondo("+", mais, podeMais, alvo) { subiu = true; aoMais() }
        }
    }
}

/** Os −/+ da velocidade no dock da cifra: usados com a cifra rolando, maiores que o mínimo do app. */
internal val ALVO_DOCK = 56.dp

/**
 * Os instrumentos ligados ([INSTRUMENTOS_VISIVEIS]: violão, viola caipira, ukulele) em chips (pílula), partes da
 * mesma largura. O escolhido é bronze cheio com ✓. Os nomes são sempre os inteiros (iguais ao resto do app): se não
 * couberem lado a lado, com o ✓, ficam um embaixo do outro.
 */
@Composable
internal fun SeletorInstrumentoCifra(atual: Int, escolher: (Int) -> Unit) {
    val c = LocalCores.current
    val medidor = rememberTextMeasurer()
    val estilo = Tipo.botao.copy(fontSize = spAte(16f, 1.3f), lineHeight = spAte(20f, 1.3f))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val vao = 6.dp
        val visiveis = INSTRUMENTOS_VISIVEIS
        val k = visiveis.size.coerceAtLeast(1)
        val parte = (maxWidth - vao * (k - 1)) / k
        val dens = LocalDensity.current
        // largura de cada chip: texto + ✓ + 4 dp + 12 dp de margem interna + 4 dp de folga
        val check = medidor.measure("✓", estilo).size.width
        val folgaPx = with(dens) { (parte - 20.dp).toPx() } - check
        val cabeLado = visiveis.all { medidor.measure(INSTRUMENTOS[it].nome, estilo).size.width <= folgaPx }
        @Composable
        fun Opcao(i: Int, mod: Modifier) {
            val ins = INSTRUMENTOS[i]
            val ativo = i == atual
            val forma = RoundedCornerShape(RAIO_CHIP)
            Row(
                mod.heightIn(min = ALVO_MIN).toqueVivo().clip(forma).background(if (ativo) c.bronze else Color.Transparent)
                    .border(BORDA, if (ativo) c.bronze else c.filete, forma)
                    .selectable(selected = ativo, role = Role.RadioButton) { escolher(i) }
                    .semantics { contentDescription = ins.nome }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) {
                if (ativo) {
                    Text("✓", style = estilo, color = c.sobreBronze, maxLines = 1)
                    Spacer(Modifier.width(4.dp))
                }
                Text(ins.nome, style = estilo, color = if (ativo) c.sobreBronze else c.texto, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
            }
        }
        if (cabeLado) {
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(vao)) {
                visiveis.forEach { i -> Opcao(i, Modifier.weight(1f)) }
            }
        } else {
            Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(vao)) {
                visiveis.forEach { i -> Opcao(i, Modifier.fillMaxWidth()) }
            }
        }
    }
}

/** Botões em linhas de [porLinha]; a última linha divide a largura entre os que sobrarem. */
@Composable
private fun GradeBotoes(porLinha: Int, botoes: List<@Composable (Modifier) -> Unit>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        botoes.chunked(porLinha).forEach { linha ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                linha.forEach { b -> b(Modifier.weight(1f)) }
            }
        }
    }
}

/** Botão do painel: mesmo visual do BotaoCartao, com menos margem interna. */
@Composable
private fun BotaoBarra(
    texto: String,
    modifier: Modifier = Modifier,
    altura: Dp = 54.dp,
    fonte: Int = 17,
    habilitado: Boolean = true,
    descricao: String? = null,
    onClick: () -> Unit,
) {
    val c = LocalCores.current
    val fonteToque = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        modifier = modifier.toqueVivo(fonteToque).heightIn(min = maxOf(altura, ALVO_MIN)),
        enabled = habilitado,
        shape = RoundedCornerShape(RAIO_BOTAO),
        colors = ButtonDefaults.buttonColors(
            containerColor = c.cartao, contentColor = c.texto, disabledContainerColor = c.cartao, disabledContentColor = c.apoio.copy(alpha = 0.6f),
        ),
        border = BorderStroke(BORDA, c.linha),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        interactionSource = fonteToque,
    ) {
        TextoBotao(texto, fonte, descricao)
    }
}

/** Rótulo das seções do painel de opções: cota com filete (CAPOTRASTE, TROCAR VERSÃO). */
@Composable
private fun RotuloPainel(texto: String) {
    Cota(texto, Modifier.padding(top = 8.dp))
}

/** "Opções" com o ícone de controles deslizantes (a engrenagem confundia com os Ajustes do app). */
@Composable
private fun BotaoOpcoes(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalCores.current
    val fonteToque = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        modifier = modifier.toqueVivo(fonteToque).heightIn(min = ALVO_MIN)
            .clearAndSetSemantics {
                contentDescription = "Opções da cifra: tamanho do texto, desenhos dos acordes, salvar e vídeo"
                onClick { onClick(); true }
            },
        shape = RoundedCornerShape(RAIO_BOTAO),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = c.texto),
        border = BorderStroke(BORDA, c.filete),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        interactionSource = fonteToque,
    ) {
        Icon(Icones.Controles, contentDescription = null, tint = c.texto, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        // até 115%: com a letra no dobro em 320 dp o "Opções" saía cortado ao lado do tom
        Text("Opções", style = Tipo.botao.copy(fontSize = spAte(18f, 1.15f), lineHeight = spAte(22f, 1.15f)), maxLines = 1, softWrap = false)
    }
}
