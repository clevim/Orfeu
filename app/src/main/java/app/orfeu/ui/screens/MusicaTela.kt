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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import app.orfeu.ui.theme.Cinzel
import app.orfeu.ui.theme.LocalCores
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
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

private val ABAS_MUSICA = listOf("Cifra", "Letra", "Ouvir", "Sobre")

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
    val versoes = remember(url) { mutableStateListOf<Versao>().apply { addAll(inicial.versoes) } }
    // Começa pela versão tocada na busca; se já se sabe que ela não abre, pela primeira que abre.
    val primeira = remember(url) {
        val est = Fontes.acessivel.value
        if (est[url] == false) Fontes.ordenarVersoes(inicial.versoes, est).firstOrNull { est[it.url] != false }?.url ?: url else url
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
            b.versoes.forEach { v -> if (versoes.none { it.url.trimEnd('/') == v.url.trimEnd('/') }) versoes += v }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Cabeçalho: "← Voltar" e "Início" em cima; o nome com a estrela ao lado e "Artista · Tom G (Sol)" embaixo.
        BarraVoltarInicio(r.voltar, r.inicio)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                TituloMusica(nomeMusica)
                val info = juntarInfo(listOfNotNull(nomeArtista.ifBlank { null }, cifra?.tom?.takeIf { it.isNotBlank() }?.let { rotuloTom(it) }))
                if (info.isNotEmpty()) Text(zeroLimpo(info), fontSize = spAte(16f, 1.3f), lineHeight = spAte(20f, 1.3f), color = c.apoio, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            // A estrela só com a cifra aberta (sem ela não havia o que salvar e o botão parecia quebrado).
            if (cifra != null) {
                Spacer(Modifier.width(8.dp))
                BotaoIcone(
                    if (guardada != null) Icones.EstrelaCheia else Icones.Estrela,
                    if (guardada != null) "No repertório. Tocar para remover" else "Salvar no repertório",
                    contorno = true,
                ) {
                    val b = cifra ?: return@BotaoIcone
                    if (guardada == null) escopo.launch { Repertorio.salvar(comoMusica(b)) } else perguntarRemover = true
                }
            }
        }
        AbasMusica(aba) { aba = it }
        Crossfade(aba, animationSpec = tween(if (anima) 150 else 0), label = "abaMusica") { atual ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (atual) {
                    0 -> {
                        if (versoes.size > 1) {
                            SeletorVersao(
                                versaoAtual, ordenadas.indexOfFirst { it.url == escolhida } + 1, ordenadas.size,
                                temFacil = ordenadas.any { versaoFacil(it) && estadoVersoes[it.url] != false },
                            ) { verVersoes = true }
                        }
                        ConteudoCifra(
                            cifra, erro, ajustes, umaVersao = versoes.size <= 1,
                            aoTentar = { automatico = false; tentativa++ }, abrir = abrirParaTocar,
                        )
                    }
                    1 -> ConteudoLetra(cifra, erro)
                    2 -> Ouvir(if (nomeArtista.isNotBlank()) "$nomeMusica $nomeArtista" else nomeMusica, cifra?.youtubeId.orEmpty()) {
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
        ModalBottomSheet(onDismissRequest = { verVersoes = false }, sheetState = estadoPainel, containerColor = c.barra, contentColor = c.texto) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    zeroLimpo("Versões (${ordenadas.size})"), fontWeight = FontWeight.Bold, fontSize = spAte(22f, 1.4f), lineHeight = spAte(27f, 1.4f),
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
 * Seletor segmentado fino: Cifra / Letra / Ouvir / Sobre. A aba escolhida tem borda de ouro e texto em ouro
 * (o ouro sólido fica só para a ação principal); a moldura desliza de uma aba para a outra em 220 ms.
 */
@Composable
private fun AbasMusica(atual: Int, escolher: (Int) -> Unit) {
    val c = LocalCores.current
    val anima = animacoesLigadas()
    // Até 115%: com a letra no dobro, "Ouvir" e "Sobre" não cabiam em quatro partes de 320 dp.
    val tam = spAte(17f, 1.15f)
    BoxWithConstraints(
        Modifier.fillMaxWidth().heightIn(min = ALVO_MIN).clip(RoundedCornerShape(RAIO_BOTAO)).background(c.cartao)
            .border(BORDA, c.linha, RoundedCornerShape(RAIO_BOTAO)).padding(3.dp),
    ) {
        val largura = maxWidth / ABAS_MUSICA.size
        val x by animateDpAsState(largura * atual, tween(if (anima) 220 else 0), label = "indicadorAba")
        Box(
            Modifier.matchParentSize().padding(end = maxWidth - largura).offset(x = x)
                .border(BORDA_SELECAO, c.ouro, RoundedCornerShape(RAIO_BOTAO - 3.dp)),
        )
        Row(Modifier.fillMaxWidth().selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            ABAS_MUSICA.forEachIndexed { i, nome ->
                val ativo = i == atual
                Box(
                    Modifier.weight(1f).heightIn(min = 46.dp).clip(RoundedCornerShape(RAIO_BOTAO - 3.dp))
                        .selectable(selected = ativo, role = Role.Tab) { escolher(i) }.padding(horizontal = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(nome, fontSize = tam, fontWeight = FontWeight.Bold, color = if (ativo) c.ouro else c.texto, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** A versão "Simplificada" dos sites aparece como "Versão fácil" (a palavra que a pessoa procura). */
private fun versaoFacil(v: Versao) = v.rotulo.contains("simplificada", ignoreCase = true)

private fun rotuloVersao(v: Versao) = if (versaoFacil(v)) "Versão fácil" else v.rotulo

/** Uma linha só com a versão aberta; tocar abre a lista com todas. */
@Composable
private fun SeletorVersao(v: Versao?, posicao: Int, total: Int, temFacil: Boolean, abrir: () -> Unit) {
    val c = LocalCores.current
    val chipFacil = temFacil && (v == null || !versaoFacil(v))
    Row(
        Modifier.fillMaxWidth().heightIn(min = ALVO_MIN).toqueVivo().clip(RoundedCornerShape(RAIO_BOTAO))
            .border(BORDA, c.linha, RoundedCornerShape(RAIO_BOTAO))
            .clickable(role = Role.Button, onClickLabel = "Escolher outra versão", onClick = abrir)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                zeroLimpo(if (posicao > 0) "Versão $posicao de $total" else "$total versões"), fontSize = spAte(14f, 1.3f), lineHeight = spAte(17f, 1.3f),
                color = c.apoio, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (v != null) {
                Text(
                    if (versaoFacil(v)) "Versão fácil · ${Fontes.nome(v.fonte)}" else "${Fontes.nome(v.fonte)} · ${v.rotulo}",
                    fontSize = spAte(17f, 1.3f), lineHeight = spAte(21f, 1.3f), fontWeight = FontWeight.Bold,
                    color = if (versaoFacil(v)) c.ouro else c.texto, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            // Há uma versão fácil e não é esta: um chip na própria linha, embaixo do nome
            // (antes era uma frase a mais; ao lado do nome, ele virava "Cifra Clu…" com a letra maior).
            if (chipFacil) ChipFacil(Modifier.padding(top = 4.dp))
        }
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = c.ouro, modifier = Modifier.size(28.dp))
    }
}

/** Chip "Versão fácil": há uma versão para iniciantes (tocar na linha abre a lista). */
@Composable
private fun ChipFacil(modifier: Modifier = Modifier) {
    val c = LocalCores.current
    Text(
        "Versão fácil", fontSize = spAte(14f, 1.2f), lineHeight = spAte(17f, 1.2f), fontWeight = FontWeight.Bold, color = c.ouro, maxLines = 1, softWrap = false,
        modifier = modifier.border(BORDA, c.ouro, RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun LinhaVersao(v: Versao, escolhida: Boolean, naoAbre: Boolean, onClick: () -> Unit) {
    val c = LocalCores.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).toqueVivo().clip(RoundedCornerShape(RAIO_BOTAO))
            .background(if (escolhida) c.cartao else Color.Transparent)
            .border(if (escolhida) BORDA_SELECAO else BORDA, if (escolhida) c.ouro else c.linha, RoundedCornerShape(RAIO_BOTAO))
            .selectable(selected = escolhida, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).alpha(if (naoAbre) 0.55f else 1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(Fontes.nome(v.fonte).uppercase(), fontSize = spAte(13f, 1.4f), fontWeight = FontWeight.Bold, color = c.ouro, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(rotuloVersao(v), fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = if (versaoFacil(v)) c.ouro else c.texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val sub = if (naoAbre) "não abre agora" else v.detalhe
            if (sub.isNotBlank()) Text(sub, fontSize = 15.sp, lineHeight = 20.sp, color = c.apoio, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (escolhida) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Filled.Check, contentDescription = null, tint = c.ouro, modifier = Modifier.size(26.dp))
        }
    }
}

/** Quantas linhas da cifra a página mostra antes do "Tocar esta cifra" (menos com a letra grande). */
private const val LINHAS_PREVIA = 8
private const val LINHAS_PREVIA_GRANDE = 6

@Composable
private fun ConteudoCifra(cifra: CifraBaixada?, erro: String?, ajustes: Ajustes, umaVersao: Boolean, aoTentar: () -> Unit, abrir: () -> Unit) {
    val c = LocalCores.current
    when {
        erro != null -> CaixaAviso(erro) {
            BotaoOuro(if (umaVersao) "Procurar de novo" else "Tentar de novo", Modifier.fillMaxWidth(), icone = Icones.Recomecar, maxLinhas = 1, onClick = aoTentar)
        }
        cifra == null -> Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CarregandoOrfeu("Buscando a cifra…") }
        else -> EntradaSuave {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val tomBase = cifra.tom.ifEmpty { Acordes.acordesDoTexto(cifra.texto, 0).firstOrNull().orEmpty() }
                val bemol = Acordes.bemolPara(tomBase, 0)
                val acordes = remember(cifra.texto) { Acordes.acordesDoTexto(cifra.texto, 0, bemol) }
                var balao by remember(cifra.texto) { mutableStateOf<String?>(null) }
                if (acordes.isNotEmpty()) {
                    // Uma linha discreta; tocar mostra todos os acordes (e cada ficha mostra o desenho).
                    var acordesAbertos by remember(cifra.texto) { mutableStateOf(false) }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = ALVO_MIN).clip(RoundedCornerShape(RAIO_BOTAO))
                            .clickable(role = Role.Button, onClickLabel = if (acordesAbertos) "Esconder os acordes" else "Ver todos os acordes") { acordesAbertos = !acordesAbertos }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Acordes", fontSize = spAte(15f, 1.3f), fontWeight = FontWeight.Bold, color = c.apoio, maxLines = 1, softWrap = false)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (acordesAbertos) "" else acordes.joinToString("  "),
                            fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold,
                            fontSize = spAte(17f, 1.3f), color = c.acorde,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        )
                        Icon(
                            if (acordesAbertos) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = null, tint = c.ouro, modifier = Modifier.size(28.dp),
                        )
                    }
                    AnimatedVisibility(acordesAbertos) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FichasAcordes(acordes) { balao = it }
                            Text("Toque num acorde para ver o desenho.", fontSize = spAte(15f, 1.3f), lineHeight = spAte(19f, 1.3f), color = c.apoio, modifier = Modifier.padding(bottom = 6.dp))
                        }
                    }
                }
                // Prévia: as primeiras linhas, apagando embaixo; tocar nela também abre a cifra para tocar.
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.linha))
                val tamSp = Tamanhos.cifraSp[ajustes.fonte.coerceIn(0, Tamanhos.cifraSp.size - 1)]
                val tam = spCifra(tamSp)
                val linhas = if (letraGrande()) LINHAS_PREVIA_GRANDE else LINHAS_PREVIA
                val alturaPrevia = with(LocalDensity.current) { (tam * 1.7f * linhas).toDp() }
                Box(
                    Modifier.fillMaxWidth().heightIn(max = alturaPrevia).clipToBounds()
                        .clickable(role = Role.Button, onClickLabel = "Tocar esta cifra", onClick = abrir),
                ) {
                    CifraSemCaixa(cifra.texto, 0, bemol, tamSp, Modifier.padding(top = 4.dp))
                    Box(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(alturaPrevia / 3)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, c.fundo))),
                    )
                }
                BotaoOuro(
                    "Tocar esta cifra", Modifier.fillMaxWidth(), altura = 58.dp, fonte = 19, icone = Icones.Cifra, maxLinhas = 1,
                    descricao = "Tocar esta cifra: tela cheia, com rolagem automática", onClick = abrir,
                )
                balao?.let { a -> BalaoAcorde(a, ajustes.instrumentoAcordes, ajustes.afinacaoViola) { balao = null } }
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
                CaixaAviso("Esta versão só tem acordes, sem a letra escrita. Escolha outra versão na aba Cifra.")
            } else {
                EntradaSuave {
                    Column(Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(RAIO_CARTAO)).padding(18.dp)) {
                        linhas.forEach { l ->
                            when (l.tipo) {
                                TipoLinha.SECAO -> Text(l.texto, fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = c.apoio, modifier = Modifier.padding(top = 4.dp, bottom = 2.dp).semantics { heading() })
                                TipoLinha.VAZIA -> Spacer(Modifier.height(16.dp))
                                else -> Text(l.texto, fontFamily = Atkinson, fontSize = 22.sp, lineHeight = 32.sp, color = c.texto)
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
        } catch (e: Exception) {
            null
        }
        carregando = false
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (composicao.isNotBlank()) {
            // O site manda "Composição de Fulano": o título já diz "Composição", então mostra só os nomes.
            val nomes = composicao.replace(Regex("^\\s*composi[çc][ãa]o\\s*(de|:)?\\s*", RegexOption.IGNORE_CASE), "").ifBlank { composicao }
            Text("COMPOSIÇÃO", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
            Text(nomes, fontSize = 20.sp, lineHeight = 27.sp, color = c.texto)
        }
        val s = sobre
        when {
            carregando -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CarregandoOrfeu("Procurando a história da música…") }
            s == null -> CaixaAviso("Não achei informações sobre esta música. A aba Ouvir tem a música para escutar.")
            else -> EntradaSuave {
                Column(
                    Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(RAIO_CARTAO)).border(BorderStroke(BORDA, c.linha), RoundedCornerShape(RAIO_CARTAO)).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // "SOBRE QUEM CANTA" + o nome embaixo (antes o nome aparecia duas vezes seguidas).
                    Text(if (s.doArtista) "SOBRE QUEM CANTA" else "SOBRE A MÚSICA", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
                    Text(zeroLimpo(s.titulo), fontWeight = FontWeight.Bold, fontSize = spAte(22f, 1.5f), lineHeight = spAte(27f, 1.5f), color = c.texto)
                    if (s.descricao.isNotBlank()) Text(s.descricao.replaceFirstChar { it.uppercase() }, fontSize = 17.sp, lineHeight = 23.sp, color = c.apoio)
                    Text(s.texto, fontSize = 20.sp, lineHeight = 30.sp, color = c.texto)
                    if (s.doArtista) Text("Não achei um texto só sobre esta música; este é sobre quem canta.", fontSize = 16.sp, color = c.apoio)
                    Text("Texto da Wikipédia", fontSize = 15.sp, color = c.apoio)
                    if (s.url.startsWith("https://pt.m.wikipedia.org/") || s.url.startsWith("https://pt.wikipedia.org/")) {
                        BotaoCartao("Ler mais na Wikipédia", Modifier.fillMaxWidth(), fonte = 17) { abrir(s.url) }
                    }
                }
            }
        }
    }
}

/** Um jeito de ouvir a música sem sair da página: o player do YouTube e outras versões. */
@Composable
private fun Ouvir(consulta: String, videoDaCifra: String = "", tocarComCifra: () -> Unit) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val dono = LocalLifecycleOwner.current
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
        if (prox != null) atual = prox else erro = "Nenhuma versão toca dentro do Orfeu. Use \"Abrir no app do YouTube\"."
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
        } catch (e: Exception) {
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
                tocando = state == PlayerConstants.PlayerState.PLAYING || state == PlayerConstants.PlayerState.BUFFERING
            }
            // Qualquer erro (inclusive o do HTML5) passa para a próxima gravação.
            override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) = pularAtual()
        }
    }
    DisposableEffect(dono) {
        val obs = LifecycleEventObserver { origem, evento ->
            if (evento == Lifecycle.Event.ON_RESUME || evento == Lifecycle.Event.ON_STOP) vista[0]?.onStateChanged(origem, evento)
        }
        dono.lifecycle.addObserver(obs)
        onDispose { dono.lifecycle.removeObserver(obs) }
    }
    // Deixa o vídeo pronto, sem tocar sozinho: a pessoa toca quando quiser.
    LaunchedEffect(atual, player) {
        val v = atual ?: return@LaunchedEffect
        player?.cueVideo(v.id, 0f)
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
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(RAIO_CARTAO)).background(Color(0xFF05091A)).border(BORDA, c.linha, RoundedCornerShape(RAIO_CARTAO))) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { contexto -> YouTubePlayerView(contexto).also { v -> v.addYouTubePlayerListener(ouvinte); vista[0] = v } },
                onRelease = { v ->
                    vista[0] = null
                    player = null
                    v.removeYouTubePlayerListener(ouvinte)
                    v.release()
                },
            )
            if (atual == null) {
                AvisoPlayer("Procurando a música…", Modifier.fillMaxSize())
            } else if (player == null || (pedidoTocar > 0 && !tocando)) {
                // Dentro do quadro até o player ficar pronto (ou o vídeo pedido começar): antes era um quadro preto.
                Box(Modifier.fillMaxSize().background(Color(0xFF05091A)), contentAlignment = Alignment.Center) {
                    CarregandoOrfeu("Preparando o vídeo…", compacto = true, corTexto = Color(0xFFDCE2F2))
                }
            }
        }
        atual?.let { v ->
            Text(zeroLimpo(v.titulo), fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, color = c.texto)
            val sub = juntarInfo(listOf(v.canal, v.duracao))
            if (sub.isNotEmpty()) Text(zeroLimpo(sub), fontSize = 16.sp, color = c.apoio)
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
                        p.play()
                        pedidoTocar++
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
            Text("OUTRAS GRAVAÇÕES", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
            outras.forEachIndexed { i, v ->
                EntradaSuave(atraso = i * PASSO_CASCATA) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).toqueVivo().clip(RoundedCornerShape(RAIO_CARTAO)).background(c.cartao).border(BORDA, c.linha, RoundedCornerShape(RAIO_CARTAO))
                            .clickable(role = Role.Button, onClickLabel = "Tocar esta gravação") { atual = v }.padding(14.dp),
                    ) {
                        Text(zeroLimpo(v.titulo), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val sub = juntarInfo(listOf(v.canal, if (v.aoVivo) "ao vivo" else v.duracao))
                        if (sub.isNotEmpty()) Text(zeroLimpo(sub), fontSize = 16.sp, color = c.apoio)
                    }
                }
            }
        }
        Text("A música toca pelo player oficial do YouTube.", fontSize = 15.sp, color = c.apoio, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}
