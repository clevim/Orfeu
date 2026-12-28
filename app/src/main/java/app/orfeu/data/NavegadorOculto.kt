package app.orfeu.data

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.io.IOException
import java.lang.ref.WeakReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Abre a página num navegador de verdade (WebView, o mesmo Chrome do celular), sem mostrar nada,
 * e devolve o HTML depois que ela carregou.
 *
 * Por quê: alguns sites de cifra recusam (erro 403) pedidos que não vêm de um navegador
 * ou mostram primeiro uma checagem em JavaScript ("Just a moment..."). O WebView roda essa
 * checagem como qualquer navegador e chega à página da cifra. O Orfeu só lê o texto da cifra
 * e mostra no motor dele; a página nunca aparece para a pessoa.
 *
 * O WebView fica preso na janela do app, por baixo de todo o conteúdo (coberto pela tela do app,
 * sem receber toques nem aparecer para o leitor de tela). Solto, sem janela, o Chrome trata a
 * página como escondida: segura os temporizadores e não roda os quadros de animação, e a
 * checagem anti-robô podia não terminar.
 */
object NavegadorOculto {
    /** Fila da thread principal (criada na hora: assim os testes de lógica, sem Android, usam o resto do objeto). */
    private val principal: Handler get() = Handler(Looper.getMainLooper())

    /** Desfaz o texto que o WebView devolve (páginas de 1 a 2 MB) fora da thread principal, para a tela não engasgar. */
    private val decodificador by lazy { java.util.concurrent.Executors.newSingleThreadExecutor() }

    /** A tela do app aberta agora (posta pela MainActivity), para prender o WebView na janela dela. */
    @Volatile
    private var janela: WeakReference<Activity>? = null

    fun usarJanela(a: Activity) {
        janela = WeakReference(a)
    }

    fun soltarJanela(a: Activity) {
        if (janela?.get() === a) janela = null
    }

    /** Sinais de que a página ainda é a checagem anti-robô, e não a página de verdade. */
    private val CHECAGEM = listOf(
        "challenge-platform", "cf-chl", "_cf_chl", "Just a moment", "Checking your browser", "Um momento",
        "Verifying you are human", "Verificando se você é humano", "cf-error-details", "Attention Required!",
    )

    private val ERROS_DE_REDE = setOf(
        WebViewClient.ERROR_HOST_LOOKUP, WebViewClient.ERROR_CONNECT, WebViewClient.ERROR_TIMEOUT,
        WebViewClient.ERROR_IO, WebViewClient.ERROR_FAILED_SSL_HANDSHAKE,
    )

    fun ehChecagem(html: String): Boolean = CHECAGEM.any { html.contains(it, ignoreCase = true) } && !html.contains("<pre", ignoreCase = true)

    /**
     * HTML da página, ou null se não deu (tempo esgotado, WebView indisponível).
     * Página que não existe ou bloqueio do site: ErroHttp. Sem internet: IOException.
     */
    suspend fun baixar(ctx: Context, url: String, limiteMs: Long = 25_000): String? = withContext(Dispatchers.Main) {
        withTimeoutOrNull(limiteMs) { carregar(ctx.applicationContext, url) }
    }

