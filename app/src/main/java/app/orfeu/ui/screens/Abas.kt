package app.orfeu.ui.screens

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
import app.orfeu.data.Musica
import app.orfeu.data.Repertorio
import app.orfeu.data.Tamanhos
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
import app.orfeu.ui.theme.Cinzel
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
fun CampoBusca(valor: String, aoMudar: (String) -> Unit, aoBuscar: () -> Unit, aoFalar: () -> Unit, ajuda: String = "Nome da música") {
    val c = LocalCores.current
    val foco = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // A letra digitada cresce com a do celular até 160%; mais que isso o campo mostrava só 6 letras.
        val tamCampo = spAte(19f, 1.6f)
        OutlinedTextField(
            value = valor, onValueChange = aoMudar, modifier = Modifier.fillMaxWidth().heightIn(min = 62.dp),
            // Numa linha só: com letra grande o texto de ajuda quebrava e o campo dobrava de altura.
            // Com a letra grande só "Música": "Nome da música" virava "Nome da m…".
            placeholder = { Text(if (letraGrande()) "Música" else ajuda, fontSize = tamCampo, color = c.apoio, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icones.Lupa, contentDescription = null, tint = c.ouro) },
            trailingIcon = if (valor.isNotEmpty()) {
                {
                    IconButton(onClick = { aoMudar("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Apagar o que foi escrito", tint = c.apoio)
                    }
                }
            } else {
                null
            },
            textStyle = TextStyle(fontSize = tamCampo, color = c.texto),
            singleLine = true, shape = RoundedCornerShape(RAIO_BOTAO),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, capitalization = KeyboardCapitalization.Sentences),
            keyboardActions = KeyboardActions(onSearch = { foco.clearFocus(); aoBuscar() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = c.ouro, unfocusedBorderColor = c.ouro, focusedContainerColor = c.cartao, unfocusedContainerColor = c.cartao,
                cursorColor = c.ouro, focusedTextColor = c.texto, unfocusedTextColor = c.texto,
            ),
        )
        // Lado a lado; com a letra grande, um embaixo do outro.
        ParDeBotoes(
            { BotaoOuro("Procurar", it, altura = 54.dp, fonte = 18, icone = Icones.Lupa) { foco.clearFocus(); aoBuscar() } },
            { BotaoCartao("Falar", it, altura = 54.dp, fonte = 18, descricao = "Falar o nome da música", icone = Icones.Microfone) { foco.clearFocus(); aoFalar() } },
            pesos = 1.2f to 1f,
        )
    }
}

@Composable
fun InicioTela(r: Rotas) {
    val c = LocalCores.current
    var q by rememberSaveable { mutableStateOf("") }
    val falar = lancadorVoz { q = it; r.buscar(it) }
    val pdf = lancadorPdf(r.abrirPdf)
    val ultima by Repertorio.ultima.collectAsState()
    val hora = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val saudacao = when (hora) { in 5..11 -> "Bom dia!"; in 12..17 -> "Boa tarde!"; else -> "Boa noite!" }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SimboloOrfeu(56.dp)
            Spacer(Modifier.width(8.dp))
            // O nome é o logotipo: cresce pouco com a letra do celular (no dobro, empurrava o "Ajustes" para fora).
            Text("ORFEU", fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = spAte(26f, 1.15f), color = c.ouro, maxLines = 1, softWrap = false)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            // Mesmo formato do "Início" das telas cheias: ícone e texto numa linha.
            Row(
                Modifier.heightIn(min = ALVO_MIN).toqueVivo().clip(RoundedCornerShape(RAIO_BOTAO)).background(c.cartao).border(BORDA, c.linha, RoundedCornerShape(RAIO_BOTAO))
                    .clickable(role = Role.Button, onClick = r.ajustes).padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Ícone e texto com teto (1,15×): no dobro, "Ajustes" saía cortado ao lado do logotipo em 320 dp.
                Icon(Icones.Engrenagem, contentDescription = null, tint = c.ouro, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ajustes", fontSize = spAte(17f, 1.15f), lineHeight = spAte(21f, 1.15f), fontWeight = FontWeight.Bold, color = c.texto, maxLines = 1, softWrap = false)
            }
        }
        Column {
            // Com teto: no dobro, a saudação de 30 sp quebrava e empurrava a busca para baixo.
            Text(saudacao, fontSize = spAte(30f, 1.3f), lineHeight = spAte(36f, 1.3f), fontWeight = FontWeight.Bold, color = c.texto)
            if (!letraGrande()) Text("O que vamos tocar hoje?", fontSize = 20.sp, color = c.apoio)
        }
        CampoBusca(q, { q = it }, { if (q.isNotBlank()) r.buscar(q.trim()) }, falar)
        // A última música logo abaixo da busca: é o que a pessoa mais quer de volta no dia seguinte.
        ultima?.let { u -> EntradaSuave(0) { CartaoUltima(u) { abrirMusica(r, u) } } }
        EntradaSuave(PASSO_CASCATA) { CartaoAcao(Icones.Afinar, "Afinar", "Violão, viola caipira ou cavaquinho", r.afinar) }
        EntradaSuave(PASSO_CASCATA * 2) { CartaoAcao(Icones.Pdf, "Abrir PDF", "Uma cifra em PDF guardada no celular", pdf) }
        // Com uma música aberta antes, o YouTube já abre procurando por ela (e com a cifra dela embaixo).
        val u = ultima
        EntradaSuave(PASSO_CASCATA * 3) {
            if (u != null) {
                CartaoAcao(Icones.Tocar, "Ouvir no YouTube", "Para tocar junto: ${u.titulo}") { r.ouvirCifra(u) }
            } else {
                CartaoAcao(Icones.Tocar, "Ouvir no YouTube", "Para tocar junto") { r.ouvir("") }
            }
        }
    }
}

