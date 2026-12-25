package app.orfeu.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.orfeu.data.Ajustes
import app.orfeu.data.Musica
import app.orfeu.data.Repertorio
import app.orfeu.data.Tamanhos
import app.orfeu.data.Video
import app.orfeu.data.YouTube
import app.orfeu.music.Acordes
import app.orfeu.ui.components.BotaoCartao
import app.orfeu.ui.components.BotaoOuro
import app.orfeu.ui.components.Titulo
import app.orfeu.ui.components.Voltar
import app.orfeu.ui.theme.AtkinsonMono
import app.orfeu.ui.theme.Cinzel
import app.orfeu.ui.theme.LocalCores
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private class LeitorPdf(val renderer: PdfRenderer, val fd: ParcelFileDescriptor) {
    val trava = Mutex()
    fun fechar() { runCatching { renderer.close() }; runCatching { fd.close() } }
}

@Composable
fun PdfTela(musica: Musica?, ajustes: Ajustes, voltar: () -> Unit) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    var leitor by remember { mutableStateOf<LeitorPdf?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    var zoom by remember { mutableIntStateOf(0) }
    var rolar by remember { mutableStateOf(false) }
    val lista = rememberLazyListState()
    val uri = musica?.url
    DisposableEffect(uri) {
        if (uri != null) {
            runCatching {
                val fd = ctx.contentResolver.openFileDescriptor(Uri.parse(uri), "r") ?: error("sem arquivo")
                leitor = LeitorPdf(PdfRenderer(fd), fd)
            }.onFailure { erro = "Não consegui abrir este PDF. Ele pode ter sido apagado ou movido." }
        }
        onDispose { leitor?.fechar(); leitor = null }
    }
    LaunchedEffect(musica?.id) { musica?.let { Repertorio.marcarUltima(ctx, it) } }
    LaunchedEffect(rolar) {
        while (rolar) {
            delay(30)
            lista.scrollBy(0.6f * ajustes.velocidade)
            if (!lista.canScrollForward) rolar = false
        }
    }
    val escopo = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().background(c.barra).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Voltar(onClick = voltar)
            Text(musica?.titulo ?: "PDF", fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = c.texto)
            leitor?.let { Text("Página ${lista.firstVisibleItemIndex + 1} de ${it.renderer.pageCount}", fontSize = 18.sp, color = c.apoio) }
        }
        val l = leitor
        if (erro != null || l == null) {
            Text(erro ?: "Abrindo…", fontSize = 20.sp, color = c.texto, modifier = Modifier.padding(24.dp))
            return@Column
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val larguraPx = with(LocalDensity.current) { maxWidth.toPx() }.toInt()
            val escala = listOf(1f, 1.4f, 1.8f)[zoom]
            LazyColumn(state = lista, modifier = Modifier.fillMaxSize().clickable(enabled = rolar) { rolar = false }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(l.renderer.pageCount) { i ->
                    PaginaPdf(l, i, (larguraPx * escala).toInt())
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(c.barra).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotaoCartao("‹ Página", Modifier.weight(1f), fonte = 16) { escopo.launch { lista.animateScrollToItem((lista.firstVisibleItemIndex - 1).coerceAtLeast(0)) } }
            BotaoCartao("Página ›", Modifier.weight(1f), fonte = 16) { escopo.launch { lista.animateScrollToItem((lista.firstVisibleItemIndex + 1).coerceAtMost(l.renderer.pageCount - 1)) } }
            BotaoCartao(if (zoom < 2) "Ampliar +" else "Tamanho normal", Modifier.weight(1f), fonte = 15) { zoom = (zoom + 1) % 3 }
            BotaoOuro(if (rolar) "Parar" else "Rolar", Modifier.weight(1f), fonte = 16) { rolar = !rolar }
        }
    }
}

@Composable
private fun PaginaPdf(l: LeitorPdf, i: Int, largura: Int) {
    var bmp by remember(i, largura) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(i, largura) {
        bmp = withContext(Dispatchers.IO) {
            l.trava.withLock {
                runCatching {
                    l.renderer.openPage(i).use { p ->
                        val alt = (largura.toFloat() * p.height / p.width).toInt()
                        val b = Bitmap.createBitmap(largura, alt, Bitmap.Config.ARGB_8888)
                        b.eraseColor(AColor.WHITE)
                        p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        b
                    }
                }.getOrNull()
            }
        }
    }
    val b = bmp
    Box(Modifier.horizontalScroll(rememberScrollState())) {
        if (b != null) {
            val w = with(LocalDensity.current) { b.width.toDp() }
            Image(b.asImageBitmap(), contentDescription = "Página ${i + 1}", modifier = Modifier.width(w).aspectRatio(b.width.toFloat() / b.height), contentScale = ContentScale.FillWidth)
        } else {
            Box(Modifier.fillMaxWidth().height(400.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = LocalCores.current.ouro) }
        }
    }
}

