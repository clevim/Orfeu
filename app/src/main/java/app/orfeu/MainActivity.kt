package app.orfeu

import android.content.Intent
import android.graphics.Color as AColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.orfeu.data.Ajustes
import app.orfeu.data.AjustesRepo
import app.orfeu.data.Atualizador
import app.orfeu.data.Musica
import app.orfeu.data.NavegadorOculto
import app.orfeu.data.Rede
import app.orfeu.data.Repertorio
import app.orfeu.data.Tamanhos
import app.orfeu.ui.components.animacoesLigadas
import app.orfeu.ui.components.SimboloOrfeu
import app.orfeu.ui.screens.AfinadorTela
import app.orfeu.ui.screens.ABAS_APP
import app.orfeu.ui.screens.AjustesTela
import app.orfeu.ui.screens.AprenderTela
import app.orfeu.ui.screens.ExercicioTela
import app.orfeu.ui.screens.BarraAbas
import app.orfeu.ui.screens.BuscaTela
import app.orfeu.ui.screens.CifraTela
import app.orfeu.ui.screens.InicioTela
import app.orfeu.ui.screens.MusicaTela
import app.orfeu.ui.screens.GravacaoEscolhida
import app.orfeu.ui.screens.PdfTela
import app.orfeu.ui.screens.RepertorioTela
import app.orfeu.ui.screens.Rotas
import app.orfeu.ui.screens.YouTubeTela
import app.orfeu.ui.screens.receberPdf
import app.orfeu.ui.theme.LocalCores
import app.orfeu.ui.theme.OrfeuTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** PDF que chegou de outro app (WhatsApp, gerenciador de arquivos) e ainda não foi aberto. */
    private val pdfRecebido = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Só na primeira criação: ao girar a tela o mesmo PDF não abre de novo.
        if (savedInstanceState == null) pdfRecebido.value = pdfDoIntent(intent)
        enableEdgeToEdge()
        val repo = AjustesRepo(applicationContext)
        // O navegador oculto (para sites de cifra que recusam pedidos diretos) usa o contexto do app.
        Rede.contexto = applicationContext
        // Procura versão nova no GitHub em segundo plano (no máximo uma vez por dia; nunca segura a abertura).
        Atualizador.aoAbrir(applicationContext, repo)
        // ...e fica preso na janela desta tela, por baixo do conteúdo (sem janela o Chrome segura o JavaScript).
        NavegadorOculto.usarJanela(this)
        setContent {
            val ajustesLidos by repo.fluxo.collectAsState(initial = null)
            val repertorioPronto by Repertorio.pronto.collectAsState()
            val escopo = rememberCoroutineScope()
            LaunchedEffect(Unit) { Repertorio.carregar(applicationContext) }
            // No primeiro uso segue o tema do Android (claro ou escuro do sistema); depois que a pessoa mexe no
            // "Modo claro" dos Ajustes, vale a escolha dela. As telas recebem o tema já resolvido.
            val sistemaEscuro = isSystemInDarkTheme()
            val lidos = ajustesLidos
            val claro = if (lidos != null && lidos.temaEscolhido) lidos.claro else !sistemaEscuro
            val ajustes = lidos?.let { if (it.claro == claro) it else it.copy(claro = claro) }
            // Ícones da barra de cima e da de baixo escuros no modo creme e claros no modo azul,
            // seguindo o tema do app (e não o modo escuro do Android).
            DisposableEffect(claro) {
                val estilo = if (claro) {
                    SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(AColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = estilo, navigationBarStyle = estilo)
                onDispose { }
            }
            val letra = Tamanhos.letraApp.getOrElse(ajustes?.letra ?: 0) { 1f }
            OrfeuTheme(claro = claro, contraste = ajustes?.contraste ?: false, letra = letra) {
                if (ajustes == null || !repertorioPronto) {
                    // Um instante enquanto lê os ajustes e o repertório: as telas só abrem com tudo pronto
                    // (senão uma cifra salva reaberta depois do app fechado não acharia o texto).
                    Box(Modifier.fillMaxSize().background(LocalCores.current.fundo), contentAlignment = Alignment.Center) {
                        SimboloOrfeu(140.dp, descricao = "Orfeu")
                    }
                } else {
                    App(ajustes, pdfRecebido.value, { pdfRecebido.value = null }) { f -> escopo.launch { repo.mudar(f) } }
                }
            }
        }
    }

    // O app já estava aberto (singleTop) e chegou um PDF: abre por cima do que estiver na tela.
    // Voltou da tela "Instalar apps desconhecidos": se a permissão foi dada, segue a instalação.
    override fun onResume() {
        super.onResume()
        Atualizador.aoVoltar(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pdfDoIntent(intent)?.let { pdfRecebido.value = it }
    }

    override fun onDestroy() {
        NavegadorOculto.soltarJanela(this)
        super.onDestroy()
    }
}

