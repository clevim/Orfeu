package app.orfeu.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import app.orfeu.ui.components.spAte
import app.orfeu.ui.components.juntarInfo
import app.orfeu.ui.components.CifraDesenhada
import app.orfeu.ui.components.AvisoPlayer
import app.orfeu.ui.components.CaixaAviso
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.orfeu.data.Ajustes
import app.orfeu.data.Musica
import app.orfeu.data.Repertorio
import app.orfeu.data.Tamanhos
import app.orfeu.data.Video
import app.orfeu.data.YouTube
import app.orfeu.music.Acordes
import app.orfeu.ui.components.ALVO_MIN
import app.orfeu.ui.components.BotaoCartao
import app.orfeu.ui.components.CarregandoOrfeu
import app.orfeu.ui.components.EntradaSuave
import app.orfeu.ui.components.BotaoOuro
import app.orfeu.ui.components.Titulo
import app.orfeu.ui.components.Voltar
import app.orfeu.ui.components.toqueVivo
import app.orfeu.ui.theme.AtkinsonMono
import app.orfeu.ui.theme.Cinzel
import app.orfeu.ui.theme.LocalCores
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

// ---------------------------------------------------------------------------------------------
// Tela acesa
// ---------------------------------------------------------------------------------------------

/** Quantas telas pediram para manter a tela acesa agora (só a thread principal mexe nisto). */
private var pedidosTelaAcesa = 0

/**
 * Não deixa a tela apagar enquanto esta tela estiver aberta (lendo cifra ou tocando junto).
 * Conta os pedidos: se uma tela entra antes da outra sair, a tela continua acesa.
 */
@Composable
fun ManterTelaAcesa() {
    val vista = LocalView.current
    DisposableEffect(vista) {
        pedidosTelaAcesa++
        vista.keepScreenOn = true
        onDispose {
            pedidosTelaAcesa = (pedidosTelaAcesa - 1).coerceAtLeast(0)
            if (pedidosTelaAcesa == 0) vista.keepScreenOn = false
        }
    }
}

// ---------------------------------------------------------------------------------------------
// PDF
// ---------------------------------------------------------------------------------------------

private const val VEL_MIN = 1
private const val VEL_MAX = 6
private val ESCALAS = listOf(1f, 1.4f, 1.8f)

/** Proporção de uma folha A4 em pé (largura / altura), usada até a página ser aberta. */
private const val A4 = 0.7071f

private class ErroPdf(mensagem: String) : Exception(mensagem)

/**
 * Guarda o PdfRenderer aberto. O PdfRenderer só aceita uma página aberta por vez e não pode ser
 * usado por duas threads juntas, então tudo passa pela [trava]. Fechar também passa por ela, para
 * nunca fechar no meio de uma página sendo desenhada.
 */
private class LeitorPdf(private val fd: ParcelFileDescriptor, private val renderer: PdfRenderer) {
    val paginas: Int = renderer.pageCount

    /** largura / altura de cada página, guardada na primeira vez que ela é desenhada (0 = ainda não sei) */
    val proporcao = FloatArray(paginas)

    private val trava = Any()

    @Volatile
    private var fechado = false

    /**
     * Desenha a página [i] com [larguraAlvo] pixels de largura, sem passar de [maxPixels]
     * (com zoom, uma página pode virar um bitmap enorme e estourar a memória).
     * Devolve null se o leitor já foi fechado.
     */
    fun desenhar(i: Int, larguraAlvo: Int, maxPixels: Long): Bitmap? {
        synchronized(trava) {
            if (fechado) return null
            val p = renderer.openPage(i)
            try {
                val prop = p.width.coerceAtLeast(1).toFloat() / p.height.coerceAtLeast(1)
                proporcao[i] = prop
                var w = larguraAlvo.coerceAtLeast(1)
                var h = (w / prop).toInt().coerceAtLeast(1)
                val total = w.toLong() * h
                if (total > maxPixels) {
                    val f = sqrt(maxPixels.toDouble() / total)
                    w = (w * f).toInt().coerceAtLeast(1)
                    h = (h * f).toInt().coerceAtLeast(1)
                }
                val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                b.eraseColor(AColor.WHITE)
                // Sem matriz, o PdfRenderer estica a página para caber no bitmap inteiro.
                p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                return b
            } finally {
                p.close()
            }
        }
    }