    /** WebView que nunca reage a toques (fica por baixo da tela do app). */
    private class WebSemToque(ctx: Context) : WebView(ctx) {
        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent?): Boolean = false
        override fun dispatchTouchEvent(event: MotionEvent?): Boolean = false
    }

    private fun prender(web: WebView): Boolean {
        val a = janela?.get() ?: return false
        if (a.isFinishing || a.isDestroyed) return false
        val raiz = a.window?.decorView as? ViewGroup ?: return false
        return runCatching {
            web.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            web.isFocusable = false
            web.isFocusableInTouchMode = false
            // Não mexe nas margens das barras do sistema: até o Android 10, quem vem antes na janela
            // e "consome" as margens deixa a tela do app sem elas.
            web.setOnApplyWindowInsetsListener { _, insets -> insets }
            // Índice 0: desenhado antes (por baixo) do conteúdo do app, que tem fundo e o cobre.
            raiz.addView(web, 0, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            true
        }.getOrDefault(false)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun carregar(ctx: Context, url: String): String? = suspendCancellableCoroutine { cont ->
        val web: WebView = try {
            WebSemToque(ctx)
        } catch (e: Throwable) {
            // WebView sendo atualizado ou ausente no celular: segue sem ele. Throwable: durante a atualização
            // pela Play Store a biblioteca nativa do WebView pode faltar (UnsatisfiedLinkError, que é Error).
            cont.resume(null)
            return@suspendCancellableCoroutine
        }
        var terminou = false
        fun desmontar() {
            runCatching { web.stopLoading() }
            runCatching { (web.parent as? ViewGroup)?.removeView(web) }
            runCatching { web.destroy() }
        }
        fun fim(html: String?, erro: Throwable? = null) {
            if (terminou) return
            terminou = true
            principal.post { desmontar() }
            if (!cont.isActive) return
            if (erro != null) cont.resumeWithException(erro) else cont.resume(html)
        }
        cont.invokeOnCancellation { principal.post { if (!terminou) { terminou = true; desmontar() } } }

        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.loadsImagesAutomatically = false
        web.settings.blockNetworkImage = true
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        if (!prender(web)) {
            // Sem janela: ao menos um tamanho de tela de celular (sem ele a página fica com 0 de largura).
            web.measure(
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
            )
            web.layout(0, 0, 1080, 1920)
        }

        // Código HTTP da página principal (0 = certo); zera a cada página nova (a checagem recarrega a página).
        var codigo = 0
        var lendo = false
        var tentativas = 0
        fun lerQuandoPronta() {
            if (terminou) return
            // Enquanto a página ainda está chegando (readyState "loading") devolve vazio: HTML pela metade não serve.
            web.evaluateJavascript("(function(){return document.readyState=='loading'?'':document.documentElement.outerHTML;})()") { bruto ->
                if (terminou) return@evaluateJavascript
                decodificador.execute {
                    val html = runCatching { JSONArray("[$bruto]").getString(0) }.getOrNull().orEmpty()
                    val pronta = html.isNotBlank() && !ehChecagem(html)
                    principal.post {
                        when {
                            terminou -> {}
                            // Página de erro do próprio site (bloqueio 403...): devolve o erro, não o HTML dela.
                            pronta -> if (codigo >= 400) fim(null, ErroHttp(codigo)) else fim(html)
                            // ainda na checagem: o próprio site recarrega sozinho; olha de novo daqui a pouco
                            ++tentativas < 20 -> principal.postDelayed({ lerQuandoPronta() }, 800)
                            else -> fim(null)
                        }
                    }
                }
            }
        }
        web.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, u: String?, favicon: Bitmap?) {
                codigo = 0
            }

            override fun onPageFinished(view: WebView?, u: String?) {
                // Pode vir mais de uma vez (redirecionamento, checagem que recarrega): um laço de leitura só.
                if (terminou || lendo) return
                lendo = true
                principal.postDelayed({ lerQuandoPronta() }, 400)
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                // só segue redirecionamentos http(s) do próprio carregamento; nada de abrir apps
                val esquema = request?.url?.scheme.orEmpty()
                return esquema != "http" && esquema != "https"
            }

            override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
                if (request?.isForMainFrame != true) return
                val c = errorResponse?.statusCode ?: return
                // 404/410 não muda esperando; 403/503 pode ser a checagem, que recarrega sozinha.
                if (c == 404 || c == 410) fim(null, ErroHttp(c)) else codigo = c
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                // Sem internet ou site fora do ar: avisa na hora, em vez de esperar o tempo todo.
                // Só os erros de rede de verdade: um carregamento trocado no meio (a checagem recarregando) não conta.
                if (request?.isForMainFrame != true || error?.errorCode !in ERROS_DE_REDE) return
                fim(null, IOException(error?.description?.toString() ?: "falha de rede"))
            }

            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                // Sem isto, quando o Android derruba o processo do WebView (falta de memória), o app inteiro fecha.
                fim(null)
                return true
            }
        }
        web.loadUrl(url, mapOf("Accept-Language" to "pt-BR,pt;q=0.9"))
        // O "terminou de carregar" só vem depois de todos os anúncios e imagens da página. A cifra já está
        // no HTML bem antes: começa a olhar em 1,5 s.
        principal.postDelayed({
            if (!terminou && !lendo) {
                lendo = true
                lerQuandoPronta()
            }
        }, 1500)
    }
}