/** Cartão "Tocou por último", com louro, nome e o botão de abrir. */
@Composable
private fun CartaoUltima(u: Musica, abrir: () -> Unit) {
    val c = LocalCores.current
    Column(
        Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(RAIO_CARTAO)).border(BORDA, c.ouro, RoundedCornerShape(RAIO_CARTAO)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Louro(150.dp)
        Text("TOCOU POR ÚLTIMO", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
        Text(zeroLimpo(u.titulo), fontWeight = FontWeight.Bold, fontSize = spAte(24f, 1.3f), lineHeight = spAte(29f, 1.3f), color = c.texto, textAlign = TextAlign.Center)
        val infoUltima = juntarInfo(listOf(u.artista.takeIf { u.fonte != "pdf" }.orEmpty(), tomSalvo(u)?.let { rotuloTom(it) } ?: ""))
        // Passa o id junto: assim abre a cópia guardada no celular, mesmo sem internet.
        if (letraGrande()) {
            if (infoUltima.isNotEmpty()) Text(infoUltima, fontSize = 17.sp, lineHeight = 22.sp, color = c.apoio, textAlign = TextAlign.Center)
            BotaoOuro("Abrir a cifra", Modifier.fillMaxWidth(), fonte = 18, icone = Icones.Cifra, onClick = abrir)
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(infoUltima, fontSize = 17.sp, lineHeight = 22.sp, color = c.apoio, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                BotaoOuro("Abrir a cifra", altura = 52.dp, fonte = 17, maxLinhas = 1, onClick = abrir)
            }
        }
    }
}

/** O tom em que a pessoa deixou a música (o original já com a transposição guardada); null sem tom. */
private fun tomSalvo(m: Musica): String? {
    if (m.tom.isEmpty()) return null
    val t = Acordes.normalizarTransposicao(m.transposicao)
    return if (t == 0) m.tom else Acordes.transpor(m.tom, t, Acordes.bemolPara(m.tom, t))
}

/** "você baixou 1 tom" / "você subiu meio tom"; null no tom original. */
private fun mudancaDeTom(m: Musica): String? {
    val t = Acordes.normalizarTransposicao(m.transposicao)
    if (t == 0) return null
    val quanto = Acordes.descreverTransposicao(t).removeSuffix(" acima").removeSuffix(" abaixo")
    return if (t < 0) "você baixou $quanto" else "você subiu $quanto"
}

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
    var erro by remember { mutableStateOf<String?>(null) }
    var colar by rememberSaveable { mutableStateOf(false) }
    var tarefa by remember { mutableStateOf<Job?>(null) }
    val escopo = rememberCoroutineScope()
    val salvas by Repertorio.lista.collectAsState()
    val pdf = lancadorPdf(r.abrirPdf)
    fun buscar() {
        val termo = q.trim()
        if (termo.isEmpty()) return
        feita = termo
        buscando = true; erro = null; aba = 0
        tarefa?.cancel()
        tarefa = escopo.launch {
            val res = runCatching { Fontes.buscar(termo) }
            // Uma busca nova cancelou esta: não mexe no que a nova vai mostrar.
            if (!isActive) return@launch
            buscando = false
            resultados = res.getOrNull()
            erro = when {
                res.isFailure -> Fontes.mensagemDeErro(res.exceptionOrNull() ?: Exception())
                resultados.isNullOrEmpty() -> "Não achei em nenhum site. Tente \"nome da música - cantor\" ou cole o link de uma cifra."
                else -> null
            }
            // Testa em segundo plano se as primeiras músicas abrem: as que abrem sobem na lista,
            // as que o site não deixa ler descem para o fim. A cifra testada já fica guardada.
            resultados.orEmpty().take(8).forEach { a ->
                launch {
                    for (v in a.versoes.take(2)) if (Fontes.verificar(v.url)) break
                }
            }
        }
    }
    val estado by Fontes.acessivel.collectAsState()
    val falar = lancadorVoz { q = it; buscar() }
    // Veio uma busca nova da tela de Início (ou o app voltou depois de fechado): busca de novo.
    LaunchedEffect(inicial) {
        if (inicial.isNotBlank() && (inicial != feita || resultados == null)) {
            q = inicial
            buscar()
        }
    }

    val rolagem = rememberScrollState()
    Column(Modifier.fillMaxSize().verticalScroll(rolagem).padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Titulo("Cifras")
        CampoBusca(q, { q = it }, { buscar() }, falar)
        // Quebra em duas linhas quando não cabe (com a rolagem de lado, "Salvas" ficava cortado na borda).
        // O filtro do repertório só aparece quando há música nele (com 0, era um filtro que não mostrava nada).
        if (salvas.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Todos os sites", aba == 0) { aba = 0 }
                Chip("No repertório (${salvas.size})", aba == 1) { aba = 1 }
            }
        }
        if (aba == 0 || salvas.isEmpty()) {
            val lista = resultados
            val msg = erro
            when {
                buscando -> CarregandoOrfeu("Procurando…")
                msg != null -> Text(msg, fontSize = 19.sp, color = c.texto)
                lista != null -> {
                    Text(zeroLimpo(quantos(lista.size, "música encontrada", "músicas encontradas")), fontSize = 18.sp, color = c.apoio)
                    // A verificação em segundo plano reordena a lista (as que abrem sobem). Só nos primeiros 2 s
                    // ou até a pessoa rolar a tela: depois a ordem fica parada (antes os cartões trocavam
                    // de lugar enquanto ela lia, e o toque caía na música errada).
                    val ordemViva = remember(lista, estado) { Fontes.ordenarAchados(lista, estado) }
                    var ordemFixa by remember(lista) { mutableStateOf<List<Achado>?>(null) }
                    val viva by rememberUpdatedState(ordemViva)
                    LaunchedEffect(lista) {
                        delay(2000)
                        if (ordemFixa == null) ordemFixa = viva
                    }
                    LaunchedEffect(lista, rolagem.isScrollInProgress) {
                        if (rolagem.isScrollInProgress && ordemFixa == null) ordemFixa = viva
                    }
                    val ordem = ordemFixa ?: ordemViva
                    ordem.forEachIndexed { i, a ->
                        val fechada = a.versoes.isNotEmpty() && a.versoes.all { estado[it.url] == false }
                        val guardada = a.versoes.any { v -> Repertorio.acharPorUrl(v.url) != null }
                        // Só quantas versões: os nomes dos sites (quatro linhas em dourado) ficam na página da música.
                        val versoes = quantos(a.versoes.size, "versão", "versões")
                        val info = juntarInfo(
                            listOf(versoes) + listOfNotNull(if (guardada) "no\u00A0repertório" else null, if (fechada) "não abre agora" else null),
                        )
                        // chave fixa por música: quando a lista se reordena, cada cartão vai junto com a sua música
                        androidx.compose.runtime.key(a.chave) {
                            EntradaSuave(atraso = i * PASSO_CASCATA) {
                                ItemMusica(a.titulo, a.artista, info) {
                                    Selecao.achado = a
                                    r.detalhe(a)
                                }
                            }
                        }
                    }
                }
                else -> Text("Escreva ou fale o nome da música. O Orfeu procura no Cifra Club, no Cifras.com.br, no Ultimate Guitar e em outros sites. Você também pode colar o link de uma cifra.", fontSize = 18.sp, color = c.apoio)
            }
        } else {
            val filtradas = salvas.filter { q.isBlank() || it.titulo.contains(q.trim(), true) || it.artista.contains(q.trim(), true) }
            when {
                salvas.isEmpty() -> Text("Nenhuma música no repertório ainda.", fontSize = 18.sp, color = c.apoio)
                filtradas.isEmpty() -> Text("Nenhuma música do repertório com \"${q.trim()}\".", fontSize = 18.sp, color = c.apoio)
            }
            filtradas.forEach { m ->
                ItemMusica(m.titulo, if (m.fonte == "pdf") "" else m.artista, when (m.fonte) { "pdf" -> "PDF"; "texto" -> "Colada"; else -> "No repertório" }, pdf = m.fonte == "pdf") { abrirMusica(r, m) }
            }
        }
        BotoesPdfColar(pdf) { colar = true }
    }
    if (colar) ColarCifra(aoFechar = { colar = false }) { m -> escopo.launch { Repertorio.salvar(m); colar = false; r.abrirCifra(null, m.id) } }
}

