package app.orfeu.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import app.orfeu.ui.components.spAte
import app.orfeu.ui.components.letraGrande
import app.orfeu.ui.components.juntarInfo
import app.orfeu.ui.components.FichasAcordes
import app.orfeu.ui.components.CifraDesenhada
import app.orfeu.ui.components.AvisoPlayer
import app.orfeu.ui.components.CaixaAviso
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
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
import app.orfeu.ui.components.Titulo
import app.orfeu.ui.components.SimboloOrfeu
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
    var escolhida by rememberSaveable(url) { mutableStateOf(url) }
    var aba by rememberSaveable(url) { mutableIntStateOf(0) }
    var cifra by remember(url) { mutableStateOf<CifraBaixada?>(null) }
    var erro by remember(url) { mutableStateOf<String?>(null) }
    var tentativa by remember { mutableIntStateOf(0) }
    // Enquanto a pessoa não escolheu nada, uma versão que não abre passa sozinha para a próxima.
    var automatico by remember(url) { mutableStateOf(true) }
    val falharam = remember(url) { mutableStateListOf<String>() }
    val salvas by Repertorio.lista.collectAsState()

    LaunchedEffect(escolhida, tentativa) {
        cifra = null
        erro = null
        val alvo = escolhida
        try {
            val b = Fontes.baixar(alvo)
            cifra = b
            // Abriu agora (num "Tentar de novo"): tira o "não abriu" do cartão dela.
            falharam.remove(alvo)
            b.versoes.forEach { v -> if (versoes.none { it.url.trimEnd('/') == v.url.trimEnd('/') }) versoes += v }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (alvo !in falharam) falharam += alvo
            val proxima = versoes.firstOrNull { it.url !in falharam }
            if (automatico && proxima != null) {
                escolhida = proxima.url
            } else {
                erro = Fontes.mensagemDeErro(e)
            }
        }
    }

    val nomeMusica = cifra?.titulo?.takeIf { it.isNotBlank() && it != "Cifra" } ?: inicial.titulo
    val nomeArtista = cifra?.artista?.ifBlank { null } ?: inicial.artista
    val versaoAtual = versoes.firstOrNull { it.url == escolhida }
    val guardada = salvas.firstOrNull { it.url == escolhida }

    fun comoMusica(b: CifraBaixada) = guardada ?: Musica(
        titulo = nomeMusica, artista = nomeArtista, fonte = b.fonte, url = escolhida, tom = b.tom, texto = b.texto,
    )

    val grande = letraGrande()
    val margem = 18.dp
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = margem, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Voltar("Voltar à busca", r.voltar)
        // Cabeçalho: símbolo do Orfeu (parado) ao lado do nome. Com a letra grande o símbolo sai e o nome usa a largura toda.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (!grande) SimboloOrfeu(76.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Titulo(nomeMusica)
                if (nomeArtista.isNotBlank()) Text(nomeArtista, fontSize = 20.sp, lineHeight = 25.sp, color = c.apoio, fontWeight = FontWeight.Bold)
                // Cada parte inteira numa linha ("4 versões" não quebra entre o número e a palavra).
                val info = juntarInfo(
                    listOfNotNull(
                        cifra?.tom?.takeIf { it.isNotBlank() }?.let { "Tom $it" },
                        if (versoes.size > 1) "${versoes.size} versões" else null,
                        versaoAtual?.let { Fontes.nome(it.fonte) },
                    ),
                )
                if (info.isNotEmpty()) Text(info, fontSize = 16.sp, lineHeight = 21.sp, color = c.ouro, fontWeight = FontWeight.Bold)
            }
        }
        // Sem cifra aberta (todas as versões falharam) os dois botões não fazem nada: saem da tela
        // em vez de ficarem apagados (pareciam quebrados).
        if (cifra != null || erro == null) {
            ParDeBotoes(
                {
                    BotaoOuro("Tocar com a cifra", it, habilitado = cifra != null, descricao = "Abrir a cifra em tela cheia, com rolagem automática") {
                        val b = cifra ?: return@BotaoOuro
                        if (guardada == null) Repertorio.ultima.value = comoMusica(b)
                        r.abrirCifra(escolhida, guardada?.id)
                    }
                },
                {
                    BotaoCartao(
                        if (guardada != null) "★ Salva" else "☆ Salvar", it, habilitado = cifra != null,
                        descricao = if (guardada != null) "Já está no repertório" else "Salvar no repertório",
                    ) {
                        val b = cifra ?: return@BotaoCartao
                        if (guardada == null) escopo.launch { Repertorio.salvar(comoMusica(b)) }
                    }
                },
                pesos = 1.4f to 1f,
            )
        }
        AbasMusica(aba) { aba = it }
        when (aba) {
            0 -> {
                if (versoes.size > 1) {
                    Text("VERSÕES", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro, modifier = Modifier.semantics { heading() })
                    val escolher: (Versao) -> Unit = { v ->
                        automatico = false
                        if (escolhida != v.url) escolhida = v.url else tentativa++
                    }
                    if (grande) {
                        // Letra grande: uma versão embaixo da outra, cada uma com a largura toda.
                        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            versoes.forEachIndexed { i, v ->
                                EntradaSuave(atraso = i * 50) { CartaoVersao(v, v.url == escolhida, v.url in falharam, Modifier.fillMaxWidth()) { escolher(v) } }
                            }
                        }
                    } else {
                        // A faixa vai até a borda da tela (antes o cartão era cortado reto na margem)
                        // e o próximo cartão aparece pela metade, mostrando que dá para arrastar.
                        Row(
                            Modifier.sangrar(margem).horizontalScroll(rememberScrollState()).padding(horizontal = margem).selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            versoes.forEachIndexed { i, v ->
                                EntradaSuave(atraso = i * 50) { CartaoVersao(v, v.url == escolhida, v.url in falharam, Modifier.width(210.dp)) { escolher(v) } }
                            }
                        }
                    }
                }
                ConteudoCifra(cifra, erro, ajustes, aoTentar = { automatico = false; tentativa++ })
            }
            1 -> ConteudoLetra(cifra, erro)
            2 -> Ouvir(if (nomeArtista.isNotBlank()) "$nomeMusica $nomeArtista" else nomeMusica) {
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
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AbasMusica(atual: Int, escolher: (Int) -> Unit) {
    val c = LocalCores.current
    val medidor = rememberTextMeasurer()
    val tam = 17.sp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Mede a maior palavra: se as 4 abas não cabem numa linha, viram 2 linhas de 2 (antes ficava "Ouvi", "Sobr").
        val maior = remember(medidor, tam, LocalDensity.current) {
            ABAS_MUSICA.maxOf { medidor.measure(AnnotatedString(it), TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = tam)).size.width }
        }
        val folga = with(LocalDensity.current) { 16.dp.roundToPx() }
        val porLinha = if ((constraints.maxWidth - 3 * 6 * LocalDensity.current.density) / 4 >= maior + folga) 4 else 2
        Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ABAS_MUSICA.indices.chunked(porLinha).forEach { linha ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    linha.forEach { i ->
                        val ativo = i == atual
                        Box(
                            Modifier.weight(1f).heightIn(min = 56.dp).toqueVivo()
                                .background(if (ativo) c.ouro else c.cartao, RoundedCornerShape(14.dp))
                                .border(2.dp, if (ativo) c.ouro else c.linha, RoundedCornerShape(14.dp))
                                .selectable(selected = ativo, role = Role.Tab) { escolher(i) }
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(ABAS_MUSICA[i], fontSize = tam, fontWeight = FontWeight.Bold, color = if (ativo) c.sobreOuro else c.texto, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

/** Deixa o conteúdo passar por cima da margem lateral da tela (para faixas que rolam de lado). */
private fun Modifier.sangrar(margem: Dp): Modifier = layout { medida, limites ->
    val m = margem.roundToPx()
    val p = medida.measure(limites.copy(minWidth = 0, maxWidth = if (limites.hasBoundedWidth) limites.maxWidth + 2 * m else limites.maxWidth))
    layout(p.width - 2 * m, p.height) { p.place(-m, 0) }
}

@Composable
private fun CartaoVersao(v: Versao, escolhida: Boolean, falhou: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalCores.current
    Column(
        modifier.heightIn(min = 96.dp).toqueVivo()
            .background(c.cartao, RoundedCornerShape(16.dp))
            .border(if (escolhida) 3.dp else 2.dp, if (escolhida) c.ouro else c.linha, RoundedCornerShape(16.dp))
            .selectable(selected = escolhida, role = Role.Tab, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Fontes.nome(v.fonte).uppercase(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = c.ouro, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (escolhida) Text("  ✓", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro, maxLines = 1)
        }
        Text(v.rotulo, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = c.texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val sub = if (falhou) "Não abriu agora" else v.detalhe
        if (sub.isNotBlank()) Text(sub, fontSize = 15.sp, lineHeight = 20.sp, color = if (falhou) c.agudo else c.apoio, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ConteudoCifra(cifra: CifraBaixada?, erro: String?, ajustes: Ajustes, aoTentar: () -> Unit) {
    val c = LocalCores.current
    when {
        erro != null -> CaixaAviso(erro) { BotaoOuro("Tentar de novo", Modifier.fillMaxWidth(), onClick = aoTentar) }
        cifra == null -> Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CarregandoOrfeu("Buscando a cifra…") }
        else -> EntradaSuave {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val tomBase = cifra.tom.ifEmpty { Acordes.acordesDoTexto(cifra.texto, 0).firstOrNull().orEmpty() }
                val bemol = Acordes.bemolPara(tomBase, 0)
                val acordes = remember(cifra.texto) { Acordes.acordesDoTexto(cifra.texto, 0, bemol) }
                if (acordes.isNotEmpty()) {
                    Text("ACORDES DA MÚSICA", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
                    FichasAcordes(acordes)
                }
                Text("Tom, tamanho da letra e rolagem automática ficam em \"Tocar com a cifra\".", fontSize = 16.sp, lineHeight = 22.sp, color = c.apoio)
                CifraDesenhada(cifra.texto, 0, bemol, Tamanhos.cifraSp[ajustes.fonte.coerceIn(0, Tamanhos.cifraSp.size - 1)])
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
                    Column(Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(16.dp)).padding(18.dp)) {
                        linhas.forEach { l ->
                            when (l.tipo) {
                                TipoLinha.SECAO -> Text(l.texto.uppercase(), fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = c.ouro, modifier = Modifier.padding(bottom = 2.dp))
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
                    Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(16.dp)).border(BorderStroke(2.dp, c.linha), RoundedCornerShape(16.dp)).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // "SOBRE QUEM CANTA" + o nome embaixo (antes o nome aparecia duas vezes seguidas).
                    Text(if (s.doArtista) "SOBRE QUEM CANTA" else "SOBRE A MÚSICA", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
                    Text(s.titulo, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = spAte(22f, 1.5f), lineHeight = spAte(27f, 1.5f), color = c.texto)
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
private fun Ouvir(consulta: String, tocarComCifra: () -> Unit) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val dono = LocalLifecycleOwner.current
    var videos by remember(consulta) { mutableStateOf<List<Video>?>(null) }
    var erro by remember(consulta) { mutableStateOf<String?>(null) }
    var atual by remember(consulta) { mutableStateOf<Video?>(null) }
    var player by remember { mutableStateOf<YouTubePlayer?>(null) }
    var tocando by remember { mutableStateOf(false) }
    val falhos = remember(consulta) { mutableStateListOf<String>() }
    val vista = remember { arrayOfNulls<YouTubePlayerView>(1) }
    var tentativa by remember { mutableIntStateOf(0) }

    LaunchedEffect(consulta, tentativa) {
        erro = null
        val achados = try {
            YouTube.buscar(consulta)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        when {
            achados == null -> erro = "Não consegui falar com o YouTube. Confira a internet."
            achados.isEmpty() -> erro = "Não achei a música no YouTube."
            else -> { videos = achados; atual = achados.first() }
        }
    }
    val ouvinte = remember {
        object : AbstractYouTubePlayerListener() {
            override fun onReady(youTubePlayer: YouTubePlayer) { player = youTubePlayer }
            override fun onStateChange(youTubePlayer: YouTubePlayer, state: PlayerConstants.PlayerState) {
                tocando = state == PlayerConstants.PlayerState.PLAYING || state == PlayerConstants.PlayerState.BUFFERING
            }
            override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) {
                tocando = false
                val v = atual ?: return
                if (v.id !in falhos) falhos += v.id
                // Muita música oficial não toca fora do YouTube: passa para a próxima versão.
                val prox = videos?.firstOrNull { it.id !in falhos }
                if (prox != null) atual = prox else erro = "Nenhuma versão toca dentro do Orfeu. Use \"Abrir no app do YouTube\"."
            }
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
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp)).background(Color(0xFF05091A)).border(2.dp, c.ouro.copy(alpha = 0.6f), RoundedCornerShape(16.dp))) {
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
            if (atual == null) AvisoPlayer("Procurando a música…", Modifier.fillMaxSize())
        }
        atual?.let { v ->
            Text(v.titulo, fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, color = c.texto)
            val sub = juntarInfo(listOf(v.canal, v.duracao))
            if (sub.isNotEmpty()) Text(sub, fontSize = 16.sp, color = c.apoio)
        }
        erro?.let { CaixaAviso(it) }
        ParDeBotoes(
            {
                BotaoOuro(if (tocando) "Pausar" else "Tocar", it, 60.dp, 21, habilitado = player != null && atual != null) {
                    val p = player ?: return@BotaoOuro
                    if (tocando) p.pause() else p.play()
                }
            },
            { BotaoCartao("Tocar junto com a cifra", it, 60.dp, 16, onClick = { player?.pause(); tocarComCifra() }) },
        )
        BotaoCartao("Abrir no app do YouTube", Modifier.fillMaxWidth(), fonte = 17) {
            player?.pause()
            val u = atual?.let { "https://www.youtube.com/watch?v=${it.id}" } ?: "https://www.youtube.com/results?search_query=${Uri.encode(consulta)}"
            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
        }
        val outras = videos.orEmpty().filter { it.id != atual?.id && it.id !in falhos }.take(5)
        if (outras.isNotEmpty()) {
            Text("OUTRAS GRAVAÇÕES", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
            outras.forEachIndexed { i, v ->
                EntradaSuave(atraso = i * 60) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).toqueVivo().background(c.cartao, RoundedCornerShape(16.dp)).border(2.dp, c.linha, RoundedCornerShape(16.dp))
                            .clickable(role = Role.Button, onClickLabel = "Tocar esta gravação") { atual = v }.padding(14.dp),
                    ) {
                        Text(v.titulo, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val sub = juntarInfo(listOf(v.canal, if (v.aoVivo) "ao vivo" else v.duracao))
                        if (sub.isNotEmpty()) Text(sub, fontSize = 16.sp, color = c.apoio)
                    }
                }
            }
        }
        Text("A música toca pelo player oficial do YouTube.", fontSize = 15.sp, color = c.apoio, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}