    /** Fecha fora da thread principal: espera a página que estiver sendo desenhada terminar. */
    fun fechar() {
        fechado = true
        Thread {
            synchronized(trava) {
                runCatching { renderer.close() }
                runCatching { fd.close() }
            }
        }.start()
    }
}

/** Abre o PDF (chamar fora da thread principal). Erros viram [ErroPdf] com uma mensagem clara. */
private fun abrirPdf(ctx: Context, uri: String?): LeitorPdf {
    if (uri.isNullOrBlank()) throw ErroPdf("Não achei o arquivo deste PDF. Escolha o arquivo de novo na tela inicial.")
    val fd = try {
        ctx.contentResolver.openFileDescriptor(Uri.parse(uri), "r")
    } catch (e: Exception) {
        // FileNotFoundException (apagado/movido) ou SecurityException (o celular tirou a permissão)
        null
    } ?: throw ErroPdf("Não achei este PDF. Ele pode ter sido apagado ou movido. Escolha o arquivo de novo na tela inicial.")
    val renderer = try {
        PdfRenderer(fd)
    } catch (e: SecurityException) {
        runCatching { fd.close() }
        throw ErroPdf("Este PDF está protegido por senha. O Orfeu ainda não abre PDF com senha.")
    } catch (e: Exception) {
        runCatching { fd.close() }
        throw ErroPdf("Não consegui ler este PDF. O arquivo pode estar danificado ou ainda estar só na nuvem.")
    }
    if (renderer.pageCount <= 0) {
        runCatching { renderer.close() }
        runCatching { fd.close() }
        throw ErroPdf("Este PDF não tem nenhuma página.")
    }
    return LeitorPdf(fd, renderer)
}

private fun velocidadeInicial(musica: Musica?, ajustes: Ajustes): Int =
    (musica?.velocidade?.takeIf { it > 0 } ?: ajustes.velocidade).coerceIn(VEL_MIN, VEL_MAX)

