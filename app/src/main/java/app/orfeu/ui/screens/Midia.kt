package app.orfeu.ui.screens

import androidx.compose.ui.text.TextStyle

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.OpenableColumns
import java.io.File
import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import app.orfeu.ui.components.spAte
import app.orfeu.ui.components.juntarInfo
import app.orfeu.ui.components.CifraDesenhada
import app.orfeu.ui.components.AvisoPlayer
import app.orfeu.ui.components.CaixaAviso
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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import app.orfeu.ui.components.AcordeTocado
import app.orfeu.ui.components.BalaoDoAcorde
import app.orfeu.ui.components.MapaDeAcordes
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.layout.onPlaced
import app.orfeu.data.indiceAfinacao
import app.orfeu.tuner.instrumentoValido
import androidx.compose.runtime.rememberUpdatedState
import app.orfeu.ui.components.BotaoCartao
import app.orfeu.ui.components.CarregandoOrfeu
import app.orfeu.ui.components.EntradaSuave
import app.orfeu.ui.components.BotaoOuro
import app.orfeu.ui.components.TituloTela
import app.orfeu.ui.components.TituloMusica
import app.orfeu.ui.components.PASSO_CASCATA
import app.orfeu.ui.components.animacoesLigadas
import app.orfeu.ui.components.rotuloTom
import app.orfeu.ui.components.textoVelocidade
import app.orfeu.ui.components.zeroLimpo
import app.orfeu.ui.theme.BORDA
import app.orfeu.ui.theme.RAIO_CARTAO
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import app.orfeu.ui.components.Ajustador
import app.orfeu.ui.components.BarraVoltarInicio
import app.orfeu.ui.components.CifraSemCaixa
import app.orfeu.ui.components.Icones
import app.orfeu.ui.components.RolarSozinho
import app.orfeu.ui.components.letraGrande
import app.orfeu.ui.components.linhasPorMinuto
import app.orfeu.ui.components.spCifra
import app.orfeu.ui.components.toqueVivo
import app.orfeu.ui.theme.AtkinsonMono
import app.orfeu.ui.theme.*
import app.orfeu.ui.components.*
import app.orfeu.music.Capotraste
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.mutableFloatStateOf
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.sqrt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import app.orfeu.data.CifraDoPdf
import app.orfeu.data.FONTE_PDF_CIFRA
import app.orfeu.data.LeitorCifrasPdf
import app.orfeu.data.PdfsDecididos
import app.orfeu.ui.components.DialogoCifrasDoPdf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.orfeu.ui.components.LinhaDoPlayer
import app.orfeu.ui.components.TextoEstavel
import app.orfeu.ui.components.estiloCota
import app.orfeu.ui.components.tamanhoDoPlayer
import app.orfeu.ui.components.textoTempoVideo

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
private val VEL_MAX = Tamanhos.VEL_MAX
/** Zoom do PDF: de 1× (a página na largura da tela) a 3×; "Ampliar" e "Reduzir" andam de 0,5 em 0,5. */
private const val ZOOM_MIN = 1f
private const val ZOOM_MAX = 3f
private const val PASSO_ZOOM = 0.5f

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

/** O que fazer depois de um erro: o mesmo botão "Abrir PDF" do Início, da busca e do Repertório. */
private const val DE_NOVO = "Abra o PDF de novo pelo botão Abrir PDF."

/** Abre o PDF (chamar fora da thread principal). Erros viram [ErroPdf] com uma mensagem clara. */
private fun abrirPdf(ctx: Context, uri: String?): LeitorPdf {
    if (uri.isNullOrBlank()) throw ErroPdf("Não achei o arquivo deste PDF. $DE_NOVO")
    val fd = try {
        ctx.contentResolver.openFileDescriptor(Uri.parse(uri), "r")
    } catch (e: Exception) {
        // FileNotFoundException (apagado/movido) ou SecurityException (o celular tirou a permissão)
        null
    } ?: throw ErroPdf("Não achei este PDF. Ele pode ter sido apagado ou movido. $DE_NOVO")
    val renderer = try {
        PdfRenderer(fd)
    } catch (e: SecurityException) {
        runCatching { fd.close() }
        throw ErroPdf("Este PDF está protegido por senha. O Orfeu ainda não abre PDF com senha.")
    } catch (e: Exception) {
        runCatching { fd.close() }
        throw ErroPdf("Não consegui ler este PDF. O arquivo pode estar danificado ou ainda estar só na nuvem. $DE_NOVO")
    }
    if (renderer.pageCount <= 0) {
        runCatching { renderer.close() }
        runCatching { fd.close() }
        throw ErroPdf("Este PDF não tem nenhuma página.")
    }
    return LeitorPdf(fd, renderer)
}

/**
 * PDF que chegou de outro app ("Abrir com" ou "Compartilhar"). Se o outro app deixar, guarda a permissão
 * de vez; senão (WhatsApp) a permissão acaba quando a tela fecha, então copia o arquivo agora para dentro
 * do Orfeu. Salva no repertório (como o PDF escolhido pelo botão) e devolve a música para abrir.
 */
suspend fun receberPdf(ctx: Context, uri: Uri): Musica = withContext(Dispatchers.IO) {
    val cr = ctx.contentResolver
    val nome = runCatching {
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cur -> if (cur.moveToFirst()) cur.getString(0) else null }
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/').orEmpty()
    val titulo = nome.replace(Regex("\\.pdf$", RegexOption.IGNORE_CASE), "").ifBlank { "Cifra em PDF" }
    val duradoura = uri.scheme == "content" &&
        runCatching { cr.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }.isSuccess
    val endereco = if (duradoura || uri.scheme != "content") {
        uri.toString()
    } else {
        runCatching {
            val pasta = File(ctx.filesDir, "pdfs").apply { mkdirs() }
            val base = titulo.replace(Regex("[^\\p{L}\\p{N} ._-]"), "_").take(60).ifBlank { "cifra" }
            var destino = File(pasta, "$base.pdf")
            var n = 2
            // Mesmo nome, outro arquivo: não apaga o PDF que já estava salvo.
            while (destino.exists()) destino = File(pasta, "$base (${n++}).pdf")
            cr.openInputStream(uri)?.use { entrada -> destino.outputStream().use { entrada.copyTo(it) } } ?: error("sem arquivo")
            Uri.fromFile(destino).toString()
        }.getOrElse { uri.toString() }
    }
    val m = Repertorio.acharPorUrl(endereco) ?: Musica(titulo = titulo, artista = "PDF", fonte = "pdf", url = endereco)
    Repertorio.salvar(m)
    m
}

/**
 * Abre o vídeo exato no app do YouTube ("vnd.youtube:ID"); sem o app, no navegador.
 * Sem vídeo escolhido, abre a busca.
 */
