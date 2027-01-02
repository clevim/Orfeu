package app.orfeu.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import app.orfeu.ui.components.ALVO_MIN
import app.orfeu.ui.components.BarraVoltarInicio
import app.orfeu.ui.components.CifraSemCaixa
import app.orfeu.ui.components.Icones
import app.orfeu.ui.components.BotaoIcone
import app.orfeu.ui.components.BalaoAcorde
import app.orfeu.ui.components.DialogoRemover
import app.orfeu.ui.components.TituloMusica
import app.orfeu.ui.components.PASSO_CASCATA
import app.orfeu.ui.components.animacoesLigadas
import app.orfeu.ui.components.rotuloTom
import app.orfeu.ui.components.zeroLimpo
import app.orfeu.data.ErroHttp
import app.orfeu.ui.theme.BORDA
import app.orfeu.ui.theme.BORDA_SELECAO
import app.orfeu.ui.theme.RAIO_BOTAO
import app.orfeu.ui.theme.RAIO_CARTAO
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import app.orfeu.ui.components.spCifra
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import java.io.IOException
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import app.orfeu.ui.components.spAte
import app.orfeu.ui.components.letraGrande
import app.orfeu.ui.components.juntarInfo
import app.orfeu.ui.components.FichasAcordes
import app.orfeu.ui.components.AvisoPlayer
import app.orfeu.ui.components.CaixaAviso
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.orfeu.data.Achado
import app.orfeu.data.Ajustes
import app.orfeu.data.CifraBaixada
import app.orfeu.data.Fontes
import app.orfeu.data.Musica
import app.orfeu.data.Repertorio
import app.orfeu.data.Sobre
import app.orfeu.data.SobreMusica
import app.orfeu.data.Tamanhos
import app.orfeu.data.Versao
import app.orfeu.data.Video
import app.orfeu.data.Casamento
import app.orfeu.data.Lrclib
import androidx.compose.ui.text.TextStyle
import app.orfeu.data.RegistroLrclib
import app.orfeu.data.afinacaoIndiceDosAcordes
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.layout.onSizeChanged
import app.orfeu.data.YouTube
import app.orfeu.music.Acordes
import app.orfeu.music.Cifra
import app.orfeu.music.TipoLinha
import app.orfeu.ui.components.BotaoCartao
import app.orfeu.ui.components.BotaoOuro
import app.orfeu.ui.components.CarregandoOrfeu
import app.orfeu.ui.components.EntradaSuave
import app.orfeu.ui.components.Voltar
import app.orfeu.ui.components.toqueVivo
import app.orfeu.ui.theme.Atkinson
import app.orfeu.ui.theme.AtkinsonMono
import app.orfeu.ui.theme.*
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import app.orfeu.ui.components.*
import androidx.compose.foundation.layout.IntrinsicSize
import app.orfeu.ui.theme.LocalCores
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import app.orfeu.ui.components.LinhaDoPlayer
import app.orfeu.ui.components.playerPodeTocar
import app.orfeu.ui.components.tamanhoDoPlayer
import app.orfeu.ui.components.vigiarVisibilidade
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import app.orfeu.data.comAfinacao
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.INSTRUMENTOS_VISIVEIS
import app.orfeu.tuner.afinacaoDe
import app.orfeu.tuner.instrumentoValido

/**
 * A música escolhida na busca, com todas as versões achadas nos sites.
 * Fica na memória só para passar da busca para a página da música (a rota leva o endereço como reserva).
 */
object Selecao {
    var achado: Achado? = null
}

/**
 * A gravação escolhida no "Ouvir junto" da página da música, guardada por música (título + artista): é a MESMA que
 * toca no Tocar junto, e dali o Ajustar da cifra também a usa. Antes a tela do vídeo procurava de novo pelo nome e
 * tocava o primeiro resultado, do zero. [segundo]: onde a pessoa parou de ouvir na página (o Tocar junto continua dali).
 */
object GravacaoEscolhida {
    data class Escolha(val video: Video, val segundo: Float = 0f)

    private val mapa = java.util.concurrent.ConcurrentHashMap<String, Escolha>()

    private fun chave(titulo: String, artista: String) = Fontes.chave(titulo, artista)

    fun guardar(titulo: String, artista: String, e: Escolha) {
        mapa[chave(titulo, artista)] = e
    }

    fun de(titulo: String, artista: String): Escolha? = mapa[chave(titulo, artista)]
}

/** As partes da página, em abas discretas no estilo cota (traste embaixo da escolhida). O Ouvir virou a linha Ouvir junto. */
private val ABAS_MUSICA = listOf("Acordes", "Letra", "Sobre")

/** Alvo de toque das linhas novas da página (Para tocar, Ouvir junto): 56 dp ou mais. */
private val ALVO_LINHA = 56.dp

