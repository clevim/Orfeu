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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.layout.fillMaxHeight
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

/**
 * A música escolhida na busca, com todas as versões achadas nos sites.
 * Fica na memória só para passar da busca para a página da música (a rota leva o endereço como reserva).
 */
object Selecao {
    var achado: Achado? = null
}

/** As partes da página, em abas discretas no estilo cota (traste embaixo da escolhida). */
private val ABAS_MUSICA = listOf("Acordes", "Letra", "Ouvir", "Sobre")

/**
 * Página da música: cabeçalho, versões de todos os sites, a cifra e a letra no motor do Orfeu,
 * um jeito de ouvir e o que se sabe dela. Nunca abre a página do site.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicaTela(url: String, titulo: String, artista: String, ajustes: Ajustes, r: Rotas) {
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

    fun comoMusica(b: CifraBaixada) = guardada ?: Musica(
        titulo = nomeMusica, artista = nomeArtista, fonte = b.fonte, url = escolhida, tom = b.tom, texto = b.texto,
    )

    var perguntarRemover by remember { mutableStateOf(false) }
    val anima = animacoesLigadas()
    val abrirParaTocar: () -> Unit = {
        cifra?.let { b ->
            if (guardada == null) Repertorio.ultima.value = comoMusica(b)
            r.abrirCifra(escolhida, guardada?.id)
        }
    }
    val rolagem = rememberScrollState()
    Column(Modifier.fillMaxSize().verticalScroll(rolagem).padding(horizontal = MARGEM, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BarraVoltarInicio(r.voltar, r.inicio)
        val posicao = ordenadas.indexOfFirst { it.url == escolhida } + 1
        val acordes = remember(cifra?.texto) {
            val b = cifra ?: return@remember emptyList()
            val tomBase = b.tom.ifEmpty { Acordes.acordesDoTexto(b.texto, 0).firstOrNull().orEmpty() }
            Acordes.acordesDoTexto(b.texto, 0, Acordes.bemolPara(tomBase, 0))
        }
        // A etiqueta do luthier: o que é, o nome, quem canta e a ficha técnica (tom, acordes, versão).
        EntradaSuave {
            EtiquetaMusica(
                nomeMusica, nomeArtista, versaoAtual, cifra?.tom.orEmpty(), if (cifra != null) acordes.size else null,
                posicao, ordenadas.size, abrirVersoes = if (versoes.size > 1) ({ verVersoes = true }) else null,
            )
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
                // Uma ação principal, na largura toda. Salvar e Ouvir embaixo, meio a meio.
                BotaoOuro(
                    "Tocar a cifra", Modifier.fillMaxWidth(), altura = 60.dp, fonte = 19, icone = Icones.Tocar, maxLinhas = 1,
                    descricao = "Tocar a cifra: tela cheia, com rolagem automática", onClick = abrirParaTocar,
                )
                ParDeBotoes(
                    { m ->
                        BotaoCartao(
                            if (guardada != null) "Salva" else "Salvar", m, icone = if (guardada != null) Icones.MarcadorCheio else Icones.Marcador, maxLinhas = 1,
                            descricao = if (guardada != null) "No repertório. Tocar para remover" else "Salvar no repertório",
                        ) {
                            val b = cifra ?: return@BotaoCartao
                            if (guardada == null) escopo.launch { Repertorio.salvar(comoMusica(b)) } else perguntarRemover = true
                        }
                    },
                    { m -> BotaoCartao("Ouvir", m, icone = Icones.Video, maxLinhas = 1, descricao = "Ouvir no YouTube") { aba = 2 } },
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        AbasMusica(aba) { aba = it }
        Crossfade(aba, animationSpec = tween(if (anima) 150 else 0), label = "abaMusica") { atual ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (atual) {
                    0 -> ConteudoAcordes(
                        cifra, acordes, ajustes, ordenadas, escolhida, estadoVersoes,
                        abrirVersoes = { verVersoes = true },
                        escolherVersao = { u -> automatico = false; if (escolhida != u) escolhida = u },
                    )
                    1 -> ConteudoLetra(cifra, erro)
                    2 -> Ouvir(if (nomeArtista.isNotBlank()) "$nomeMusica $nomeArtista" else nomeMusica, cifra?.youtubeId.orEmpty(), coberto = perguntarRemover) {
                        val b = cifra
                        if (b != null) {
                            // Uma Musica só (cada comoMusica() nova ganhava outro id).
                            r.ouvirCifra(comoMusica(b))
                        } else {
                            r.ouvir(if (nomeArtista.isNotBlank()) "$nomeMusica $nomeArtista" else nomeMusica)
                        }
                    }
                    else -> ConteudoSobre(nomeMusica, nomeArtista, cifra?.composicao.orEmpty()) { u ->
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
    val salva = guardada
    if (perguntarRemover && salva != null) {
        DialogoRemover(
            salva.titulo, colada = salva.fonte == "texto",
            remover = { escopo.launch { Repertorio.remover(salva.id) }; perguntarRemover = false },
            cancelar = { perguntarRemover = false },
        )
    }

    // Lista de versões: sobe por baixo, uma por linha; as que não abrem ficam por último, apagadas.
    if (verVersoes) {
        val estadoPainel = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { verVersoes = false }, sheetState = estadoPainel, containerColor = c.sup, contentColor = c.texto, shape = RoundedCornerShape(topStart = RAIO_BOTAO, topEnd = RAIO_BOTAO)) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    zeroLimpo("Versões (${ordenadas.size})"), style = Tipo.titulo28, fontSize = spAte(28f, 1.3f), lineHeight = spAte(33f, 1.3f),
                    color = c.texto, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp).semantics { heading() },
                )
                ordenadas.forEach { v ->
                    LinhaVersao(v, v.url == escolhida, estadoVersoes[v.url] == false) {
                        automatico = false
                        verVersoes = false
                        if (escolhida != v.url) escolhida = v.url else if (cifra == null) tentativa++
                    }
                }
            }
        }
    }
}

/**
 * Abas discretas no estilo cota: rótulos em mono caixa-alta, a escolhida em texto forte com um traste de bronze
 * embaixo (não depende só da cor), e um filete sob a fileira. O traste desliza de uma aba para a outra em 220 ms.
 * Os rótulos são medidos: se algum não couber inteiro (com folga) no seu quarto da largura, viram duas
 * fileiras (2 + 2). Antes a troca dependia só da letra grande e, em 411 dp com 130%, "ACORDES" encostava em "LETRA".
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
        val fileiras = if (cabem) listOf(ABAS_MUSICA.indices.toList()) else ABAS_MUSICA.indices.chunked(2)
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
                                Modifier.weight(1f).heightIn(min = ALVO_MIN).selectable(selected = ativo, role = Role.Tab) { escolher(i) }.padding(horizontal = 2.dp),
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
 * A etiqueta da música: ficha em mono ("CIFRA · PRINCIPAL"), o nome em Literata 40, quem canta e a
 * ficha técnica em três colunas com filetes: TOM, ACORDES e VERSÃO. Tocar na versão abre a lista de versões.
 */
