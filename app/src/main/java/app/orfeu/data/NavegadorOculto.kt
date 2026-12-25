package app.orfeu.data

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import kotlin.coroutines.resume

/**
 * Abre a página num navegador de verdade (WebView, o mesmo Chrome do celular), sem mostrar nada,
 * e devolve o HTML depois que ela carregou.
 *
 * Por quê: alguns sites de cifra recusam (erro 403) pedidos que não vêm de um navegador
 * ou mostram primeiro uma checagem em JavaScript ("Just a moment..."). O WebView roda essa
 * checagem como qualquer navegador e chega à página da cifra. O Orfeu só lê o texto da cifra
 * e mostra no motor dele; a página nunca aparece para a pessoa.
 */
object NavegadorOculto {
    private val principal = Handler(Looper.getMainLooper())

    /** Sinais de que a página ainda é a checagem anti-robô, e não a página de verdade. */
    private val CHECAGEM = listOf("challenge-platform", "cf-chl", "Just a moment", "Checking your browser", "Um momento")

    fun ehChecagem(html: String): Boolean = CHECAGEM.any { html.contains(it, ignoreCase = true) } && !html.contains("<pre", ignoreCase = true)

    suspend fun baixar(ctx: Context, url: String, limiteMs: Long = 25_000): String? = withContext(Dispatchers.Main) {
        withTimeoutOrNull(limiteMs) { carregar(ctx.applicationContext, url) }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun carregar(ctx: Context, url: String): String = suspendCancellableCoroutine { cont ->
        val web = WebView(ctx)
        var terminou = false
        fun fim(html: String?) {
            if (terminou) return
            terminou = true
            principal.post {
                web.stopLoading()
                web.destroy()
            }
            if (cont.isActive) cont.resume(html.orEmpty())
        }
        cont.invokeOnCancellation { principal.post { if (!terminou) { terminou = true; web.stopLoading(); web.destroy() } } }

        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.loadsImagesAutomatically = false
        web.settings.blockNetworkImage = true
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)

        var tentativas = 0
        fun lerQuandoPronta() {
            web.evaluateJavascript("(function(){return document.documentElement.outerHTML;})()") { bruto ->
                val html = runCatching { JSONArray("[$bruto]").getString(0) }.getOrNull().orEmpty()
                if (html.isNotBlank() && !ehChecagem(html)) {
                    fim(html)
                } else if (++tentativas < 20) {
                    // ainda na checagem: o próprio site recarrega sozinho; olha de novo daqui a pouco
                    principal.postDelayed({ if (!terminou) lerQuandoPronta() }, 800)
                } else {
                    fim(null)
                }
            }
        }
        web.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, u: String?, favicon: Bitmap?) {}
            override fun onPageFinished(view: WebView?, u: String?) {
                if (!terminou) principal.postDelayed({ if (!terminou) lerQuandoPronta() }, 400)
            }
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                // só segue redirecionamentos http(s) do próprio carregamento; nada de abrir apps
                val esquema = request?.url?.scheme.orEmpty()
                return esquema != "http" && esquema != "https"
            }
            override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {}
        }
        web.loadUrl(url, mapOf("Accept-Language" to "pt-BR,pt;q=0.9"))
    }
}