/** O endereço do PDF de um "Abrir com" (ACTION_VIEW) ou "Compartilhar" (ACTION_SEND); null se não for PDF. */
private fun pdfDoIntent(i: Intent?): Uri? {
    if (i == null) return null
    val uri: Uri? = when (i.action) {
        Intent.ACTION_VIEW -> i.data
        // Ler o extra desempacota todos os extras do outro app: um Parcelable que só existe nele dá
        // BadParcelableException e fechava o Orfeu ao abrir. A versão tipada só a partir do 34 (no 33 ela
        // tem um defeito conhecido; o IntentCompat do AndroidX faz o mesmo corte).
        Intent.ACTION_SEND -> try {
            if (Build.VERSION.SDK_INT >= 34) {
                i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                i.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
            }
        } catch (e: RuntimeException) {
            null
        }
        else -> null
    }
    return uri?.takeIf { it.scheme == "content" || it.scheme == "file" }
}

private val ROTAS_ABAS = ABAS_APP.map { it.rota }.toSet()

/** Telas cheias (abrem por cima das abas, deslizando de leve da direita). */
private val TELAS_CHEIAS = setOf("musica", "cifra", "youtube", "pdf", "ajustes", "exercicio")

private fun cheia(e: NavBackStackEntry): Boolean = e.destination.route?.substringBefore('?') in TELAS_CHEIAS

private fun enc(s: String) = Uri.encode(s)

/**
 * Segura a navegação por um instante: um toque duplo (comum com a mão tremendo) não abre a mesma tela
 * duas vezes nem volta duas telas. Abrir e voltar contam separado: um "Voltar" logo seguido de "abrir outra"
 * não é engolido (antes os dois dividiam o mesmo relógio). Abrir só bloqueia a MESMA tela repetida.
 * Por tempo, e não pelo estado da tela, porque o resultado do seletor de PDF chega
 * antes de a tela voltar a ficar ativa.
 */
internal class Trava(private val relogio: () -> Long = { SystemClock.uptimeMillis() }) {
    private var ultimaAbertura = Long.MIN_VALUE / 2
    private var ultimaRota = ""
    private var ultimaVolta = Long.MIN_VALUE / 2

    /** Pode abrir [rota]? Não, se a mesma rota foi aberta há menos de [JANELA] ms. */
    fun podeAbrir(rota: String): Boolean {
        val agora = relogio()
        if (rota == ultimaRota && agora - ultimaAbertura < JANELA) return false
        ultimaRota = rota
        ultimaAbertura = agora
        return true
    }

    /** Pode voltar? Não, se já voltou há menos de [JANELA] ms (toque duplo no Voltar). */
    fun podeVoltar(): Boolean {
        val agora = relogio()
        if (agora - ultimaVolta < JANELA) return false
        ultimaVolta = agora
        // Depois de voltar, abrir de novo a mesma tela é um pedido novo.
        ultimaRota = ""
        return true
    }

    companion object {
        const val JANELA = 400L
    }
}

private fun NavHostController.abrir(trava: Trava, rota: String) {
    if (trava.podeAbrir(rota)) navigate(rota) { launchSingleTop = true }
}

/** Volta uma tela, sem nunca tirar a tela de Início (o que deixaria o app em branco). */
private fun NavHostController.voltarUma(trava: Trava) {
    if (previousBackStackEntry != null && trava.podeVoltar()) popBackStack()
}

