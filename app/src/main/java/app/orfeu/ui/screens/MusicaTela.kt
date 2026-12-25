package app.orfeu.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import app.orfeu.ui.components.Violao3D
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
            b.versoes.forEach { v -> if (versoes.none { it.url.trimEnd('/') == v.url.trimEnd('/') }) versoes += v }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            falharam += alvo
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Voltar("Voltar à busca", r.voltar)
        // Cabeçalho: violão 3D girando devagar ao lado do nome.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Violao3D(100.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Titulo(nomeMusica)
                if (nomeArtista.isNotBlank()) Text(nomeArtista, fontSize = 20.sp, color = c.apoio, fontWeight = FontWeight.Bold)
                val info = listOfNotNull(
                    cifra?.tom?.takeIf { it.isNotBlank() }?.let { "Tom $it" },
                    if (versoes.size > 1) "${versoes.size} versões" else null,
                    versaoAtual?.let { Fontes.nome(it.fonte) },
                ).joinToString(" · ")
                if (info.isNotEmpty()) Text(info, fontSize = 16.sp, color = c.ouro, fontWeight = FontWeight.Bold)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotaoOuro("Tocar com a cifra", Modifier.weight(1.4f), habilitado = cifra != null, descricao = "Abrir a cifra em tela cheia, com rolagem automática") {
                val b = cifra ?: return@BotaoOuro
                r.abrirCifra(escolhida, guardada?.id)
                if (guardada == null) Repertorio.ultima.value = comoMusica(b)
            }
            BotaoCartao(if (guardada != null) "★ Salva" else "☆ Salvar", Modifier.weight(1f), habilitado = cifra != null,
                descricao = if (guardada != null) "Já está no repertório" else "Salvar no repertório") {
                val b = cifra ?: return@BotaoCartao
                if (guardada == null) escopo.launch { Repertorio.salvar(comoMusica(b)) }
            }
        }
        AbasMusica(aba) { aba = it }
        when (aba) {
            0 -> {
                if (versoes.size > 1) {
                    Text("VERSÕES", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro, modifier = Modifier.semantics { heading() })
                    Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        versoes.forEachIndexed { i, v ->
                            EntradaSuave(atraso = i * 50) {
                                CartaoVersao(v, v.url == escolhida, v.url in falharam) {
                                    automatico = false
                                    if (escolhida != v.url) escolhida = v.url else tentativa++
                                }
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
                    Repertorio.ultima.value = comoMusica(b)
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
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ABAS_MUSICA.forEachIndexed { i, nome ->
            val ativo = i == atual
            Box(
                Modifier.weight(1f).heightIn(min = 56.dp).toqueVivo()
                    .background(if (ativo) c.ouro else c.cartao, RoundedCornerShape(14.dp))
                    .border(2.dp, if (ativo) c.ouro else c.linha, RoundedCornerShape(14.dp))
                    .selectable(selected = ativo, role = Role.Tab) { escolher(i) }
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(nome, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (ativo) c.sobreOuro else c.texto, maxLines = 1)
            }
        }
    }
}

@Composable
private fun CartaoVersao(v: Versao, escolhida: Boolean, falhou: Boolean, onClick: () -> Unit) {
    val c = LocalCores.current
    Column(
        Modifier.width(196.dp).heightIn(min = 96.dp).toqueVivo()
            .background(c.cartao, RoundedCornerShape(16.dp))
            .border(if (escolhida) 3.dp else 2.dp, if (escolhida) c.ouro else c.linha, RoundedCornerShape(16.dp))
            .selectable(selected = escolhida, role = Role.Tab, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(Fontes.nome(v.fonte).uppercase(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = c.ouro, maxLines = 1)
        Text(v.rotulo, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val sub = if (falhou) "não abriu" else v.detalhe
        if (sub.isNotBlank()) Text(sub, fontSize = 15.sp, color = c.apoio, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ConteudoCifra(cifra: CifraBaixada?, erro: String?, ajustes: Ajustes, aoTentar: () -> Unit) {
    val c = LocalCores.current
    when {
        erro != null -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(erro, fontSize = 19.sp, color = c.texto)
            BotaoCartao("Tentar de novo", Modifier.fillMaxWidth(), onClick = aoTentar)
        }
        cifra == null -> Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CarregandoOrfeu("Buscando a cifra…") }
        else -> EntradaSuave {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val tomBase = cifra.tom.ifEmpty { Acordes.acordesDoTexto(cifra.texto, 0).firstOrNull().orEmpty() }
                val bemol = Acordes.bemolPara(tomBase, 0)
                val acordes = remember(cifra.texto) { Acordes.acordesDoTexto(cifra.texto, 0, bemol) }
                if (acordes.isNotEmpty()) {
                    Text("ACORDES DA MÚSICA", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
                    Text(acordes.joinToString("   "), fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = c.acorde, lineHeight = 28.sp)
                }
                Text("Tom, tamanho da letra e rolagem automática ficam em \"Tocar com a cifra\".", fontSize = 16.sp, color = c.apoio)
                CorpoCifra(cifra.texto, bemol, Tamanhos.cifraSp[ajustes.fonte.coerceIn(0, Tamanhos.cifraSp.size - 1)])
            }
        }
    }
}

/** A cifra desenhada pelo Orfeu (acordes em ouro, letra embaixo, linhas compridas quebradas juntas). */
@Composable
private fun CorpoCifra(texto: String, bemol: Boolean, tamSp: Int) {
    val c = LocalCores.current
    val densidade = LocalDensity.current
    val medidor = rememberTextMeasurer()
    val larguraLetra = remember(tamSp, medidor, densidade) {
        val estilo = TextStyle(fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = tamSp.sp)
        (medidor.measure(AnnotatedString("M".repeat(20)), estilo).size.width / 20f).coerceAtLeast(1f)
    }
    BoxWithConstraints(Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(16.dp)).padding(14.dp)) {
        val colunas = ((constraints.maxWidth / larguraLetra).toInt() - 1).coerceAtLeast(12)
        val blocos = remember(texto, bemol, colunas) { Cifra.agrupar(Cifra.montar(texto, 0, bemol, colunas)) }
        Column {
            blocos.forEach { bloco ->
                val l = bloco.first()
                when (l.tipo) {
                    TipoLinha.TAB -> Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        val t = (tamSp * 0.75f).coerceAtLeast(16f)
                        Text(bloco.joinToString("\n") { it.texto }, fontFamily = AtkinsonMono, fontSize = t.sp, lineHeight = (t * 1.2f).sp, color = c.texto, softWrap = false)
                    }
                    TipoLinha.ACORDES -> Text(l.texto, fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = tamSp.sp, lineHeight = (tamSp * 1.25f).sp, color = c.acorde)
                    TipoLinha.SECAO -> Text(l.texto, fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = tamSp.sp, lineHeight = (tamSp * 1.3f).sp, color = c.ouro)
                    TipoLinha.VAZIA -> Spacer(Modifier.height((tamSp * 0.8f).dp))
                    TipoLinha.LETRA -> Text(l.texto, fontFamily = AtkinsonMono, fontSize = tamSp.sp, lineHeight = (tamSp * 1.3f).sp, color = c.texto)
                }
            }
        }
    }
}

@Composable
private fun ConteudoLetra(cifra: CifraBaixada?, erro: String?) {
    val c = LocalCores.current
    when {
        erro != null -> Text(erro, fontSize = 19.sp, color = c.texto)
        cifra == null -> Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CarregandoOrfeu("Buscando a letra…") }
        else -> {
            val linhas = remember(cifra.texto) { Cifra.letra(cifra.texto) }
            if (linhas.none { it.tipo == TipoLinha.LETRA }) {
                Text("Esta versão só tem acordes, sem a letra escrita. Escolha outra versão na aba Cifra.", fontSize = 19.sp, color = c.texto)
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
            Text("COMPOSIÇÃO", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
            Text(composicao, fontSize = 20.sp, color = c.texto)
        }
        val s = sobre
        when {
            carregando -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CarregandoOrfeu("Procurando a história da música…") }
            s == null -> Text(
                "Não achei informações sobre esta música. A aba Ouvir tem a música para escutar.",
                fontSize = 19.sp, color = c.texto,
            )
            else -> EntradaSuave {
                Column(
                    Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(16.dp)).border(BorderStroke(2.dp, c.linha), RoundedCornerShape(16.dp)).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(if (s.doArtista) "SOBRE ${artista.uppercase()}" else "SOBRE A MÚSICA", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
                    Text(s.titulo, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = c.texto)
                    if (s.descricao.isNotBlank()) Text(s.descricao.replaceFirstChar { it.uppercase() }, fontSize = 17.sp, color = c.apoio)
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

    LaunchedEffect(consulta) {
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
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color(0xFF05091A), RoundedCornerShape(16.dp)).border(2.dp, c.ouro.copy(alpha = 0.6f), RoundedCornerShape(16.dp))) {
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
        }
        atual?.let { v ->
            Text(v.titulo, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.texto)
            val sub = listOf(v.canal, v.duracao).filter { it.isNotEmpty() }.joinToString(" · ")
            if (sub.isNotEmpty()) Text(sub, fontSize = 16.sp, color = c.apoio)
        }
        erro?.let { Text(it, fontSize = 18.sp, color = c.texto) }
        if (videos == null && erro == null) CarregandoOrfeu("Procurando a música…", compacto = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotaoOuro(if (tocando) "Pausar" else "Tocar", Modifier.weight(1f), 60.dp, 21, habilitado = player != null && atual != null) {
                val p = player ?: return@BotaoOuro
                if (tocando) p.pause() else p.play()
            }
            BotaoCartao("Tocar junto com a cifra", Modifier.weight(1.3f), 60.dp, 16, onClick = { player?.pause(); tocarComCifra() })
        }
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
                        val sub = listOf(v.canal, if (v.aoVivo) "ao vivo" else v.duracao).filter { it.isNotEmpty() }.joinToString(" · ")
                        if (sub.isNotEmpty()) Text(sub, fontSize = 16.sp, color = c.apoio)
                    }
                }
            }
        }
        Text("A música toca pelo player oficial do YouTube.", fontSize = 15.sp, color = c.apoio, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}
