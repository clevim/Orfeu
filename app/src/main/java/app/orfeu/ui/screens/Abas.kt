package app.orfeu.ui.screens

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.ui.semantics.clearAndSetSemantics
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import app.orfeu.ui.components.spCifra
import app.orfeu.ui.components.spAte
import app.orfeu.ui.components.letraGrande
import app.orfeu.ui.components.juntarInfo
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orfeu.R
import app.orfeu.data.Ajustes
import app.orfeu.data.Achado
import app.orfeu.data.Fontes
import app.orfeu.data.FONTE_PDF_CIFRA
import app.orfeu.data.Musica
import app.orfeu.data.Repertorio
import app.orfeu.data.Tamanhos
import app.orfeu.data.Texto
import app.orfeu.music.Acordes
import app.orfeu.ui.components.BotaoCartao
import app.orfeu.ui.components.BotaoOuro
import app.orfeu.ui.components.CartaoAcao
import app.orfeu.ui.components.CarregandoOrfeu
import app.orfeu.ui.components.Chip
import app.orfeu.ui.components.EntradaSuave
import app.orfeu.ui.components.SimboloOrfeu
import app.orfeu.ui.components.Ajustador
import app.orfeu.ui.components.DialogoRemover
import app.orfeu.ui.components.BotaoIcone
import app.orfeu.ui.components.TituloTela
import app.orfeu.ui.components.zeroLimpo
import app.orfeu.ui.components.rotuloTom
import app.orfeu.ui.components.textoVelocidade
import app.orfeu.ui.components.tamanhoIcone
import app.orfeu.ui.components.ALVO_MIN
import app.orfeu.ui.components.PASSO_CASCATA
import app.orfeu.ui.theme.Atkinson
import app.orfeu.ui.theme.BORDA
import app.orfeu.ui.theme.RAIO_BOTAO
import app.orfeu.ui.theme.RAIO_CARTAO
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.selection.selectable
import app.orfeu.ui.theme.BORDA_SELECAO
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.NavigationBar
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import app.orfeu.ui.components.toqueVivo
import app.orfeu.ui.components.Icones
import app.orfeu.ui.components.LinhaInterruptor
import app.orfeu.ui.components.Louro
import app.orfeu.ui.components.Titulo
import app.orfeu.ui.components.BarraVoltarInicio
import app.orfeu.ui.theme.AtkinsonMono
import app.orfeu.ui.theme.*
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.fillMaxHeight
import app.orfeu.ui.components.*
import app.orfeu.ui.theme.LocalCores
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

/** Ações de navegação que as telas pedem para o app. */
class Rotas(
    val abrirCifra: (url: String?, id: String?) -> Unit,
    val abrirPdf: (Musica) -> Unit,
    val buscar: (String) -> Unit,
    val afinar: () -> Unit,
    val ouvir: (String) -> Unit,
    val ajustes: () -> Unit,
    val voltar: () -> Unit,
    /** página da música escolhida na busca (com as versões de todos os sites) */
    val detalhe: (Achado) -> Unit = {},
    /** tocar o YouTube com esta cifra embaixo */
    val ouvirCifra: (Musica) -> Unit = {},
    /** volta direto para a tela de Início (botão "Início" das telas cheias) */
    val inicio: () -> Unit = {},
)

/** "1 música" / "3 músicas". */
private fun quantos(n: Int, um: String, varios: String) = if (n == 1) "1 $um" else "$n $varios"

/** Abre uma música salva do jeito certo (PDF no leitor de PDF, o resto na tela da cifra). */
private fun abrirMusica(r: Rotas, m: Musica) {
    if (m.fonte == "pdf") r.abrirPdf(m) else r.abrirCifra(m.url.ifEmpty { null }, m.id)
}