@Composable
fun YouTubeTela(consulta: String, musica: Musica?, ajustes: Ajustes, voltar: () -> Unit) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val dono = LocalLifecycleOwner.current
    var q by remember { mutableStateOf(consulta) }
    var videos by remember { mutableStateOf<List<Video>>(emptyList()) }
    var atual by remember { mutableStateOf<Video?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    var buscando by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<YouTubePlayer?>(null) }
    var tocando by remember { mutableStateOf(false) }
    val escopo = rememberCoroutineScope()
    fun buscar() {
        if (q.isBlank()) return
        buscando = true; erro = null
        escopo.launch {
            val r = runCatching { YouTube.buscar(q) }
            buscando = false
            videos = r.getOrDefault(emptyList())
            if (videos.isEmpty()) erro = "Não achei vídeos agora. Dá para abrir a busca direto no app do YouTube."
            atual = videos.firstOrNull()
        }
    }
    LaunchedEffect(consulta) { if (consulta.isNotBlank()) buscar() }
    LaunchedEffect(atual, player) {
        val v = atual; val p = player
        if (v != null && p != null) { p.loadVideo(v.id, 0f); tocando = true }
    }
    val falar = lancadorVoz { q = it; buscar() }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Voltar(if (musica != null) "Voltar à cifra" else "Voltar", voltar)
            Titulo("Tocar junto")
            CampoBusca(q, { q = it }, { buscar() }, falar)
        }
        Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(16f / 9f).background(androidx.compose.ui.graphics.Color(0xFF05091A), RoundedCornerShape(16.dp)).border(1.dp, c.ouro.copy(alpha = 0.4f), RoundedCornerShape(16.dp))) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { contexto ->
                    YouTubePlayerView(contexto).apply {
                        enableAutomaticInitialization = false
                        dono.lifecycle.addObserver(this)
                        initialize(object : AbstractYouTubePlayerListener() {
                            override fun onReady(youTubePlayer: YouTubePlayer) { player = youTubePlayer }
                        }, IFramePlayerOptions.Builder().controls(1).build())
                    }
                },
            )
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            atual?.let { Text(it.titulo, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.texto) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotaoOuro(if (tocando) "Pausar" else "Tocar", Modifier.weight(1f), 60.dp, 21) {
                    player?.let { if (tocando) it.pause() else it.play(); tocando = !tocando }
                }
                BotaoCartao("Do começo", Modifier.weight(1f), 60.dp, 17) { player?.seekTo(0f); player?.play(); tocando = true }
            }
            when {
                buscando -> Text("Procurando vídeos…", fontSize = 18.sp, color = c.apoio)
                erro != null -> Text(erro!!, fontSize = 18.sp, color = c.texto)
            }
            BotaoCartao("Abrir no app do YouTube", Modifier.fillMaxWidth(), fonte = 17) {
                val u = atual?.let { "https://www.youtube.com/watch?v=${it.id}" } ?: "https://www.youtube.com/results?search_query=${android.net.Uri.encode(q)}"
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
            }
            if (musica != null && musica.texto.isNotEmpty()) {
                Text("A CIFRA", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
                val tam = Tamanhos.cifraSp[ajustes.fonte]
                Column(Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(16.dp)).padding(14.dp)) {
                    musica.texto.lines().forEach { linha ->
                        if (Acordes.linhaDeAcordes(linha)) Text(Acordes.transporLinha(linha, musica.transposicao), fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = tam.sp, color = c.acorde)
                        else Text(linha.ifEmpty { " " }, fontFamily = AtkinsonMono, fontSize = tam.sp, color = c.texto)
                    }
                }
            }
            if (videos.size > 1) {
                Text("OUTRAS VERSÕES", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
                videos.filter { it.id != atual?.id }.forEach { v ->
                    Column(
                        Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(16.dp)).border(1.dp, c.linha, RoundedCornerShape(16.dp))
                            .clickable(role = Role.Button) { atual = v }.padding(14.dp),
                    ) {
                        Text(v.titulo, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.texto)
                        if (v.canal.isNotEmpty()) Text(v.canal, fontSize = 16.sp, color = c.apoio)
                    }
                }
            }
            Text("Os vídeos tocam pelo player oficial do YouTube.", fontSize = 14.sp, color = c.apoio, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}