/**
 * Página da música: a etiqueta (nome, quem canta, tom, acordes), "Para tocar" com três linhas na ordem em que a
 * pessoa decide (Versão, Desenhos para, Ouvir junto), as abas Acordes, Letra e Sobre, e um botão só, fixo embaixo
 * ("Tocar a cifra" ou "Tocar com a música"). Salvar fica na barra de cima. Nunca abre a página do site.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicaTela(
    url: String,
    titulo: String,
    artista: String,
    ajustes: Ajustes,
    r: Rotas,
    /** grava nos Ajustes (instrumento e afinação dos desenhos: valem para a cifra e as próximas músicas) */
    mudar: ((Ajustes) -> Ajustes) -> Unit = {},
) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val inicial = remember(url) {
        Selecao.achado?.takeIf { a -> a.versoes.any { it.url == url } }
            ?: Achado(titulo.ifBlank { "Música" }, artista, listOf(Versao(Fontes.idDaUrl(url), url, "Principal")))
    }
    // versões de instrumento desligado (o cavaquinho, por enquanto) não aparecem; a que a pessoa abriu fica
    val versoes = remember(url) { mutableStateListOf<Versao>().apply { addAll(Fontes.versoesVisiveis(inicial.versoes, manter = url)) } }
    // Começa pela versão tocada na busca; se já se sabe que ela não abre, pela primeira que abre.
    val primeira = remember(url) {
        val est = Fontes.acessivel.value
        if (est[url] == false) Fontes.ordenarVersoes(Fontes.versoesVisiveis(inicial.versoes, manter = url), est).firstOrNull { est[it.url] != false }?.url ?: url else url
    }
    var escolhida by rememberSaveable(url) { mutableStateOf(primeira) }
    var aba by rememberSaveable(url) { mutableIntStateOf(0) }
    var cifra by remember(url) { mutableStateOf<CifraBaixada?>(null) }
    var erro by remember(url) { mutableStateOf<String?>(null) }
    var tentativa by remember { mutableIntStateOf(0) }
    // Enquanto a pessoa não escolheu nada, uma versão que não abre passa sozinha para a próxima.
    var automatico by remember(url) { mutableStateOf(true) }
    var verVersoes by remember(url) { mutableStateOf(false) }
    val falharam = remember(url) { mutableStateListOf<String>() }
    val salvas by Repertorio.lista.collectAsState()
    val estadoFontes by Fontes.acessivel.collectAsState()

    LaunchedEffect(escolhida, tentativa) {
        cifra = null
        erro = null
        val alvo = escolhida
        try {
            val b = Fontes.baixar(alvo)
            cifra = b
            Fontes.marcar(alvo, true)
            // Abriu agora (num "Tentar de novo"): tira o "não abre agora" da versão.
            falharam.remove(alvo)
            Fontes.versoesVisiveis(b.versoes).forEach { v -> if (versoes.none { it.url.trimEnd('/') == v.url.trimEnd('/') }) versoes += v }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // Throwable: um erro grave ao ler a página (ex.: regex que o Android não aceita) vira aviso, não fecha o app.
            // Sem internet não quer dizer que a versão é ruim: só marca "não abre" quando o site respondeu mal.
            if (e !is IOException) Fontes.marcar(alvo, false)
            if (alvo !in falharam) falharam += alvo
            val est = Fontes.acessivel.value
            val proxima = Fontes.ordenarVersoes(versoes.toList(), est).firstOrNull { it.url !in falharam && est[it.url] != false }
            if (automatico && proxima != null) {
                escolhida = proxima.url
            } else {
                // Só uma versão e o site recusou: diz o que fazer (sem mandar escolher outra versão, que não há).
                val recusou = e is ErroHttp && e.codigo != 404 && e.codigo != 410
                erro = if (versoes.size <= 1 && recusou) "O site não deixou abrir agora. Tente daqui a pouco." else Fontes.mensagemDeErro(e)
            }
        }
    }

    // Em segundo plano, testa se as outras versões abrem (no máximo 6), para a lista ficar na ordem certa.
    val testadas = remember(url) { mutableSetOf<String>() }
    LaunchedEffect(url, versoes.size) {
        val est = Fontes.acessivel.value
        versoes.filter { est[it.url] == null && it.url != escolhida && it.url !in testadas }
            .take((6 - testadas.size).coerceAtLeast(0))
            .forEach { v ->
                testadas += v.url
                escopo.launch { Fontes.verificar(v.url) }
            }
    }

    // As que abrem em cima, as que não abrem por último (inclusive as que falharam nesta tela).
    val estadoVersoes = estadoFontes + falharam.associateWith { false }
    val ordenadas = Fontes.ordenarVersoes(versoes.toList(), estadoVersoes)
    val nomeMusica = cifra?.titulo?.takeIf { it.isNotBlank() && it != "Cifra" } ?: inicial.titulo
    val nomeArtista = cifra?.artista?.ifBlank { null } ?: inicial.artista
    val versaoAtual = versoes.firstOrNull { it.url == escolhida }
    val guardada = salvas.firstOrNull { it.url == escolhida }
    val consulta = if (nomeArtista.isNotBlank()) "$nomeMusica $nomeArtista" else nomeMusica

    fun comoMusica(b: CifraBaixada) = guardada ?: Musica(
        titulo = nomeMusica, artista = nomeArtista, fonte = b.fonte, url = escolhida, tom = b.tom, texto = b.texto,
    )

    // ---- Ouvir junto: a gravação se escolhe aqui e é a mesma que toca com a cifra.
    var ouvirJunto by rememberSaveable(url) { mutableStateOf(false) }
    var verOuvir by remember(url) { mutableStateOf(false) }
    var escolhaVideo by remember(url) { mutableStateOf(GravacaoEscolhida.de(inicial.titulo, inicial.artista)) }
    var videos by remember(url) { mutableStateOf<List<Video>?>(null) }
    var erroVideos by remember(url) { mutableStateOf<String?>(null) }
    var pedidoVideos by remember(url) { mutableIntStateOf(0) }
    LaunchedEffect(pedidoVideos) {
        if (pedidoVideos == 0) return@LaunchedEffect
        erroVideos = null
        val achados = try {
            YouTube.buscar(consulta)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            null
        }
        val lista = listaDeGravacoes(achados, cifra?.youtubeId.orEmpty(), consulta)
        when {
            lista == null -> erroVideos = "Não consegui falar com o YouTube. Confira a internet."
            lista.isEmpty() -> erroVideos = "Não achei a música no YouTube."
            else -> videos = lista
        }
        // Ligou o Ouvir junto e não há gravação nenhuma: a chave volta a desligar (o aviso diz por quê).
        if (videos.isNullOrEmpty() && cifra?.youtubeId.isNullOrBlank()) ouvirJunto = false
    }
    fun carregarVideos() {
        if (videos == null) pedidoVideos++
    }
    // Letras com tempo (LRCLIB) da música, para marcar com ✓ as gravações cuja duração casa com uma delas ("a letra
    // acompanha"). Só com o Ouvir junto ligado ou aberto (sai do celular só o nome, o cantor e, depois, a duração);
    // o ✓ aparece quando a resposta chega, sem segurar nada.
    var letrasComTempo by remember(url) { mutableStateOf<List<RegistroLrclib>?>(null) }
    val querLetra = (ouvirJunto || verOuvir) && cifra != null && cifra?.fonte != "pdf"
    LaunchedEffect(querLetra, nomeMusica, nomeArtista) {
        if (!querLetra || letrasComTempo != null || nomeMusica.isBlank()) return@LaunchedEffect
        letrasComTempo = try {
            Lrclib.candidatos(nomeArtista, nomeMusica)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            null
        }
    }
    /** A gravação [v] tem letra com tempo que casa com ela? null: ainda não se sabe (ou sem a duração). */
    fun letraAcompanha(v: Video?): Boolean? {
        val l = letrasComTempo ?: return null
        val d = Lrclib.segundosDe(v?.duracao.orEmpty())
        if (v == null || d <= 0.0) return null
        return Lrclib.casamento(l, d) == Casamento.ACOMPANHA
    }
    val indicada = cifra?.youtubeId?.takeIf { it.isNotBlank() }
    val gravacao: Video? = escolhaVideo?.video ?: videos?.firstOrNull()
        ?: indicada?.let { Video(it, "Gravação indicada pela cifra", "") }
    fun guardarEscolha(e: GravacaoEscolhida.Escolha) {
        escolhaVideo = e
        // pelo nome da busca e pelo da cifra (a cifra às vezes escreve o nome de outro jeito)
        GravacaoEscolhida.guardar(inicial.titulo, inicial.artista, e)
        GravacaoEscolhida.guardar(nomeMusica, nomeArtista, e)
    }

    var perguntarRemover by remember { mutableStateOf(false) }
    val anima = animacoesLigadas()
    val comMusica = ouvirJunto && cifra != null
    val tocar: () -> Unit = {
        cifra?.let { b ->
            val m = comoMusica(b)
            if (guardada == null) Repertorio.ultima.value = m
            if (comMusica) {
                val g = gravacao
                if (g != null) guardarEscolha(escolhaVideo?.takeIf { it.video.id == g.id } ?: GravacaoEscolhida.Escolha(g))
                r.ouvirCifra(m)
            } else {
                r.abrirCifra(escolhida, guardada?.id)
            }
        }
    }
    val salvar: () -> Unit = {
        cifra?.let { b -> if (guardada == null) escopo.launch { Repertorio.salvar(comoMusica(b)) } else perguntarRemover = true }
    }
    val rolagem = rememberScrollState()
    val acordes = remember(cifra?.texto) {
        val b = cifra ?: return@remember emptyList()
        val tomBase = b.tom.ifEmpty { Acordes.acordesDoTexto(b.texto, 0).firstOrNull().orEmpty() }
        Acordes.acordesDoTexto(b.texto, 0, Acordes.bemolPara(tomBase, 0))
    }
    val instrumento = instrumentoValido(ajustes.instrumentoAcordes)
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rolagem).padding(horizontal = MARGEM, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BarraDaMusica(r.voltar, r.inicio, salva = guardada != null, pronta = cifra != null, salvar = salvar)
            // A etiqueta do luthier: o que é e de que site, o nome, quem canta, o tom e os acordes.
            EntradaSuave {
                EtiquetaMusica(nomeMusica, nomeArtista, versaoAtual, cifra?.tom.orEmpty(), if (cifra != null) acordes.size else null)
            }
            when {
                erro != null -> CaixaAviso(erro.orEmpty()) {
                    BotaoOuro(if (versoes.size <= 1) "Procurar de novo" else "Tentar de novo", Modifier.fillMaxWidth(), icone = Icones.Recomecar, maxLinhas = 1) {
                        automatico = false; tentativa++
                    }
                }
                cifra == null -> Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) { CarregandoOrfeu("Buscando a cifra…") }
                else -> {
                    // Sem internet, a cópia guardada: avisa (a cifra pode estar desatualizada).
                    if (cifra?.copiaGuardada == true) Text(Fontes.AVISO_COPIA + ".", style = Tipo.apoio, color = c.apoio)
                }
            }
            // "Para tocar": o que se decide antes de tocar, numa ordem só. Aparece com a cifra aberta.
            if (cifra != null) {
                val paraInstrumento = remember(ordenadas, instrumento, estadoVersoes) { Fontes.versaoParaInstrumento(ordenadas, instrumento, estadoVersoes) }
                val temFacil = ordenadas.any { it.url != escolhida && versaoFacil(it) && estadoVersoes[it.url] != false }
                val inst = INSTRUMENTOS[instrumento]
                val afinacao = afinacaoDe(instrumento, ajustes.afinacaoIndiceDosAcordes)
                ParaTocar(
                    versao = versaoAtual,
                    temOutras = versoes.size > 1,
                    dica = if (temFacil) "Tem uma versão fácil" else null,
                    abrirVersoes = { verVersoes = true },
                    versaoDoInstrumento = paraInstrumento?.takeIf { it.url != escolhida }?.let { v ->
                        "Abrir a versão para ${inst.nome.lowercase()}" to { automatico = false; escolhida = v.url }
                    },
                    instrumento = instrumento,
                    escolherInstrumento = { i -> mudar { a -> a.copy(instrumentoAcordes = i) } },
                    afinacao = if (inst.afinacoes.size > 1) afinacao.nome else null,
                    trocarAfinacao = {
                        val nova = (ajustes.afinacaoIndiceDosAcordes + 1) % inst.afinacoes.size.coerceAtLeast(1)
                        mudar { a -> a.comAfinacao(instrumento, nova) }
                    },
                    gravacao = gravacao,
                    ouvirJunto = ouvirJunto,
                    letraAcompanha = letraAcompanha(gravacao) == true,
                    procurando = ouvirJunto && gravacao == null && erroVideos == null,
                    erroOuvir = erroVideos?.takeIf { gravacao == null },
                    ligarOuvir = { ligar ->
                        ouvirJunto = ligar
                        if (ligar) carregarVideos()
                    },
                    abrirOuvir = { carregarVideos(); verOuvir = true },
                )
            }
            Spacer(Modifier.height(2.dp))
            AbasMusica(aba) { aba = it }
            Crossfade(aba, animationSpec = tween(if (anima) 150 else 0), label = "abaMusica") { atual ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (atual) {
                        0 -> ConteudoAcordes(cifra, acordes, ajustes)
                        1 -> ConteudoLetra(cifra, erro)
                        else -> ConteudoSobre(nomeMusica, nomeArtista, cifra?.composicao.orEmpty()) { u ->
                            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        // Um botão só, fixo embaixo, no polegar: diz o que vai acontecer.
        BarraTocar(comMusica, habilitado = cifra != null, onClick = tocar)
    }
    val salva = guardada
    if (perguntarRemover && salva != null) {
        DialogoRemover(
            salva.titulo, colada = salva.fonte == "texto",
            remover = { escopo.launch { Repertorio.remover(salva.id) }; perguntarRemover = false },
            cancelar = { perguntarRemover = false },
        )
    }

    // Lista de versões, uma só, agrupada pelo que a pessoa procura; as que não abrem ficam por último, apagadas.
    if (verVersoes) {
        val estadoPainel = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { verVersoes = false }, sheetState = estadoPainel, containerColor = c.sup, contentColor = c.texto, shape = RoundedCornerShape(topStart = RAIO_BOTAO, topEnd = RAIO_BOTAO)) {
            PainelVersoes(ordenadas, escolhida, estadoVersoes) { v ->
                automatico = false
                verVersoes = false
                if (escolhida != v.url) escolhida = v.url else if (cifra == null) tentativa++
            }
        }
    }

    // Ouvir junto: o player oficial em cima (inteiro, nada por cima), a gravação indicada e as outras.
    if (verOuvir) {
        PainelOuvirJunto(
            videos = videos, erro = erroVideos, videoDaCifra = indicada.orEmpty(), escolhida = gravacao?.id, ligado = ouvirJunto,
            acompanha = { v -> letraAcompanha(v) },
            consulta = consulta, coberto = perguntarRemover,
            ligar = { ligar -> ouvirJunto = ligar },
            tentar = { videos = null; pedidoVideos++ },
            usar = { v, seg ->
                guardarEscolha(GravacaoEscolhida.Escolha(v, seg))
                ouvirJunto = true
                verOuvir = false
            },
            fechar = { verOuvir = false },
        )
    }
}

