package app.orfeu.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orfeu.R
import app.orfeu.data.Ajustes
import app.orfeu.data.CifraClub
import app.orfeu.data.Musica
import app.orfeu.data.Repertorio
import app.orfeu.data.Resultado
import app.orfeu.data.Tamanhos
import app.orfeu.ui.components.BotaoCartao
import app.orfeu.ui.components.BotaoOuro
import app.orfeu.ui.components.CartaoAcao
import app.orfeu.ui.components.Chip
import app.orfeu.ui.components.Icones
import app.orfeu.ui.components.LinhaInterruptor
import app.orfeu.ui.components.Louro
import app.orfeu.ui.components.Titulo
import app.orfeu.ui.components.Voltar
import app.orfeu.ui.theme.Cinzel
import app.orfeu.ui.theme.LocalCores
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
)

@Composable
fun lancadorVoz(aoOuvir: (String) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val l = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(aoOuvir)
        }
    }
    return {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale o nome da música")
        try { l.launch(i) } catch (_: ActivityNotFoundException) {
            android.widget.Toast.makeText(ctx, "Este celular não tem reconhecimento de voz.", android.widget.Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
fun lancadorPdf(aoEscolher: (Musica) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val l = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val nome = ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cur ->
                if (cur.moveToFirst()) cur.getString(0) else null
            } ?: "Cifra em PDF"
            val m = Repertorio.acharPorUrl(uri.toString()) ?: Musica(titulo = nome.removeSuffix(".pdf"), artista = "PDF", fonte = "pdf", url = uri.toString())
            escopo.launch { Repertorio.salvar(m) }
            aoEscolher(m)
        }
    }
    return { l.launch(arrayOf("application/pdf")) }
}

@Composable
fun CampoBusca(valor: String, aoMudar: (String) -> Unit, aoBuscar: () -> Unit, aoFalar: () -> Unit) {
    val c = LocalCores.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = valor, onValueChange = aoMudar, modifier = Modifier.weight(1f).heightIn(min = 62.dp),
            placeholder = { Text("Música ou cantor", fontSize = 19.sp, color = c.apoio) },
            leadingIcon = { Icon(Icones.Lupa, contentDescription = null, tint = c.ouro) },
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 19.sp, color = c.texto),
            singleLine = true, shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { aoBuscar() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = c.ouro, unfocusedBorderColor = c.ouro, focusedContainerColor = c.cartao, unfocusedContainerColor = c.cartao, cursorColor = c.ouro,
            ),
        )
        Column(
            Modifier.size(62.dp).background(c.ouro, RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = aoFalar),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icones.Microfone, contentDescription = null, tint = c.sobreOuro)
            Text("Falar", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.sobreOuro)
        }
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
            Image(painterResource(if (c.claro) R.drawable.simbolo_azul else R.drawable.simbolo_ouro), contentDescription = null, modifier = Modifier.width(40.dp).height(56.dp), contentScale = ContentScale.Fit)
            Spacer(Modifier.width(8.dp))
            Text("ORFEU", fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = c.ouro)
            Spacer(Modifier.weight(1f))
            Column(
                Modifier.background(c.cartao, RoundedCornerShape(14.dp)).border(1.dp, c.linha, RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClick = r.ajustes).padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icones.Engrenagem, contentDescription = null, tint = c.ouro)
                Text("Ajustes", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = c.texto)
            }
        }
        Column {
            Text(saudacao, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = c.texto)
            Text("O que vamos tocar hoje?", fontSize = 20.sp, color = c.apoio)
        }
        CampoBusca(q, { q = it }, { if (q.isNotBlank()) r.buscar(q) }, falar)
        CartaoAcao(Icones.Afinar, "Afinar o instrumento", "Violão, viola ou cavaquinho", r.afinar)
        CartaoAcao(Icones.Pdf, "Abrir cifra em PDF", "Arquivos do celular", pdf)
        CartaoAcao(Icones.Tocar, "Ouvir no YouTube", "Para tocar junto", { r.ouvir("") })
        ultima?.let { u ->
            Column(
                Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(22.dp)).border(1.dp, c.ouro.copy(alpha = 0.4f), RoundedCornerShape(22.dp)).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Louro(150.dp)
                Text("TOCOU POR ÚLTIMO", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
                Text(u.titulo, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = c.texto, textAlign = TextAlign.Center)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(listOf(u.artista, if (u.tom.isNotEmpty()) "Tom ${u.tom}" else "").filter { it.isNotEmpty() }.joinToString(" · "), fontSize = 17.sp, color = c.apoio, modifier = Modifier.weight(1f))
                    BotaoOuro("Abrir", altura = 48.dp, fonte = 17) { if (u.fonte == "pdf") r.abrirPdf(u) else r.abrirCifra(u.url.ifEmpty { null }, if (u.url.isEmpty()) u.id else null) }
                }
            }
        }
    }
}