@Composable
private fun EtiquetaMusica(
    titulo: String, artista: String, versao: Versao?, tom: String, nAcordes: Int?, posicao: Int, total: Int, abrirVersoes: (() -> Unit)?,
) {
    val c = LocalCores.current
    Etiqueta {
        val cabeca = juntarInfo(listOfNotNull("Cifra", versao?.let { rotuloVersao(it) })).uppercase()
        val grande = letraGrande()
        Text(cabeca, style = estiloCota(14f, 1.3f), color = c.apoio)
        Spacer(Modifier.height(6.dp))
        // Com a letra grande o nome cresce menos (até 110%): em 320 × 600 o "Tocar a cifra" tem de aparecer sem rolar.
        val escTitulo = if (grande) 1.1f else 1.25f
        Text(zeroLimpo(titulo), style = Tipo.tituloMusica, fontSize = spAte(40f, escTitulo), lineHeight = spAte(46f, escTitulo), color = c.texto, modifier = Modifier.semantics { heading() })
        if (artista.isNotBlank()) Text(zeroLimpo(artista), style = Tipo.corpo, color = c.apoio)
        Spacer(Modifier.height(14.dp))
        val colunas = listOf(
            Triple("Tom", tom.ifBlank { "—" }, if (tom.isBlank()) "" else nomeTomExibir(tom)),
            Triple("Acordes", nAcordes?.toString() ?: "—", when { nAcordes == null -> ""; nAcordes <= 4 -> "fácil"; else -> "na música" }),
            Triple("Versão", if (total > 0 && posicao > 0) "$posicao/$total" else "1/1", versao?.let { Fontes.nome(it.fonte) }.orEmpty()),
        )
        val verVersoes = abrirVersoes
        val celula: @Composable (Int, Modifier) -> Unit = { i, m ->
            val (rot, valor, sub) = colunas[i]
            val toque = if (i == 2 && verVersoes != null) Modifier.toqueVivo().clickable(role = Role.Button, onClickLabel = "Escolher outra versão", onClick = verVersoes) else Modifier
            Column(m.then(toque).padding(horizontal = 8.dp, vertical = 10.dp)) {
                Text(rot.uppercase(), style = estiloCota(14f, 1.15f), color = c.apoio, maxLines = 1, softWrap = false)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(zeroLimpo(valor), style = Tipo.numero, fontSize = spAte(28f, 1.15f), lineHeight = spAte(32f, 1.15f), color = c.texto, maxLines = 1, softWrap = false)
                    if (i == 2 && verVersoes != null) Icon(Icones.Seta, contentDescription = null, tint = c.bronze, modifier = Modifier.size(20.dp))
                }
                if (sub.isNotEmpty()) Text(zeroLimpo(sub), style = Tipo.apoio, fontSize = spAte(15f, 1.3f), lineHeight = spAte(19f, 1.3f), color = c.apoio, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        // Três colunas só quando os rótulos ("ACORDES", "VERSÃO") cabem inteiros na coluna; senão (letra grande,
        // ou 320 dp com 130%) a ficha vira uma linha compacta.
        val medidor = rememberTextMeasurer()
        val estRot = estiloCota(14f, 1.15f)
        val folgaCol = with(LocalDensity.current) { 22.dp.toPx() }
        var larguraFicha by remember { mutableIntStateOf(0) }
        val colunasCabem = larguraFicha > 0 && remember(estRot, larguraFicha) {
            colunas.all { medidor.measure(it.first.uppercase(), estRot, maxLines = 1, softWrap = false).size.width + folgaCol <= larguraFicha / 3f }
        }
        Box(Modifier.fillMaxWidth().height(0.dp).onSizeChanged { larguraFicha = it.width })
        if (grande || !colunasCabem) {
            // Letra grande: a ficha vira uma linha compacta que quebra entre os itens ("TOM G · 3 ACORDES · VERSÃO 1/4 ›").
            // Antes eram três linhas altas e o "Tocar a cifra" ficava fora da primeira tela em celular baixo.
            FichaCompacta(colunas.map { it.first to it.second }, verVersoes)
        } else {
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                    .drawBehind { drawLine(c.filete, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = FILETE.toPx()) },
            ) {
                colunas.indices.forEach { i ->
                    celula(i, Modifier.weight(1f).fillMaxHeight())
                    if (i < 2) Box(Modifier.width(FILETE).fillMaxHeight().background(c.filete))
                }
            }
        }
    }
}

/** A versão "Simplificada" dos sites aparece como "Simplificada (fácil)": o nome do site e a palavra que a pessoa procura. */
private fun versaoFacil(v: Versao) = v.rotulo.contains("simplificada", ignoreCase = true)

private fun rotuloVersao(v: Versao) = Fontes.rotuloVisivel(v)

/**
 * A ficha técnica numa linha que quebra entre os itens (letra grande): rótulo em cota e valor em mono.
 * "VERSÃO 1/4 ›" é um botão (52 dp de altura) quando há outras versões.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FichaCompacta(itens: List<Pair<String, String>>, abrirVersoes: (() -> Unit)?) {
    val c = LocalCores.current
    val estiloRot = estiloCota(14f, 1.15f)
    val tam = spAte(24f, 1.15f)
    Column(Modifier.fillMaxWidth().fileteEmbaixo(c.filete, topo = true).padding(top = 6.dp, bottom = 2.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            itens.forEachIndexed { i, (rot, valor) ->
                val versao = i == itens.lastIndex && abrirVersoes != null
                val toque = if (versao) Modifier.toqueVivo().clickable(role = Role.Button, onClickLabel = "Escolher outra versão", onClick = abrirVersoes!!) else Modifier
                Row(
                    toque.heightIn(min = if (versao) ALVO_MIN else 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(rot.uppercase(), style = estiloRot, color = c.apoio, maxLines = 1, softWrap = false)
                    Spacer(Modifier.width(6.dp))
                    Text(zeroLimpo(valor), style = Tipo.numero, fontSize = tam, lineHeight = tam * 1.15f, color = c.texto, maxLines = 1, softWrap = false)
                    if (versao) Icon(Icones.Seta, contentDescription = null, tint = c.bronze, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun LinhaVersao(v: Versao, escolhida: Boolean, naoAbre: Boolean, onClick: () -> Unit) {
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
            val sub = if (naoAbre) "não abre agora" else v.detalhe
            if (sub.isNotBlank()) Text(sub, style = Tipo.apoio, color = c.apoio, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (escolhida) {
            Spacer(Modifier.width(8.dp))
            Icon(Icones.Check, contentDescription = null, tint = c.bronze, modifier = Modifier.size(26.dp))
        }
    }
}

/**
 * Os acordes da música desenhados como planta (pestana sólida, trastes de níquel, dedos de bronze) e,
 * embaixo, "Outras versões" com o aviso de versão fácil. Tocar num desenho mostra ele maior.
 */
@Composable
private fun ConteudoAcordes(
    cifra: CifraBaixada?, acordes: List<String>, ajustes: Ajustes, ordenadas: List<Versao>, escolhida: String,
    estado: Map<String, Boolean>, abrirVersoes: () -> Unit, escolherVersao: (String) -> Unit = {},
) {
    val c = LocalCores.current
    if (cifra == null) return
    var balao by remember(cifra.texto) { mutableStateOf<String?>(null) }
    EntradaSuave {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (acordes.isNotEmpty()) {
                Cota("Acordes desta música", Modifier.padding(top = 4.dp))
                FaixaAcordes(acordes, ajustes.instrumentoAcordes, ajustes.afinacaoIndiceDosAcordes, comTitulo = false, aoTocar = { balao = it })
                Text(
                    tituloFaixaAcordes(ajustes.instrumentoAcordes, ajustes.afinacaoIndiceDosAcordes) + ". Toque num acorde para ver maior.",
                    style = Tipo.apoio, color = c.apoio,
                )
            } else {
                Text("Esta versão não tem acordes reconhecidos.", style = Tipo.corpo, color = c.apoio)
            }
            // "Tem versão para cavaquinho": o arranjo do site para o instrumento dos desenhos, a um toque.
            val paraInstrumento = remember(ordenadas, ajustes.instrumentoAcordes, estado) {
                Fontes.versaoParaInstrumento(ordenadas, ajustes.instrumentoAcordes, estado)
            }
            val aviso = remember(ordenadas, ajustes.instrumentoAcordes, estado) {
                Fontes.avisoVersaoInstrumento(ordenadas, ajustes.instrumentoAcordes, estado)
            }
            if (paraInstrumento != null && aviso != null && paraInstrumento.url != escolhida) {
                Spacer(Modifier.height(4.dp))
                BotaoCartao(aviso, Modifier.fillMaxWidth(), fonte = 17, icone = Icones.Afinar, descricao = "$aviso. Abrir essa versão") {
                    escolherVersao(paraInstrumento.url)
                }
            }
            if (ordenadas.size > 1) {
                val outras = ordenadas.count { it.url != escolhida }
                val temFacil = ordenadas.any { it.url != escolhida && versaoFacil(it) && estado[it.url] != false }
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().toqueVivo().fileteEmbaixo(c.filete, topo = true)
                        .clickable(role = Role.Button, onClickLabel = "Escolher outra versão", onClick = abrirVersoes)
                        .heightIn(min = 76.dp).padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(zeroLimpo("Outras versões ($outras)"), style = Tipo.corpoForte, color = c.texto)
                        if (temFacil) {
                            Text(
                                buildAnnotatedString {
                                    append("Tem uma versão ")
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = c.texto)) { append("simplificada (fácil)") }
                                    append(", para quem está começando")
                                },
                                style = Tipo.apoio, color = c.apoio,
                            )
                        } else {
                            Text("Outros sites e outros arranjos", style = Tipo.apoio, color = c.apoio)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    // Com a letra grande fica só a seta: o "Ver" roubava a largura e o título quebrava em três linhas.
                    if (!letraGrande()) Text("Ver", style = Tipo.botao, color = c.bronze, maxLines = 1, softWrap = false)
                    Icon(Icones.Seta, contentDescription = null, tint = c.bronze, modifier = Modifier.size(if (letraGrande()) 30.dp else 22.dp))
                }
            }
        }
    }
    balao?.let { a -> BalaoAcorde(a, ajustes.instrumentoAcordes, ajustes.afinacaoIndiceDosAcordes) { balao = null } }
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
                CaixaAviso("Esta versão só tem acordes, sem a letra escrita. Escolha outra versão em Acordes, na linha Outras versões.")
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
            s == null -> CaixaAviso("Não achei informações sobre esta música. Em Ouvir, a música toca para escutar.")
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

