package app.orfeu

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import app.orfeu.data.Repertorio
import app.orfeu.ui.components.Icones
import app.orfeu.ui.screens.AfinadorTela
import app.orfeu.ui.screens.AjustesTela
import app.orfeu.ui.screens.BuscaTela
import app.orfeu.ui.screens.CifraTela
import app.orfeu.ui.screens.InicioTela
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
        setContent {
            val ajustes by repo.fluxo.collectAsState(initial = Ajustes())
            val escopo = rememberCoroutineScope()
            val ctx = LocalContext.current
            LaunchedEffect(Unit) { Repertorio.carregar(ctx) }
            OrfeuTheme(claro = ajustes.claro, contraste = ajustes.contraste) {
                App(ajustes) { escopo.launch { repo.salvar(it) } }
            }
        }
    }
}

private data class Aba(val rota: String, val nome: String, val icone: androidx.compose.ui.graphics.vector.ImageVector)

private val ABAS = listOf(
    Aba("inicio", "Início", Icones.Casa),
    Aba("cifras", "Cifras", Icones.Lupa),
    Aba("afinar", "Afinar", Icones.Afinar),
    Aba("repertorio", "Repertório", Icones.Coracao),
)

private fun enc(s: String) = Uri.encode(s)

@Composable
private fun App(ajustes: Ajustes, salvar: (Ajustes) -> Unit) {
    val c = LocalCores.current
    val nav = rememberNavController()
    val entrada by nav.currentBackStackEntryAsState()
    val rotaAtual = entrada?.destination?.route?.substringBefore('?')
    val rotas = remember(nav) {
        Rotas(
            abrirCifra = { url, id -> nav.navigate("cifra?url=${enc(url ?: "")}&id=${enc(id ?: "")}") },
            abrirPdf = { m -> nav.navigate("pdf?id=${enc(m.id)}&url=${enc(m.url)}&titulo=${enc(m.titulo)}") },
            buscar = { q -> irAba(nav, "cifras?q=${enc(q)}") },
            afinar = { irAba(nav, "afinar") },
            ouvir = { q -> nav.navigate("youtube?q=${enc(q)}&id=") },
            ajustes = { nav.navigate("ajustes") },
            voltar = { nav.popBackStack() },
        )
    }
    Scaffold(
        containerColor = c.fundo,
        bottomBar = {
            if (rotaAtual in ABAS.map { it.rota }) {
                NavigationBar(containerColor = c.barra) {
                    ABAS.forEach { a ->
                        NavigationBarItem(
                            selected = rotaAtual == a.rota,
                            onClick = { irAba(nav, a.rota) },
                            icon = { Icon(a.icone, contentDescription = null) },
                            label = { Text(a.nome, fontSize = 15.sp, fontWeight = FontWeight.Bold) },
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
        Box(Modifier.fillMaxSize().background(c.fundo).padding(pad)) {
            NavHost(nav, startDestination = "inicio") {
                composable("inicio") { InicioTela(rotas) }
                composable("cifras?q={q}", arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" })) {
                    BuscaTela(it.arguments?.getString("q") ?: "", rotas)
                }
                composable("afinar") { AfinadorTela(ajustes) }
                composable("repertorio") { RepertorioTela(rotas) }
                composable("ajustes") { AjustesTela(ajustes, salvar) { nav.popBackStack() } }
                composable(
                    "cifra?url={url}&id={id}",
                    arguments = listOf(
                        navArgument("url") { type = NavType.StringType; defaultValue = "" },
                        navArgument("id") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { e ->
                    val url = e.arguments?.getString("url").orEmpty().ifEmpty { null }
                    val id = e.arguments?.getString("id").orEmpty().ifEmpty { null }
                    CifraTela(url, id, ajustes, { nav.popBackStack() }) { m ->
                        val tom = if (m.artista.isNotEmpty()) "${m.titulo} ${m.artista}" else m.titulo
                        Repertorio.ultima.value = m
                        nav.navigate("youtube?q=${enc(tom)}&id=${enc(m.id)}")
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
                    val m = Repertorio.achar(id) ?: Musica(
                        id = id.ifEmpty { "pdf" }, titulo = e.arguments?.getString("titulo") ?: "PDF", fonte = "pdf",
                        url = e.arguments?.getString("url").orEmpty(),
                    )
                    PdfTela(m, ajustes) { nav.popBackStack() }
                }
                composable(
                    "youtube?q={q}&id={id}",
                    arguments = listOf(
                        navArgument("q") { type = NavType.StringType; defaultValue = "" },
                        navArgument("id") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { e ->
                    val id = e.arguments?.getString("id").orEmpty()
                    val m = if (id.isEmpty()) null else Repertorio.achar(id) ?: Repertorio.ultima.value?.takeIf { it.id == id }
                    YouTubeTela(e.arguments?.getString("q").orEmpty(), m, ajustes) { nav.popBackStack() }
                }
            }
        }
    }
}

private fun irAba(nav: NavHostController, rota: String) {
    nav.navigate(rota) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = !rota.contains('?')
    }
}