fun abrirNoYouTube(ctx: Context, id: String?, consulta: String) {
    val tentativas = if (id != null) {
        listOf("vnd.youtube:$id", "https://www.youtube.com/watch?v=$id")
    } else {
        listOf("https://www.youtube.com/results?search_query=${Uri.encode(consulta)}")
    }
    for (u in tentativas) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
            return
        } catch (_: ActivityNotFoundException) {
        } catch (_: Exception) {
            return
        }
    }
}

/**
 * O player do YouTube (biblioteca androidyoutubeplayer) é um WebView sem WebViewClient próprio. Quando o Android
 * derruba o processo que desenha as páginas (falta de memória, ou ele quebra com as páginas pesadas que o
 * navegador oculto abre na busca e na página da música), cada WebView do app precisa dizer que tratou a queda:
 * um só que não diz (o do player) fecha o app inteiro. Este WebViewClient repassa tudo ao de antes (o padrão do
 * Android, que abre links fora do app) e, na queda, chama [aoCair] para a tela trocar o player por um novo:
 * o antigo não pode mais ser usado.
 */
internal fun YouTubePlayerView.tratarQuedaDoWebView(aoCair: () -> Unit) {
    val web = acharWebView(this) ?: return
    val antes = web.webViewClient
    web.webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean =
            antes.shouldOverrideUrlLoading(view, request)

        override fun shouldOverrideKeyEvent(view: WebView?, event: KeyEvent?): Boolean = antes.shouldOverrideKeyEvent(view, event)

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) = antes.onPageStarted(view, url, favicon)

        override fun onPageFinished(view: WebView?, url: String?) = antes.onPageFinished(view, url)

        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) =
            antes.onReceivedError(view, request, error)

        override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) =
            antes.onReceivedHttpError(view, request, errorResponse)

        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? =
            antes.shouldInterceptRequest(view, request)

        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
            aoCair()
            return true
        }
    }
}

private fun acharWebView(v: View): WebView? {
    if (v is WebView) return v
    if (v is ViewGroup) for (i in 0 until v.childCount) acharWebView(v.getChildAt(i))?.let { return it }
    return null
}

private fun velocidadeInicial(musica: Musica?, ajustes: Ajustes): Int =
    (musica?.velocidade?.takeIf { it > 0 } ?: ajustes.velocidade).coerceIn(VEL_MIN, VEL_MAX)

/** Procura de cifras dentro do PDF aberto (o texto do PDF virando cifras do Orfeu). */
private sealed interface BuscaCifras {
    data object Parada : BuscaCifras
    data class Lendo(val pagina: Int, val total: Int) : BuscaCifras
    data class Achou(val musicas: List<CifraDoPdf>) : BuscaCifras
    data object Nenhuma : BuscaCifras
}

/** Texto do andamento da procura ("Procurando cifras… página 12 de 105"). */
internal fun textoProcurando(pagina: Int, total: Int): String =
    if (total > 0 && pagina > 0) "Procurando cifras no PDF… página $pagina de $total" else "Procurando cifras no PDF…"

/** Recado curto por cima do PDF (some sozinho); [acao] vira um botão dentro dele. */
private class RecadoPdf(val texto: String, val ms: Long = 6000, val acao: String? = null, val fazer: () -> Unit = {})