@Composable
fun BuscaTela(inicial: String, r: Rotas) {
    val c = LocalCores.current
    var q by rememberSaveable { mutableStateOf(inicial) }
    var aba by rememberSaveable { mutableStateOf(0) }
    var resultados by remember { mutableStateOf<List<Resultado>?>(null) }
    var buscando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    var colar by remember { mutableStateOf(false) }
    val escopo = rememberCoroutineScope()
    val salvas by Repertorio.lista.collectAsState()
    val pdf = lancadorPdf(r.abrirPdf)
    fun buscar() {
        if (q.isBlank()) return
        buscando = true; erro = null; aba = 0
        escopo.launch {
            val res = runCatching { CifraClub.buscar(q) }
            buscando = false
            resultados = res.getOrNull()
            if (res.isFailure) erro = "Não consegui buscar agora. Confira a internet ou cole o link da cifra do Cifra Club."
            else if (resultados.isNullOrEmpty()) erro = "Não achei. Tente \"nome da música - cantor\" ou cole o link da cifra."
        }
    }
    val falar = lancadorVoz { q = it; buscar() }
    LaunchedEffect(inicial) { if (inicial.isNotBlank() && resultados == null) buscar() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Titulo("Cifras")
        CampoBusca(q, { q = it }, { buscar() }, falar)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Cifra Club", aba == 0) { aba = 0 }
            Chip("Salvas (${salvas.size})", aba == 1) { aba = 1 }
        }
        if (aba == 0) {
            when {
                buscando -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = c.ouro, modifier = Modifier.size(28.dp)); Spacer(Modifier.width(12.dp))
                    Text("Procurando…", fontSize = 19.sp, color = c.apoio)
                }
                erro != null -> Text(erro!!, fontSize = 19.sp, color = c.texto)
                resultados != null -> {
                    Text("${resultados!!.size} cifras encontradas", fontSize = 18.sp, color = c.apoio)
                    resultados!!.forEach { res -> ItemMusica(res.titulo, res.artista, "Cifra Club") { r.abrirCifra(res.url, null) } }
                }
                else -> Text("Escreva ou fale o nome da música. Você também pode colar o link de uma cifra do Cifra Club.", fontSize = 18.sp, color = c.apoio)
            }
        } else {
            val filtradas = salvas.filter { q.isBlank() || it.titulo.contains(q, true) || it.artista.contains(q, true) }
            if (filtradas.isEmpty()) Text("Nenhuma música salva ainda.", fontSize = 18.sp, color = c.apoio)
            filtradas.forEach { m -> ItemMusica(m.titulo, m.artista, if (m.fonte == "pdf") "PDF" else "Salva") { if (m.fonte == "pdf") r.abrirPdf(m) else r.abrirCifra(m.url.ifEmpty { null }, m.id) } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotaoCartao("Abrir um PDF", Modifier.weight(1f), fonte = 17, onClick = pdf)
            BotaoCartao("Colar uma cifra", Modifier.weight(1f), fonte = 17) { colar = true }
        }
    }
    if (colar) ColarCifra(aoFechar = { colar = false }) { m -> escopo.launch { Repertorio.salvar(m); colar = false; r.abrirCifra(null, m.id) } }
}

@Composable
fun ItemMusica(titulo: String, artista: String, info: String, onClick: () -> Unit) {
    val c = LocalCores.current
    Row(
        Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(20.dp)).border(1.dp, c.linha, RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp).background(c.ouro.copy(alpha = 0.15f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(Icones.Nota, contentDescription = null, tint = c.ouro)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = c.texto)
            if (artista.isNotEmpty()) Text(artista, fontSize = 17.sp, color = c.apoio)
            Text(info, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = c.ouro)
        }
        Text("Abrir", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = c.ouro)
    }
}

@Composable
fun ColarCifra(aoFechar: () -> Unit, aoSalvar: (Musica) -> Unit) {
    val c = LocalCores.current
    var titulo by remember { mutableStateOf("") }
    var texto by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text("Colar uma cifra", fontSize = 22.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(titulo, { titulo = it }, label = { Text("Nome da música") }, singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 18.sp, color = c.texto))
                OutlinedTextField(texto, { texto = it }, label = { Text("Cifra (acordes em cima da letra)") }, modifier = Modifier.height(220.dp), textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, color = c.texto))
            }
        },
        confirmButton = { TextButton(onClick = { if (texto.isNotBlank()) aoSalvar(Musica(titulo = titulo.ifBlank { "Minha cifra" }, fonte = "texto", texto = texto)) }) { Text("Salvar", fontSize = 18.sp, color = c.ouro) } },
        dismissButton = { TextButton(onClick = aoFechar) { Text("Cancelar", fontSize = 18.sp, color = c.texto) } },
        containerColor = c.barra,
    )
}

