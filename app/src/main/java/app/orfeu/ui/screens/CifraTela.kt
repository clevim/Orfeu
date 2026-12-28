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
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.ui.components.ALVO_MIN
import app.orfeu.ui.components.Ajustador
import app.orfeu.ui.components.BotaoCartao
import app.orfeu.ui.components.BotaoInicio
import app.orfeu.ui.components.BotaoOuro
import app.orfeu.ui.components.BotaoRedondo
import app.orfeu.ui.components.CaixaAviso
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

/** Abaixo de tantas letras por linha a cifra quebra demais: aparece (uma vez) a dica de virar o celular. */
private const val COLUNAS_APERTADAS = 24

/** Toque na cifra só para a rolagem quando o dedo fica parado pelo menos este tempo (toque curto não para). */
private const val TOQUE_LONGO_MS = 300L

/** A rolagem sai do zero e chega à velocidade escolhida neste tempo (sem tranco no começo). */
private const val RAMPA_MS = 600f

/** Letras da cifra um pouco mais juntas (−0,02 em); acordes e letra iguais, para o acorde ficar sobre a sílaba. */
private val ESPACO_LETRA = (-0.02).em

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
    var instDiag by remember(ajustes.instrumentoAcordes) { mutableIntStateOf(ajustes.instrumentoAcordes.coerceIn(0, INSTRUMENTOS.size - 1)) }
    var afinViola by remember(ajustes.afinacaoViola) { mutableIntStateOf(ajustes.afinacaoViola) }
    var confirmarTirar by remember { mutableStateOf(false) }
    val grande = letraGrande()
    // Letra, desenhos, salvar e vídeo ficam no painel de opções; o tom fica também na barra de baixo.
    var ajustesAbertos by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<AvisoCifra?>(null) }
    /** a rolagem parou por um toque longo na cifra (outro toque longo volta a rolar) */
    var pausadoPorToque by remember { mutableStateOf(false) }
    var dicaVista by remember { mutableStateOf(ajustes.dicaVirarVista) }
    /** transposição de antes da série de toques no tom (o "Desfazer" volta para ela) */
    var tomDesfazer by remember { mutableIntStateOf(0) }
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
                versoes = b.versoes.filter { it.url != b.url && it.url != endereco }
                salva?.copy(titulo = b.titulo, artista = b.artista, tom = b.tom, texto = b.texto)
                    ?: anterior?.copy(titulo = b.titulo, artista = b.artista, fonte = b.fonte, tom = b.tom, texto = b.texto)
                    ?: Musica(titulo = b.titulo, artista = b.artista, fonte = b.fonte, url = endereco, tom = b.tom, texto = b.texto)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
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
        transp = Acordes.normalizarTransposicao(transp + d)
        lembrarEscolhas()
        val novo = tomDe(transp)
        val texto = if (novo.isNotEmpty()) "Tom mudou para $novo." else "Tom mudou: ${Acordes.descreverTransposicao(transp)}."
        aviso = AvisoCifra(texto, 4000, "tom", "Desfazer") {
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
        if (!rolar && rolagem.maxValue > 0 && rolagem.value >= rolagem.maxValue) {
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
    RolarCifra(rolar, rolagem, pxPorSegundo, rampa = anima) { rolar = false }

    val tomAtual = tomDe(transp)
    // null no tom original: o resto da tela já trata assim.
    val descTransp = if (transp == 0) null else Acordes.descreverTransposicao(transp)
    // Cabeçalho limpo: o tom fica no ajustador de baixo; aqui só o que mudou (tom e capotraste).
    val sub = juntarInfo(
        listOfNotNull(
            if (descTransp != null && tomAtual.isNotEmpty()) rotuloTom(tomAtual) else null,
            descTransp,
            if (capo > 0) Capotraste.descrever(capo) else null,
        ),
    )
    Column(Modifier.fillMaxSize()) {
        val m = musica
        Cabecalho(m?.titulo, sub, voltar, inicio)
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
                val estiloLetra = TextStyle(fontFamily = AtkinsonMono, fontSize = tam, lineHeight = tam * 1.3f, letterSpacing = ESPACO_LETRA, color = c.texto)
                val estiloAcorde = TextStyle(
                    fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = tam, lineHeight = tam * 1.25f,
                    letterSpacing = ESPACO_LETRA, color = c.acorde,
                )
                val medidor = rememberTextMeasurer()
                val larguraLetra = remember(tam, medidor, densidade) {
                    (medidor.measure(AnnotatedString("M".repeat(20)), estiloAcorde).size.width / 20f).coerceAtLeast(1f)
                }
                val margemPx = with(densidade) { 32.dp.toPx() }
                val segurar by rememberUpdatedState<() -> Unit>({ segurouNaCifra() })
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    // a cifra aparece com um fade curto ao abrir (uma vez; nada anima enquanto ela rola)
                    EntradaSuave(modifier = Modifier.fillMaxSize()) {
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            // Quantas letras cabem numa linha: o que passar disso desce junto com o acorde de cima.
                            val colunas = (((constraints.maxWidth - margemPx) / larguraLetra).toInt() - 1).coerceAtLeast(8)
                            val blocos = remember(m.texto, transpForma, bemol, colunas) { Cifra.agrupar(Cifra.montar(m.texto, transpForma, bemol, colunas)) }
                            // Letra grande ou tela estreita: a dica de virar o celular aparece uma vez só, como aviso que some.
                            val apertada = colunas < COLUNAS_APERTADAS || fonte > Tamanhos.FONTE_NORMAL
                            LaunchedEffect(apertada) {
                                if (apertada && !dicaVista) {
                                    dicaVista = true
                                    mudarAjustes { it.copy(dicaVirarVista = true) }
                                    if (aviso == null) aviso = AvisoCifra("Vire o celular de lado para caber melhor.", 4000, "dica")
                                }
                            }
                            Column(
                                Modifier.fillMaxSize().verticalScroll(rolagem)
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
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                blocos.forEachIndexed { bi, bloco ->
                                    val l = bloco.first()
                                    when (l.tipo) {
                                        TipoLinha.TAB -> {
                                            val tamTab = tam * 0.75f
                                            Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                                                Text(
                                                    bloco.joinToString("\n") { it.texto }, fontFamily = AtkinsonMono, fontSize = tamTab,
                                                    lineHeight = tamTab * 1.2f, color = c.texto, softWrap = false,
                                                )
                                            }
                                        }
                                        // Troca de tom: os acordes trocam com um fade curto (150 ms).
                                        TipoLinha.ACORDES -> {
                                            val sozinha = blocos.getOrNull(bi + 1)?.first()?.tipo != TipoLinha.LETRA
                                            Crossfade(l.texto, animationSpec = if (anima) tween(150) else snap(), label = "acordes") { t ->
                                                LinhaDeAcordes(t, estiloAcorde, sozinha)
                                            }
                                        }
                                        // Nome da parte sem colchetes ("Primeira Parte", "Refrão"), diferente do acorde.
                                        TipoLinha.SECAO -> Text(
                                            l.texto, fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = tam * 0.85f,
                                            lineHeight = tam * 1.15f, color = c.apoio, modifier = Modifier.padding(top = 12.dp).semantics { heading() },
                                        )
                                        TipoLinha.VAZIA -> Spacer(Modifier.height(with(densidade) { (tam * 0.6f).toDp() }))
                                        TipoLinha.LETRA -> Text(l.texto, style = estiloLetra)
                                    }
                                }
                                FimDaMusica { escopo.launch { if (anima) rolagem.animateScrollTo(0) else rolagem.scrollTo(0) } }
                            }
                        }
                    }
                    AvisoFlutuante(aviso, anima, Modifier.align(Alignment.BottomCenter))
                }
                val acordes = remember(m.texto, transpForma, bemol) { Acordes.acordesDoTexto(m.texto, transpForma, bemol) }
                // Desenhos dos acordes: só quando ligados no painel, numa faixa baixa que rola de lado.
                if (verAcordes && acordes.isNotEmpty()) {
                    FaixaAcordes(acordes, instDiag, afinViola, Modifier.background(c.barra).padding(horizontal = 8.dp, vertical = 4.dp))
                }
                // Barra de baixo, perto do polegar. Parada: "Tom" com "Opções" e "Rolar" com a velocidade.
                // Rolando: uma linha só, "Pausar" e o tom (a velocidade volta quando pausar).
                val tom: @Composable () -> Unit = {
                    AjustadorCifra(
                        "Tom", tomAtual.ifEmpty { if (transp == 0) "—" else (if (transp > 0) "+$transp" else "$transp") },
                        descricao = if (tomAtual.isNotEmpty()) rotuloTom(tomAtual) + (descTransp?.let { ", $it" } ?: "") else "Tom",
                        menos = "Baixar meio tom", mais = "Subir meio tom", aoMenos = { mudarTom(-1) }, aoMais = { mudarTom(1) },
                    )
                }
                Column(
                    Modifier.fillMaxWidth().background(c.barra)
                        .then(if (anima) Modifier.animateContentSize(tween(220)) else Modifier)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (rolar) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BotaoRolar(true, Modifier.weight(1f)) { alternarRolagem() }
                            tom()
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            tom()
                            BotaoOpcoes(Modifier.weight(1f)) { ajustesAbertos = true }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BotaoRolar(false, Modifier.weight(1f)) { alternarRolagem() }
                            // Com letra grande, só o número (o "de 6" não deixava caber o "Rolar" ao lado em 320 dp).
                            AjustadorCifra(
                                "Velocidade", if (grande) "$vel" else textoVelocidade(vel), descricao = "Velocidade ${textoVelocidade(vel)}",
                                menos = "Mais devagar", mais = "Mais rápido",
                                podeMenos = vel > Tamanhos.VEL_MIN, podeMais = vel < Tamanhos.VEL_MAX,
                                aoMenos = { mudarVelocidade(-1) }, aoMais = { mudarVelocidade(1) },
                            )
                        }
                    }
                }
            }
        }
    }

    // Painel de opções: sobe por baixo e fecha tocando fora (ou com o voltar do celular).
    val mp = musica
    if (ajustesAbertos && mp != null) {
        val estadoPainel = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { ajustesAbertos = false }, sheetState = estadoPainel,
            containerColor = c.barra, contentColor = c.texto,
        ) {
            val salva = salvaDe(mp)
            val inst = INSTRUMENTOS[instDiag.coerceIn(0, INSTRUMENTOS.size - 1)]
            val afinacao = if (inst.emPares) inst.afinacoes[afinViola.coerceIn(0, inst.afinacoes.size - 1)] else inst.afinacoes[0]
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
                    "Opções da cifra", fontWeight = FontWeight.Bold, fontSize = spAte(22f, 1.4f), lineHeight = spAte(27f, 1.4f),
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
                Ajustador(
                    "Tom", if (tomAtual.isNotEmpty()) rotuloTom(tomAtual).removePrefix("Tom ") else (descTransp ?: "original"),
                    descricao = if (tomAtual.isNotEmpty()) rotuloTom(tomAtual) + (descTransp?.let { ", $it" } ?: "") else "Tom",
                    menos = "Baixar meio tom", mais = "Subir meio tom", largo = true, aoMenos = { mudarTom(-1) }, aoMais = { mudarTom(1) },
                )
                if (descTransp != null) Text(descTransp.replaceFirstChar { it.uppercase() }, fontSize = 16.sp, lineHeight = 21.sp, color = c.apoio)
                // Voltar ao original é secundário: um botão de texto, não o dourado principal.
                if (transp != 0) {
                    TextButton(
                        onClick = { transp = 0; lembrarEscolhas() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = ALVO_MIN),
                    ) {
                        Icon(Icones.Recomecar, contentDescription = null, tint = c.ouro, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Voltar ao tom original", fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.ouro, textAlign = TextAlign.Center)
                    }
                }
                if (capo > 0 || sugerida > 0) {
                    RotuloPainel("CAPOTRASTE")
                    if (capo > 0) {
                        Text(
                            "Com o ${Capotraste.descrever(capo)}, a cifra e os desenhos mostram o jeito de tocar. " +
                                "O som continua no ${rotuloTom(tomAtual).ifEmpty { "mesmo tom" }}.",
                            fontSize = 16.sp, lineHeight = 21.sp, color = c.apoio,
                        )
                        BotaoCartao("Tirar o capotraste", Modifier.fillMaxWidth(), altura = 54.dp, fonte = 17) {
                            capo = 0
                            lembrarEscolhas()
                        }
                    } else {
                        val antes = Capotraste.pestanas(soando, 0, inst.id, notas)
                        val depois = Capotraste.pestanas(soando, sugerida, inst.id, notas)
                        Text(
                            "Esta cifra tem $antes ${if (antes == 1) "acorde" else "acordes"} com pestana ${if (inst.id == "viola") "na" else "no"} ${inst.nome.lowercase()}. " +
                                "Com o ${Capotraste.descrever(sugerida)}, ${if (depois == 0) "nenhum" else "só $depois"}.",
                            fontSize = 16.sp, lineHeight = 21.sp, color = c.apoio,
                        )
                        BotaoCartao("Usar capotraste na ${sugerida}ª casa", Modifier.fillMaxWidth(), altura = 54.dp, fonte = 17) {
                            capo = sugerida
                            lembrarEscolhas()
                        }
                    }
                }
                val nomeTam = Tamanhos.nomes[fonte.coerceIn(0, Tamanhos.nomes.size - 1)]
                Ajustador(
                    "Tamanho do texto", nomeTam, descricao = "Tamanho do texto da cifra: $nomeTam",
                    menos = "Texto menor", mais = "Texto maior", podeMenos = fonte > 0, podeMais = fonte < Tamanhos.cifraSp.size - 1,
                    sinalMenos = "A−", sinalMais = "A+", largo = true, aoMenos = { mudarFonte(-1) }, aoMais = { mudarFonte(1) },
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
                            mudarAjustes { a -> a.copy(instrumentoAcordes = i) }
                        }
                        if (inst.emPares && inst.afinacoes.size > 1) {
                            BotaoBarra("Afinação: ${afinacao.nome} (tocar para trocar)", Modifier.fillMaxWidth(), altura = 52.dp, fonte = 15) {
                                val nova = (afinViola + 1) % inst.afinacoes.size
                                afinViola = nova
                                mudarAjustes { a -> a.copy(afinacaoViola = nova) }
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
 * Linha de acordes. "Intro:", "Solo:", "Final:" no começo saem no estilo do título de parte (c.apoio) e só os
 * acordes na cor de acorde. Numa linha [sozinha] (sem letra embaixo) o rótulo usa a letra comum, menor;
 * com letra embaixo fica na letra de largura fixa, para não tirar os acordes de cima das sílabas.
 */
@Composable
private fun LinhaDeAcordes(texto: String, estilo: TextStyle, sozinha: Boolean) {
    val c = LocalCores.current
    val k = Cifra.rotuloDaLinha(texto)
    if (k == 0) {
        Text(texto, style = estilo)
        return
    }
    val rotulo = buildAnnotatedString {
        withStyle(
            if (sozinha) SpanStyle(fontFamily = Atkinson, fontWeight = FontWeight.Bold, color = c.apoio, fontSize = estilo.fontSize * 0.85f, letterSpacing = 0.sp)
            else SpanStyle(color = c.apoio),
        ) { append(texto.take(k)) }
        append(texto.drop(k))
    }
    Text(rotulo, style = estilo)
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
        Box(Modifier.width(64.dp).height(BORDA).background(c.linha))
        Text("Fim da música", fontSize = spAte(17f, 1.3f), lineHeight = spAte(22f, 1.3f), fontWeight = FontWeight.Bold, color = c.apoio)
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
private fun RolarCifra(ativo: Boolean, rolagem: ScrollState, pxPorSegundo: Float, rampa: Boolean, aoChegarNoFim: () -> Unit) {
    val vel by rememberUpdatedState(pxPorSegundo)
    val fim by rememberUpdatedState(aoChegarNoFim)
    LaunchedEffect(ativo) {
        if (!ativo) return@LaunchedEffect
        val comeco = withFrameNanos { it }
        var antes = comeco
        while (isActive) {
            val agora = withFrameNanos { it }
            val dt = ((agora - antes) / 1_000_000_000f).coerceIn(0f, 0.1f)
            antes = agora
            if (rolagem.isScrollInProgress) continue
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
 * Barra de cima: "← Voltar", o nome da música e "Início". O nome fica na mesma linha entre os dois só se couber
 * inteiro; senão desce para baixo deles (até 2 linhas). Embaixo, [sub] (tom mudado, capotraste), só quando há.
 */
@Composable
private fun Cabecalho(titulo: String?, sub: String, voltar: () -> Unit, inicio: () -> Unit) {
    val c = LocalCores.current
    Column(Modifier.fillMaxWidth().background(c.barra).padding(start = 8.dp, end = 12.dp, top = 2.dp, bottom = 6.dp)) {
        val vao = with(LocalDensity.current) { 8.dp.roundToPx() }
        Layout(
            contents = listOf(
                { Voltar("Voltar", maxEscala = 1.3f, onClick = voltar) },
                {
                    if (titulo != null) {
                        Text(
                            zeroLimpo(titulo), fontWeight = FontWeight.Bold, fontSize = spAte(19f, 1.3f), lineHeight = spAte(23f, 1.3f), color = c.texto,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp).semantics { heading() },
                        )
                    }
                },
                { BotaoInicio(inicio) },
            ),
        ) { (mv, mt, mi), restricoes ->
            val livres = restricoes.copy(minWidth = 0, minHeight = 0)
            val v = mv.first().measure(livres)
            val i = mi.first().measure(livres)
            val largura = restricoes.maxWidth
            val meio = largura - v.width - i.width - vao * 2
            val t0 = mt.firstOrNull()
            val cabe = t0 != null && meio > 0 && t0.maxIntrinsicWidth(Constraints.Infinity) <= meio
            val t = t0?.measure(Constraints(maxWidth = if (cabe) meio else largura))
            val linha = maxOf(v.height, i.height, if (cabe) t?.height ?: 0 else 0)
            val altura = linha + if (!cabe && t != null) t.height else 0
            layout(largura, altura) {
                v.place(0, (linha - v.height) / 2)
                i.place(largura - i.width, (linha - i.height) / 2)
                if (t != null) {
                    if (cabe) t.place(v.width + vao, (linha - t.height) / 2) else t.place(0, linha)
                }
            }
        }
        if (titulo != null && sub.isNotEmpty()) {
            Text(sub, fontSize = spAte(15f, 1.3f), lineHeight = spAte(19f, 1.3f), color = c.apoio, maxLines = 2, modifier = Modifier.padding(start = 4.dp))
        }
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
        enter = if (anima) fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 3 } else EnterTransition.None,
        exit = if (anima) fadeOut(tween(180)) else ExitTransition.None,
    ) {
        val a = ultimo ?: return@AnimatedVisibility
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp).fillMaxWidth()
                .background(c.cartao, RoundedCornerShape(RAIO_BOTAO)).border(BORDA, c.linha, RoundedCornerShape(RAIO_BOTAO))
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                .heightIn(min = 52.dp)
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(a.texto, fontSize = spAte(16f, 1.3f), lineHeight = spAte(21f, 1.3f), color = c.texto, modifier = Modifier.weight(1f))
            val acao = a.acao
            if (acao != null) {
                TextButton(onClick = a.aoAcao, modifier = Modifier.heightIn(min = ALVO_MIN)) {
                    Text(acao, fontSize = spAte(16f, 1.3f), fontWeight = FontWeight.Bold, color = c.ouro, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/**
 * "[−] Tom G [+]" da barra da cifra: igual ao Ajustador, mas o valor novo entra de baixo (+) ou de cima (−),
 * em 180 ms (sem animação quando o celular pede para reduzir).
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
    aoMenos: () -> Unit,
    aoMais: () -> Unit,
) {
    val c = LocalCores.current
    val anima = animacoesLigadas()
    var subiu by remember { mutableStateOf(true) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        BotaoRedondo("−", menos, podeMenos) { subiu = false; aoMenos() }
        Column(
            Modifier.widthIn(min = 44.dp).clearAndSetSemantics { contentDescription = descricao },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(rotulo, fontSize = spAte(13f, 1.15f), lineHeight = spAte(15f, 1.15f), fontWeight = FontWeight.Bold, color = c.apoio, maxLines = 1, softWrap = false)
            AnimatedContent(
                valor, Modifier.clipToBounds(), label = "valor",
                transitionSpec = {
                    if (!anima) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val d = if (subiu) 1 else -1
                        (slideInVertically(tween(180)) { it * d } + fadeIn(tween(180))) togetherWith
                            (slideOutVertically(tween(180)) { -it * d } + fadeOut(tween(120)))
                    }
                },
            ) { v ->
                Text(
                    zeroLimpo(v), fontSize = spAte(22f, 1.2f), lineHeight = spAte(25f, 1.2f), fontWeight = FontWeight.Bold, color = c.texto,
                    maxLines = 1, softWrap = false,
                )
            }
        }
        BotaoRedondo("+", mais, podeMais) { subiu = true; aoMais() }
    }
}

/**
 * Violão | Viola caipira | Cavaquinho, três partes da mesma largura. Se um nome não couber, aparecem encurtados
 * ("Viola", "Cavaco"), mas o leitor de tela lê o nome inteiro.
 */
@Composable
private fun SeletorInstrumentoCifra(atual: Int, escolher: (Int) -> Unit) {
    val c = LocalCores.current
    val medidor = rememberTextMeasurer()
    val estilo = TextStyle(fontFamily = Atkinson, fontSize = spAte(16f, 1.3f), fontWeight = FontWeight.Bold)
    val curtos = listOf("Violão", "Viola", "Cavaco")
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
                        .semantics { contentDescription = ins.nome }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (cabeInteiro) ins.nome else curtos.getOrElse(i) { ins.nome }, style = estilo, color = if (ativo) c.ouro else c.texto,
                        maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                    )
                }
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

/** Rótulo pequeno das seções do painel de opções. */
@Composable
private fun RotuloPainel(texto: String) {
    val c = LocalCores.current
    Text(
        texto, fontSize = spAte(14f, 1.4f), fontWeight = FontWeight.Bold, color = c.apoio,
        modifier = Modifier.padding(top = 6.dp).semantics { heading() },
    )
}

/** Botão principal da barra de baixo: "Rolar" / "Pausar". O rótulo cresce com a letra do celular só até 130%. */
@Composable
private fun BotaoRolar(rolando: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalCores.current
    val fonteToque = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        modifier = modifier.toqueVivo(fonteToque).heightIn(min = ALVO_MIN)
            .clearAndSetSemantics {
                contentDescription = if (rolando) "Pausar a rolagem" else "Rolar a cifra sozinha"
                onClick { onClick(); true }
            },
        shape = RoundedCornerShape(RAIO_BOTAO),
        colors = ButtonDefaults.buttonColors(containerColor = c.ouro, contentColor = c.sobreOuro),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        interactionSource = fonteToque,
    ) {
        Icon(if (rolando) Icones.Pausar else Icones.Tocar, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            if (rolando) "Pausar" else "Rolar", fontWeight = FontWeight.Bold, fontSize = spAte(18f, 1.3f), lineHeight = spAte(22f, 1.3f),
            maxLines = 1, softWrap = false,
        )
    }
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
        colors = ButtonDefaults.buttonColors(containerColor = c.cartao, contentColor = c.texto),
        border = BorderStroke(BORDA, c.linha),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        interactionSource = fonteToque,
    ) {
        Icon(Icones.Controles, contentDescription = null, tint = c.ouro, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        Text("Opções", fontWeight = FontWeight.Bold, fontSize = spAte(17f, 1.3f), lineHeight = spAte(21f, 1.3f), maxLines = 1, softWrap = false)
    }
}
