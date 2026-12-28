package app.orfeu

import android.graphics.Color as AColor
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import app.orfeu.data.Musica
import app.orfeu.data.NavegadorOculto
import app.orfeu.data.Rede
import app.orfeu.data.Repertorio
import app.orfeu.data.Tamanhos
import app.orfeu.ui.components.Icones
import app.orfeu.ui.components.SimboloOrfeu
import app.orfeu.ui.screens.AfinadorTela
import app.orfeu.ui.screens.AjustesTela
import app.orfeu.ui.screens.BuscaTela
import app.orfeu.ui.screens.CifraTela
import app.orfeu.ui.screens.InicioTela
import app.orfeu.ui.screens.MusicaTela
import app.orfeu.ui.screens.PdfTela
import app.orfeu.ui.screens.RepertorioTela
import app.orfeu.ui.screens.Rotas
import app.orfeu.ui.screens.YouTubeTela
import app.orfeu.ui.theme.LocalCores
import app.orfeu.ui.theme.OrfeuTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = AjustesRepo(applicationContext)
        // O navegador oculto (para sites de cifra que recusam pedidos diretos) usa o contexto do app.
        Rede.contexto = applicationContext
        // ...e fica preso na janela desta tela, por baixo do conteúdo (sem janela o Chrome segura o JavaScript).
        NavegadorOculto.usarJanela(this)
        setContent {
            val ajustesLidos by repo.fluxo.collectAsState(initial = null)
            val repertorioPronto by Repertorio.pronto.collectAsState()
            val escopo = rememberCoroutineScope()
            LaunchedEffect(Unit) { Repertorio.carregar(applicationContext) }
            val ajustes = ajustesLidos
            val claro = ajustes?.claro ?: false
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
                    App(ajustes) { f -> escopo.launch { repo.mudar(f) } }
                }
            }
        }
    }

    override fun onDestroy() {
        NavegadorOculto.soltarJanela(this)
        super.onDestroy()
    }
}

private data class Aba(val rota: String, val nome: String, val icone: ImageVector)

private val ABAS = listOf(
    Aba("inicio", "Início", Icones.Casa),
    Aba("cifras", "Cifras", Icones.Lupa),
    Aba("afinar", "Afinar", Icones.Afinar),
    Aba("repertorio", "Repertório", Icones.Coracao),
)
private val ROTAS_ABAS = ABAS.map { it.rota }.toSet()

private fun enc(s: String) = Uri.encode(s)

/**
 * Segura a navegação por um instante depois de cada troca de tela: um toque duplo
 * (comum com a mão tremendo) não abre a mesma tela duas vezes nem volta duas telas.
 * Por tempo, e não pelo estado da tela, porque o resultado do seletor de PDF chega
 * antes de a tela voltar a ficar ativa.
 */
private class Trava {
    private var ate = 0L
    fun pode(): Boolean {
        val agora = SystemClock.uptimeMillis()
        if (agora < ate) return false
        ate = agora + 600
        return true
    }
}

private fun NavHostController.abrir(trava: Trava, rota: String) {
    if (trava.pode()) navigate(rota) { launchSingleTop = true }
}