/**
 * As gravações do Ouvir junto: a que o próprio site da cifra indica vem primeiro (é a gravação certa da música),
 * depois o que a busca achou. null: não conseguiu falar com o YouTube (e a cifra não indicou nenhuma).
 */
internal fun listaDeGravacoes(achados: List<Video>?, videoDaCifra: String, consulta: String): List<Video>? {
    if (videoDaCifra.isBlank()) return achados
    val indicada = achados?.firstOrNull { it.id == videoDaCifra } ?: Video(videoDaCifra, consulta.ifBlank { "Gravação indicada pela cifra" }, "Indicada pela cifra")
    return listOf(indicada) + achados.orEmpty().filter { it.id != videoDaCifra }
}

/** Barra de cima da página: "← Voltar" e, à direita, Salvar (ícone e palavra) e Início. */
@Composable
private fun BarraDaMusica(voltar: () -> Unit, inicio: () -> Unit, salva: Boolean, pronta: Boolean, salvar: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Voltar("Voltar", Modifier.weight(1f, fill = false), maxEscala = 1.3f, onClick = voltar)
        Row(verticalAlignment = Alignment.CenterVertically) {
            BotaoQuadrado(
                if (salva) Icones.MarcadorCheio else Icones.Marcador, if (salva) "Salva" else "Salvar",
                Modifier.padding(start = 8.dp).alpha(if (pronta) 1f else 0.5f),
                rotuloToque = if (salva) "No repertório. Tocar para remover" else "Salvar no repertório",
            ) { if (pronta) salvar() }
            BotaoInicio(inicio, Modifier.padding(start = 8.dp))
        }
    }
}