@Composable
fun PdfTela(musica: Musica?, ajustes: Ajustes, voltar: () -> Unit) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val densidade = LocalDensity.current
    val uri = musica?.url
    var leitor by remember { mutableStateOf<LeitorPdf?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    var zoom by remember { mutableIntStateOf(0) }
    var rolar by remember { mutableStateOf(false) }
    var vel by remember(musica?.id, ajustes.velocidade) { mutableIntStateOf(velocidadeInicial(musica, ajustes)) }
    val lista = rememberLazyListState()
    val horizontal = rememberScrollState()
    val escopo = rememberCoroutineScope()
    ManterTelaAcesa()

    // Abre fora da thread principal e fecha sozinho ao sair da tela (ou se o arquivo mudar).
    LaunchedEffect(uri) {
        erro = null
        var aberto: LeitorPdf? = null
        try {
            aberto = withContext(Dispatchers.IO + NonCancellable) { abrirPdf(ctx, uri) }
            leitor = aberto
            awaitCancellation()
        } catch (e: ErroPdf) {
            erro = e.message
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            erro = "Não consegui abrir este PDF."
        } finally {
            leitor = null
            aberto?.fechar()
        }
    }
    LaunchedEffect(musica?.id) { musica?.let { Repertorio.marcarUltima(ctx, it) } }

    // Rolagem automática: anda por tempo (não por quadro), então a velocidade é a mesma em todo celular.
    LaunchedEffect(rolar, vel) {
        if (!rolar) return@LaunchedEffect
        val pxPorSegundo = with(densidade) { (6.5f * vel).dp.toPx() }
        var antes = withFrameNanos { it }
        while (isActive) {
            val agora = withFrameNanos { it }
            val segundos = ((agora - antes) / 1_000_000_000f).coerceAtMost(0.1f)
            antes = agora
            try {
                lista.scrollBy(pxPorSegundo * segundos)
            } catch (e: CancellationException) {
                if (!isActive) throw e
                // A pessoa arrastou a página com o dedo (ou trocou de página): pausa a rolagem.
                rolar = false
                break
            }
            if (!lista.canScrollForward) {
                rolar = false
                break
            }
        }
    }

    // Página que está no meio da tela (no fim do arquivo, a última).
    val paginaAtual by remember {
        derivedStateOf {
            val info = lista.layoutInfo
            val vis = info.visibleItemsInfo
            when {
                vis.isEmpty() -> lista.firstVisibleItemIndex
                !lista.canScrollForward -> vis.last().index
                else -> {
                    val centro = (info.viewportStartOffset + info.viewportEndOffset) / 2
                    (vis.firstOrNull { it.offset <= centro && it.offset + it.size >= centro } ?: vis.first()).index
                }
            }
        }
    }

    fun mudarVelocidade(d: Int) {
        vel = (vel + d).coerceIn(VEL_MIN, VEL_MAX)
        val nova = vel
        // Se a música está no repertório, guarda a velocidade só para ela.
        val id = musica?.id ?: return
        val salva = Repertorio.lista.value.firstOrNull { it.id == id } ?: return
        escopo.launch { Repertorio.salvar(salva.copy(velocidade = nova)) }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().background(c.barra).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Voltar(onClick = voltar)
            Text(musica?.titulo ?: "PDF", fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = spAte(22f, 1.4f), lineHeight = spAte(27f, 1.4f), color = c.texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
            leitor?.let { Text("Página ${paginaAtual + 1} de ${it.paginas}", fontSize = 18.sp, color = c.apoio) }
        }
        val l = leitor
        if (l == null) {
            Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val e = erro
                if (e != null) {
                    Text(e, fontSize = 20.sp, color = c.texto)
                    BotaoOuro("Voltar", Modifier.fillMaxWidth(), onClick = voltar)
                } else {
                    CarregandoOrfeu("Abrindo o PDF…", compacto = true)
                }
            }
            return@Column
        }
        val maxPixels = remember { (Runtime.getRuntime().maxMemory() / 10 / 4).coerceIn(2_000_000L, 8_000_000L) }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val larguraPagina = maxWidth * ESCALAS[zoom]
            val larguraPx = with(densidade) { larguraPagina.roundToPx() }
            // Uma rolagem de lado só para o documento inteiro (com zoom, todas as páginas andam juntas).
            // Tocar na página enquanto rola pausa a rolagem. Sem clickable: ele juntava todas as
            // páginas num botão só para o leitor de tela, mesmo com a rolagem parada.
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(rolar) { if (rolar) detectTapGestures(onTap = { rolar = false }) }
                    .semantics {
                        if (rolar) {
                            onClick(label = "Parar a rolagem") {
                                rolar = false
                                true
                            }
                        }
                    }
                    .horizontalScroll(horizontal),
            ) {
                LazyColumn(
                    state = lista,
                    modifier = Modifier.width(larguraPagina).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(l.paginas, key = { it }) { i ->
                        PaginaPdf(l, i, larguraPagina, larguraPx, maxPixels)
                    }
                }
            }
        }
        if (rolar) {
            Row(
                Modifier.fillMaxWidth().background(c.barra).padding(start = 10.dp, end = 10.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BotaoCartao("Mais devagar", Modifier.weight(1f), 52.dp, 15, habilitado = vel > VEL_MIN) { mudarVelocidade(-1) }
                Text("Velocidade $vel", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.texto, textAlign = TextAlign.Center)
                BotaoCartao("Mais rápido", Modifier.weight(1f), 52.dp, 15, habilitado = vel < VEL_MAX) { mudarVelocidade(+1) }
            }
        }
        // Duas linhas de dois botões: quatro numa linha só quebravam as palavras a 360 dp.
        Column(Modifier.fillMaxWidth().background(c.barra).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotaoCartao("‹ Página anterior", Modifier.weight(1f), fonte = 16, habilitado = paginaAtual > 0, descricao = "Página anterior") {
                    escopo.launch { lista.animateScrollToItem((paginaAtual - 1).coerceAtLeast(0)) }
                }
                BotaoCartao("Próxima página ›", Modifier.weight(1f), fonte = 16, habilitado = paginaAtual < l.paginas - 1, descricao = "Próxima página") {
                    escopo.launch { lista.animateScrollToItem((paginaAtual + 1).coerceAtMost(l.paginas - 1)) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotaoCartao(
                    if (zoom < ESCALAS.size - 1) "Ampliar +" else "Tamanho normal", Modifier.weight(1f), fonte = 16,
                    descricao = if (zoom < ESCALAS.size - 1) "Ampliar a página" else "Voltar ao tamanho normal",
                ) {
                    zoom = (zoom + 1) % ESCALAS.size
                }
                BotaoOuro(
                    if (rolar) "Parar" else "Rolar", Modifier.weight(1f), fonte = 16,
                    descricao = if (rolar) "Parar a rolagem" else "Rolar a página sozinha",
                ) { rolar = !rolar }
            }
        }
    }
}