/** Um jeito de ouvir a música sem sair da página: o player do YouTube e outras versões. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Ouvir(consulta: String, videoDaCifra: String = "", coberto: Boolean = false, tocarComCifra: () -> Unit) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val dono = LocalLifecycleOwner.current
    val escopo = rememberCoroutineScope()
    // Regras do YouTube: o player está numa página que rola; com menos da metade dele à vista ele pausa, e só
    // toca de novo num toque da pessoa (que antes traz o player para a tela).
    var visivel by remember { mutableFloatStateOf(0f) }
    val trazer = remember { BringIntoViewRequester() }
    // o ouvinte do player é criado uma vez: lê o "coberto" de agora por aqui
    val cobertoAgora by rememberUpdatedState(coberto)
    // Sem chave de propósito: o ouvinte do player (criado uma vez) lê e escreve estes mesmos estados.
    // Com remember(consulta), ao mudar o nome da música o ouvinte ficava preso aos estados antigos
    // e o "passar para a próxima gravação" deixava de funcionar. A troca de consulta zera tudo abaixo.
    var videos by remember { mutableStateOf<List<Video>?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    var atual by remember { mutableStateOf<Video?>(null) }
    var player by remember { mutableStateOf<YouTubePlayer?>(null) }
    var tocando by remember { mutableStateOf(false) }
    val falhos = remember { mutableStateListOf<String>() }
    val vista = remember { arrayOfNulls<YouTubePlayerView>(1) }
    /** Muda quando o WebView do player cai: a vista é trocada por uma nova (ver [tratarQuedaDoWebView]). */
    var vidaPlayer by remember { mutableIntStateOf(0) }
    var tentativa by remember { mutableIntStateOf(0) }
    /** Conta os toques em "Tocar o vídeo": cada um dá 10 s para o vídeo começar. */
    var pedidoTocar by remember { mutableIntStateOf(0) }

    /** Este vídeo não toca: passa para a próxima gravação da lista. */
    fun pularAtual() {
        tocando = false
        val v = atual ?: return
        if (v.id !in falhos) falhos += v.id
        // Muita música oficial não toca fora do YouTube: passa para a próxima versão.
        val prox = videos?.firstOrNull { it.id !in falhos }
        if (prox != null) {
            atual = prox
            // a próxima também ganha os 10 s para começar
            if (pedidoTocar > 0) pedidoTocar++
        } else {
            erro = "Nenhuma versão toca dentro do Orfeu. Use \"Abrir no app do YouTube\"."
        }
    }

    LaunchedEffect(consulta, videoDaCifra, tentativa) {
        erro = null
        videos = null
        atual = null
        falhos.clear()
        val achados = try {
            YouTube.buscar(consulta)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            null
        }
        // O vídeo que o próprio site da cifra indica vem primeiro: é a gravação certa da música.
        val lista = if (videoDaCifra.isBlank()) achados
        else listOf(achados?.firstOrNull { it.id == videoDaCifra } ?: Video(videoDaCifra, consulta, "Indicado pela cifra")) +
            achados.orEmpty().filter { it.id != videoDaCifra }
        when {
            lista == null -> erro = "Não consegui falar com o YouTube. Confira a internet."
            lista.isEmpty() -> erro = "Não achei a música no YouTube."
            else -> { videos = lista; atual = lista.first() }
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
    // Deixa o vídeo pronto, sem tocar sozinho: a pessoa toca quando quiser. Depois que ela pediu para tocar
    // (Tocar o vídeo, ou uma gravação da lista), a gravação seguinte já toca: antes ela só ficava pronta e o quadro
    // mostrava "Preparando o vídeo…" para sempre, esperando um toque que ninguém sabia que faltava.
    LaunchedEffect(atual, player) {
        val v = atual ?: return@LaunchedEffect
        val p = player ?: return@LaunchedEffect
        if (pedidoTocar > 0) p.loadVideo(v.id, 0f) else p.cueVideo(v.id, 0f)
    }
    // Saiu da tela rolando a página (ou um aviso cobriu o player): pausa.
    val podeTocar = playerPodeTocar(visivel) && !coberto
    LaunchedEffect(podeTocar) { if (!podeTocar && tocando) { player?.pause(); tocando = false } }
    /** Traz o player para a tela (se a página rolou) e só então [acao]: tocar, ou trocar de gravação (que toca). */
    fun naTela(acao: () -> Unit) {
        escopo.launch {
            if (!playerPodeTocar(visivel)) runCatching { trazer.bringIntoView() }
            acao()
        }
    }
    // Tocou "Tocar o vídeo" e em 10 s ele não começou (vídeo travado ou bloqueado sem erro): próxima gravação.
    LaunchedEffect(pedidoTocar) {
        if (pedidoTocar == 0) return@LaunchedEffect
        delay(10_000)
        if (!tocando && atual != null) pularAtual()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val semVideos = videos == null && erro != null
        if (semVideos) {
            // Não achou nada: no lugar de um player preto vazio, o aviso e o que dá para fazer.
            CaixaAviso(erro.orEmpty()) {
                BotaoOuro("Tentar de novo", Modifier.fillMaxWidth()) { tentativa++ }
                BotaoCartao("Procurar no app do YouTube", Modifier.fillMaxWidth(), fonte = 17) {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(consulta)}"))) }
                }
            }
            return@Column
        }
        // Regras do YouTube: no mínimo 200 × 200 dp (em 320 dp a página dá 288 de largura: 288 × 200, não 288 × 162),
        // nada do Orfeu por cima (sem borda nem canto cortado; o "Preparando" fica embaixo).
        Box(
            Modifier.fillMaxWidth().bringIntoViewRequester(trazer).tamanhoDoPlayer().background(c.ilha().boca)
                .vigiarVisibilidade { visivel = it },
        ) {
            // Sem gravação ainda, o quadro mostra o aviso no lugar do player (não por cima dele).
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
                        // na troca por um player novo, o novo pode já estar guardado
                        if (vista[0] === v) vista[0] = null
                        player = null
                        v.removeYouTubePlayerListener(ouvinte)
                        v.release()
                    },
                )
            }
        }
        // Embaixo do player, fora dele, até ele ficar pronto (ou o vídeo pedido começar); depois a linha fica vazia.
        val preparando = atual != null && atual?.id !in falhos && (player == null || (pedidoTocar > 0 && !tocando && podeTocar))
        LinhaDoPlayer(if (preparando) "Preparando o vídeo…" else null, listOf("Preparando o vídeo…"), Modifier.fillMaxWidth())
        atual?.let { v ->
            Text(zeroLimpo(v.titulo), style = Tipo.corpoForte, color = c.texto)
            val sub = juntarInfo(listOf(v.canal, v.duracao))
            if (sub.isNotEmpty()) Text(zeroLimpo(sub.uppercase()), style = Tipo.ficha, color = c.apoio)
        }
        erro?.let { CaixaAviso(it) }
        // Um embaixo do outro: lado a lado "Vídeo + cifra juntos" quebrava em três linhas.
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BotaoOuro(
                    if (tocando) "Pausar o vídeo" else "Tocar o vídeo", Modifier.fillMaxWidth(), 58.dp, 18, habilitado = player != null && atual != null,
                    icone = if (tocando) Icones.Pausar else Icones.Tocar, maxLinhas = 1,
                ) {
                    val p = player ?: return@BotaoOuro
                    if (tocando) {
                        p.pause()
                    } else {
                        naTela {
                            p.play()
                            pedidoTocar++
                        }
                    }
                }
            BotaoCartao("Vídeo com a cifra", Modifier.fillMaxWidth(), 58.dp, 17, icone = Icones.Video, maxLinhas = 1, onClick = { player?.pause(); tocarComCifra() })
        }
        BotaoCartao("Abrir no app do YouTube", Modifier.fillMaxWidth(), fonte = 17) {
            player?.pause()
            abrirNoYouTube(ctx, atual?.id, consulta)
        }
        val outras = videos.orEmpty().filter { it.id != atual?.id && it.id !in falhos }.take(5)
        if (outras.isNotEmpty()) {
            Cota("Outras gravações", Modifier.padding(top = 6.dp))
            outras.forEachIndexed { i, v ->
                EntradaSuave(atraso = i * PASSO_CASCATA) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = 64.dp).toqueVivo().fileteEmbaixo(c.filete)
                            .clickable(role = Role.Button, onClickLabel = "Tocar esta gravação") { naTela { atual = v; pedidoTocar++ } }.padding(vertical = 12.dp),
                    ) {
                        Text(zeroLimpo(v.titulo), style = Tipo.corpoForte, fontSize = 18.sp, color = c.texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val sub = juntarInfo(listOf(v.canal, if (v.aoVivo) "ao vivo" else v.duracao))
                        if (sub.isNotEmpty()) Text(zeroLimpo(sub), style = Tipo.apoio, color = c.apoio)
                    }
                }
            }
        }
        Text("A música toca pelo player oficial do YouTube.", style = Tipo.apoio, fontSize = 15.sp, color = c.apoio, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}