/** Volta direto para a tela de Início, de qualquer tela cheia. */
private fun NavHostController.irInicio(trava: Trava) {
    if (previousBackStackEntry != null && trava.podeVoltar()) popBackStack(graph.findStartDestination().id, inclusive = false)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun App(ajustes: Ajustes, pdfRecebido: Uri?, pdfAberto: () -> Unit, mudar: ((Ajustes) -> Ajustes) -> Unit) {
    val c = LocalCores.current
    val nav = rememberNavController()
    val trava = remember { Trava() }
    val entrada by nav.currentBackStackEntryAsState()
    val rotaAtual = entrada?.destination?.route?.substringBefore('?')
    val rotas = remember(nav, trava) {
        Rotas(
            abrirCifra = { url, id -> nav.abrir(trava, "cifra?url=${enc(url ?: "")}&id=${enc(id ?: "")}&m=&v=&t=") },
            abrirPdf = { m -> nav.abrir(trava, "pdf?id=${enc(m.id)}&url=${enc(m.url)}&titulo=${enc(m.titulo)}") },
            buscar = { q -> irAba(nav, "cifras?q=${enc(q)}") },
            afinar = { irAba(nav, "afinar") },
            ouvir = { q -> nav.abrir(trava, "youtube?q=${enc(q)}&v=&t=") },
            ajustes = { nav.abrir(trava, "ajustes") },
            voltar = { nav.voltarUma(trava) },
            detalhe = { a ->
                val v = a.versoes.firstOrNull()
                if (v != null) nav.abrir(trava, "musica?url=${enc(v.url)}&t=${enc(a.titulo)}&a=${enc(a.artista)}")
            },
            // a cifra com o vídeo em cima; um PDF (sem cifra do Orfeu) só ouve
            ouvirCifra = { m ->
                if (m.fonte == "pdf" || m.texto.isBlank() && m.url.isBlank()) nav.abrir(trava, "youtube?q=${enc(m.titulo)}&v=&t=")
                else nav.abrir(trava, rotaTocarJunto(m))
            },
            inicio = { nav.irInicio(trava) },
        )
    }
    val ctx = LocalContext.current
    // PDF vindo do WhatsApp ou do gerenciador de arquivos: guarda uma cópia (a permissão de leitura
    // que o outro app dá acaba quando esta tela fecha) e abre o leitor de PDF.
    LaunchedEffect(pdfRecebido) {
        val uri = pdfRecebido ?: return@LaunchedEffect
        val m = receberPdf(ctx, uri)
        pdfAberto()
        nav.navigate("pdf?id=${enc(m.id)}&url=${enc(m.url)}&titulo=${enc(m.titulo)}") { launchSingleTop = true }
    }
    Scaffold(
        containerColor = c.fundo,
        contentColor = c.texto,
        bottomBar = {
            if (rotaAtual in ROTAS_ABAS) {
                BarraAbas(ABAS_APP.indexOfFirst { it.rota == rotaAtual }) { i -> irAba(nav, ABAS_APP[i].rota) }
            }
        },
    ) { pad ->
        Box(
            Modifier.fillMaxSize().background(c.fundo).padding(pad).consumeWindowInsets(pad)
                // Com o teclado aberto, a tela encolhe acima dele (o app desenha atrás das barras do sistema).
                .imePadding(),
        ) {
            // Telas cheias entram deslizando 1/8 da largura com fade (250 ms) e o Voltar faz o inverso;
            // trocar de aba é só um fade de 150 ms. Com "Remover animações", troca direto.
            val anima = animacoesLigadas()
            val t = if (anima) 250 else 0
            val tAba = if (anima) 150 else 0
            NavHost(
                nav, startDestination = "inicio",
                enterTransition = {
                    if (!anima) EnterTransition.None
                    else if (cheia(targetState)) slideInHorizontally(tween(t)) { it / 8 } + fadeIn(tween(t)) else fadeIn(tween(tAba))
                },
                exitTransition = {
                    if (!anima) ExitTransition.None
                    else if (cheia(targetState)) slideOutHorizontally(tween(t)) { -it / 8 } + fadeOut(tween(t)) else fadeOut(tween(tAba))
                },
                popEnterTransition = {
                    if (!anima) EnterTransition.None
                    else if (cheia(initialState)) slideInHorizontally(tween(t)) { -it / 8 } + fadeIn(tween(t)) else fadeIn(tween(tAba))
                },
                popExitTransition = {
                    if (!anima) ExitTransition.None
                    else if (cheia(initialState)) slideOutHorizontally(tween(t)) { it / 8 } + fadeOut(tween(t)) else fadeOut(tween(tAba))
                },
            ) {
                composable("inicio") { InicioTela(rotas, ajustes, mudar) }
                composable("cifras?q={q}", arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" })) {
                    BuscaTela(it.arguments?.getString("q") ?: "", rotas)
                }
                composable("afinar") { AfinadorTela(ajustes) }
                composable(
                    "musica?url={url}&t={t}&a={a}",
                    arguments = listOf(
                        navArgument("url") { type = NavType.StringType; defaultValue = "" },
                        navArgument("t") { type = NavType.StringType; defaultValue = "" },
                        navArgument("a") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { e ->
                    MusicaTela(
                        e.arguments?.getString("url").orEmpty(), e.arguments?.getString("t").orEmpty(),
                        e.arguments?.getString("a").orEmpty(), ajustes, rotas, mudar,
                    )
                }
                composable("aprender") { AprenderTela(ajustes, mudar) { q -> nav.abrir(trava, "exercicio?q=${enc(q)}") } }
                composable("exercicio?q={q}", arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" })) { e ->
                    ExercicioTela(e.arguments?.getString("q").orEmpty(), ajustes, { nav.voltarUma(trava) }, rotas.inicio)
                }
                composable("repertorio") { RepertorioTela(rotas) }
                composable("ajustes") { AjustesTela(ajustes, mudar, { nav.voltarUma(trava) }, inicio = rotas.inicio) }
                composable(
                    "cifra?url={url}&id={id}&m={m}&v={v}&t={t}",
                    arguments = listOf(
                        navArgument("url") { type = NavType.StringType; defaultValue = "" },
                        navArgument("id") { type = NavType.StringType; defaultValue = "" },
                        // "Tocar com a música": a cifra abre com o vídeo em cima (a gravação v, do segundo t)
                        navArgument("m") { type = NavType.StringType; defaultValue = "" },
                        navArgument("v") { type = NavType.StringType; defaultValue = "" },
                        navArgument("t") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { e ->
                    val url = e.arguments?.getString("url").orEmpty().ifEmpty { null }
                    val id = e.arguments?.getString("id").orEmpty().ifEmpty { null }
                    CifraTela(
                        url, id, ajustes, voltar = { nav.voltarUma(trava) },
                        inicio = rotas.inicio, mudarAjustes = mudar,
                        comMusica = e.arguments?.getString("m") == "1",
                        videoId = e.arguments?.getString("v").orEmpty().takeIf { RE_VIDEO.matches(it) }.orEmpty(),
                        videoEm = e.arguments?.getString("t")?.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f } ?: 0f,
                    )
                }
                composable(
                    "pdf?id={id}&url={url}&titulo={titulo}",
                    arguments = listOf(
                        navArgument("id") { type = NavType.StringType; defaultValue = "" },
                        navArgument("url") { type = NavType.StringType; defaultValue = "" },
                        navArgument("titulo") { type = NavType.StringType; defaultValue = "PDF" },
                    ),
                ) { e ->
                    val id = e.arguments?.getString("id").orEmpty()
                    val url = e.arguments?.getString("url").orEmpty()
                    val m = (if (id.isEmpty()) null else Repertorio.achar(id))
                        ?: Repertorio.acharPorUrl(url)
                        ?: Musica(
                            id = id.ifEmpty { "pdf" }, titulo = e.arguments?.getString("titulo").orEmpty().ifEmpty { "PDF" }, fonte = "pdf",
                            url = url,
                        )
                    PdfTela(
                        m, ajustes, { nav.voltarUma(trava) }, inicio = rotas.inicio,
                        // Uma música só convertida do PDF: abre direto na cifra (no lugar do PDF).
                        abrirCifra = { id -> nav.popBackStack(); rotas.abrirCifra(null, id) },
                        irRepertorio = { irAba(nav, "repertorio") },
                    )
                }
                composable(
                    "youtube?q={q}&v={v}&t={t}",
                    arguments = listOf(
                        navArgument("q") { type = NavType.StringType; defaultValue = "" },
                        navArgument("v") { type = NavType.StringType; defaultValue = "" },
                        navArgument("t") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { e ->
                    // só ouvir (do Início): a cifra com o vídeo agora é a própria tela da cifra
                    YouTubeTela(
                        e.arguments?.getString("q").orEmpty(), { nav.voltarUma(trava) }, inicio = rotas.inicio,
                        videoId = e.arguments?.getString("v").orEmpty().takeIf { RE_VIDEO.matches(it) }.orEmpty(),
                        inicioEm = e.arguments?.getString("t")?.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f } ?: 0f,
                    )
                }
            }
        }
    }
}

/** id de vídeo do YouTube (11 caracteres). */
private val RE_VIDEO = Regex("^[A-Za-z0-9_-]{11}$")

/**
 * Rota do "Tocar com a música" para [m]: a própria tela da cifra, com o vídeo em cima (uma cifra só, com ou sem
 * vídeo), a gravação escolhida no Ouvir junto da página da música e onde a pessoa parou de ouvir. A cifra não salva
 * abre pelo endereço (a mesma versão, com as outras versões no Ajustar); a salva, pelo id.
 */
private fun rotaTocarJunto(m: Musica): String {
    val salva = Repertorio.lista.value.firstOrNull { it.id == m.id }
    val g = GravacaoEscolhida.de(m.titulo, m.artista)
    val v = g?.video?.id.orEmpty()
    val t = g?.segundo?.takeIf { it > 0f }?.let { "%.1f".format(java.util.Locale.ROOT, it) }.orEmpty()
    val url = salva?.url ?: m.url
    return "cifra?url=${enc(url)}&id=${enc(salva?.id.orEmpty())}&m=1&v=${enc(v)}&t=${enc(t)}"
}

/** Vai para uma aba guardando o estado das outras (cada aba volta como estava). */
private fun irAba(nav: NavHostController, rota: String) {
    nav.navigate(rota) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = !rota.contains('?')
    }
}