@Composable
fun lancadorVoz(aoOuvir: (String) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val l = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let(aoOuvir)
        }
    }
    return {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale o nome da música")
        try {
            l.launch(i)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(ctx, "Este celular não tem reconhecimento de voz.", Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
fun lancadorPdf(aoEscolher: (Musica) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val l = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            // Permissão que vale depois de fechar o app: assim o PDF salvo abre de novo amanhã.
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val nome = runCatching {
                ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cur ->
                    if (cur.moveToFirst()) cur.getString(0) else null
                }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Cifra em PDF"
            val titulo = nome.replace(Regex("\\.pdf$", RegexOption.IGNORE_CASE), "").ifBlank { "Cifra em PDF" }
            val m = Repertorio.acharPorUrl(uri.toString()) ?: Musica(titulo = titulo, artista = "PDF", fonte = "pdf", url = uri.toString())
            escopo.launch { Repertorio.salvar(m) }
            aoEscolher(m)
        }
    }
    return {
        try {
            l.launch(arrayOf("application/pdf"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(ctx, "Este celular não tem um app para escolher arquivos.", Toast.LENGTH_LONG).show()
        }
    }
}

/**
 * Campo de busca com os botões "Procurar" e "Falar" embaixo, sempre à vista
 * (antes só a lupa do teclado procurava, e quem não sabia disso ficava parada no campo).
 */
@Composable
fun CampoBusca(valor: String, aoMudar: (String) -> Unit, aoBuscar: () -> Unit, aoFalar: () -> Unit, ajuda: String = "Nome da música ou cantor") {
    val c = LocalCores.current
    val foco = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // A letra digitada cresce com a do celular até 160%; mais que isso o campo mostrava só 6 letras.
        val tamCampo = spAte(19f, 1.6f)
        OutlinedTextField(
            value = valor, onValueChange = aoMudar, modifier = Modifier.fillMaxWidth().heightIn(min = 62.dp),
            // Numa linha só: com letra grande o texto de ajuda quebrava e o campo dobrava de altura.
            // Com a letra grande só "Música": "Nome da música" virava "Nome da m…".
            placeholder = {
                val e = LocalDensity.current.fontScale
                val opcoes = when {
                    letraGrande() -> listOf("Música")
                    e > 1.1f -> listOf("Nome da música", "Música")
                    else -> listOf(ajuda, "Nome da música", "Música")
                }
                // O mais longo que couber inteiro: em 320 dp a ajuda inteira virava "Nome da música ou ca…".
                val medidor = rememberTextMeasurer()
                val estilo = Tipo.corpo.copy(fontSize = tamCampo)
                BoxWithConstraints {
                    val cabe = opcoes.firstOrNull { medidor.measure(it, estilo, maxLines = 1, softWrap = false).size.width <= constraints.maxWidth } ?: opcoes.last()
                    Text(cabe, style = Tipo.corpo, fontSize = tamCampo, color = c.apoio, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            leadingIcon = { Icon(Icones.Lupa, contentDescription = null, tint = c.apoio) },
            trailingIcon = if (valor.isNotEmpty()) {
                {
                    IconButton(onClick = { aoMudar("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Apagar o que foi escrito", tint = c.apoio)
                    }
                }
            } else {
                null
            },
            textStyle = Tipo.corpo.copy(fontSize = tamCampo, color = c.texto),
            singleLine = true, shape = RoundedCornerShape(RAIO_BOTAO),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, capitalization = KeyboardCapitalization.Sentences),
            keyboardActions = KeyboardActions(onSearch = { foco.clearFocus(); aoBuscar() }),
            colors = OutlinedTextFieldDefaults.colors(
                // Campo é controle: contorno de filete (bronze só com o foco), fundo Jacarandá.
                focusedBorderColor = c.bronze, unfocusedBorderColor = c.filete, focusedContainerColor = c.sup, unfocusedContainerColor = c.sup,
                cursorColor = c.bronze, focusedTextColor = c.texto, unfocusedTextColor = c.texto,
            ),
        )
        // Lado a lado; com a letra grande, um embaixo do outro.
        ParDeBotoes(
            { BotaoOuro("Procurar", it, altura = 56.dp, fonte = 19, icone = Icones.Lupa) { foco.clearFocus(); aoBuscar() } },
            { BotaoCartao("Falar", it, altura = 56.dp, fonte = 19, descricao = "Falar o nome da música", icone = Icones.Microfone) { foco.clearFocus(); aoFalar() } },
            pesos = 1.85f to 1f, rotulos = "Procurar" to "Falar",
        )
    }
}

@Composable
fun InicioTela(r: Rotas, ajustes: Ajustes? = null, mudar: (((Ajustes) -> Ajustes) -> Unit)? = null) {
    val c = LocalCores.current
    var q by rememberSaveable { mutableStateOf("") }
    val falar = lancadorVoz { q = it; r.buscar(it) }
    val pdf = lancadorPdf(r.abrirPdf)
    val ultima by Repertorio.ultima.collectAsState()
    val hora = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val saudacao = when (hora) { in 5..11 -> "Bom dia."; in 12..17 -> "Boa tarde."; else -> "Boa noite." }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = MARGEM, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SimboloOrfeu(48.dp)
            Spacer(Modifier.width(10.dp))
            // A marca: ORFEU em Literata espaçada. Cresce pouco com a letra (no dobro, empurrava o "Ajustes").
            Text("ORFEU", style = Tipo.marca, fontSize = spAte(19f, 1.15f), color = c.texto, maxLines = 1, softWrap = false)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            BotaoQuadrado(Icones.Engrenagem, "Ajustes", onClick = r.ajustes)
        }
        Spacer(Modifier.height(24.dp))
        // Saudação em Literata, caixa mista (com teto: no dobro, quebrava e empurrava a busca para baixo).
        Text(saudacao, style = Tipo.tituloTela, fontSize = spAte(38f, 1.3f), lineHeight = spAte(44f, 1.3f), color = c.texto, modifier = Modifier.semantics { heading() })
        if (!letraGrande()) Text("O que vamos tocar hoje?", style = Tipo.corpo, color = c.apoio)
        Spacer(Modifier.height(16.dp))
        CampoBusca(q, { q = it }, { if (q.isNotBlank()) r.buscar(q.trim()) }, falar)
        // Versão nova do Orfeu (só quando a procura automática achou e a pessoa não tocou "Depois").
        AvisoAtualizacao(ajustes, mudar, Modifier.padding(top = 20.dp))
        // A última música logo abaixo da busca: é o que a pessoa mais quer de volta no dia seguinte.
        ultima?.let { u ->
            Spacer(Modifier.height(28.dp))
            EntradaSuave(0) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Cota("Continuar tocando")
                    EtiquetaUltima(u) { abrirMusica(r, u) }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
        EntradaSuave(PASSO_CASCATA) { Cota("Ferramentas") }
        Spacer(Modifier.height(2.dp))
        EntradaSuave(PASSO_CASCATA) { LinhaFerramenta(Icones.Afinar, "Afinar o instrumento", app.orfeu.tuner.nomesDosInstrumentos(), tituloCurto = "Afinar", onClick = r.afinar) }
        EntradaSuave(PASSO_CASCATA * 2) {
            Column {
                LinhaFerramenta(Icones.Pdf, "Abrir PDF", "Uma cifra em PDF guardada no celular", onClick = pdf)
                AjudaPdf(Modifier.padding(top = 8.dp, bottom = 4.dp))
            }
        }
        // Com uma música aberta antes, o YouTube já abre procurando por ela (e com a cifra dela embaixo).
        val u = ultima
        EntradaSuave(PASSO_CASCATA * 3) {
            if (u != null) {
                LinhaFerramenta(Icones.Video, "Ouvir no YouTube", "Para tocar junto: ${u.titulo}", tituloCurto = "YouTube") { r.ouvirCifra(u) }
            } else {
                LinhaFerramenta(Icones.Video, "Ouvir no YouTube", "Para tocar junto", tituloCurto = "YouTube") { r.ouvir("") }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/**
 * "Continuar tocando": a etiqueta do luthier com a última música (o que está colado dentro do violão).
 * Ficha em mono em cima, nome em Literata, cantor, a peça "Tom G" e o botão Tocar.
 */
@Composable
private fun EtiquetaUltima(u: Musica, abrir: () -> Unit) {
    val c = LocalCores.current
    val pdf = u.fonte == "pdf"
    Etiqueta {
        val ficha = juntarInfo(listOf(if (pdf) "PDF" else "Cifra", Fontes.nome(u.fonte).takeIf { !pdf }.orEmpty())).uppercase()
        Text(ficha, style = Tipo.ficha, fontSize = spAte(14f, 1.3f), color = c.apoio)
        Spacer(Modifier.height(4.dp))
        Text(zeroLimpo(u.titulo), style = Tipo.titulo28, fontSize = spAte(28f, 1.3f), lineHeight = spAte(33f, 1.3f), color = c.texto, modifier = Modifier.semantics { heading() })
        val artista = u.artista.takeIf { !pdf }.orEmpty()
        val tom = tomSalvo(u)
        val botao: @Composable (Modifier) -> Unit = { m ->
            BotaoOuro(if (pdf) "Abrir" else "Tocar", m, altura = 52.dp, fonte = 18, icone = Icones.Tocar, maxLinhas = 1, onClick = abrir)
        }
        if (letraGrande()) {
            if (artista.isNotEmpty()) Text(zeroLimpo(artista), style = Tipo.apoio, fontSize = 17.sp, color = c.apoio)
            if (tom != null) { Spacer(Modifier.height(6.dp)); Peca("Tom $tom") }
            Spacer(Modifier.height(10.dp))
            botao(Modifier.fillMaxWidth())
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (artista.isNotEmpty()) Text(zeroLimpo(artista), style = Tipo.apoio, fontSize = 17.sp, color = c.apoio)
                    if (tom != null) Peca("Tom $tom")
                }
                Spacer(Modifier.width(8.dp))
                botao(Modifier.widthIn(min = 112.dp))
            }
        }
    }
}

/** "você baixou 1 tom" / "você subiu meio tom"; null no tom original. */
private fun mudancaDeTom(m: Musica): String? {
    val t = Acordes.normalizarTransposicao(m.transposicao)
    if (t == 0) return null
    val quanto = Acordes.descreverTransposicao(t).removeSuffix(" acima").removeSuffix(" abaixo")
    return if (t < 0) "você baixou $quanto" else "você subiu $quanto"
}

/** Quantas músicas a busca mostra de cada vez ("Ver mais" mostra outras tantas). */
private const val POR_VEZ = 12

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuscaTela(inicial: String, r: Rotas) {
    val c = LocalCores.current
    var q by rememberSaveable { mutableStateOf(inicial) }
    var aba by rememberSaveable { mutableStateOf(0) }
    var feita by rememberSaveable { mutableStateOf("") }
    // A lista não sobrevive à ida para a página da música (a tela sai da composição): volta da última busca guardada.
    var resultados by remember { mutableStateOf(Fontes.buscaGuardada(feita)) }
    var buscando by remember { mutableStateOf(false) }
    /** sites que ainda não responderam (os resultados aparecem aos poucos, sem esperar o mais lento) */
    var faltam by remember { mutableStateOf(0) }
    var erro by remember { mutableStateOf<String?>(null) }
    var colar by rememberSaveable { mutableStateOf(false) }
    var tarefa by remember { mutableStateOf<Job?>(null) }
    // Saveable: ao voltar da página da música (aberta depois de um "Ver mais"), a lista continua do mesmo
    // tamanho e a rolagem volta para a música que estava na tela (antes encolhia para 12 e a rolagem pulava).
    var mostrar by rememberSaveable { mutableStateOf(POR_VEZ) }
    /** A busca [feita] chegou ao fim (ou a pessoa tocou em Parar); false enquanto ainda falta algum site. */
    var completa by rememberSaveable { mutableStateOf(true) }
    val escopo = rememberCoroutineScope()
    val salvas by Repertorio.lista.collectAsState()
    val pdf = lancadorPdf(r.abrirPdf)
    /** [manter]: a mesma busca de novo (voltou para a tela antes de ela terminar): a lista que já estava fica à vista. */
    fun buscar(manter: Boolean = false) {
        val termo = q.trim()
        if (termo.isEmpty()) return
        feita = termo
        completa = false
        buscando = true; erro = null; faltam = 1
        if (!manter) { aba = 0; resultados = null; mostrar = POR_VEZ }
        tarefa?.cancel()
        tarefa = escopo.launch {
            val testados = mutableSetOf<String>()
            // Testa em segundo plano se as músicas abrem: as que abrem sobem na lista, as que o site não deixa
            // ler descem (e os endereços adivinhados que não abrem somem). A cifra testada já fica guardada.
            fun testar(lista: List<Achado>) {
                lista.forEachIndexed { i, a ->
                    val alvo = if (a.soPalpite) a.versoes else if (i < 8) a.versoes.take(2) else emptyList()
                    val novos = alvo.filter { testados.add(it.url) }
                    if (novos.isNotEmpty()) launch { for (v in novos) if (Fontes.verificar(v.url) && !v.palpite) break }
                }
            }
            try {
                Fontes.buscarAosPoucos(termo).collect { p ->
                    faltam = p.faltam
                    if (p.semInternet) {
                        resultados = null
                        erro = Fontes.mensagemDeErro(java.io.IOException("sem internet"))
                    } else if (p.achados.isNotEmpty() || p.terminou) {
                        // Refazendo a mesma busca: a lista que estava na tela só é trocada quando a nova chega ao mesmo tamanho.
                        if (!manter || p.terminou || p.achados.size >= (resultados?.size ?: 0)) resultados = p.achados
                        // O que já chegou fica guardado: a página da música aberta no meio da busca não perde a lista.
                        if (!p.terminou && p.achados.isNotEmpty()) Fontes.guardarBusca(termo, p.achados)
                        testar(p.achados)
                        erro = if (p.terminou && p.achados.isEmpty()) "Não achei em nenhum site. Tente só o nome da música, ou toque em Falar." else null
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Throwable, e não só Exception: um erro grave dentro da busca (como o ExceptionInInitializerError
                // da regex que o Android não aceitava) vira aviso na tela em vez de fechar o app.
                if (resultados.isNullOrEmpty()) erro = Fontes.mensagemDeErro(e)
            }
            // Uma busca nova cancelou esta: não mexe no que a nova vai mostrar.
            if (isActive) {
                buscando = false
                faltam = 0
                completa = true
            }
        }
    }
    /** "Parar": fica com o que já chegou. */
    fun parar() {
        tarefa?.cancel()
        tarefa = null
        buscando = false
        faltam = 0
        completa = true
        resultados?.takeIf { it.isNotEmpty() }?.let { Fontes.guardarBusca(feita, it) }
        if (resultados.isNullOrEmpty()) {
            resultados = null
            erro = "Busca parada. Toque em Procurar para tentar de novo."
        }
    }
    val estado by Fontes.acessivel.collectAsState()
    val falar = lancadorVoz { q = it; buscar() }
    // Veio uma busca nova da tela de Início (ou o app voltou depois de fechado): busca de novo.
    // Também refaz a busca que ficou pela metade: a tela girou, ou a pessoa abriu uma música antes de todos os
    // sites responderem (a busca para quando a tela sai). Antes, aberta pela aba Cifras (sem [inicial]),
    // a tela voltava vazia com o texto ainda no campo.
    LaunchedEffect(inicial) {
        if (inicial.isNotBlank() && (inicial != feita || resultados == null)) {
            q = inicial
            buscar()
        } else if (feita.isNotBlank() && (resultados == null || !completa)) {
            q = feita
            buscar(manter = resultados != null)
        }
    }

    val rolagem = rememberScrollState()
    Column(Modifier.fillMaxSize().verticalScroll(rolagem).padding(horizontal = MARGEM, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Titulo("Cifras")
        CampoBusca(q, { q = it }, { buscar() }, falar)
        // Quebra em duas linhas quando não cabe. O filtro do repertório só aparece quando há música nele.
        if (salvas.isNotEmpty()) {
            FiltroBusca(aba, salvas.size) { aba = it }
        }
        if (aba == 0 || salvas.isEmpty()) {
            // Endereço adivinhado que o teste disse que não abre some da lista (não fica no fim).
            val lista = resultados?.let { Fontes.semPalpitesFechados(it, estado) }
            val msg = erro
            when {
                buscando && lista.isNullOrEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CarregandoOrfeu("Procurando…", Modifier.fillMaxWidth().padding(vertical = 16.dp))
                    BotaoParar { parar() }
                }
                msg != null -> Text(msg, style = Tipo.corpo, color = c.texto)
                lista != null && lista.isEmpty() && !buscando ->
                    Text("Não achei em nenhum site. Tente só o nome da música, ou toque em Falar.", style = Tipo.corpo, color = c.texto)
                lista != null -> {
                    // A lista vem logo depois da cota, sem espaço entre as linhas (cada linha tem seu filete).
                    Column {
                    Cota(quantos(lista.size, "música encontrada", "músicas encontradas"), Modifier.padding(top = 8.dp, bottom = 2.dp))
                    // A verificação em segundo plano reordena a lista (as que abrem sobem). Só nos primeiros 2 s
                    // depois que a primeira música aparece, ou até a pessoa rolar a tela: depois a ordem de quem
                    // já está na tela fica parada e o que chega depois entra no fim (antes os cartões trocavam
                    // de lugar enquanto ela lia, e o toque caía na música errada).
                    val ordemViva = remember(lista, estado) { Fontes.ordenarAchados(lista, estado) }
                    // Saveable: a ordem que a pessoa viu continua igual ao voltar da página da música.
                    var ordemFixa by rememberSaveable(feita) { mutableStateOf<List<String>?>(null) }
                    val viva by rememberUpdatedState(ordemViva)
                    val temLista = lista.isNotEmpty()
                    LaunchedEffect(feita, temLista) {
                        if (!temLista) return@LaunchedEffect
                        delay(2000)
                        if (ordemFixa == null) ordemFixa = viva.map { it.chave }
                    }
                    LaunchedEffect(feita, rolagem.isScrollInProgress) {
                        if (rolagem.isScrollInProgress && ordemFixa == null && viva.isNotEmpty()) ordemFixa = viva.map { it.chave }
                    }
                    val ordem = Fontes.ordemNaTela(ordemViva, ordemFixa)
                    ordem.take(mostrar).forEachIndexed { i, a ->
                        val fechada = a.versoes.isNotEmpty() && a.versoes.all { estado[it.url] == false }
                        val guardada = a.versoes.any { v -> Repertorio.acharPorUrl(v.url) != null }
                        // Só quantas versões: os nomes dos sites (quatro linhas em dourado) ficam na página da música.
                        val versoes = quantos(Fontes.versoesVisiveis(a.versoes).size.coerceAtLeast(1), "versão", "versões")
                        val info = juntarInfo(
                            listOf(versoes) + listOfNotNull(if (guardada) "no\u00A0repertório" else null, if (fechada) "não abre agora" else null),
                        )
                        // chave fixa por música: quando a lista se reordena, cada cartão vai junto com a sua música
                        androidx.compose.runtime.key(a.chave) {
                            EntradaSuave(atraso = (i % POR_VEZ) * PASSO_CASCATA) {
                                ItemMusica(a.titulo, a.artista, info) {
                                    Selecao.achado = a
                                    r.detalhe(a)
                                }
                            }
                        }
                    }
                    if (ordem.size > mostrar) {
                        Spacer(Modifier.height(12.dp))
                        BotaoCartao(
                            "Ver mais (${ordem.size - mostrar})", Modifier.fillMaxWidth(), altura = 54.dp, fonte = 17,
                            descricao = "Ver mais ${ordem.size - mostrar} músicas", icone = Icones.Expandir,
                        ) { mostrar += POR_VEZ }
                    }
                    if (buscando && faltam > 0) {
                        Spacer(Modifier.height(12.dp))
                        ProcurandoMais { parar() }
                    }
                    }
                }
                else -> Text("Escreva ou fale o nome da música. O Orfeu procura no Cifra Club, no Cifras.com.br, no Ultimate Guitar e em outros sites. Você também pode colar o link de uma cifra.", style = Tipo.corpo, color = c.apoio)
            }
        } else {
            // Sem acento, palavra por palavra e aceitando um ou dois erros de digitação.
            val filtradas = salvas.filter { Texto.parecido(q, "${it.titulo} ${it.artista}") }
            when {
                salvas.isEmpty() -> Text("Nenhuma música no repertório ainda.", style = Tipo.corpo, color = c.apoio)
                filtradas.isEmpty() -> Text("Nenhuma música do repertório com \"${q.trim()}\".", style = Tipo.corpo, color = c.apoio)
            }
            Column {
                filtradas.forEach { m ->
                    ItemMusica(m.titulo, if (m.fonte == "pdf") "" else m.artista, when (m.fonte) { "pdf" -> "PDF"; "texto" -> "Colada"; FONTE_PDF_CIFRA -> "Do PDF"; else -> "No repertório" }, pdf = m.fonte == "pdf") { abrirMusica(r, m) }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        BotoesPdfColar(pdf) { colar = true }
    }
    if (colar) ColarCifra(aoFechar = { colar = false }) { m -> escopo.launch { Repertorio.salvar(m); colar = false; r.abrirCifra(null, m.id) } }
}

/**
 * "Todos os sites" | "No repertório (N)": duas partes iguais numa linha, discretas (borda; a escolhida com borda
 * de bronze, fundo Cedro e ✓). A letra diminui um pouco para caber numa linha (411 dp com letra 1.3); se nem
 * assim couber (tela estreita com letra grande), viram os chips de sempre, um embaixo do outro.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FiltroBusca(aba: Int, n: Int, escolher: (Int) -> Unit) {
    val c = LocalCores.current
    val medidor = rememberTextMeasurer()
    val dens = LocalDensity.current
    val inteiros = listOf("Todos os sites", "No repertório ($n)")
    val curtos = listOf("Todos os sites", "Repertório ($n)")
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val vao = 8.dp
        // texto + ✓ (18 + 4 dp) + 8 dp de cada lado + 4 dp de folga
        val livre = with(dens) { ((maxWidth - vao) / 2 - 16.dp - 22.dp - 4.dp).toPx() }
        // primeiro o nome inteiro, a letra baixando até 90% (nunca abaixo de 14 sp); depois "Repertório (N)"
        val escolha = listOf(inteiros, curtos).firstNotNullOfOrNull { rots ->
            listOf(1.3f, 1.15f, 1f, 0.9f).firstOrNull { e ->
                val t = spAte(16f, e)
                rots.all { medidor.measure(it, Tipo.botao.copy(fontSize = t, fontWeight = FontWeight.Bold)).size.width <= livre }
            }?.let { rots to it }
        }
        val rotulos = escolha?.first ?: inteiros
        val escala = escolha?.second
        if (escala == null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(rotulos[0], aba == 0) { escolher(0) }
                Chip(rotulos[1], aba == 1) { escolher(1) }
            }
        } else {
            val tam = spAte(16f, escala)
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(vao)) {
                rotulos.forEachIndexed { i, rot ->
                    val ativo = aba == i
                    val forma = RoundedCornerShape(RAIO_BOTAO)
                    Row(
                        Modifier.weight(1f).heightIn(min = ALVO_MIN).toqueVivo().clip(forma)
                            .background(if (ativo) c.sup2 else Color.Transparent)
                            .border(if (ativo) BORDA_SELECAO else BORDA, if (ativo) c.bronze else c.filete, forma)
                            .selectable(selected = ativo, role = Role.Tab) { escolher(i) }
                            .semantics { contentDescription = inteiros[i] }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                    ) {
                        if (ativo) {
                            Icon(Icones.Check, contentDescription = null, tint = c.bronze, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            rot, style = Tipo.botao, fontSize = tam, lineHeight = tam * 1.25f, color = c.texto,
                            fontWeight = if (ativo) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

/** "Parar" a busca: fica com o que já chegou. */
@Composable
private fun BotaoParar(onClick: () -> Unit) {
    BotaoCartao("Parar", Modifier.fillMaxWidth(), altura = 54.dp, fonte = 17, descricao = "Parar a busca", icone = Icones.Pausar, onClick = onClick)
}

/** Embaixo da lista enquanto os sites mais lentos não responderam. */
@Composable
private fun ProcurandoMais(parar: () -> Unit) {
    val c = LocalCores.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CarregandoOrfeu("Procurando em mais sites…", Modifier.fillMaxWidth(), compacto = true, corTexto = c.apoio)
        BotaoParar(parar)
    }
}

/**
 * "Abrir PDF" e "Colar cifra": os mesmos nomes e ícones na busca e no Repertório.
 * Na Bancada são linhas de ferramenta (ícone, nome e explicação), depois da cota "Outras formas".
 */
@Composable
fun BotoesPdfColar(abrirPdf: () -> Unit, colar: () -> Unit) {
    Column {
        Cota("Outras formas", Modifier.padding(bottom = 2.dp))
        LinhaFerramenta(Icones.Pdf, "Abrir PDF", "Uma cifra em PDF guardada no celular", onClick = abrirPdf)
        LinhaFerramenta(Icones.Cifra, "Colar cifra", "Uma cifra copiada de outro app", onClick = colar)
    }
}

/**
 * Como abrir no Orfeu um PDF que chegou pelo WhatsApp (a pergunta mais comum de quem abre um PDF).
 * O caminho verdadeiro é o "Abrir com" do próprio WhatsApp (a pasta Documentos > WhatsApp muda de lugar
 * em cada Android e nem sempre aparece no seletor de arquivos).
 */
@Composable
fun AjudaPdf(modifier: Modifier = Modifier) {
    Text(
        "No WhatsApp, toque no PDF, depois em ⋮ › Abrir com › Orfeu.", style = Tipo.apoio,
        fontSize = spAte(16f, 1.5f), lineHeight = spAte(22f, 1.5f),
        color = LocalCores.current.apoio, modifier = modifier,
    )
}

/**
 * Uma música numa lista (busca): linha com filete embaixo, nome em Literata, cantor em apoio
 * e a ficha em mono caixa-alta ("4 VERSÕES · NO REPERTÓRIO"). A linha inteira abre; "›" no fim.
 */
@Composable
fun ItemMusica(titulo: String, artista: String, info: String, pdf: Boolean = info == "PDF", onClick: () -> Unit) {
    val c = LocalCores.current
    val grande = letraGrande()
    Row(
        Modifier.fillMaxWidth().toqueVivo().fileteEmbaixo(c.filete)
            .clickable(role = Role.Button, onClickLabel = "Abrir", onClick = onClick).heightIn(min = 76.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Com letra grande o ícone sai: o texto precisa da largura (antes quebrava "Cifr-as.com.br").
        if (!grande && pdf) {
            Icon(Icones.Pdf, contentDescription = null, tint = c.bronze, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(zeroLimpo(titulo), style = Tipo.tituloLinha, color = c.texto)
            if (artista.isNotEmpty()) Text(zeroLimpo(artista), style = Tipo.apoio, fontSize = 17.sp, color = c.apoio)
            if (info.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(zeroLimpo(info.uppercase()), style = Tipo.ficha, fontSize = spAte(14f, 1.5f), lineHeight = spAte(18f, 1.5f), color = c.apoio)
            }
        }
        Spacer(Modifier.width(8.dp))
        if (!grande) Text("Abrir", style = Tipo.botao, fontSize = 16.sp, color = c.bronze, maxLines = 1, softWrap = false)
        Icon(Icones.Seta, contentDescription = null, tint = c.bronze, modifier = Modifier.size(if (grande) 30.dp else 22.dp))
    }
}

/**
 * Dois botões lado a lado; com a letra grande, um embaixo do outro (lado a lado, "Abrir um PDF" quebrava em três linhas).
 * Com [rotulos] (texto de cada botão, com ícone), os nomes são medidos: se algum não couber inteiro na sua parte
 * da largura, também empilha (em 320 dp com 130% o "Falar" virava "Fal/ar"). Cada botão recebe o Modifier que deve usar.
 */
@Composable
fun ParDeBotoes(
    primeiro: @Composable (Modifier) -> Unit, segundo: @Composable (Modifier) -> Unit, pesos: Pair<Float, Float> = 1f to 1f,
    rotulos: Pair<String, String>? = null, fonte: Int = 19,
) {
    val empilhado: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            primeiro(Modifier.fillMaxWidth())
            segundo(Modifier.fillMaxWidth())
        }
    }
    if (letraGrande()) { empilhado(); return }
    if (rotulos == null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            primeiro(Modifier.weight(pesos.first))
            segundo(Modifier.weight(pesos.second))
        }
        return
    }
    val medidor = rememberTextMeasurer()
    val estilo = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = fonte.sp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val d = LocalDensity.current
        val e = d.fontScale.coerceIn(1f, 1.6f)
        // ícone (22 dp × letra) + 8 dp + recuo de 10 dp de cada lado + 2 dp de folga
        val extra = with(d) { (22.dp * e + 8.dp + 22.dp).toPx() }
        val util = constraints.maxWidth - with(d) { 8.dp.toPx() }
        val soma = pesos.first + pesos.second
        val cabe = remember(rotulos, estilo, util) {
            medidor.measure(rotulos.first, estilo, maxLines = 1, softWrap = false).size.width + extra <= util * pesos.first / soma &&
                medidor.measure(rotulos.second, estilo, maxLines = 1, softWrap = false).size.width + extra <= util * pesos.second / soma
        }
        if (!cabe) empilhado() else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            primeiro(Modifier.weight(pesos.first))
            segundo(Modifier.weight(pesos.second))
        }
    }
}

@Composable
fun ColarCifra(aoFechar: () -> Unit, aoSalvar: (Musica) -> Unit) {
    val c = LocalCores.current
    var titulo by rememberSaveable { mutableStateOf("") }
    var texto by rememberSaveable { mutableStateOf("") }
    val cores = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.bronze, unfocusedBorderColor = c.filete, focusedLabelColor = c.bronze, unfocusedLabelColor = c.apoio,
        cursorColor = c.bronze, focusedTextColor = c.texto, unfocusedTextColor = c.texto,
    )
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text("Colar cifra", style = Tipo.tituloLinha) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    titulo, { titulo = it }, label = { Text("Nome da música") }, singleLine = true,
                    textStyle = TextStyle(fontSize = 18.sp, color = c.texto), colors = cores,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next, capitalization = KeyboardCapitalization.Sentences),
                )
                OutlinedTextField(
                    texto, { texto = it }, label = { Text("Cifra (acordes em cima da letra)") }, modifier = Modifier.height(220.dp),
                    textStyle = Tipo.letraCifra.copy(fontSize = 16.sp, lineHeight = 21.sp, color = c.texto), colors = cores,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { aoSalvar(Musica(titulo = titulo.trim().ifBlank { "Minha cifra" }, fonte = "texto", texto = texto.trimEnd())) },
                enabled = texto.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Salvar", style = Tipo.botao, color = if (texto.isNotBlank()) c.bronze else c.apoio) }
        },
        dismissButton = {
            TextButton(onClick = aoFechar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar", style = Tipo.botao, color = c.texto) }
        },
        containerColor = c.barra, titleContentColor = c.texto, textContentColor = c.texto,
        shape = RoundedCornerShape(RAIO_CARTAO),
    )
}

@Composable
fun RepertorioTela(r: Rotas) {
    val c = LocalCores.current
    val salvas by Repertorio.lista.collectAsState()
    val escopo = rememberCoroutineScope()
    var removerId by rememberSaveable { mutableStateOf<String?>(null) }
    var colar by rememberSaveable { mutableStateOf(false) }
    var filtro by rememberSaveable { mutableStateOf("") }
    val pdf = lancadorPdf(r.abrirPdf)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = MARGEM, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Titulo("Repertório")
        // Com várias músicas, um campo para achar no caderno: sem acento, palavra por palavra e com 1–2 letras erradas.
        if (salvas.size >= 4) FiltroRepertorio(filtro) { filtro = it }
        if (salvas.isEmpty()) {
            // Vazio: o caderno desenhado e uma frase que diz o que fazer.
            Column(
                Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(Icones.Repertorio, contentDescription = null, tint = c.apoio, modifier = Modifier.size(56.dp))
                Text(
                    "Seu caderno está vazio. Toque em Salvar numa música para ela ficar aqui.",
                    style = Tipo.corpo, color = c.apoio, textAlign = TextAlign.Center,
                )
            }
        } else {
            // O caderno: cota com quantas, e as músicas em linhas com filete.
            Column {
                val achadas = if (filtro.isBlank()) salvas else salvas.filter { Texto.parecido(filtro, "${it.titulo} ${it.artista}") }
                Cota(
                    if (filtro.isBlank()) quantos(salvas.size, "música no caderno", "músicas no caderno")
                    else quantos(achadas.size, "música achada", "músicas achadas"),
                    Modifier.padding(top = 4.dp, bottom = 2.dp),
                )
                if (achadas.isEmpty()) {
                    Text("Nenhuma música do caderno com \"${filtro.trim()}\". Para procurar nos sites, use a aba Cifras.", style = Tipo.corpo, color = c.apoio, modifier = Modifier.padding(vertical = 8.dp))
                }
                achadas.forEachIndexed { i, m ->
                    EntradaSuave(atraso = i * PASSO_CASCATA) {
                        LinhaRepertorio(m, abrir = { abrirMusica(r, m) }, remover = { removerId = m.id })
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        BotoesPdfColar(pdf) { colar = true }
        AjudaPdf()
    }
    val remover = removerId?.let { id -> salvas.firstOrNull { it.id == id } }
    if (remover != null) {
        DialogoRemover(
            remover.titulo, colada = remover.fonte == "texto",
            remover = { escopo.launch { Repertorio.remover(remover.id) }; removerId = null },
            cancelar = { removerId = null },
        )
    }
    if (colar) ColarCifra(aoFechar = { colar = false }) { m -> escopo.launch { Repertorio.salvar(m); colar = false; r.abrirCifra(null, m.id) } }
}

/**
 * Uma música do caderno: a linha inteira abre; a lixeira (só o ícone, 52 dp, com nome para o
 * leitor de tela) fica afastada à direita, depois de um filete em pé, para não ser tocada sem querer.
 * Nome em Literata, cantor em apoio, ficha em mono ("TOM G · CIFRA CLUB") e, se mudou, quanto mudou o tom.
 */
@Composable
private fun LinhaRepertorio(m: Musica, abrir: () -> Unit, remover: () -> Unit) {
    val c = LocalCores.current
    val grande = letraGrande()
    val textos: @Composable (Modifier) -> Unit = { mod ->
        Column(mod, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(zeroLimpo(m.titulo), style = Tipo.tituloLinha, color = c.texto)
            if (m.artista.isNotEmpty() && m.fonte != "pdf") Text(zeroLimpo(m.artista), style = Tipo.apoio, fontSize = 17.sp, color = c.apoio)
            // O tom em que ela deixou a música (não o original do site).
            val tom = tomSalvo(m)
            val ficha = fichaDoRepertorio(m)
            if (ficha.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(zeroLimpo(ficha), style = Tipo.ficha, fontSize = spAte(14f, 1.5f), lineHeight = spAte(18f, 1.5f), color = c.apoio)
            }
            val mudou = mudancaDeTom(m)
            if (tom != null && mudou != null) Text(zeroLimpo("${rotuloTom(tom)}, $mudou"), style = Tipo.apoio, color = c.apoio)
        }
    }
    val lixeira: @Composable () -> Unit = {
        BotaoIcone(Icones.Lixeira, "Remover ${m.titulo} do repertório", tamanhoIcone = 24.dp, onClick = remover)
    }
    val fundo = Modifier.fillMaxWidth().fileteEmbaixo(c.filete)
    if (grande) {
        // Letra grande: o texto ganha a largura toda e a lixeira desce para uma linha própria.
        Column(fundo) {
            textos(
                Modifier.fillMaxWidth().heightIn(min = 72.dp).toqueVivo().clickable(role = Role.Button, onClickLabel = "Abrir", onClick = abrir)
                    .padding(vertical = 12.dp),
            )
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.End) { lixeira() }
        }
        return
    }
    Row(fundo.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).fillMaxHeight().heightIn(min = 76.dp).toqueVivo().clickable(role = Role.Button, onClickLabel = "Abrir", onClick = abrir)
                .padding(end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            textos(Modifier.weight(1f))
            Spacer(Modifier.width(4.dp))
            Icon(Icones.Seta, contentDescription = null, tint = c.bronze, modifier = Modifier.size(24.dp))
        }
        Box(Modifier.width(FILETE).fillMaxHeight().padding(vertical = 16.dp).background(c.filete))
        Box(Modifier.padding(start = 6.dp)) { lixeira() }
    }
}

/** Campo para achar uma música no caderno (Repertório), com lupa e o "x" para apagar. */
@Composable
private fun FiltroRepertorio(valor: String, aoMudar: (String) -> Unit) {
    val c = LocalCores.current
    val foco = LocalFocusManager.current
    val tam = spAte(19f, 1.6f)
    OutlinedTextField(
        value = valor, onValueChange = aoMudar, modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
        placeholder = { Text(if (letraGrande()) "Achar" else "Achar no caderno", style = Tipo.corpo, fontSize = tam, color = c.apoio, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icones.Lupa, contentDescription = null, tint = c.apoio) },
        trailingIcon = if (valor.isNotEmpty()) {
            { IconButton(onClick = { aoMudar("") }) { Icon(Icons.Filled.Close, contentDescription = "Apagar o que foi escrito", tint = c.apoio) } }
        } else null,
        textStyle = Tipo.corpo.copy(fontSize = tam, color = c.texto), singleLine = true, shape = RoundedCornerShape(RAIO_BOTAO),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, capitalization = KeyboardCapitalization.Sentences),
        keyboardActions = KeyboardActions(onDone = { foco.clearFocus() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.bronze, unfocusedBorderColor = c.filete, focusedContainerColor = c.sup, unfocusedContainerColor = c.sup,
            cursorColor = c.bronze, focusedTextColor = c.texto, unfocusedTextColor = c.texto,
        ),
    )
}

/** Grupo dos Ajustes: cota com o nome, explicação e o controle (sem cartão: só a cota e o espaço). */
@Composable
private fun CaixaAjuste(titulo: String, explicacao: String = "", conteudo: @Composable () -> Unit) {
    val c = LocalCores.current
    Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Cota(titulo)
        if (explicacao.isNotEmpty()) Text(zeroLimpo(explicacao), style = Tipo.apoio, color = c.apoio)
        conteudo()
    }
}

/**
 * Tela de Ajustes. [mudar] recebe uma função que parte do valor gravado agora
 * (assim dois toques rápidos em "A+" contam os dois).
 */
@Composable
fun AjustesTela(a: Ajustes, mudar: ((Ajustes) -> Ajustes) -> Unit, voltar: () -> Unit, inicio: () -> Unit = voltar) {
    val c = LocalCores.current
    val maxCifra = Tamanhos.cifraSp.size - 1
    val maxLetra = Tamanhos.letraApp.size - 1
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = MARGEM, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BarraVoltarInicio(voltar, inicio)
        TituloTela("Ajustes")
        // Os mesmos "− valor +" redondos da tela da cifra (antes eram dois botões "A− Menor" / "A+ Maior").
        CaixaAjuste("Texto do app", "Deixa maiores os botões e os textos de todas as telas.") {
            Ajustador(
                "Tamanho", Tamanhos.nomesLetraApp[a.letra], descricao = "Texto do app: ${Tamanhos.nomesLetraApp[a.letra]}",
                menos = "Diminuir o texto do app", mais = "Aumentar o texto do app", podeMenos = a.letra > 0, podeMais = a.letra < maxLetra,
                sinalMenos = "A−", sinalMais = "A+", largo = true,
                aoMenos = { mudar { it.copy(letra = (it.letra - 1).coerceAtLeast(0)) } },
                aoMais = { mudar { it.copy(letra = (it.letra + 1).coerceAtMost(maxLetra)) } },
            )
        }
        CaixaAjuste("Texto da cifra") {
            // Mesmo tamanho que a cifra terá na tela (o aumento do celular entra só até 130%).
            val fonte = a.fonte.coerceIn(0, maxCifra)
            val tam = spCifra(Tamanhos.cifraSp[fonte])
            Column(Modifier.fillMaxWidth().background(c.sup, RoundedCornerShape(RAIO_ETIQUETA)).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text("G      D", style = Tipo.acorde, fontSize = tam, lineHeight = tam * 1.25f, color = c.bronze, maxLines = 1, softWrap = false)
                Text("Lá no alto", style = Tipo.letraCifra, fontSize = tam, lineHeight = tam * 1.3f, color = c.texto)
            }
            val nome = Tamanhos.nomes.getOrElse(fonte) { "" }
            Ajustador(
                "Tamanho", nome, descricao = "Texto da cifra: $nome",
                menos = "Diminuir o texto da cifra", mais = "Aumentar o texto da cifra", podeMenos = fonte > 0, podeMais = fonte < maxCifra,
                sinalMenos = "A−", sinalMais = "A+", largo = true,
                aoMenos = { mudar { it.copy(fonte = (it.fonte - 1).coerceAtLeast(0)) } },
                aoMais = { mudar { it.copy(fonte = (it.fonte + 1).coerceAtMost(maxCifra)) } },
            )
        }
        Column(Modifier.padding(top = 10.dp)) {
        Cota("Aparência e afinador")
        LinhaInterruptor(
            "Modo claro (creme)", a.claro,
            if (a.temaEscolhido) "Fundo creme, bom para lugares bem iluminados." else "Fundo creme, bom para lugares bem iluminados. Por enquanto segue o tema do celular.",
        ) { v -> mudar { it.copy(claro = v, temaEscolhido = true) } }
        LinhaInterruptor("Alto contraste", a.contraste, "Cores mais fortes e bordas bem marcadas.") { v -> mudar { it.copy(contraste = v) } }
        LinhaInterruptor("Afinador fala comigo", a.voz, "Diz em voz alta se a corda está grave, aguda ou afinada.") { v -> mudar { it.copy(voz = v) } }
        LinhaInterruptor("Achar a corda sozinho", a.automatico, "O afinador descobre qual corda você tocou.") { v -> mudar { it.copy(automatico = v) } }
        }
        CaixaAjuste("Rolagem automática", "Quanto maior o número, mais rápido a cifra desce sozinha.") {
            Ajustador(
                "Velocidade", textoVelocidade(a.velocidade), descricao = "Velocidade ${textoVelocidade(a.velocidade)}",
                menos = "Mais devagar", mais = "Mais rápido", podeMenos = a.velocidade > Tamanhos.VEL_MIN, podeMais = a.velocidade < Tamanhos.VEL_MAX, largo = true,
                aoMenos = { mudar { it.copy(velocidade = (it.velocidade - 1).coerceAtLeast(Tamanhos.VEL_MIN)) } },
                aoMais = { mudar { it.copy(velocidade = (it.velocidade + 1).coerceAtMost(Tamanhos.VEL_MAX)) } },
            )
        }
        CaixaAjuste("Nota Lá de referência", "Deixe em 440 Hz, a menos que o grupo combine outra.") {
            Ajustador(
                "Lá", "${a.la} Hz", descricao = "Nota Lá de referência: ${a.la} hertz",
                menos = "Baixar 1 hertz", mais = "Subir 1 hertz", podeMenos = a.la > Tamanhos.LA_MIN, podeMais = a.la < Tamanhos.LA_MAX, largo = true,
                aoMenos = { mudar { it.copy(la = (it.la - 1).coerceAtLeast(Tamanhos.LA_MIN)) } },
                aoMais = { mudar { it.copy(la = (it.la + 1).coerceAtMost(Tamanhos.LA_MAX)) } },
            )
            if (a.la != 440) BotaoCartao("Voltar para 440 Hz", Modifier.fillMaxWidth(), fonte = 17) { mudar { it.copy(la = 440) } }
        }
        SecaoAtualizacao(a, mudar)
        Text(
            zeroLimpo("As cifras vêm de sites como Cifra Club, Cifras.com.br e Ultimate Guitar, e os vídeos do YouTube. Tudo fica guardado só neste celular."),
            style = Tipo.apoio, fontSize = 15.sp, color = c.apoio, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}

/** As quatro abas da barra de baixo (rota, nome e ícone): casa, lupa do luthier, diapasão e caderno de cifras. */
/** Uma aba da barra de baixo. [curto] é o nome mostrado só quando o inteiro não cabe (o leitor de tela lê o [nome]). */
class AbaApp(val rota: String, val nome: String, val icone: ImageVector, val curto: String? = null)

val ABAS_APP = listOf(
    AbaApp("inicio", "Início", Icones.Casa),
    AbaApp("cifras", "Cifras", Icones.Lupa),
    AbaApp("afinar", "Afinar", Icones.Afinar),
    AbaApp("aprender", "Aprender", Icones.Aprender),
    AbaApp("repertorio", "Repertório", Icones.Repertorio),
)

/** Menor tamanho (sp de verdade) do nome da aba antes de trocar pelo nome curto. */
private const val ROTULO_MIN = 13f

/**
 * Barra de baixo (Jacarandá, com filete em cima): a aba escolhida ganha um traste de bronze em cima,
 * o ícone em bronze e o nome em negrito (não depende só da cor). As outras ficam em apoio.
 * Cinco abas: sem o vão de 8 dp do NavigationBar entre elas (cada aba ganha 64 dp em 320 dp).
 * O nome cresce com a letra do celular até 18 sp; todos usam o mesmo tamanho, o que faz o mais comprido caber.
 * Se ainda assim ficar abaixo de [ROTULO_MIN], usa o nome curto da aba (quando houver).
 */
@Composable
fun BarraAbas(atual: Int, escolher: (Int) -> Unit) {
    val c = LocalCores.current
    val e = LocalDensity.current.fontScale
    val medidor = rememberTextMeasurer()
    val filete = c.filete
    BoxWithConstraints(
        Modifier.fillMaxWidth().background(c.sup)
            .drawBehind { drawLine(filete, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = FILETE.toPx()) }
            .windowInsetsPadding(NavigationBarDefaults.windowInsets),
    ) {
        val dens = LocalDensity.current
        val larguraAba = constraints.maxWidth / ABAS_APP.size - with(dens) { 4.dp.toPx() }
        // tamanho "de verdade" (em sp com a letra 1,0): 14,5 normal, crescendo até 18 com a letra grande
        val alvo = minOf(14.5f * e, 18f)
        fun maiorLargura(nomes: List<String>) = nomes.maxOf { n ->
            medidor.measure(n, TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = (alvo / e).sp)).size.width
        }
        val (nomes, real) = remember(alvo, e, larguraAba) {
            val inteiros = ABAS_APP.map { it.nome }
            val m = maiorLargura(inteiros)
            val r = if (m > larguraAba) alvo * larguraAba / m else alvo
            if (r >= ROTULO_MIN || ABAS_APP.none { it.curto != null }) inteiros to r
            else {
                val curtos = ABAS_APP.map { it.curto ?: it.nome }
                val mc = maiorLargura(curtos)
                curtos to (if (mc > larguraAba) alvo * larguraAba / mc else alvo)
            }
        }
        Row(Modifier.fillMaxWidth().height(80.dp).selectableGroup()) {
            ABAS_APP.forEachIndexed { i, a ->
                val ativo = i == atual
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .selectable(selected = ativo, role = Role.Tab) { if (!ativo) escolher(i) }
                        .semantics { contentDescription = a.nome },
                    contentAlignment = Alignment.Center,
                ) {
                    // O traste: barra de bronze reta de 4 dp no alto da barra, sobre a aba escolhida.
                    if (ativo) Box(Modifier.align(Alignment.TopCenter).width(46.dp).height(4.dp).background(c.bronze))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clearAndSetSemantics { }) {
                        Icon(a.icone, contentDescription = null, tint = if (ativo) c.bronze else c.apoio, modifier = Modifier.size(26.dp * e.coerceIn(1f, 1.3f)))
                        Spacer(Modifier.height(4.dp))
                        Text(
                            nomes[i], fontFamily = Atkinson, fontSize = (real / e).sp, lineHeight = (real * 1.2f / e).sp,
                            fontWeight = if (ativo) FontWeight.Bold else FontWeight.Normal, color = if (ativo) c.texto else c.apoio,
                            maxLines = 1, softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