/** "Abrir PDF" e "Colar cifra": os mesmos nomes e ícones na busca e no Repertório. */
@Composable
fun BotoesPdfColar(abrirPdf: () -> Unit, colar: () -> Unit) {
    ParDeBotoes(
        { BotaoCartao("Abrir PDF", it, fonte = 17, icone = Icones.Pdf, maxLinhas = 1, onClick = abrirPdf) },
        { BotaoCartao("Colar cifra", it, fonte = 17, icone = Icones.Cifra, maxLinhas = 1, onClick = colar) },
    )
}

/** Onde ficam os PDFs que chegaram pelo WhatsApp (a pergunta mais comum de quem abre um PDF). */
@Composable
fun AjudaPdf() {
    Text(
        "Os PDFs do WhatsApp ficam em Documentos > WhatsApp.", fontSize = 16.sp, lineHeight = 21.sp,
        color = LocalCores.current.apoio,
    )
}

@Composable
fun ItemMusica(titulo: String, artista: String, info: String, pdf: Boolean = info == "PDF", onClick: () -> Unit) {
    val c = LocalCores.current
    val grande = letraGrande()
    Row(
        Modifier.fillMaxWidth().toqueVivo().clip(RoundedCornerShape(RAIO_CARTAO)).background(c.cartao).border(BORDA, c.linha, RoundedCornerShape(RAIO_CARTAO))
            .clickable(role = Role.Button, onClickLabel = "Abrir", onClick = onClick).heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Com letra grande o ícone sai e o "Abrir" vira uma seta: o texto precisa da largura (antes quebrava "Cifr-as.com.br").
        if (!grande) {
            Box(Modifier.size(46.dp).background(c.fundo, RoundedCornerShape(RAIO_BOTAO)), contentAlignment = Alignment.Center) {
                Icon(if (pdf) Icones.Pdf else Icones.Nota, contentDescription = null, tint = c.ouro)
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(zeroLimpo(titulo), fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = c.texto)
            if (artista.isNotEmpty()) Text(zeroLimpo(artista), fontSize = 17.sp, lineHeight = 22.sp, color = c.apoio)
            if (info.isNotEmpty()) Text(zeroLimpo(info), fontSize = spAte(15f, 1.5f), lineHeight = spAte(20f, 1.5f), fontWeight = FontWeight.Bold, color = c.ouro)
        }
        Spacer(Modifier.width(8.dp))
        if (grande) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = c.ouro, modifier = Modifier.size(32.dp))
        } else {
            Text("Abrir", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = c.ouro, maxLines = 1, softWrap = false)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = c.ouro, modifier = Modifier.size(22.dp))
        }
    }
}