@Composable
fun PdfTela(
    musicaInicial: Musica?,
    ajustes: Ajustes,
    voltar: () -> Unit,
    inicio: () -> Unit = voltar,
    abrirCifra: (String) -> Unit = {},
    irRepertorio: () -> Unit = {},
) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val densidade = LocalDensity.current
    val anima = animacoesLigadas()
    // O "Abrir PDF" do aviso de erro troca o PDF aqui mesmo (sem abrir outra tela por cima).
    var musica by remember(musicaInicial?.id, musicaInicial?.url) { mutableStateOf(musicaInicial) }
    val escolherOutro = lancadorPdf { m -> musica = m }
    val uri = musica?.url
    var leitor by remember { mutableStateOf<LeitorPdf?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    /** Zoom guardado (a página é redesenhada nesta largura) e o zoom de um gesto de pinça em andamento. */
    var zoom by remember { mutableFloatStateOf(ZOOM_MIN) }
    var pinca by remember { mutableFloatStateOf(1f) }
    var rolar by remember { mutableStateOf(false) }
    var vel by remember(musica?.id, ajustes.velocidade) { mutableIntStateOf(velocidadeInicial(musica, ajustes)) }
    /**
     * Barras de cima e de baixo à vista. Somem quando o dedo mexe no PDF (arrastar, pinça) e a de cima também
     * enquanto rola sozinho, como na cifra: o PDF ganha a tela. Um toque curto na página traz de volta.
     */
    var barras by remember { mutableStateOf(true) }
    var dicaDada by remember { mutableStateOf(false) }
    var busca by remember(uri) { mutableStateOf<BuscaCifras>(BuscaCifras.Parada) }
    /** 0: a procura automática (só em PDF ainda não decidido); cada toque em "Procurar cifras" soma 1. */
    var pedido by remember(uri) { mutableIntStateOf(0) }
    var decidido by remember(uri) { mutableStateOf<String?>(null) }
    var dialogo by remember(uri) { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var recado by remember { mutableStateOf<RecadoPdf?>(null) }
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
        } catch (e: Throwable) {
            erro = "Não consegui abrir este PDF."
        } finally {
            leitor = null
            aberto?.fechar()
        }
    }
    LaunchedEffect(musica?.id) { musica?.let { Repertorio.marcarUltima(ctx, it) } }

    // Cifras dentro do PDF: lê o texto em segundo plano (a página já aparece e mexe enquanto isso).
    val pdfAberto = leitor != null
    LaunchedEffect(uri, pdfAberto, pedido) {
        val u = uri ?: return@LaunchedEffect
        if (!pdfAberto) return@LaunchedEffect
        val antes = withContext(Dispatchers.IO) { PdfsDecididos.estado(ctx, u) }
        decidido = antes
        // Já decidido: só procura de novo se a pessoa pedir.
        if (pedido == 0 && antes != null) return@LaunchedEffect
        busca = BuscaCifras.Lendo(0, 0)
        val r = try {
            LeitorCifrasPdf.ler(ctx, u) { p, t -> busca = BuscaCifras.Lendo(p, t) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // PDF com senha, danificado, grande demais ou sem memória: continua abrindo como imagem.
            null
        }
        val nomeArquivo = musica?.titulo.orEmpty().ifBlank { "Cifra do PDF" }
        val achadas = r?.musicas.orEmpty().map { it.copy(titulo = it.titulo.ifBlank { nomeArquivo }) }
        when {
            r == null -> {
                busca = BuscaCifras.Nenhuma
                if (pedido > 0) recado = RecadoPdf("Não consegui ler o texto deste PDF. Ele continua abrindo como está.")
            }
            !r.temTexto -> {
                busca = BuscaCifras.Nenhuma
                withContext(Dispatchers.IO) { PdfsDecididos.marcar(ctx, u, PdfsDecididos.IMAGEM) }
                decidido = PdfsDecididos.IMAGEM
                recado = RecadoPdf("Este PDF é uma imagem (foi escaneado): ele abre como está, sem virar cifra do Orfeu.", 7000)
            }
            achadas.isEmpty() -> {
                busca = BuscaCifras.Nenhuma
                withContext(Dispatchers.IO) { PdfsDecididos.marcar(ctx, u, PdfsDecididos.NENHUMA) }
                decidido = PdfsDecididos.NENHUMA
                if (pedido > 0) recado = RecadoPdf("Não achei cifras com acordes neste PDF.")
            }
            else -> {
                busca = BuscaCifras.Achou(achadas)
                val todasJa = achadas.all { Repertorio.temNomeArtista(it.titulo, it.artista) }
                // Importado antes e nada novo: não pergunta de novo sozinho.
                if (pedido > 0 || !todasJa) dialogo = true
            }
        }
    }

    fun guardar(selecionadas: List<CifraDoPdf>) {
        val u = uri ?: return
        if (guardando) return
        guardando = true
        escopo.launch {
            try {
                val novas = selecionadas.map {
                    Musica(titulo = it.titulo, artista = it.artista, fonte = FONTE_PDF_CIFRA, tom = it.tom, texto = it.texto)
                }
                val n = Repertorio.salvarVarias(novas)
                withContext(Dispatchers.IO) { PdfsDecididos.marcar(ctx, u, PdfsDecididos.IMPORTADO) }
                decidido = PdfsDecididos.IMPORTADO
                dialogo = false
                when {
                    n == 0 -> recado = RecadoPdf("Essas músicas já estavam no repertório.")
                    novas.size == 1 -> {
                        recado = RecadoPdf("Guardei no repertório.")
                        abrirCifra(novas.first().id)
                    }
                    else -> recado = RecadoPdf(
                        if (n == 1) "Guardei 1 música no repertório." else "Guardei $n músicas no repertório.", 9000, "Ver no repertório", irRepertorio,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                recado = RecadoPdf("Não consegui guardar as cifras. Tente de novo.")
            } finally {
                guardando = false
            }
        }
    }

    fun soAbrir() {
        dialogo = false
        val u = uri ?: return
        decidido = PdfsDecididos.RECUSADO
        escopo.launch(Dispatchers.IO) { PdfsDecididos.marcar(ctx, u, PdfsDecididos.RECUSADO) }
    }

    LaunchedEffect(recado) {
        val r = recado ?: return@LaunchedEffect
        delay(r.ms)
        if (recado === r) recado = null
    }

    // Rolando sozinho, a barra de cima some (a de baixo fica, com a velocidade e o Parar); ao parar, tudo volta.
    LaunchedEffect(rolar) { barras = !rolar }
    // Com as barras escondidas, o Voltar do celular primeiro traz as barras (não sai do PDF sem querer).
    BackHandler(enabled = !barras && !rolar && leitor != null) { barras = true }

    // Rolagem automática: anda por tempo (não por quadro), então a velocidade é a mesma em todo celular.
    LaunchedEffect(rolar, vel) {
        if (!rolar) return@LaunchedEffect
        // mesma escala da cifra: 0,8 dp/s por linha/min (a velocidade 3 rola o PDF a 6,5 dp/s, como a antiga 1)
        val pxPorSegundo = with(densidade) { (0.8125f * linhasPorMinuto(vel)).dp.toPx() }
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

    /** O dedo mexeu no PDF (arrastou ou fez pinça): as barras saem da frente. */
    fun mexeu() {
        if (!barras) return
        barras = false
        if (!dicaDada && !rolar) {
            dicaDada = true
            if (recado == null) recado = RecadoPdf("Toque na página para ver os botões.", 3500)
        }
    }

    /** Toque curto na página: rolando, para (e as barras voltam); parado, mostra ou esconde as barras. */
    fun tocou() {
        if (rolar) rolar = false else barras = !barras
    }

    val l = leitor
    val topoVisivel = l == null || barras
    Column(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            topoVisivel,
            enter = if (anima) expandVertically(tween(220)) + fadeIn(tween(220)) else EnterTransition.None,
            exit = if (anima) shrinkVertically(tween(220)) + fadeOut(tween(160)) else ExitTransition.None,
        ) {
            Column(Modifier.fillMaxWidth().background(c.barra).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BarraVoltarInicio(voltar, inicio)
                TituloMusica(musica?.titulo ?: "PDF")
                l?.let { Text(zeroLimpo("Página ${paginaAtual + 1} de ${it.paginas}".uppercase()), style = Tipo.cota, fontSize = spAte(15f, 1.3f), color = c.apoio) }
                if (l != null) {
                    val b = busca
                    if (b is BuscaCifras.Lendo || b is BuscaCifras.Achou) {
                        // "Procurando cifras no PDF… página 9 de 105" conta sozinho e, no fim, vira o botão "Guardar":
                        // a faixa tem a altura do maior dos dois (e os algarismos não mudam de largura), e a página do
                        // PDF embaixo não desce nem sobe enquanto a pessoa lê.
                        val estLendo = Tipo.apoio.copy(fontSize = spAte(16f, 1.3f)).numerosFixos()
                        val total = (b as? BuscaCifras.Lendo)?.total?.takeIf { it > 0 } ?: l.paginas
                        val n = (b as? BuscaCifras.Achou)?.musicas?.size ?: 100
                        AlturaDoMaior(2, if (b is BuscaCifras.Achou) 1 else 0, Modifier.fillMaxWidth()) { v ->
                            if (v == 0) {
                                val lendo = b as? BuscaCifras.Lendo
                                TextoEstavel(
                                    if (lendo != null) textoProcurando(lendo.pagina, lendo.total) else textoProcurando(0, 0),
                                    listOf(textoProcurando(0, 0), textoProcurando(total.coerceAtLeast(1), total.coerceAtLeast(1)).replace(Regex("[0-9]"), "8")),
                                    style = estLendo, color = c.apoio, esmaecer = false, modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                BotaoCartao(
                                    if (n == 1) "Guardar como cifra" else "Guardar $n cifras",
                                    Modifier.fillMaxWidth(), altura = ALVO_MIN, fonte = 16, icone = Icones.Cifra, maxLinhas = 2,
                                    descricao = "Guardar as cifras deste PDF no repertório",
                                    reservar = listOf("Guardar como cifra", "Guardar 888 cifras"),
                                ) { dialogo = true }
                            }
                        }
                    } else if (decidido == PdfsDecididos.RECUSADO || decidido == PdfsDecididos.IMPORTADO) {
                        BotaoCartao("Procurar cifras neste PDF", Modifier.fillMaxWidth(), altura = ALVO_MIN, fonte = 16, icone = Icones.Cifra, maxLinhas = 2) { pedido++ }
                    }
                }
            }
        }
        if (l == null) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val e = erro
                if (e != null) {
                    // O aviso já traz o que fazer: o botão "Abrir PDF" dentro dele (o "Voltar" já está em cima).
                    CaixaAviso(e.removeSuffix(" $DE_NOVO"), iconePequeno = true) {
                        BotaoOuro("Abrir PDF", Modifier.fillMaxWidth(), icone = Icones.Pdf, maxLinhas = 1, onClick = escolherOutro)
                    }
                } else {
                    CarregandoOrfeu("Abrindo o PDF…", compacto = true)
                }
            }
            return@Column
        }
        val maxPixels = remember { (Runtime.getRuntime().maxMemory() / 10 / 4).coerceIn(2_000_000L, 8_000_000L) }
        val aoMexer by rememberUpdatedState<() -> Unit>({ mexeu() })
        val aoTocar by rememberUpdatedState<() -> Unit>({ tocou() })
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth()
                // Pinça com dois dedos: durante o gesto só aumenta a imagem (graphicsLayer); ao soltar, a página é
                // redesenhada na largura nova. Com um dedo nada é consumido: a página continua rolando.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var mudou = false
                        do {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            if (ev.changes.count { it.pressed } >= 2) {
                                val z = ev.calculateZoom()
                                if (z != 1f) {
                                    pinca = (pinca * z).coerceIn(ZOOM_MIN / zoom, ZOOM_MAX / zoom)
                                    mudou = true
                                }
                                ev.changes.forEach { it.consume() }
                            }
                        } while (ev.changes.any { it.pressed })
                        if (mudou) zoom = (zoom * pinca).coerceIn(ZOOM_MIN, ZOOM_MAX)
                        pinca = 1f
                    }
                }
                // Só observa (não consome nada): arrastar ou pinçar esconde as barras; um toque curto parado as traz.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val baixo = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var moveu = false
                        var dedos = 1
                        var fim = baixo.uptimeMillis
                        do {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            dedos = maxOf(dedos, ev.changes.count { it.pressed })
                            ev.changes.firstOrNull { it.id == baixo.id }?.let { ch ->
                                fim = ch.uptimeMillis
                                if (!moveu && (ch.position - baixo.position).getDistance() > viewConfiguration.touchSlop) moveu = true
                            }
                            if (!moveu && dedos >= 2) moveu = true
                            if (moveu) aoMexer()
                        } while (ev.changes.any { it.pressed })
                        if (!moveu && fim - baixo.uptimeMillis < TOQUE_CURTO_PDF_MS) aoTocar()
                    }
                },
        ) {
            val larguraPagina = maxWidth * zoom
            val larguraPx = with(densidade) { larguraPagina.roundToPx() }
            // Uma rolagem de lado só para o documento inteiro (com zoom, todas as páginas andam juntas).
            // Sem clickable: ele juntava todas as páginas num botão só para o leitor de tela.
            Box(
                Modifier.fillMaxSize()
                    .semantics {
                        if (rolar) {
                            onClick(label = "Parar a rolagem") {
                                rolar = false
                                true
                            }
                        } else if (!barras) {
                            onClick(label = "Mostrar os botões") {
                                barras = true
                                true
                            }
                        }
                    }
                    .horizontalScroll(horizontal)
                    .graphicsLayer {
                        scaleX = pinca
                        scaleY = pinca
                        transformOrigin = TransformOrigin(0f, 0f)
                    },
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
            val r = recado
            if (r != null) {
                Row(
                    Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth()
                        .background(c.barra, RoundedCornerShape(RAIO_CARTAO)).border(BORDA, c.linha, RoundedCornerShape(RAIO_CARTAO))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(zeroLimpo(r.texto), style = Tipo.corpo, fontSize = spAte(18f, 1.5f), color = c.texto, modifier = Modifier.weight(1f))
                    if (r.acao != null) {
                        BotaoCartao(r.acao, altura = ALVO_MIN, fonte = 16, maxLinhas = 2) {
                            recado = null
                            r.fazer()
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            barras || rolar,
            enter = if (anima) expandVertically(tween(220), expandFrom = Alignment.Top) + fadeIn(tween(220)) else EnterTransition.None,
            exit = if (anima) shrinkVertically(tween(220), shrinkTowards = Alignment.Top) + fadeOut(tween(160)) else ExitTransition.None,
        ) {
            Column(Modifier.fillMaxWidth()) {
                if (rolar) {
                    Row(
                        Modifier.fillMaxWidth().background(c.barra).padding(start = 10.dp, end = 10.dp, top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BotaoCartao("Mais devagar", Modifier.weight(1f), 52.dp, 15, habilitado = vel > VEL_MIN) { mudarVelocidade(-1) }
                        Text("VELOCIDADE\n${textoVelocidade(vel)}", style = Tipo.cota, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = c.texto, textAlign = TextAlign.Center)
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
                    // Reduzir e Ampliar continuam (para quem não faz a pinça); com a letra grande, Rolar ganha a linha de baixo.
                    val reduzir: @Composable (Modifier) -> Unit = { m ->
                        BotaoCartao("Reduzir −", m, fonte = 16, habilitado = zoom > ZOOM_MIN + 0.01f, descricao = "Reduzir a página", maxLinhas = 1) {
                            zoom = (zoom - PASSO_ZOOM).coerceAtLeast(ZOOM_MIN)
                        }
                    }
                    val ampliar: @Composable (Modifier) -> Unit = { m ->
                        BotaoCartao("Ampliar +", m, fonte = 16, habilitado = zoom < ZOOM_MAX - 0.01f, descricao = "Ampliar a página", maxLinhas = 1) {
                            zoom = (zoom + PASSO_ZOOM).coerceAtMost(ZOOM_MAX)
                        }
                    }
                    val botaoRolar: @Composable (Modifier) -> Unit = { m ->
                        BotaoOuro(
                            if (rolar) "Parar" else "Rolar", m, fonte = 16, icone = if (rolar) Icones.Pausar else Icones.Tocar, maxLinhas = 1,
                            descricao = if (rolar) "Parar a rolagem" else "Rolar a página sozinha",
                        ) { rolar = !rolar }
                    }
                    if (letraGrande()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { reduzir(Modifier.weight(1f)); ampliar(Modifier.weight(1f)) }
                        botaoRolar(Modifier.fillMaxWidth())
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { reduzir(Modifier.weight(1f)); ampliar(Modifier.weight(1f)); botaoRolar(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
    val b = busca
    if (dialogo && b is BuscaCifras.Achou) {
        DialogoCifrasDoPdf(
            b.musicas, jaTem = { Repertorio.temNomeArtista(it.titulo, it.artista) }, guardando = guardando,
            guardar = { sel -> guardar(sel) }, soAbrir = { soAbrir() },
        )
    }
}

/** Toque curto na página do PDF (mais que isso é segurar, não mostra nem esconde as barras). */
private const val TOQUE_CURTO_PDF_MS = 450L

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
fun YouTubeTela(
    consulta: String,
    musica: Musica?,
    ajustes: Ajustes,
    voltar: () -> Unit,
    inicio: () -> Unit = voltar,
    /** a gravação escolhida no Ouvir junto da página da música: toca ela (e não o primeiro resultado da busca) */
    videoId: String = "",
    /** onde a pessoa parou de ouvir essa gravação na página (segundos): continua dali */
    inicioEm: Float = 0f,
) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val dono = LocalLifecycleOwner.current
    val densidade = LocalDensity.current
    val ultima by Repertorio.ultima.collectAsState()
    // A última cifra aberta traz a transposição que a pessoa estava usando, mesmo sem salvar.
    val cifra = ultima?.takeIf { musica != null && it.id == musica.id } ?: musica
    val comCifra = cifra != null && cifra.texto.isNotEmpty()
    // Saveable: ao girar o celular, o que a pessoa escreveu na busca do YouTube continua no campo.
    var q by rememberSaveable { mutableStateOf(consulta) }
    var videos by remember { mutableStateOf<List<Video>>(emptyList()) }
    var atual by remember { mutableStateOf<Video?>(null) }
    var carga by remember { mutableIntStateOf(0) }
    val falhos = remember { mutableStateListOf<String>() }
    var erro by remember { mutableStateOf<String?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var buscando by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<YouTubePlayer?>(null) }
    var tocando by remember { mutableStateOf(false) }
    /** O vídeo carregado agora já chegou a tocar (se não chegar em 10 s, passa para o próximo). */
    var comecou by remember { mutableStateOf(false) }
    var busca by remember { mutableStateOf<Job?>(null) }
    val caixa = remember { CaixaPlayer() }
    // Regras do YouTube: o player não toca escondido. "Esconder" pausa e guarda onde parou; "Mostrar e ouvir"
    // devolve o player inteiro e só então continua. [segundo]: o tempo do vídeo, a cada 100 ms.
    var escondido by remember { mutableStateOf(false) }
    var segundo by remember { mutableFloatStateOf(0f) }
    var paradoEm by remember { mutableFloatStateOf(0f) }
    var tocarAoMostrar by remember { mutableStateOf(false) }
    /** Muda quando o WebView do player cai: a vista é trocada por uma nova (ver [tratarQuedaDoWebView]). */
    var vidaPlayer by remember { mutableIntStateOf(0) }
    val escopo = rememberCoroutineScope()
    // Cifra embaixo do vídeo: tom e rolagem automática, como na tela da cifra.
    var transp by remember(cifra?.id) { mutableIntStateOf(Acordes.normalizarTransposicao(cifra?.transposicao ?: 0)) }
    var rolar by remember { mutableStateOf(false) }
    val rolagem = rememberScrollState()
    ManterTelaAcesa()
    // Balão do acorde tocado na cifra (o mesmo da tela da cifra): não para a rolagem; rolando, some em 6 s.
    var balao by remember { mutableStateOf<AcordeTocado?>(null) }
    val mapaAcordes = remember { MapaDeAcordes() }
    LaunchedEffect(balao, rolar) {
        if (balao != null && rolar) {
            delay(6000)
            balao = null
        }
    }
    BackHandler(enabled = balao != null) { balao = null }

    fun tocar(v: Video) {
        atual = v
        carga++
        erro = null
    }

    /** Este vídeo não toca: passa para a próxima versão (ou avisa, se não sobrar nenhuma). */
    fun pularAtual() {
        tocando = false
        val v = atual ?: return
        if (v.id !in falhos) falhos.add(v.id)
        val proximo = videos.firstOrNull { it.id !in falhos }
        if (proximo != null) {
            aviso = "Esse vídeo não tocou dentro do Orfeu. Passei para outra gravação."
            tocar(proximo)
        } else {
            erro = "Nenhuma dessas gravações toca dentro do Orfeu. Toque em \"Abrir no app do YouTube\"."
        }
    }

    /** [primeiro]: a gravação escolhida antes (vem na frente da lista, mesmo que a busca não a traga). */
    fun buscar(primeiro: String = "") {
        val termo = q.trim()
        if (termo.isEmpty() && primeiro.isBlank()) return
        busca?.cancel()
        buscando = true
        erro = null
        aviso = null
        busca = escopo.launch {
            val r = try {
                Result.success(if (termo.isEmpty()) emptyList<Video>() else YouTube.buscar(termo))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Throwable: um erro grave ao ler a resposta vira aviso (num launch solto ele fechava o app).
                Result.failure(e)
            }
            buscando = false
            // A escolhida na página vem primeiro: sem internet para a busca, ela sozinha ainda toca.
            val achados = if (primeiro.isBlank()) r.getOrNull()
            else listOf(r.getOrNull()?.firstOrNull { it.id == primeiro } ?: Video(primeiro, musica?.titulo?.ifBlank { null } ?: "Gravação escolhida", "Gravação escolhida")) +
                r.getOrNull().orEmpty().filter { it.id != primeiro }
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
                    // escondido o player não toca (nem o que começou sozinho ao carregar)
                    PlayerConstants.PlayerState.PLAYING -> if (escondido) {
                        youTubePlayer.pause()
                    } else {
                        tocando = true
                        comecou = true
                    }
                    PlayerConstants.PlayerState.PAUSED,
                    PlayerConstants.PlayerState.ENDED,
                    PlayerConstants.PlayerState.UNSTARTED,
                    PlayerConstants.PlayerState.VIDEO_CUED -> tocando = false
                    else -> Unit
                }
            }

            // Qualquer erro do player passa para a próxima versão, inclusive o do HTML5 (antes parava ali
            // com "Confira a internet"). Os erros novos do YouTube (152, 153: "Este vídeo não está
            // disponível" dentro de apps) chegam como UNKNOWN.
            override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) = pularAtual()

            override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) { segundo = second }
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
            // no fundo (tela apagada, outro app) nada toca: o player da biblioteca já pausa no onStop; aqui garante
            if (evento == Lifecycle.Event.ON_STOP) player?.pause()
        }
        dono.lifecycle.addObserver(obs)
        onDispose { dono.lifecycle.removeObserver(obs) }
    }

    // A gravação escolhida na página continua de onde a pessoa parou (uma vez só; as outras começam do zero).
    var inicioPendente by remember { mutableStateOf(videoId.isNotBlank() && inicioEm > 0f) }
    LaunchedEffect(consulta, videoId) { if (consulta.isNotBlank() || videoId.isNotBlank()) buscar(videoId) }
    LaunchedEffect(atual, carga, player) {
        val v = atual ?: return@LaunchedEffect
        val p = player ?: return@LaunchedEffect
        comecou = false
        val de = if (inicioPendente && v.id == videoId) inicioEm else 0f
        inicioPendente = false
        // escondido, só deixa pronto (sem tocar); toca ao mostrar
        if (escondido) {
            p.cueVideo(v.id, de)
            return@LaunchedEffect
        }
        p.loadVideo(v.id, de)
        // Carregou e em 10 s não começou a tocar (travado, ou bloqueado sem avisar): próxima versão.
        delay(10_000)
        if (!comecou && atual?.id == v.id) pularAtual()
    }
    val falar = lancadorVoz { q = it; buscar() }

    // ---- Tom e rolagem da cifra
    val tomBase = cifra?.let { m -> m.tom.ifEmpty { Acordes.acordesDoTexto(m.texto, 0).firstOrNull().orEmpty() } }.orEmpty()
    // Capotraste da música (o mesmo da tela da cifra): a cifra mostra o desenho tocado (tom − capo);
    // o tom escrito continua sendo o que soa.
    val capo = (cifra?.capotraste ?: 0).coerceIn(0, 11)
    val transpForma = Acordes.normalizarTransposicao(transp - capo)
    val bemol = Acordes.bemolPara(tomBase, transpForma)
    val tomAtual = if (cifra != null && cifra.tom.isNotEmpty()) Acordes.transpor(cifra.tom, transp, Acordes.bemolPara(cifra.tom, transp)) else ""
    val tamSp = Tamanhos.cifraSp[ajustes.fonte.coerceIn(0, Tamanhos.cifraSp.size - 1)]
    var vel by remember(cifra?.id, ajustes.velocidade) {
        mutableIntStateOf((cifra?.velocidade?.takeIf { it in Tamanhos.VEL_MIN..Tamanhos.VEL_MAX } ?: ajustes.velocidade).coerceIn(Tamanhos.VEL_MIN, Tamanhos.VEL_MAX))
    }
    val tam = spCifra(tamSp)
    val pxPorSegundo = with(densidade) { (tam * 1.3f).toPx() } * linhasPorMinuto(vel) / 60f
    RolarSozinho(rolar, rolagem, pxPorSegundo) { rolar = false }

    /** Muda o tom e guarda (no repertório, se salva; e na última aberta, para a tela da cifra voltar igual). */
    fun mudarTom(d: Int) {
        val m = cifra ?: return
        transp = Acordes.normalizarTransposicao(transp + d)
        val nova = m.copy(transposicao = transp)
        if (Repertorio.ultima.value?.id == m.id) Repertorio.ultima.value = Repertorio.ultima.value?.copy(transposicao = transp)
        val salva = Repertorio.lista.value.firstOrNull { it.id == m.id || (m.url.isNotEmpty() && it.url == m.url) }
        if (salva != null) escopo.launch { Repertorio.salvar(salva.copy(transposicao = nova.transposicao)) }
    }

    /** Muda a velocidade da rolagem e, se a música está no repertório, guarda só para ela. */
    fun mudarVelocidade(d: Int) {
        vel = (vel + d).coerceIn(Tamanhos.VEL_MIN, Tamanhos.VEL_MAX)
        val nova = vel
        val m = cifra ?: return
        val salva = Repertorio.lista.value.firstOrNull { it.id == m.id || (m.url.isNotEmpty() && it.url == m.url) } ?: return
        escopo.launch { Repertorio.salvar(salva.copy(velocidade = nova)) }
    }

    /** Esconde o vídeo: a música para junto (as regras do YouTube não deixam tocar com o player escondido). */
    fun esconder() {
        player?.pause()
        tocando = false
        paradoEm = segundo
        tocarAoMostrar = false
        escondido = true
    }

    /** Mostra o vídeo inteiro de novo e, com [ouvir], continua de onde parou quando ele já estiver todo à vista. */
    fun mostrar(ouvir: Boolean) {
        tocarAoMostrar = ouvir
        escondido = false
    }

    fun tocarOuPausar() {
        val p = player
        if (escondido) {
            mostrar(true)
        } else if (p != null && atual != null) {
            if (tocando) p.pause() else p.play()
            tocando = !tocando
        }
    }

    // "Tocar o vídeo" numa linha só; lado a lado (pouca largura) fica só "Tocar".
    val botaoVideo: @Composable (Modifier, Boolean) -> Unit = { mod, curto ->
        val pronto = player != null && atual != null
        BotaoOuro(
            when {
                curto && tocando -> "Pausar"
                curto -> "Tocar"
                tocando -> "Pausar o vídeo"
                else -> "Tocar o vídeo"
            },
            mod, 52.dp, 18, habilitado = pronto, descricao = if (tocando) "Pausar o vídeo" else "Tocar o vídeo",
            icone = if (tocando) Icones.Pausar else Icones.Tocar, maxLinhas = 1,
        ) { tocarOuPausar() }
    }
    val botaoYouTube: @Composable () -> Unit = {
        BotaoCartao("Abrir no app do YouTube", Modifier.fillMaxWidth(), fonte = 17) {
            player?.pause()
            abrirNoYouTube(ctx, atual?.id, q)
        }
    }
    val outrasVersoes: @Composable () -> Unit = {
        val outras = videos.filter { it.id != atual?.id && it.id !in falhos }
        if (outras.isNotEmpty()) {
            Cota("Outras gravações", Modifier.padding(top = 6.dp))
            outras.forEachIndexed { i, v ->
                key(v.id) {
                    EntradaSuave(atraso = i * PASSO_CASCATA) {
                        Column(
                            Modifier.fillMaxWidth().toqueVivo().fileteEmbaixo(c.filete)
                                .clickable(role = Role.Button, onClickLabel = "Tocar esta gravação") { aviso = null; tocar(v) }
                                .heightIn(min = 64.dp).padding(vertical = 12.dp),
                        ) {
                            Text(zeroLimpo(v.titulo), style = Tipo.corpoForte, fontSize = 18.sp, color = c.texto)
                            val sub = juntarInfo(listOf(v.canal, if (v.aoVivo) "ao vivo" else v.duracao))
                            if (sub.isNotEmpty()) Text(zeroLimpo(sub), style = Tipo.apoio, color = c.apoio)
                        }
                    }
                }
            }
        }
    }

    val anima = animacoesLigadas()
    // o quanto do player está à mostra (1 = inteiro; 0 = escondido, pausado)
    val mostra by animateFloatAsState(if (escondido && comCifra) 0f else 1f, tween(if (anima) 220 else 0), label = "mostraVideo")
    LaunchedEffect(escondido) {
        if (!escondido && tocarAoMostrar) {
            // espera o player aparecer inteiro antes de tocar
            delay(if (anima) 260 else 0)
            tocarAoMostrar = false
            player?.let { p -> if (atual != null) { p.play(); tocando = true } }
        }
    }
    val grande = letraGrande()
    val letra130 = densidade.fontScale >= 1.3f
    val preparando = atual != null && !comecou && atual?.id !in falhos && !escondido && erro == null
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BarraVoltarInicio(voltar, inicio, textoVoltar = if (musica != null) "Voltar à cifra" else "Voltar")
            if (!comCifra) {
                TituloTela("Ouvir no YouTube")
                CampoBusca(q, { q = it }, { buscar() }, falar, ajuda = "Nome da música no YouTube")
            }
        }
        // O vídeo fica parado em cima; só o que está embaixo dele rola (a cifra não leva o vídeo embora).
        // Regras do YouTube: no mínimo 200 × 200 dp (com a cifra, a largura toda: 360 × 203), nada do Orfeu por cima
        // (sem borda, sem canto cortado, o "Preparando" fica embaixo) e escondido = pausado.
        Box(
            (if (comCifra) Modifier.fillMaxWidth() else Modifier.padding(horizontal = 16.dp).fillMaxWidth())
                .clipToBounds().tamanhoDoPlayer(mostra).background(c.ilha().boca),
        ) {
            // Sem vídeo escolhido ainda, o quadro mostra o aviso no lugar do player (não por cima dele).
            if (atual == null) {
                AvisoPlayer(
                    when {
                        buscando -> "Procurando vídeos…"
                        erro != null -> "Nenhum vídeo para mostrar"
                        else -> "Escreva ou fale o nome da música acima"
                    },
                    Modifier.fillMaxSize(),
                )
            } else key(vidaPlayer) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    // A vista criada por código já se inicia sozinha (com os controles do YouTube);
                    // chamar initialize() de novo registrava o observador de rede duas vezes.
                    factory = { contexto ->
                        YouTubePlayerView(contexto).also { v ->
                            v.addYouTubePlayerListener(ouvinte)
                            caixa.vista = v
                            v.tratarQuedaDoWebView {
                                // o player antigo não pode mais ser chamado; o novo toca o mesmo vídeo quando ficar pronto
                                if (caixa.vista === v) caixa.vista = null
                                player = null
                                tocando = false
                                vidaPlayer++
                            }
                        }
                    },
                    onRelease = { v ->
                        // na troca por um player novo, o novo pode já estar na caixa
                        if (caixa.vista === v) caixa.vista = null
                        player = null
                        v.removeYouTubePlayerListener(ouvinte)
                        v.release()
                    },
                )
            }
        }
        if (comCifra && cifra != null) {
            // Escondido: no lugar do vídeo, a faixa com onde a música parou e o botão que mostra e continua.
            AnimatedVisibility(
                escondido,
                enter = if (anima) expandVertically(tween(220)) + fadeIn(tween(220)) else EnterTransition.None,
                exit = if (anima) shrinkVertically(tween(220)) + fadeOut(tween(160)) else ExitTransition.None,
            ) {
                Row(
                    Modifier.fillMaxWidth().background(c.barra).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // com a letra grande sem o ícone e em até duas linhas ("Mostrar …" não diz o que faz)
                    BotaoOuro(
                        "Mostrar e ouvir", Modifier.weight(1f), 56.dp, 18, icone = if (grande) null else Icones.Expandir, maxLinhas = 2,
                        descricao = "Mostrar o vídeo e continuar a música de ${textoTempoVideo(paradoEm)}",
                    ) { mostrar(true) }
                    Column(Modifier.clearAndSetSemantics { }) {
                        Text("PARADA EM", style = estiloCota(13f, 1.15f), color = c.apoio, maxLines = 1, softWrap = false)
                        Text(textoTempoVideo(paradoEm), style = Tipo.numeroGrande.copy(fontSize = spAte(22f, 1.15f), lineHeight = spAte(26f, 1.15f)), color = c.texto, maxLines = 1, softWrap = false)
                    }
                }
            }
            // Nome e tom fixos entre o vídeo e a cifra, com o botão de esconder o vídeo (esconder pausa a música).
            // Enquanto o vídeo carrega, a linha do tom diz "Preparando o vídeo…" (fora do player, no mesmo lugar).
            // (com a altura do botão mesmo sem ele: ao esconder, a cifra não sobe uns dp a mais)
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 6.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    TituloMusica(cifra.titulo, maxLinhas = 1)
                    val tomTexto = juntarInfo(listOfNotNull(rotuloTom(tomAtual).ifEmpty { null }, if (capo > 0) Capotraste.descrever(capo) else null))
                    // frase curta (com a letra a partir de 130%, mais curta ainda): "Preparando o vídeo…" quebrava em
                    // duas linhas em 320 dp e tirava uma linha da cifra
                    val textoPreparando = if (letra130) "Abrindo…" else "Abrindo o vídeo…"
                    val linha = if (preparando) textoPreparando else tomTexto
                    TextoEstavel(
                        linha, listOf(tomTexto, textoPreparando), style = TextStyle(fontSize = spAte(16f, 1.3f), lineHeight = spAte(20f, 1.3f)),
                        color = c.apoio, maxLinhas = 2, modifier = Modifier.fillMaxWidth(),
                    )
                }
                // Escondido, quem mostra é a faixa logo acima: o botão daqui sai e o nome da música ganha o lugar.
                // Com a letra a partir de 130% sem o ícone (o nome da música precisa do lugar).
                if (!escondido) {
                    Spacer(Modifier.width(8.dp))
                    BotaoCartao(
                        "Esconder", altura = 56.dp, fonte = 17, maxLinhas = 1, icone = if (letra130) null else Icones.Recolher,
                        descricao = "Esconder o vídeo (a música para)",
                    ) { esconder() }
                }
            }
            val alvoMinPx = with(densidade) { ALVO_MIN.toPx() }
            val folgaPx = with(densidade) { 6.dp.toPx() }
            val tocouNaCifra by rememberUpdatedState<(Offset) -> Unit>({ p ->
                val achado = mapaAcordes.achar(p, alvoMinPx, folgaPx)
                when {
                    // num acorde: abre (ou troca) o balão, sem parar a rolagem
                    achado != null -> balao = achado
                    balao != null -> balao = null
                    // tocar na cifra enquanto ela rola pausa a rolagem
                    rolar -> rolar = false
                }
            })
            LaunchedEffect(transpForma, tamSp) { balao = null }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rolagem)
                    .onPlaced { mapaAcordes.base = it }
                    // toque curto (o botão, o campo e o toque que arrasta a cifra ficam com quem é deles)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val baixo = awaitFirstDown(requireUnconsumed = false)
                            val solto = withTimeoutOrNull(400L) { waitForUpOrCancellation() }
                            if (solto != null) tocouNaCifra(baixo.position)
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                aviso?.let { Text(it, fontSize = 17.sp, lineHeight = 22.sp, color = c.apoio) }
                erro?.let { CaixaAviso(it) }
                CifraSemCaixa(cifra.texto, transpForma, bemol, tamSp, mapa = mapaAcordes) { balao = it }
                Spacer(Modifier.heightIn(min = 16.dp))
                atual?.let { v ->
                    Text(zeroLimpo("Vídeo: ${v.titulo}"), fontSize = 16.sp, lineHeight = 21.sp, color = c.apoio)
                }
                botaoYouTube()
                outrasVersoes()
                Cota("Procurar outro vídeo", Modifier.padding(top = 6.dp))
                CampoBusca(q, { q = it }, { buscar() }, falar, ajuda = "Nome da música no YouTube")
                Spacer(Modifier.heightIn(min = 24.dp))
            }
            balao?.let { b ->
                BalaoDoAcorde(
                    b, rolagem, constraints.maxWidth, constraints.maxHeight, instrumentoValido(ajustes.instrumentoAcordes),
                    ajustes.indiceAfinacao(instrumentoValido(ajustes.instrumentoAcordes)), capo,
                    bemolSom = Acordes.bemolPara(tomBase, transp), preferirAcima = !rolar, ajustarRolagem = !rolar,
                ) { balao = null }
            }
            }
            // Dock igual ao da tela da cifra, no alcance do polegar: TOM [−] G [+] e o vídeo; depois "▶ Rolar" (bronze)
            // e VELOCIDADE [−] 3 [+] com a escada de trastes. Com capotraste, o tom diz "Soa em" e a casa embaixo.
            Column(
                Modifier.fillMaxWidth().background(c.sup)
                    .drawBehind { drawLine(c.filete, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DockAjustador(
                        if (capo > 0) "Soa em" else "Tom", tomAtual.ifEmpty { if (transp == 0) "—" else (if (transp > 0) "+$transp" else "$transp") },
                        descricao = (if (tomAtual.isNotEmpty()) rotuloTom(tomAtual) else "Tom") + (if (capo > 0) ", ${Capotraste.descrever(capo)}" else ""),
                        menos = "Baixar meio tom", mais = "Subir meio tom", corValor = c.bronze,
                        aoMenos = { mudarTom(-1) }, aoMais = { mudarTom(1) },
                        possiveis = (-11..11).map { Acordes.normalizarTransposicao(it) }.distinct().map { t ->
                            if (cifra.tom.isNotEmpty()) Acordes.transpor(cifra.tom, t, Acordes.bemolPara(cifra.tom, t)) else if (t == 0) "—" else (if (t > 0) "+$t" else "$t")
                        },
                        embaixo = if (capo > 0) ({ Text(zeroLimpo("CAPO $capo"), style = estiloCota(14f, 1.1f), color = c.apoio, maxLines = 1, softWrap = false) }) else null,
                    )
                    val pronto = player != null && atual != null
                    // O ícone só entra quando cabe com o nome inteiro (em 320 dp com 130% virava "To…").
                    BoxWithConstraints(Modifier.weight(1f)) {
                        val comIcone = !grande && maxWidth >= 128.dp
                        BotaoOuro(
                            if (tocando) "Pausar" else "Tocar", Modifier.fillMaxWidth(), 52.dp, 18, habilitado = pronto,
                            descricao = if (tocando) "Pausar o vídeo" else "Tocar o vídeo",
                            icone = if (!comIcone) null else if (tocando) Icones.Pausar else Icones.Video, maxLinhas = 1,
                        ) { tocarOuPausar() }
                    }
                }
                Filete()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DockBotaoRolar(rolar, if (rolar) "Pausar a rolagem da cifra" else "Rolar a cifra sozinha", Modifier.weight(1f)) { rolar = !rolar }
                    DockAjustador(
                        "Velocidade", "$vel", descricao = "Velocidade ${textoVelocidade(vel)}", menos = "Mais devagar", mais = "Mais rápido",
                        podeMenos = vel > Tamanhos.VEL_MIN, podeMais = vel < Tamanhos.VEL_MAX,
                        aoMenos = { mudarVelocidade(-1) }, aoMais = { mudarVelocidade(1) },
                        possiveis = (Tamanhos.VEL_MIN..Tamanhos.VEL_MAX).map { "$it" },
                        embaixo = { DockEscada(vel) },
                    )
                }
            }
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp, top = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // embaixo do player, fora dele: "Preparando o vídeo…" (a linha fica vazia quando ele fica pronto)
                LinhaDoPlayer(if (preparando) "Preparando o vídeo…" else null, listOf("Preparando o vídeo…"), Modifier.fillMaxWidth())
                atual?.let { v ->
                    // Um vídeo que não toca passa sozinho para o próximo: o nome tem a altura do maior da lista, e os
                    // botões Tocar e Do começo não pulam na troca.
                    val estTitulo = TextStyle(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
                    val estSub = TextStyle(fontSize = 16.sp)
                    val subDe = { x: Video -> listOf(x.canal, x.duracao).filter { it.isNotEmpty() }.joinToString(" · ") }
                    val estados = remember(videos, v) {
                        (videos + v).distinct().map { x -> listOfNotNull(PecaTexto(x.titulo, estTitulo), subDe(x).takeIf { it.isNotEmpty() }?.let { PecaTexto(it, estSub) }) }
                    }
                    ReservaDeTexto(estados, Modifier.fillMaxWidth()) {
                        Column {
                            Text(zeroLimpo(v.titulo), style = estTitulo, color = c.texto)
                            val sub = subDe(v)
                            if (sub.isNotEmpty()) Text(zeroLimpo(sub), style = estSub, color = c.apoio)
                        }
                    }
                }
                // Sem vídeo escolhido os dois botões não fazem nada: ficam apagados (antes pareciam ligados).
                val pronto = player != null && atual != null
                ParDeBotoes(
                    { botaoVideo(it, !grande) },
                    {
                        BotaoCartao("Do começo", it, 52.dp, 17, habilitado = pronto, icone = Icones.Recomecar, maxLinhas = 1) {
                            val p = player
                            if (p != null && atual != null) {
                                p.seekTo(0f)
                                p.play()
                                tocando = true
                            }
                        }
                    },
                    // Medidos: em 320 e 360 dp com a letra em 130% o segundo virava "Do com…"; sem caber, um embaixo do outro.
                    // mede com o rótulo mais largo ("Pausar"): o vídeo começar a tocar não troca lado a lado por empilhado
                    rotulos = "Pausar" to "Do começo", fonte = 18,
                )
                if (buscando) CarregandoOrfeu("Procurando vídeos…", compacto = true)
                aviso?.let { Text(it, fontSize = 18.sp, lineHeight = 24.sp, color = c.apoio) }
                erro?.let { CaixaAviso(it) }
                botaoYouTube()
                outrasVersoes()
                Text("Os vídeos tocam pelo player oficial do YouTube.", fontSize = 14.sp, color = c.apoio, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