/** O botão fixo embaixo: "Tocar com a música" (com o Ouvir junto ligado) ou "Tocar a cifra". */
@Composable
private fun BarraTocar(comMusica: Boolean, habilitado: Boolean, onClick: () -> Unit) {
    val c = LocalCores.current
    Box(
        Modifier.fillMaxWidth().background(c.fundo)
            .drawBehind { drawLine(c.filete, Offset(0f, 0f), Offset(size.width, 0f), FILETE.toPx()) }
            .padding(horizontal = MARGEM, vertical = 10.dp),
    ) {
        BotaoOuro(
            if (comMusica) "Tocar com a música" else "Tocar a cifra", Modifier.fillMaxWidth(), altura = 60.dp, fonte = 19,
            // com a letra grande sem o ícone: assim "Tocar com a música" cabe inteiro numa linha em 320 dp ("Tocar com a músi…" não diz o que faz)
            habilitado = habilitado, icone = if (letraGrande()) null else Icones.Tocar, maxLinhas = 1,
            reservar = listOf("Tocar com a música", "Tocar a cifra"),
            descricao = if (comMusica) "Tocar com a música: a cifra com o vídeo do YouTube" else "Tocar a cifra: tela cheia, com rolagem automática",
            onClick = onClick,
        )
    }
}

/**
 * Abas discretas no estilo cota: rótulos em mono caixa-alta, a escolhida em texto forte com um traste de bronze
 * embaixo (não depende só da cor), e um filete sob a fileira. O traste desliza de uma aba para a outra em 220 ms.
 * Os rótulos são medidos: se algum não couber inteiro (com folga) na sua parte da largura, ficam um embaixo do
 * outro (uma aba por fileira).
 */