/**
 * Dois botões lado a lado; com a letra grande, um embaixo do outro (lado a lado, "Abrir um PDF" quebrava em três linhas).
 * Cada botão recebe o Modifier que deve usar.
 */
@Composable
fun ParDeBotoes(primeiro: @Composable (Modifier) -> Unit, segundo: @Composable (Modifier) -> Unit, pesos: Pair<Float, Float> = 1f to 1f) {
    if (letraGrande()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            primeiro(Modifier.fillMaxWidth())
            segundo(Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
        focusedBorderColor = c.ouro, unfocusedBorderColor = c.linha, focusedLabelColor = c.ouro, unfocusedLabelColor = c.apoio,
        cursorColor = c.ouro, focusedTextColor = c.texto, unfocusedTextColor = c.texto,
    )
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text("Colar cifra", fontSize = 22.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    titulo, { titulo = it }, label = { Text("Nome da música") }, singleLine = true,
                    textStyle = TextStyle(fontSize = 18.sp, color = c.texto), colors = cores,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next, capitalization = KeyboardCapitalization.Sentences),
                )
                OutlinedTextField(
                    texto, { texto = it }, label = { Text("Cifra (acordes em cima da letra)") }, modifier = Modifier.height(220.dp),
                    textStyle = TextStyle(fontSize = 16.sp, fontFamily = AtkinsonMono, color = c.texto), colors = cores,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { aoSalvar(Musica(titulo = titulo.trim().ifBlank { "Minha cifra" }, fonte = "texto", texto = texto.trimEnd())) },
                enabled = texto.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Salvar", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (texto.isNotBlank()) c.ouro else c.apoio) }
        },
        dismissButton = {
            TextButton(onClick = aoFechar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancelar", fontSize = 18.sp, color = c.texto) }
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
    val pdf = lancadorPdf(r.abrirPdf)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Titulo("Repertório")
        if (salvas.isEmpty()) {
            // Vazio: o símbolo apagado e uma frase (antes era só um texto solto no alto).
            Column(
                Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SimboloOrfeu(64.dp, Modifier.alpha(0.4f))
                Text(
                    "Seu repertório está vazio. Abra uma música e toque na estrela para salvar aqui.",
                    fontSize = 19.sp, lineHeight = 26.sp, color = c.apoio, textAlign = TextAlign.Center,
                )
            }
        } else {
            Text(zeroLimpo(quantos(salvas.size, "música no repertório", "músicas no repertório")), fontSize = 18.sp, color = c.apoio)
        }
        salvas.forEach { m ->
            CartaoRepertorio(m, abrir = { abrirMusica(r, m) }, remover = { removerId = m.id })
        }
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
 * Uma música do repertório: o cartão inteiro abre; a lixeira (só o ícone, 52 dp, com nome para o
 * leitor de tela) fica afastada à direita, depois de um traço, para não ser tocada sem querer.
 */
@Composable
private fun CartaoRepertorio(m: Musica, abrir: () -> Unit, remover: () -> Unit) {
    val c = LocalCores.current
    val grande = letraGrande()
    val textos: @Composable (Modifier) -> Unit = { mod ->
        Column(mod, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(zeroLimpo(m.titulo), fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, color = c.texto)
            if (m.artista.isNotEmpty() && m.fonte != "pdf") Text(zeroLimpo(m.artista), fontSize = 17.sp, lineHeight = 22.sp, color = c.apoio)
            // O tom em que ela deixou a música (e quanto mudou), não o original do site.
            val tom = tomSalvo(m)
            val linhaTom = when {
                tom == null -> null
                mudancaDeTom(m) != null -> "${rotuloTom(tom)}, ${mudancaDeTom(m)}"
                else -> rotuloTom(tom)
            }
            val info = juntarInfo(listOfNotNull(linhaTom, Fontes.nome(m.fonte).ifEmpty { null }))
            if (info.isNotEmpty()) Text(zeroLimpo(info), fontSize = 16.sp, lineHeight = 21.sp, color = c.apoio)
        }
    }
    val lixeira: @Composable () -> Unit = {
        BotaoIcone(Icones.Lixeira, "Remover ${m.titulo} do repertório", tamanhoIcone = 24.dp, onClick = remover)
    }
    val fundo = Modifier.fillMaxWidth().clip(RoundedCornerShape(RAIO_CARTAO)).background(c.cartao).border(BORDA, c.linha, RoundedCornerShape(RAIO_CARTAO))
    if (grande) {
        // Letra grande: o texto ganha a largura toda e a lixeira desce para uma linha própria, depois de um traço.
        Column(fundo) {
            textos(
                Modifier.fillMaxWidth().heightIn(min = 72.dp).toqueVivo().clickable(role = Role.Button, onClickLabel = "Abrir", onClick = abrir)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
            Box(Modifier.fillMaxWidth().height(BORDA).padding(horizontal = 14.dp).background(c.linha))
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp), horizontalArrangement = Arrangement.End) { lixeira() }
        }
        return
    }
    Row(fundo.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).fillMaxHeight().heightIn(min = 72.dp).toqueVivo().clickable(role = Role.Button, onClickLabel = "Abrir", onClick = abrir)
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            textos(Modifier.weight(1f))
            Spacer(Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = c.ouro, modifier = Modifier.size(26.dp))
        }
        Box(Modifier.width(BORDA).fillMaxHeight().padding(vertical = 14.dp).background(c.linha))
        Box(Modifier.padding(horizontal = 8.dp)) { lixeira() }
    }
}

