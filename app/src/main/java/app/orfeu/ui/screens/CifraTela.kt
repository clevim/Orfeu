package app.orfeu.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orfeu.data.Ajustes
import app.orfeu.data.CifraClub
import app.orfeu.data.Musica
import app.orfeu.data.Repertorio
import app.orfeu.data.Tamanhos
import app.orfeu.music.Acordes
import app.orfeu.music.Formas
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.ui.components.BotaoCartao
import app.orfeu.ui.components.BotaoOuro
import app.orfeu.ui.components.Chip
import app.orfeu.ui.components.Diagrama
import app.orfeu.ui.components.Icones
import app.orfeu.ui.components.Louro
import app.orfeu.ui.components.Voltar
import app.orfeu.ui.theme.AtkinsonMono
import app.orfeu.ui.theme.Cinzel
import app.orfeu.ui.theme.LocalCores
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CifraTela(url: String?, id: String?, ajustes: Ajustes, voltar: () -> Unit, ouvir: (Musica) -> Unit) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    var musica by remember { mutableStateOf<Musica?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    var tentativa by remember { mutableIntStateOf(0) }
    var transp by remember { mutableIntStateOf(0) }
    var fonte by remember { mutableIntStateOf(ajustes.fonte) }
    var rolar by remember { mutableStateOf(false) }
    var instDiag by remember { mutableIntStateOf(0) }
    val salvas by Repertorio.lista.collectAsState()
    val rolagem = rememberScrollState()

    LaunchedEffect(url, id, tentativa) {
        erro = null
        val salva = id?.let { Repertorio.achar(it) } ?: url?.let { Repertorio.acharPorUrl(it) }
        val m = if (salva != null && salva.texto.isNotEmpty()) {
            salva
        } else if (url != null) {
            runCatching { CifraClub.baixar(url) }.fold(
                onSuccess = { Musica(titulo = it.titulo, artista = it.artista, fonte = "cifraclub", url = url, tom = it.tom, texto = it.texto) },
                onFailure = { erro = "Não consegui abrir esta cifra agora. Confira a internet e tente de novo."; null },
            )
        } else null
        if (m != null) {
            musica = m
            transp = m.transposicao
            Repertorio.marcarUltima(ctx, m)
        }
    }
    LaunchedEffect(rolar) {
        while (rolar) {
            delay(30)
            rolagem.scrollBy(0.5f * ajustes.velocidade)
            if (rolagem.value >= rolagem.maxValue) rolar = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        val m = musica
        Column(Modifier.fillMaxWidth().background(c.barra).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Voltar(onClick = voltar)
                Spacer(Modifier.weight(1f))
                if (m != null) {
                    val salvo = salvas.any { it.id == m.id || (m.url.isNotEmpty() && it.url == m.url) }
                    BotaoCartao(if (salvo) "★ Salva" else "☆ Salvar", altura = 48.dp, fonte = 16) {
                        escopo.launch { if (salvo) Repertorio.remover(salvas.first { it.id == m.id || it.url == m.url }.id) else Repertorio.salvar(m.copy(transposicao = transp)) }
                    }
                    Spacer(Modifier.width(6.dp))
                    BotaoOuro("▶ Ouvir", altura = 48.dp, fonte = 16) { ouvir(m) }
                }
            }
            if (m != null) {
                Text(m.titulo, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = c.texto, lineHeight = 28.sp)
                val tomAtual = if (m.tom.isNotEmpty()) Acordes.transpor(m.tom, transp) else ""
                Text(
                    listOfNotNull(m.artista.ifEmpty { null }, if (tomAtual.isNotEmpty()) "Tom $tomAtual (${Acordes.nomeTom(tomAtual)})" else null,
                        if (transp == 0) "tom original" else if (transp > 0) "+$transp meio tom" else "$transp meio tom").joinToString(" · "),
                    fontSize = 16.sp, color = c.apoio,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    BotaoCartao("Tom −", Modifier.weight(1f), 52.dp) { transp-- }
                    BotaoOuro("Original", Modifier.weight(1f), 52.dp, 16) { transp = 0 }
                    BotaoCartao("Tom +", Modifier.weight(1f), 52.dp) { transp++ }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    BotaoCartao("A−", Modifier.weight(1f), 52.dp) { fonte = (fonte - 1).coerceAtLeast(0) }
                    BotaoCartao("A+", Modifier.weight(1f), 52.dp, 22) { fonte = (fonte + 1).coerceAtMost(3) }
                    BotaoOuro(if (rolar) "Parar" else "Rolar sozinho", Modifier.weight(1f), 52.dp, 15) { rolar = !rolar }
                }
            }
        }
        when {
            erro != null -> Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(erro!!, fontSize = 20.sp, color = c.texto)
                BotaoOuro("Tentar de novo", Modifier.fillMaxWidth()) { tentativa++ }
            }
            m == null -> Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = c.ouro)
                    Spacer(Modifier.height(12.dp))
                    Text("Abrindo a cifra…", fontSize = 19.sp, color = c.apoio)
                }
            }
            else -> {
                val tam = Tamanhos.cifraSp[fonte]
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rolagem).clickable(enabled = rolar, role = Role.Button) { rolar = false }
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                ) {
                    m.texto.lines().forEach { linha ->
                        if (Acordes.linhaDeAcordes(linha)) {
                            Text(Acordes.transporLinha(linha, transp), fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = tam.sp, lineHeight = (tam * 1.25).sp, color = c.acorde)
                        } else {
                            Text(linha.ifEmpty { " " }, fontFamily = AtkinsonMono, fontSize = tam.sp, lineHeight = (tam * 1.3).sp, color = c.texto)
                        }
                    }
                    Spacer(Modifier.height(40.dp))
                }
                val acordes = remember(m.texto, transp) { Acordes.acordesDoTexto(m.texto, transp) }
                if (acordes.isNotEmpty()) {
                    val inst = INSTRUMENTOS[instDiag]
                    val afinacao = inst.afinacoes[0].cordas.map { it.midi }
                    Column(Modifier.fillMaxWidth().background(c.barra).padding(vertical = 8.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Louro(40.dp)
                            Text("Acordes", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = c.ouro)
                            Spacer(Modifier.weight(1f))
                            INSTRUMENTOS.forEachIndexed { i, ins ->
                                val curto = when (ins.id) { "violao" -> "Violão"; "viola" -> "Viola"; else -> "Cavaco" }
                                Box(
                                    Modifier.heightIn(min = 40.dp).background(if (i == instDiag) c.ouro else c.cartao, RoundedCornerShape(12.dp))
                                        .clickable(role = Role.Tab) { instDiag = i }.padding(horizontal = 10.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) { Text(curto, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (i == instDiag) c.sobreOuro else c.texto) }
                            }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            acordes.forEach { a ->
                                Diagrama(a, remember(a, instDiag) { Formas.forma(a, inst.id, afinacao) }, afinacao.size)
                            }
                        }
                    }
                }
            }
        }
    }
}