@Composable
private fun AbasMusica(atual: Int, escolher: (Int) -> Unit) {
    val c = LocalCores.current
    val anima = animacoesLigadas()
    val estilo = estiloCota(14f, 1.3f)
    val estiloForte = estilo.copy(fontWeight = FontWeight.Bold)
    val medidor = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val folga = with(LocalDensity.current) { 8.dp.toPx() }
        val parte = constraints.maxWidth / ABAS_MUSICA.size
        val cabem = remember(estiloForte, parte) {
            ABAS_MUSICA.all { medidor.measure(it.uppercase(), estiloForte, maxLines = 1, softWrap = false).size.width + folga <= parte }
        }
        val fileiras = if (cabem) listOf(ABAS_MUSICA.indices.toList()) else ABAS_MUSICA.indices.map { listOf(it) }
        Column(Modifier.fillMaxWidth().selectableGroup()) {
            fileiras.forEach { fileira ->
                BoxWithConstraints(Modifier.fillMaxWidth().fileteEmbaixo(c.filete)) {
                    val largura = maxWidth / fileira.size
                    val pos = fileira.indexOf(atual)
                    val x by animateDpAsState(largura * pos.coerceAtLeast(0), tween(if (anima) 220 else 0), label = "indicadorAba")
                    if (pos >= 0) Box(Modifier.align(Alignment.BottomStart).offset(x = x).width(largura).height(4.dp).padding(horizontal = 10.dp).background(c.bronze))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        fileira.forEach { i ->
                            val ativo = i == atual
                            Box(
                                Modifier.weight(1f).heightIn(min = ALVO_LINHA).selectable(selected = ativo, role = Role.Tab) { escolher(i) }.padding(horizontal = 2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    ABAS_MUSICA[i].uppercase(), style = if (ativo) estiloForte else estilo,
                                    color = if (ativo) c.texto else c.apoio, maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * A etiqueta da música: ficha em mono ("CIFRA · CIFRA CLUB"), o nome em Literata 40, quem canta e as peças do tom
 * e dos acordes ("TOM G", "3 ACORDES · FÁCIL"). A versão ganhou a linha própria em "Para tocar".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EtiquetaMusica(titulo: String, artista: String, versao: Versao?, tom: String, nAcordes: Int?) {
    val c = LocalCores.current
    Etiqueta {
        val cabeca = juntarInfo(listOfNotNull("Cifra", versao?.let { Fontes.nome(it.fonte) })).uppercase()
        val grande = letraGrande()
        Text(cabeca, style = estiloCota(14f, 1.3f), color = c.apoio)
        Spacer(Modifier.height(6.dp))
        // Com a letra grande o nome cresce menos (até 110%): em 320 × 600 a linha Versão tem de aparecer sem rolar.
        val escTitulo = if (grande) 1.1f else 1.25f
        Text(zeroLimpo(titulo), style = Tipo.tituloMusica, fontSize = spAte(40f, escTitulo), lineHeight = spAte(46f, escTitulo), color = c.texto, modifier = Modifier.semantics { heading() })
        if (artista.isNotBlank()) Text(zeroLimpo(artista), style = Tipo.corpo, color = c.apoio)
        val pecas = listOfNotNull(
            tom.takeIf { it.isNotBlank() }?.let { "Tom $it" },
            nAcordes?.let { n -> (if (n == 1) "1 acorde" else "$n acordes") + (if (n in 1..4) " · fácil" else "") },
        )
        if (pecas.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            FlowRow(
                Modifier.semantics(mergeDescendants = true) {
                    contentDescription = juntarInfo(listOfNotNull(tom.takeIf { it.isNotBlank() }?.let { rotuloTom(it) }, pecas.getOrNull(if (tom.isBlank()) 0 else 1)))
                },
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pecas.forEach { Peca(it.uppercase()) }
            }
        }
    }
}

/** A versão "Simplificada" dos sites aparece como "Simplificada (fácil)": o nome do site e a palavra que a pessoa procura. */
private fun versaoFacil(v: Versao) = v.rotulo.contains("simplificada", ignoreCase = true)

private fun rotuloVersao(v: Versao) = Fontes.rotuloVisivel(v)

/**
 * Uma linha de "Para tocar": o ícone do ofício em bronze à esquerda, o rótulo em cota ("VERSÃO") e o conteúdo,
 * com um filete embaixo.
 */
@Composable
private fun LinhaParaTocar(icone: ImageVector, rotulo: String, modifier: Modifier = Modifier, conteudo: @Composable ColumnScope.() -> Unit) {
    val c = LocalCores.current
    Row(modifier.fillMaxWidth().fileteEmbaixo(c.filete).padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.width(40.dp).padding(top = 18.dp), contentAlignment = Alignment.CenterStart) {
            Icon(icone, contentDescription = null, tint = c.bronze, modifier = Modifier.size(tamanhoIcone(26.dp).coerceAtMost(34.dp)))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(rotulo.uppercase(), style = estiloCota(14f, 1.2f), color = c.apoio, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clearAndSetSemantics { })
            conteudo()
        }
    }
}

/**
 * "Para tocar": Versão (e o aviso de versão fácil ou para o instrumento), Desenhos para (violão, viola, ukulele;
 * muda ali mesmo, com a afinação quando o instrumento tem mais de uma) e Ouvir junto (liga e desliga, e mostra a
 * gravação escolhida).
 */
@Composable
private fun ParaTocar(
    versao: Versao?,
    temOutras: Boolean,
    dica: String?,
    abrirVersoes: () -> Unit,
    versaoDoInstrumento: Pair<String, () -> Unit>?,
    instrumento: Int,
    escolherInstrumento: (Int) -> Unit,
    afinacao: String?,
    trocarAfinacao: () -> Unit,
    gravacao: Video?,
    ouvirJunto: Boolean,
    /** a gravação tem letra com tempo que casa com ela (o ✓ "A letra acompanha a música") */
    letraAcompanha: Boolean,
    procurando: Boolean,
    erroOuvir: String?,
    ligarOuvir: (Boolean) -> Unit,
    abrirOuvir: () -> Unit,
) {
    val c = LocalCores.current
    val grande = letraGrande()
    // Até 130%: com a letra no dobro o nome da versão ocupava quatro linhas e empurrava o resto para fora da tela.
    val forte = Tipo.corpoForte.copy(fontSize = spAte(19f, 1.3f), lineHeight = spAte(25f, 1.3f))
    val apoio = Tipo.apoio.copy(fontSize = spAte(16f, 1.3f), lineHeight = spAte(21f, 1.3f))
    Column(Modifier.fillMaxWidth()) {
        Cota("Para tocar", Modifier.padding(top = 4.dp))
        // ---- Versão
        val nomeVersao = versao?.let { juntarInfo(listOf(rotuloVersao(it), Fontes.nome(it.fonte))) } ?: "Principal"
        val toqueVersao = if (temOutras) {
            Modifier.toqueVivo().clickable(role = Role.Button, onClickLabel = "Trocar de versão", onClick = abrirVersoes)
                .semantics(mergeDescendants = true) { }
        } else Modifier
        LinhaParaTocar(Icones.Cifra, "Versão", toqueVersao.heightIn(min = ALVO_LINHA)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(zeroLimpo(nomeVersao), style = forte, color = c.texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (dica != null) Text(dica, style = apoio, color = c.bronze)
                }
                if (temOutras) {
                    Spacer(Modifier.width(8.dp))
                    // Com a letra grande fica só a seta: o "Trocar" roubava a largura do nome da versão.
                    if (!grande) Text("Trocar", style = Tipo.botao.copy(fontSize = spAte(19f, 1.3f), lineHeight = spAte(24f, 1.3f)), color = c.bronze, maxLines = 1, softWrap = false)
                    Icon(Icones.Seta, contentDescription = null, tint = c.bronze, modifier = Modifier.size(if (grande) 30.dp else 22.dp))
                }
            }
        }
        // "Tem versão para viola caipira": o arranjo do site para o instrumento dos desenhos, a um toque.
        if (versaoDoInstrumento != null) {
            // Um botão de contorno com o texto que quebra entre as palavras (até 130%): com a letra no dobro o
            // botão comum ficava com letras enormes em três linhas.
            val forma = RoundedCornerShape(RAIO_BOTAO)
            Row(
                Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = ALVO_LINHA).toqueVivo().clip(forma).border(BORDA, c.linha, forma)
                    .clickable(role = Role.Button, onClick = versaoDoInstrumento.second)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icones.Afinar, contentDescription = null, tint = c.bronze, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(versaoDoInstrumento.first, style = Tipo.botao.copy(fontSize = spAte(17f, 1.3f), lineHeight = spAte(22f, 1.3f)), color = c.texto, modifier = Modifier.weight(1f))
            }
        }
        // ---- Desenhos para
        LinhaParaTocar(Icones.Afinar, "Desenhos para") {
            // Pílulas na largura do nome (as mesmas do Ajustar da cifra): "Viola caipira" não empurra as outras para baixo.
            val visiveis = INSTRUMENTOS_VISIVEIS
            Pilulas(visiveis.map { INSTRUMENTOS[it].nome }, marcada = { k -> visiveis[k] == instrumento }) { k -> escolherInstrumento(visiveis[k]) }
            if (afinacao != null) BotaoAfinacaoDesenhos(afinacao, trocarAfinacao)
        }
        // ---- Ouvir junto: tocar na linha abre a escolha da gravação; a chave liga e desliga.
        LinhaParaTocar(Icones.Video, "Ouvir junto") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val valor = when {
                    !ouvirJunto -> "Desligado"
                    gravacao != null -> gravacao.titulo
                    else -> "Procurando…"
                }
                val sub = when {
                    erroOuvir != null -> erroOuvir
                    ouvirJunto && gravacao != null -> juntarInfo(listOf(gravacao.canal, gravacao.duracao)).ifEmpty { "Toque para ouvir ou trocar" }
                    procurando -> ""
                    else -> "Toque para ouvir e escolher a gravação"
                }
                Column(
                    Modifier.weight(1f).heightIn(min = ALVO_LINHA).toqueVivo()
                        .clickable(role = Role.Button, onClickLabel = "Ouvir e escolher a gravação", onClick = abrirOuvir)
                        .semantics(mergeDescendants = true) { },
                    verticalArrangement = Arrangement.Center,
                ) {
                    TextoEstavel(
                        valor, listOf("Desligado", "Procurando…"), style = forte, color = c.texto, maxLinhas = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (sub.isNotEmpty()) Text(zeroLimpo(sub), style = apoio, color = if (erroOuvir != null) c.texto else c.apoio)
                    if (ouvirJunto && letraAcompanha && erroOuvir == null) LetraComTempo("A letra acompanha a música", apoio)
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.heightIn(min = ALVO_LINHA).widthIn(min = ALVO_LINHA).toqueVivo()
                        .toggleable(value = ouvirJunto, role = Role.Switch, onValueChange = ligarOuvir)
                        .semantics { contentDescription = "Ouvir junto, com o vídeo do YouTube" },
                    contentAlignment = Alignment.Center,
                ) {
                    Switch(
                        checked = ouvirJunto, onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = c.ouro, checkedThumbColor = c.sobreOuro, checkedBorderColor = c.ouro,
                            uncheckedTrackColor = c.fundo, uncheckedThumbColor = c.apoio, uncheckedBorderColor = c.filete,
                        ),
                    )
                }
            }
        }
    }
}

/**
 * O painel de versões: uma lista só, agrupada (para começar, completas, outros instrumentos e, por último e
 * apagadas, as que não abrem agora). Cada versão diz quantos acordes tem e o tom, quando já foi aberta; a escolhida
 * tem ✓ e borda de bronze. Tocar numa fecha o painel e a página troca na hora.
 */
@Composable
private fun PainelVersoes(ordenadas: List<Versao>, escolhida: String, estado: Map<String, Boolean>, escolher: (Versao) -> Unit) {
    val c = LocalCores.current
    val grupos = remember(ordenadas, estado) { Fontes.agruparVersoes(ordenadas, estado) }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            zeroLimpo("Versões (${ordenadas.size})"), style = Tipo.titulo28, fontSize = spAte(28f, 1.3f), lineHeight = spAte(33f, 1.3f),
            color = c.texto, modifier = Modifier.padding(start = 4.dp).semantics { heading() },
        )
        Text("Toque numa. Os acordes mudam junto.", style = Tipo.apoio, color = c.apoio, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        grupos.forEach { (nome, lista) ->
            Cota(nome, Modifier.padding(top = 6.dp))
            lista.forEach { v ->
                LinhaVersao(v, v.url == escolhida, estado[v.url] == false, detalheDaVersao(v, Fontes.jaBaixada(v.url))) { escolher(v) }
            }
        }
    }
}

/** "3 acordes · Tom G · para iniciantes": o que a versão aberta (ou testada) mostrou, mais o detalhe do site. */
internal fun detalheDaVersao(v: Versao, b: CifraBaixada?): String {
    val partes = mutableListOf<String>()
    if (b != null) {
        val n = Acordes.acordesDoTexto(b.texto, 0).size
        if (n > 0) partes += if (n == 1) "1 acorde" else "$n acordes"
        if (b.tom.isNotBlank()) partes += "Tom ${b.tom}"
    }
    // o "Tom G" do site não se repete
    val d = v.detalhe.trim()
    if (d.isNotEmpty() && partes.none { it.equals(d, ignoreCase = true) }) partes += d
    return juntarInfo(partes)
}

@Composable
private fun LinhaVersao(v: Versao, escolhida: Boolean, naoAbre: Boolean, detalhe: String, onClick: () -> Unit) {
    val c = LocalCores.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).toqueVivo().clip(RoundedCornerShape(RAIO_BOTAO))
            .background(if (escolhida) c.sup2 else Color.Transparent)
            .border(if (escolhida) BORDA_SELECAO else BORDA, if (escolhida) c.bronze else c.filete, RoundedCornerShape(RAIO_BOTAO))
            .selectable(selected = escolhida, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).alpha(if (naoAbre) 0.55f else 1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(Fontes.nome(v.fonte).uppercase(), style = Tipo.cota, fontSize = spAte(14f, 1.4f), color = c.apoio, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(rotuloVersao(v), style = Tipo.corpoForte, color = if (versaoFacil(v)) c.bronze else c.texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val sub = if (naoAbre) "não abre agora" else detalhe
            if (sub.isNotBlank()) Text(zeroLimpo(sub), style = Tipo.apoio, color = c.apoio, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (escolhida) {
            Spacer(Modifier.width(8.dp))
            Icon(Icones.Check, contentDescription = null, tint = c.bronze, modifier = Modifier.size(26.dp))
        }
    }
}

/**
 * Os acordes da música desenhados como planta (pestana sólida, trastes de níquel, dedos de bronze), com o ritmo
 * que o site mandou (andamento e compasso) e a levada parecida do Aprender. Tocar num desenho mostra ele maior.
 */
@Composable
private fun ConteudoAcordes(cifra: CifraBaixada?, acordes: List<String>, ajustes: Ajustes) {
    val c = LocalCores.current
    if (cifra == null) return
    var balao by remember(cifra.texto) { mutableStateOf<String?>(null) }
    EntradaSuave {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LinhaRitmo(cifra.ritmos, ajustes.instrumentoAcordes)
            if (acordes.isNotEmpty()) {
                FaixaAcordes(acordes, ajustes.instrumentoAcordes, ajustes.afinacaoIndiceDosAcordes, comTitulo = false, aoTocar = { balao = it })
                Text(
                    tituloFaixaAcordes(ajustes.instrumentoAcordes, ajustes.afinacaoIndiceDosAcordes) + ". Toque num acorde para ver maior.",
                    style = Tipo.apoio, color = c.apoio,
                )
            } else {
                Text("Esta versão não tem acordes reconhecidos.", style = Tipo.corpo, color = c.apoio)
            }
        }
    }
    balao?.let { a -> BalaoAcorde(a, ajustes.instrumentoAcordes, ajustes.afinacaoIndiceDosAcordes) { balao = null } }
}

/**
 * "RITMO 87 bpm · 3 tempos" e, embaixo, "Levada parecida no Aprender: Valsa (confira de ouvido)". Só o que o site
 * disse com clareza: a batida em setas não aparece (ver [RitmoCifraClub.resumo]). Sem ritmo do site, nada.
 */
@Composable
private fun LinhaRitmo(ritmos: List<app.orfeu.data.Ritmo>, instrumento: Int) {
    val c = LocalCores.current
    val r = remember(ritmos) { app.orfeu.data.RitmoCifraClub.principal(ritmos) }
    val resumo = app.orfeu.data.RitmoCifraClub.resumo(r) ?: return
    val levada = remember(r, instrumento) { app.orfeu.data.RitmoCifraClub.sugerirLevada(r, INSTRUMENTOS.getOrNull(instrumento)?.id) }
    Column(
        Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp).semantics(mergeDescendants = true) { },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icones.Metronomo, contentDescription = null, tint = c.bronze, modifier = Modifier.padding(top = 2.dp).size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("RITMO", style = estiloCota(14f, 1.2f), color = c.apoio, maxLines = 1)
                Text(zeroLimpo(resumo), style = Tipo.corpoForte.copy(fontSize = spAte(19f, 1.3f), lineHeight = spAte(25f, 1.3f)), color = c.texto)
                if (levada != null) {
                    Text(
                        "Levada parecida no Aprender: ${levada.nome}. Confira de ouvido.",
                        style = Tipo.apoio.copy(fontSize = spAte(16f, 1.3f), lineHeight = spAte(21f, 1.3f)), color = c.apoio,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConteudoLetra(cifra: CifraBaixada?, erro: String?) {
    val c = LocalCores.current
    when {
        erro != null -> CaixaAviso(erro)
        cifra == null -> Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CarregandoOrfeu("Buscando a letra…") }
        else -> {
            val linhas = remember(cifra.texto) { Cifra.letra(cifra.texto) }
            if (linhas.none { it.tipo == TipoLinha.LETRA }) {
                CaixaAviso("Esta versão só tem acordes, sem a letra escrita. Escolha outra versão em Para tocar, na linha Versão.")
            } else {
                EntradaSuave {
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        linhas.forEach { l ->
                            when (l.tipo) {
                                TipoLinha.SECAO -> Cota(l.texto, Modifier.padding(top = 8.dp, bottom = 4.dp))
                                TipoLinha.VAZIA -> Spacer(Modifier.height(16.dp))
                                else -> Text(l.texto, style = Tipo.corpo, fontSize = 22.sp, lineHeight = 32.sp, color = c.texto)
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun ConteudoSobre(titulo: String, artista: String, composicao: String, abrir: (String) -> Unit) {
    val c = LocalCores.current
    var sobre by remember(titulo, artista) { mutableStateOf<Sobre?>(null) }
    var carregando by remember(titulo, artista) { mutableStateOf(true) }
    LaunchedEffect(titulo, artista) {
        carregando = true
        sobre = try {
            SobreMusica.buscar(titulo, artista)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            null
        }
        carregando = false
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (composicao.isNotBlank()) {
            // O site manda "Composição de Fulano": o título já diz "Composição", então mostra só os nomes.
            val nomes = composicao.replace(Regex("^\\s*composi[çc][ãa]o\\s*(de|:)?\\s*", RegexOption.IGNORE_CASE), "").ifBlank { composicao }
            Cota("Composição")
            Text(nomes, style = Tipo.corpo, fontSize = 20.sp, color = c.texto)
        }
        val s = sobre
        when {
            carregando -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CarregandoOrfeu("Procurando a história da música…") }
            s == null -> CaixaAviso("Não achei informações sobre esta música. Em Ouvir junto, a música toca para escutar.")
            else -> EntradaSuave {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // "SOBRE QUEM CANTA" + o nome embaixo (antes o nome aparecia duas vezes seguidas).
                    Cota(if (s.doArtista) "Sobre quem canta" else "Sobre a música")
                    Text(zeroLimpo(s.titulo), style = Tipo.tituloLinha, fontSize = spAte(22f, 1.5f), lineHeight = spAte(28f, 1.5f), color = c.texto)
                    if (s.descricao.isNotBlank()) Text(s.descricao.replaceFirstChar { it.uppercase() }, style = Tipo.apoio, fontSize = 17.sp, color = c.apoio)
                    Text(s.texto, style = Tipo.corpo, fontSize = 20.sp, lineHeight = 30.sp, color = c.texto)
                    if (s.doArtista) Text("Não achei um texto só sobre esta música; este é sobre quem canta.", style = Tipo.apoio, color = c.apoio)
                    Text("Texto da Wikipédia", style = Tipo.apoio, fontSize = 15.sp, color = c.apoio)
                    if (s.url.startsWith("https://pt.m.wikipedia.org/") || s.url.startsWith("https://pt.wikipedia.org/")) {
                        BotaoCartao("Ler mais na Wikipédia", Modifier.fillMaxWidth(), fonte = 17) { abrir(s.url) }
                    }
                }
            }
        }
    }
}

/**
 * Ouvir junto: escolher a gravação que toca com a cifra. O player oficial do YouTube fica em cima, fora da parte
 * que rola, na largura toda (360 × 203 dp; nunca menos de 200 × 200) e com nada do Orfeu por cima; embaixo dele, a
 * gravação (a indicada pela cifra primeiro), "Tocar aqui para ouvir", as outras gravações e "Abrir no app do
 * YouTube"; fixo no fim, "Usar esta gravação" (a mesma que vai tocar na cifra, do ponto em que parou).
 * Regras do YouTube: pausa com menos da metade do player à vista ou coberto, e no fundo; nada toca sozinho.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun PainelOuvirJunto(
    videos: List<Video>?,
    erro: String?,
    videoDaCifra: String,
    escolhida: String?,
    ligado: Boolean,
    /** a gravação tem letra com tempo (o ✓); null: ainda não se sabe */
    acompanha: (Video) -> Boolean?,
    consulta: String,
    coberto: Boolean,
    ligar: (Boolean) -> Unit,
    tentar: () -> Unit,
    usar: (Video, Float) -> Unit,
    fechar: () -> Unit,
) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val dono = LocalLifecycleOwner.current
    val estadoPainel = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var visivel by remember { mutableFloatStateOf(0f) }
    // o ouvinte do player é criado uma vez: lê o "coberto" de agora por aqui
    val cobertoAgora by rememberUpdatedState(coberto)
    // Sem chave de propósito: o ouvinte do player (criado uma vez) lê e escreve estes mesmos estados.
    val lista by rememberUpdatedState(videos)
    var atual by remember { mutableStateOf<Video?>(null) }
    var player by remember { mutableStateOf<YouTubePlayer?>(null) }
    var tocando by remember { mutableStateOf(false) }
    var segundo by remember { mutableFloatStateOf(0f) }
    var aviso by remember { mutableStateOf<String?>(null) }
    val falhos = remember { mutableStateListOf<String>() }
    val vista = remember { arrayOfNulls<YouTubePlayerView>(1) }
    /** Muda quando o WebView do player cai: a vista é trocada por uma nova (ver [tratarQuedaDoWebView]). */
    var vidaPlayer by remember { mutableIntStateOf(0) }
    /** Conta os toques em "Tocar aqui para ouvir": cada um dá 10 s para o vídeo começar. */
    var pedidoTocar by remember { mutableIntStateOf(0) }

    // A gravação que abre: a escolhida antes (ou a indicada pela cifra, que vem primeiro na lista).
    LaunchedEffect(videos) {
        val vs = videos ?: return@LaunchedEffect
        if (atual == null || vs.none { it.id == atual?.id }) atual = vs.firstOrNull { it.id == escolhida } ?: vs.firstOrNull()
    }

    /** Este vídeo não toca: passa para a próxima gravação da lista. */
    fun pularAtual() {
        tocando = false
        val v = atual ?: return
        if (v.id !in falhos) falhos += v.id
        // Muita música oficial não toca fora do YouTube: passa para a próxima gravação.
        val prox = lista?.firstOrNull { it.id !in falhos }
        if (prox != null) {
            atual = prox
            aviso = "Essa gravação não tocou dentro do Orfeu. Passei para outra."
            // a próxima também ganha os 10 s para começar
            if (pedidoTocar > 0) pedidoTocar++
        } else {
            aviso = "Nenhuma gravação toca dentro do Orfeu. Use \"Abrir no app do YouTube\"."
        }
    }
    val ouvinte = remember {
        object : AbstractYouTubePlayerListener() {
            override fun onReady(youTubePlayer: YouTubePlayer) { player = youTubePlayer }
            override fun onStateChange(youTubePlayer: YouTubePlayer, state: PlayerConstants.PlayerState) {
                // fora da tela (ou coberto) não toca, nem o que começou sozinho ao carregar a próxima gravação
                if (state == PlayerConstants.PlayerState.PLAYING && (!playerPodeTocar(visivel) || cobertoAgora)) {
                    youTubePlayer.pause()
                    tocando = false
                    return
                }
                tocando = state == PlayerConstants.PlayerState.PLAYING || state == PlayerConstants.PlayerState.BUFFERING
            }
            // Qualquer erro (inclusive o do HTML5) passa para a próxima gravação.
            override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) = pularAtual()
            override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) { segundo = second }
        }
    }
    DisposableEffect(dono) {
        val obs = LifecycleEventObserver { origem, evento ->
            if (evento == Lifecycle.Event.ON_RESUME || evento == Lifecycle.Event.ON_STOP) vista[0]?.onStateChanged(origem, evento)
            // no fundo nada toca (o player da biblioteca já pausa no onStop; aqui garante)
            if (evento == Lifecycle.Event.ON_STOP) player?.pause()
        }
        dono.lifecycle.addObserver(obs)
        onDispose { dono.lifecycle.removeObserver(obs) }
    }
    // Deixa o vídeo pronto, sem tocar sozinho; depois que a pessoa pediu para tocar, a gravação seguinte já toca.
    LaunchedEffect(atual, player) {
        val v = atual ?: return@LaunchedEffect
        val p = player ?: return@LaunchedEffect
        segundo = 0f
        if (pedidoTocar > 0) p.loadVideo(v.id, 0f) else p.cueVideo(v.id, 0f)
    }
    // Menos da metade do player à vista (ou um aviso por cima): pausa.
    val podeTocar = playerPodeTocar(visivel) && !coberto
    LaunchedEffect(podeTocar) { if (!podeTocar && tocando) { player?.pause(); tocando = false } }
    // Pediu para tocar e em 10 s não começou (vídeo travado ou bloqueado sem erro): próxima gravação.
    LaunchedEffect(pedidoTocar) {
        if (pedidoTocar == 0) return@LaunchedEffect
        delay(10_000)
        if (!tocando && atual != null) pularAtual()
    }
    val fecharPausando: () -> Unit = { player?.pause(); fechar() }

    ModalBottomSheet(
        onDismissRequest = fecharPausando, sheetState = estadoPainel, containerColor = c.sup, contentColor = c.texto,
        shape = RoundedCornerShape(topStart = RAIO_BOTAO, topEnd = RAIO_BOTAO),
    ) {
        Column(Modifier.fillMaxWidth()) {
            // Título e a chave do Ouvir junto.
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Ouvir junto", style = Tipo.titulo28, fontSize = spAte(28f, 1.3f), lineHeight = spAte(33f, 1.3f), color = c.texto,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                Box(
                    Modifier.heightIn(min = ALVO_LINHA).widthIn(min = ALVO_LINHA).toqueVivo()
                        .toggleable(value = ligado, role = Role.Switch, onValueChange = ligar)
                        .semantics { contentDescription = "Ouvir junto com a cifra" },
                    contentAlignment = Alignment.Center,
                ) {
                    Switch(
                        checked = ligado, onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = c.ouro, checkedThumbColor = c.sobreOuro, checkedBorderColor = c.ouro,
                            uncheckedTrackColor = c.fundo, uncheckedThumbColor = c.apoio, uncheckedBorderColor = c.filete,
                        ),
                    )
                }
            }
            if (videos == null && erro != null) {
                // Não achou nada: no lugar de um player preto vazio, o aviso e o que dá para fazer.
                CaixaAviso(erro, Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
                    BotaoOuro("Tentar de novo", Modifier.fillMaxWidth()) { tentar() }
                    BotaoCartao("Procurar no app do YouTube", Modifier.fillMaxWidth(), fonte = 17) {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(consulta)}"))) }
                    }
                }
                Spacer(Modifier.height(28.dp))
                return@Column
            }
            // O player: largura toda, fora da parte que rola, sem borda nem nada por cima.
            Box(Modifier.fillMaxWidth().tamanhoDoPlayer().background(c.ilha().boca).vigiarVisibilidade { visivel = it }) {
                if (atual == null) {
                    AvisoPlayer("Procurando a música…", Modifier.fillMaxSize())
                } else key(vidaPlayer) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { contexto ->
                            YouTubePlayerView(contexto).also { v ->
                                v.addYouTubePlayerListener(ouvinte)
                                vista[0] = v
                                v.tratarQuedaDoWebView {
                                    // o player antigo não pode mais ser chamado; o novo deixa o mesmo vídeo pronto
                                    if (vista[0] === v) vista[0] = null
                                    player = null
                                    tocando = false
                                    vidaPlayer++
                                }
                            }
                        },
                        onRelease = { v ->
                            if (vista[0] === v) vista[0] = null
                            player = null
                            v.removeYouTubePlayerListener(ouvinte)
                            v.release()
                        },
                    )
                }
            }
            Column(
                Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Embaixo do player, fora dele, até ele ficar pronto (ou o vídeo pedido começar).
                val preparando = atual != null && atual?.id !in falhos && (player == null || (pedidoTocar > 0 && !tocando && podeTocar))
                LinhaDoPlayer(if (preparando) "Preparando o vídeo…" else null, listOf("Preparando o vídeo…"), Modifier.fillMaxWidth())
                atual?.let { v ->
                    Text(zeroLimpo(v.titulo), style = Tipo.corpoForte.copy(fontSize = spAte(19f, 1.3f), lineHeight = spAte(25f, 1.3f)), color = c.texto)
                    val sub = juntarInfo(listOf(v.canal.takeIf { it != "Indicada pela cifra" }.orEmpty(), if (v.aoVivo) "ao vivo" else v.duracao))
                    if (sub.isNotEmpty()) Text(zeroLimpo(sub.uppercase()), style = estiloCota(14f, 1.3f), color = c.apoio)
                    // a etiqueta quebra de linha com a letra grande (numa peça de uma linha só ela saía cortada)
                    if (videoDaCifra.isNotBlank() && v.id == videoDaCifra) {
                        Text(
                            "INDICADA PELA CIFRA", style = estiloCota(14f, 1.3f).copy(fontWeight = FontWeight.Bold), color = c.texto,
                            modifier = Modifier.border(FILETE, c.filete, RoundedCornerShape(2.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    when (acompanha(v)) {
                        true -> LetraComTempo("Tem letra com tempo: a cifra acompanha", Tipo.apoio.copy(fontSize = spAte(16f, 1.3f), lineHeight = spAte(21f, 1.3f)))
                        false -> Text("Sem letra com tempo: a cifra desce no tempo da música", style = Tipo.apoio, color = c.apoio)
                        null -> Unit
                    }
                }
                aviso?.let { Text(it, style = Tipo.apoio, color = c.apoio) }
                BotaoCartao(
                    if (tocando) "Pausar" else "Tocar aqui para ouvir", Modifier.fillMaxWidth(), ALVO_LINHA, 18,
                    habilitado = player != null && atual != null, icone = if (tocando) Icones.Pausar else Icones.Tocar, maxLinhas = if (letraGrande()) 2 else 1,
                    reservar = listOf("Tocar aqui para ouvir", "Pausar"),
                ) {
                    val p = player ?: return@BotaoCartao
                    if (tocando) p.pause() else if (podeTocar) { p.play(); pedidoTocar++ }
                }
                val outras = videos.orEmpty().filter { it.id != atual?.id && it.id !in falhos }.take(5)
                if (outras.isNotEmpty()) {
                    Cota("Outras gravações", Modifier.padding(top = 6.dp))
                    outras.forEachIndexed { i, v ->
                        EntradaSuave(atraso = i * PASSO_CASCATA) {
                            Column(
                                Modifier.fillMaxWidth().heightIn(min = 64.dp).toqueVivo().fileteEmbaixo(c.filete)
                                    .clickable(role = Role.Button, onClickLabel = "Ouvir esta gravação") { aviso = null; atual = v; pedidoTocar++ }
                                    .padding(vertical = 12.dp),
                            ) {
                                Text(zeroLimpo(v.titulo), style = Tipo.corpoForte.copy(fontSize = spAte(18f, 1.3f), lineHeight = spAte(24f, 1.3f)), color = c.texto, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                val sub = juntarInfo(listOf(v.canal, if (v.aoVivo) "ao vivo" else v.duracao))
                                if (sub.isNotEmpty()) Text(zeroLimpo(sub), style = Tipo.apoio, color = c.apoio)
                                if (acompanha(v) == true) LetraComTempo("Letra com tempo", Tipo.apoio)
                                if (v.aoVivo) Peca("AO VIVO", Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
                LinhaFerramenta(Icones.Video, "Abrir no app do YouTube", tituloCurto = "Abrir no YouTube") {
                    player?.pause()
                    abrirNoYouTube(ctx, atual?.id, consulta)
                }
                Text("A música toca pelo player oficial do YouTube.", style = Tipo.apoio, fontSize = 15.sp, color = c.apoio, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            // Fixo embaixo: guarda a escolha (a mesma que toca com a cifra, do ponto em que parou).
            Box(
                Modifier.fillMaxWidth().drawBehind { drawLine(c.filete, Offset(0f, 0f), Offset(size.width, 0f), FILETE.toPx()) }
                    .padding(horizontal = 18.dp).padding(top = 10.dp, bottom = 18.dp),
            ) {
                BotaoOuro(
                    "Usar esta gravação", Modifier.fillMaxWidth(), altura = 60.dp, fonte = 19, habilitado = atual != null, icone = Icones.Check, maxLinhas = 1,
                    descricao = "Usar esta gravação para tocar com a cifra",
                ) {
                    val v = atual ?: return@BotaoOuro
                    player?.pause()
                    // começa de onde parou só se a pessoa ouviu um pedaço (e não no finzinho)
                    usar(v, if (segundo >= 3f) segundo else 0f)
                }
            }
        }
    }
}

/** "✓ A letra acompanha a música": o ✓ verde (marchetaria) e a frase; lido como uma coisa só. */
@Composable
private fun LetraComTempo(texto: String, estilo: TextStyle) {
    val c = LocalCores.current
    Row(Modifier.padding(top = 2.dp).semantics(mergeDescendants = true) { }, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icones.Check, contentDescription = null, tint = c.afinado, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(texto, style = estilo, color = c.afinado)
    }
}