/** Caixa com título usada nos Ajustes. */
@Composable
private fun CaixaAjuste(titulo: String, explicacao: String = "", conteudo: @Composable () -> Unit) {
    val c = LocalCores.current
    Column(
        Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(RAIO_CARTAO)).border(BORDA, c.linha, RoundedCornerShape(RAIO_CARTAO)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(zeroLimpo(titulo), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.texto)
        if (explicacao.isNotEmpty()) Text(zeroLimpo(explicacao), fontSize = 16.sp, lineHeight = 21.sp, color = c.apoio)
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
            Column(Modifier.fillMaxWidth().background(c.fundo, RoundedCornerShape(RAIO_BOTAO)).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text("G      D", fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = tam, color = c.acorde, maxLines = 1, softWrap = false)
                Text("Lá no alto", fontFamily = AtkinsonMono, fontSize = tam, color = c.texto)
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
        LinhaInterruptor("Modo claro (creme)", a.claro, "Fundo creme, bom para lugares bem iluminados.") { v -> mudar { it.copy(claro = v) } }
        LinhaInterruptor("Alto contraste", a.contraste, "Cores mais fortes e bordas bem marcadas.") { v -> mudar { it.copy(contraste = v) } }
        LinhaInterruptor("Afinador fala comigo", a.voz, "Diz em voz alta se a corda está grave, aguda ou afinada.") { v -> mudar { it.copy(voz = v) } }
        LinhaInterruptor("Achar a corda sozinho", a.automatico, "O afinador descobre qual corda você tocou.") { v -> mudar { it.copy(automatico = v) } }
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
        Text(
            zeroLimpo("Orfeu 0.1 · versão de teste. As cifras vêm de sites como Cifra Club, Cifras.com.br e Ultimate Guitar, e os vídeos do YouTube. Tudo fica guardado só neste celular."),
            fontSize = 15.sp, color = c.apoio, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}

/** As quatro abas da barra de baixo (rota, nome e ícone). A estrela é a mesma do "Salvar no repertório". */
class AbaApp(val rota: String, val nome: String, val icone: ImageVector)

val ABAS_APP = listOf(
    AbaApp("inicio", "Início", Icones.Casa),
    AbaApp("cifras", "Cifras", Icones.Lupa),
    AbaApp("afinar", "Afinar", Icones.Afinar),
    AbaApp("repertorio", "Repertório", Icones.Estrela),
)

/**
 * Barra de baixo: a aba escolhida tem uma barrinha de ouro sólido de 3 dp em cima do ícone e o nome em ouro
 * (o fundo de ouro translúcido de antes sumia no tema claro). O nome cresce com a letra do celular até 16 sp,
 * diminuindo só o necessário para "Repertório" caber inteiro na largura da aba.
 */
@Composable
fun BarraAbas(atual: Int, escolher: (Int) -> Unit) {
    val c = LocalCores.current
    val e = LocalDensity.current.fontScale
    val medidor = rememberTextMeasurer()
    NavigationBar(containerColor = c.barra, contentColor = c.texto, tonalElevation = 0.dp) {
        ABAS_APP.forEachIndexed { i, a ->
            val ativo = i == atual
            BoxWithConstraints(
                Modifier.weight(1f).heightIn(min = 72.dp).align(Alignment.CenterVertically)
                    .selectable(selected = ativo, role = Role.Tab) { if (!ativo) escolher(i) },
                contentAlignment = Alignment.Center,
            ) {
                // tamanho "de verdade" (em sp com a letra 1,0): 15 normal, crescendo até 16
                val alvo = minOf(15f * e, 16f)
                val larguraMax = constraints.maxWidth - with(LocalDensity.current) { 4.dp.toPx() }
                val medida = remember(alvo, e) {
                    medidor.measure("Repertório", TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = (alvo / e).sp)).size.width
                }
                val real = if (medida > larguraMax) alvo * larguraMax / medida else alvo
                val cor = if (ativo) c.ouro else c.apoio
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(32.dp).height(3.dp).background(if (ativo) c.ouro else Color.Transparent, RoundedCornerShape(2.dp)))
                    Spacer(Modifier.height(6.dp))
                    Icon(a.icone, contentDescription = null, tint = cor, modifier = Modifier.size(24.dp * e.coerceIn(1f, 1.3f)))
                    Spacer(Modifier.height(2.dp))
                    Text(a.nome, fontSize = (real / e).sp, lineHeight = (real * 1.2f / e).sp, fontWeight = FontWeight.Bold, color = cor, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