@Composable
fun RepertorioTela(r: Rotas) {
    val c = LocalCores.current
    val salvas by Repertorio.lista.collectAsState()
    val escopo = rememberCoroutineScope()
    var remover by remember { mutableStateOf<Musica?>(null) }
    var colar by remember { mutableStateOf(false) }
    val pdf = lancadorPdf(r.abrirPdf)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Titulo("Repertório")
        Text(if (salvas.isEmpty()) "Ainda não há músicas salvas. Abra uma cifra e toque em ☆ Salvar." else "${salvas.size} músicas salvas", fontSize = 18.sp, color = c.apoio)
        salvas.forEach { m ->
            Row(
                Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(18.dp)).border(1.dp, c.linha, RoundedCornerShape(18.dp)).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).clickable(role = Role.Button) { if (m.fonte == "pdf") r.abrirPdf(m) else r.abrirCifra(m.url.ifEmpty { null }, m.id) }.padding(vertical = 8.dp)) {
                    Text(m.titulo, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.texto)
                    Text(listOf(m.artista, if (m.tom.isNotEmpty()) "Tom ${m.tom}" else "", when (m.fonte) { "pdf" -> "PDF"; "texto" -> "Colada"; else -> "Cifra Club" }).filter { it.isNotEmpty() }.joinToString(" · "), fontSize = 16.sp, color = c.apoio)
                }
                TextButton(onClick = { remover = m }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Tirar", fontSize = 16.sp, color = c.apoio) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotaoCartao("+ Abrir PDF", Modifier.weight(1f), fonte = 17, onClick = pdf)
            BotaoCartao("+ Colar cifra", Modifier.weight(1f), fonte = 17) { colar = true }
        }
    }
    remover?.let { m ->
        AlertDialog(
            onDismissRequest = { remover = null },
            title = { Text("Tirar do repertório?", fontSize = 22.sp, fontWeight = FontWeight.Bold) },
            text = { Text("\"${m.titulo}\" sai da sua lista. Dá para salvar de novo depois.", fontSize = 18.sp) },
            confirmButton = { TextButton(onClick = { escopo.launch { Repertorio.remover(m.id) }; remover = null }) { Text("Tirar", fontSize = 18.sp, color = c.ouro) } },
            dismissButton = { TextButton(onClick = { remover = null }) { Text("Cancelar", fontSize = 18.sp, color = c.texto) } },
            containerColor = c.barra,
        )
    }
    if (colar) ColarCifra(aoFechar = { colar = false }) { m -> escopo.launch { Repertorio.salvar(m); colar = false; r.abrirCifra(null, m.id) } }
}

@Composable
fun AjustesTela(a: Ajustes, salvar: (Ajustes) -> Unit, voltar: () -> Unit) {
    val c = LocalCores.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Voltar(onClick = voltar)
        Titulo("Ajustes")
        Column(
            Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(18.dp)).border(1.dp, c.linha, RoundedCornerShape(18.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Tamanho da letra da cifra: ${Tamanhos.nomes[a.fonte]}", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.texto)
            Text("Lá no alto da serra", fontSize = Tamanhos.cifraSp[a.fonte].sp, color = c.texto)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotaoCartao("A− Menor", Modifier.weight(1f)) { salvar(a.copy(fonte = (a.fonte - 1).coerceAtLeast(0))) }
                BotaoOuro("A+ Maior", Modifier.weight(1f)) { salvar(a.copy(fonte = (a.fonte + 1).coerceAtMost(3))) }
            }
        }
        LinhaInterruptor("Modo claro (creme)", a.claro) { salvar(a.copy(claro = it)) }
        LinhaInterruptor("Alto contraste", a.contraste) { salvar(a.copy(contraste = it)) }
        LinhaInterruptor("Afinador fala comigo", a.voz) { salvar(a.copy(voz = it)) }
        LinhaInterruptor("Achar a corda sozinho", a.automatico) { salvar(a.copy(automatico = it)) }
        Column(
            Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(18.dp)).border(1.dp, c.linha, RoundedCornerShape(18.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Velocidade da rolagem: ${a.velocidade}", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.texto)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotaoCartao("Mais devagar", Modifier.weight(1f), fonte = 16) { salvar(a.copy(velocidade = (a.velocidade - 1).coerceAtLeast(1))) }
                BotaoCartao("Mais rápido", Modifier.weight(1f), fonte = 16) { salvar(a.copy(velocidade = (a.velocidade + 1).coerceAtMost(6))) }
            }
        }
        Column(
            Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(18.dp)).border(1.dp, c.linha, RoundedCornerShape(18.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Nota Lá de referência: ${a.la} Hz", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.texto)
            Text("Deixe em 440 Hz, a menos que o grupo combine outra.", fontSize = 16.sp, color = c.apoio)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotaoCartao("− 1 Hz", Modifier.weight(1f)) { salvar(a.copy(la = (a.la - 1).coerceAtLeast(430))) }
                BotaoCartao("440", Modifier.weight(1f)) { salvar(a.copy(la = 440)) }
                BotaoCartao("+ 1 Hz", Modifier.weight(1f)) { salvar(a.copy(la = (a.la + 1).coerceAtMost(450))) }
            }
        }
        Text("Orfeu 0.1 · versão de teste. As cifras vêm do site Cifra Club e os vídeos do YouTube.", fontSize = 15.sp, color = c.apoio, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    }
}