/** Volta uma tela, sem nunca tirar a tela de Início (o que deixaria o app em branco). */
private fun NavHostController.voltarUma(trava: Trava) {
    if (previousBackStackEntry != null && trava.pode()) popBackStack()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun App(ajustes: Ajustes, mudar: ((Ajustes) -> Ajustes) -> Unit) {
    val c = LocalCores.current
    val nav = rememberNavController()
    val trava = remember { Trava() }
    val entrada by nav.currentBackStackEntryAsState()
    val rotaAtual = entrada?.destination?.route?.substringBefore('?')
    val rotas = remember(nav, trava) {
        Rotas(
            abrirCifra = { url, id -> nav.abrir(trava, "cifra?url=${enc(url ?: "")}&id=${enc(id ?: "")}") },
            abrirPdf = { m -> nav.abrir(trava, "pdf?id=${enc(m.id)}&url=${enc(m.url)}&titulo=${enc(m.titulo)}") },
            buscar = { q -> irAba(nav, "cifras?q=${enc(q)}") },
            afinar = { irAba(nav, "afinar") },
            ouvir = { q -> nav.abrir(trava, "youtube?q=${enc(q)}&id=") },
            ajustes = { nav.abrir(trava, "ajustes") },
            voltar = { nav.voltarUma(trava) },
            detalhe = { a ->
                val v = a.versoes.firstOrNull()
                if (v != null) nav.abrir(trava, "musica?url=${enc(v.url)}&t=${enc(a.titulo)}&a=${enc(a.artista)}")
            },
            ouvirCifra = { m ->
                Repertorio.ultima.value = m
                val busca = if (m.artista.isNotEmpty()) "${m.titulo} ${m.artista}" else m.titulo
                nav.abrir(trava, "youtube?q=${enc(busca)}&id=${enc(m.id)}")
            },
        )
    }
    // O rótulo das abas cresce com as letras, mas até um limite para "Repertório" caber.
    val escala = LocalDensity.current.fontScale
    // O rótulo cresce com a letra do celular só até caber "Repertório" (testado em 320 e 360 dp até 200%).
    val tamRotulo = if (escala <= 1f) 15.sp else (14f / escala).sp
    Scaffold(
        containerColor = c.fundo,
        contentColor = c.texto,
        bottomBar = {
            if (rotaAtual in ROTAS_ABAS) {
                NavigationBar(containerColor = c.barra, contentColor = c.texto, tonalElevation = 0.dp) {
                    ABAS.forEach { a ->
                        NavigationBarItem(
                            selected = rotaAtual == a.rota,
                            onClick = { if (rotaAtual != a.rota) irAba(nav, a.rota) },
                            icon = { Icon(a.icone, contentDescription = null) },
                            label = { Text(a.nome, fontSize = tamRotulo, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = c.ouro, selectedTextColor = c.ouro, indicatorColor = c.ouro.copy(alpha = 0.18f),
                                unselectedIconColor = c.apoio, unselectedTextColor = c.apoio,
                            ),
                        )
                    }
                }
            }
        },
    ) { pad ->
        Box(
            Modifier.fillMaxSize().background(c.fundo).padding(pad).consumeWindowInsets(pad)
                // Com o teclado aberto, a tela encolhe acima dele (o app desenha atrás das barras do sistema).
                .imePadding(),
        ) {
            NavHost(
                nav, startDestination = "inicio",
                enterTransition = { fadeIn(tween(220)) },
                exitTransition = { fadeOut(tween(160)) },
            ) {
                composable("inicio") { InicioTela(rotas) }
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
                        e.arguments?.getString("a").orEmpty(), ajustes, rotas,
                    )
                }
                composable("repertorio") { RepertorioTela(rotas) }
                composable("ajustes") { AjustesTela(ajustes, mudar) { nav.voltarUma(trava) } }
                composable(
                    "cifra?url={url}&id={id}",
                    arguments = listOf(
                        navArgument("url") { type = NavType.StringType; defaultValue = "" },
                        navArgument("id") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { e ->
                    val url = e.arguments?.getString("url").orEmpty().ifEmpty { null }
                    val id = e.arguments?.getString("id").orEmpty().ifEmpty { null }
                    CifraTela(url, id, ajustes, { nav.voltarUma(trava) }) { m ->
                        val busca = if (m.artista.isNotEmpty()) "${m.titulo} ${m.artista}" else m.titulo
                        // Guarda a cifra que está na tela para o YouTube mostrar a mesma (salva ou não).
                        Repertorio.ultima.value = m
                        nav.abrir(trava, "youtube?q=${enc(busca)}&id=${enc(m.id)}")
                    }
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
                    PdfTela(m, ajustes) { nav.voltarUma(trava) }
                }
                composable(
                    "youtube?q={q}&id={id}",
                    arguments = listOf(
                        navArgument("q") { type = NavType.StringType; defaultValue = "" },
                        navArgument("id") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { e ->
                    val id = e.arguments?.getString("id").orEmpty()
                    // achar() já olha o repertório e, se não estiver salva, a última cifra aberta.
                    val m = if (id.isEmpty()) null else Repertorio.achar(id)
                    YouTubeTela(e.arguments?.getString("q").orEmpty(), m, ajustes) { nav.voltarUma(trava) }
                }
            }
        }
    }
}

/** Vai para uma aba guardando o estado das outras (cada aba volta como estava). */
private fun irAba(nav: NavHostController, rota: String) {
    nav.navigate(rota) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = !rota.contains('?')
    }
}