@Composable
private fun PaginaPdf(l: LeitorPdf, i: Int, largura: Dp, larguraPx: Int, maxPixels: Long) {
    val c = LocalCores.current
    var bmp by remember(l, i) { mutableStateOf<Bitmap?>(null) }
    var falhou by remember(l, i) { mutableStateOf(false) }
    LaunchedEffect(l, i, larguraPx) {
        // Ao ampliar, a imagem antiga continua na tela até a nova ficar pronta.
        val r = withContext(Dispatchers.IO) { runCatching { l.desenhar(i, larguraPx, maxPixels) } }
        r.onSuccess { novo -> if (novo != null) { bmp = novo; falhou = false } }
            .onFailure { if (bmp == null) falhou = true }
    }
    val prop = l.proporcao[i].takeIf { it > 0f } ?: A4
    val tamanho = Modifier.width(largura).aspectRatio(prop)
    val b = bmp
    when {
        b != null -> {
            val imagem = remember(b) { b.asImageBitmap() }
            Image(imagem, contentDescription = "Página ${i + 1}", modifier = tamanho, contentScale = ContentScale.FillBounds)
        }
        falhou -> Box(tamanho.background(c.cartao), contentAlignment = Alignment.Center) {
            Text("Não consegui mostrar a página ${i + 1}.", fontSize = 18.sp, color = c.texto, textAlign = TextAlign.Center, modifier = Modifier.padding(16.dp))
        }
        else -> Box(tamanho.background(c.cartao), contentAlignment = Alignment.Center) {
            CarregandoOrfeu("Abrindo a página ${i + 1}…", compacto = true)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// YouTube
// ---------------------------------------------------------------------------------------------

/** Guarda a vista do player fora do estado do Compose (não precisa redesenhar quando muda). */
private class CaixaPlayer {
    var vista: YouTubePlayerView? = null
}

@Composable
fun YouTubeTela(consulta: String, musica: Musica?, ajustes: Ajustes, voltar: () -> Unit) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val dono = LocalLifecycleOwner.current
    val ultima by Repertorio.ultima.collectAsState()
    // A última cifra aberta traz a transposição que a pessoa estava usando, mesmo sem salvar.
    val cifra = ultima?.takeIf { musica != null && it.id == musica.id } ?: musica
    var q by remember { mutableStateOf(consulta) }
    var videos by remember { mutableStateOf<List<Video>>(emptyList()) }
    var atual by remember { mutableStateOf<Video?>(null) }
    var carga by remember { mutableIntStateOf(0) }
    val falhos = remember { mutableStateListOf<String>() }
    var erro by remember { mutableStateOf<String?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var buscando by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<YouTubePlayer?>(null) }
    var tocando by remember { mutableStateOf(false) }
    var busca by remember { mutableStateOf<Job?>(null) }
    val caixa = remember { CaixaPlayer() }
    val escopo = rememberCoroutineScope()
    ManterTelaAcesa()

    fun tocar(v: Video) {
        atual = v
        carga++
        erro = null
    }

    fun buscar() {
        val termo = q.trim()
        if (termo.isEmpty()) return
        busca?.cancel()
        buscando = true
        erro = null
        aviso = null
        busca = escopo.launch {
            val r = try {
                Result.success(YouTube.buscar(termo))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            buscando = false
            val achados = r.getOrNull()
            when {
                achados == null -> erro = "Não consegui falar com o YouTube. Confira a internet e tente buscar de novo."
                achados.isEmpty() -> erro = "Não achei vídeos para essa busca. Tente outras palavras ou abra a busca no app do YouTube."
                else -> {
                    falhos.clear()
                    videos = achados
                    tocar(achados.first())
                }
            }
        }
    }

    // Um ouvinte só, para a vida inteira da tela.
    val ouvinte = remember {
        object : AbstractYouTubePlayerListener() {
            override fun onReady(youTubePlayer: YouTubePlayer) {
                player = youTubePlayer
            }

            override fun onStateChange(youTubePlayer: YouTubePlayer, state: PlayerConstants.PlayerState) {
                when (state) {
                    PlayerConstants.PlayerState.PLAYING -> tocando = true
                    PlayerConstants.PlayerState.PAUSED,
                    PlayerConstants.PlayerState.ENDED,
                    PlayerConstants.PlayerState.UNSTARTED,
                    PlayerConstants.PlayerState.VIDEO_CUED -> tocando = false
                    else -> Unit
                }
            }

            override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) {
                tocando = false
                val v = atual ?: return
                // Qualquer erro do player passa para a próxima versão. Os erros novos do YouTube
                // (152, 153: "Este vídeo não está disponível" dentro de apps) chegam como UNKNOWN e antes
                // paravam no primeiro vídeo com a mensagem de "Confira a internet".
                val rede = error == PlayerConstants.PlayerError.HTML_5_PLAYER
                if (!rede) {
                    // Muita música oficial não deixa tocar fora do YouTube: passa para a próxima versão.
                    if (v.id !in falhos) falhos.add(v.id)
                    val proximo = videos.firstOrNull { it.id !in falhos }
                    if (proximo != null) {
                        aviso = "Esse vídeo não pode tocar dentro do Orfeu. Passei para outra versão."
                        tocar(proximo)
                    } else {
                        erro = "Nenhuma dessas versões toca dentro do Orfeu. Toque em \"Abrir no app do YouTube\"."
                    }
                } else {
                    erro = "Não consegui tocar este vídeo. Confira a internet ou escolha outra versão abaixo."
                }
            }
        }
    }

    // O player pausa quando o app sai da frente e volta a poder tocar quando o app volta.
    // O ON_DESTROY não é repassado: quem libera o player é o onRelease, uma vez só
    // (liberar duas vezes derruba o app).
    DisposableEffect(dono) {
        val obs = LifecycleEventObserver { origem, evento ->
            if (evento == Lifecycle.Event.ON_RESUME || evento == Lifecycle.Event.ON_STOP) {
                caixa.vista?.onStateChanged(origem, evento)
            }
        }
        dono.lifecycle.addObserver(obs)
        onDispose { dono.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(consulta) { if (consulta.isNotBlank()) buscar() }
    LaunchedEffect(atual, carga, player) {
        val v = atual ?: return@LaunchedEffect
        val p = player ?: return@LaunchedEffect
        p.loadVideo(v.id, 0f)
    }
    val falar = lancadorVoz { q = it; buscar() }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Voltar(if (musica != null) "Voltar à cifra" else "Voltar", voltar)
            Titulo("Tocar junto")
            CampoBusca(q, { q = it }, { buscar() }, falar)
        }
        Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(16f / 9f).background(Color(0xFF05091A), RoundedCornerShape(16.dp)).border(1.dp, c.ouro.copy(alpha = 0.4f), RoundedCornerShape(16.dp))) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                // A vista criada por código já se inicia sozinha (com os controles do YouTube);
                // chamar initialize() de novo registrava o observador de rede duas vezes.
                factory = { contexto ->
                    YouTubePlayerView(contexto).also { v ->
                        v.addYouTubePlayerListener(ouvinte)
                        caixa.vista = v
                    }
                },
                onRelease = { v ->
                    caixa.vista = null
                    player = null
                    v.removeYouTubePlayerListener(ouvinte)
                    v.release()
                },
            )
            if (atual == null) {
                AvisoPlayer(
                    when {
                        buscando -> "Procurando vídeos…"
                        erro != null -> "Nenhum vídeo para mostrar"
                        else -> "Escreva ou fale o nome da música acima"
                    },
                    Modifier.fillMaxSize(),
                )
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            atual?.let { v ->
                Text(v.titulo, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.texto)
                val sub = listOf(v.canal, v.duracao).filter { it.isNotEmpty() }.joinToString(" · ")
                if (sub.isNotEmpty()) Text(sub, fontSize = 16.sp, color = c.apoio)
            }
            // Sem vídeo escolhido os dois botões não fazem nada: ficam apagados (antes pareciam ligados).
            val pronto = player != null && atual != null
            ParDeBotoes(
                {
                    BotaoOuro(if (tocando) "Pausar" else "Tocar", it, 60.dp, 21, habilitado = pronto, descricao = if (tocando) "Pausar o vídeo" else "Tocar o vídeo") {
                        val p = player
                        if (p != null && atual != null) {
                            if (tocando) p.pause() else p.play()
                            tocando = !tocando
                        }
                    }
                },
                {
                    BotaoCartao("Do começo", it, 60.dp, 17, habilitado = pronto) {
                        val p = player
                        if (p != null && atual != null) {
                            p.seekTo(0f)
                            p.play()
                            tocando = true
                        }
                    }
                },
            )
            when {
                buscando -> CarregandoOrfeu("Procurando vídeos…", compacto = true)
                atual != null && player == null -> CarregandoOrfeu("Preparando o vídeo…", compacto = true)
            }
            aviso?.let { Text(it, fontSize = 18.sp, lineHeight = 24.sp, color = c.apoio) }
            erro?.let { CaixaAviso(it) }
            BotaoCartao("Abrir no app do YouTube", Modifier.fillMaxWidth(), fonte = 17) {
                player?.pause()
                val u = atual?.let { "https://www.youtube.com/watch?v=${it.id}" }
                    ?: "https://www.youtube.com/results?search_query=${Uri.encode(q)}"
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
            }
            if (cifra != null && cifra.texto.isNotEmpty()) {
                val t = cifra.transposicao
                val tomAtual = if (cifra.tom.isNotEmpty()) Acordes.transpor(cifra.tom, t) else ""
                Text(if (tomAtual.isNotEmpty()) "A CIFRA · TOM $tomAtual" else "A CIFRA", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
                val tam = Tamanhos.cifraSp[ajustes.fonte.coerceIn(0, Tamanhos.cifraSp.size - 1)]
                val tomBase = cifra.tom.ifEmpty { Acordes.acordesDoTexto(cifra.texto, 0).firstOrNull().orEmpty() }
                // O mesmo motor da página da música: antes cada linha quebrava sozinha e o acorde
                // descia separado da sílaba dele ("E/" numa linha, "G#" na outra).
                CifraDesenhada(cifra.texto, t, Acordes.bemolPara(tomBase, t), tam)
            }
            val outras = videos.filter { it.id != atual?.id && it.id !in falhos }
            if (outras.isNotEmpty()) {
                Text("OUTRAS VERSÕES", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
                outras.forEachIndexed { i, v ->
                    key(v.id) {
                        EntradaSuave(atraso = i * 60) {
                            Column(
                                Modifier.fillMaxWidth().toqueVivo().background(c.cartao, RoundedCornerShape(16.dp)).border(2.dp, c.linha, RoundedCornerShape(16.dp))
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(role = Role.Button, onClickLabel = "Tocar esta versão") { aviso = null; tocar(v) }
                                    .heightIn(min = ALVO_MIN).padding(14.dp),
                            ) {
                                Text(v.titulo, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = c.texto)
                                val sub = juntarInfo(listOf(v.canal, if (v.aoVivo) "ao vivo" else v.duracao))
                                if (sub.isNotEmpty()) Text(sub, fontSize = 16.sp, color = c.apoio)
                            }
                        }
                    }
                }
            }
            Text("Os vídeos tocam pelo player oficial do YouTube.", fontSize = 14.sp, color = c.apoio, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}
