package app.orfeu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orfeu.data.CifraDoPdf
import app.orfeu.ui.theme.BORDA
import app.orfeu.ui.theme.LocalCores
import app.orfeu.ui.theme.RAIO_BOTAO
import app.orfeu.ui.theme.RAIO_CARTAO
import app.orfeu.ui.theme.Tipo

/** "Achei 100 músicas" / "Achei 1 música". */
fun tituloAchei(n: Int): String = if (n == 1) "Achei 1 música neste PDF" else "Achei $n músicas neste PDF"

/** Rótulo do botão de guardar, com quantas estão marcadas. */
fun textoGuardar(n: Int): String = when (n) {
    0 -> "Marque uma música"
    1 -> "Guardar 1 música"
    else -> "Guardar $n músicas"
}

/**
 * Pergunta se as músicas achadas no PDF viram cifras do Orfeu. Lista para ver e desmarcar; as que já estão no
 * repertório (mesmo nome e artista) aparecem desmarcadas e apagadas. [guardando] mostra o andamento no lugar
 * dos botões.
 */
@Composable
fun DialogoCifrasDoPdf(
    musicas: List<CifraDoPdf>,
    jaTem: (CifraDoPdf) -> Boolean,
    guardando: Boolean,
    guardar: (List<CifraDoPdf>) -> Unit,
    soAbrir: () -> Unit,
) {
    val c = LocalCores.current
    val repetidas = remember(musicas) { musicas.map { jaTem(it) } }
    val marcadas = remember(musicas) { mutableStateListOf<Boolean>().apply { addAll(repetidas.map { !it }) } }
    val novas = repetidas.count { !it }
    var verLista by remember(musicas) { mutableStateOf(musicas.size <= 3) }
    val n = marcadas.count { it }
    // O texto e a lista rolam juntos num espaço só; os botões ficam sempre à vista embaixo (com a letra
    // grande, o texto sozinho já passava da altura do diálogo e empurrava os botões para fora).
    AlertDialog(
        onDismissRequest = { if (!guardando) soAbrir() },
        // Título com a letra do celular só até 140%: a 200% ele tomava um terço do diálogo.
        title = { Text(tituloAchei(musicas.size), style = Tipo.tituloLinha, fontSize = spAte(22f, 1.4f), lineHeight = spAte(28f, 1.4f)) },
        text = {
            LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item {
                    Text(
                        when {
                            novas == 0 -> "Todas já estão no seu repertório."
                            novas < musicas.size -> "Guardar no repertório como cifras do Orfeu? ${musicas.size - novas} já estão lá e ficam de fora."
                            else -> "Guardar no repertório como cifras do Orfeu? Elas abrem com rolagem, troca de tom e acordes, como as da busca."
                        },
                        style = Tipo.corpo, color = c.texto, modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                if (verLista) {
                    if (novas > 1 && !guardando) {
                        item {
                            val todas = n == novas
                            BotaoCartao(
                                if (todas) "Desmarcar todas" else "Marcar todas", Modifier.fillMaxWidth(), altura = ALVO_MIN, fonte = 17, maxLinhas = 2,
                                reservar = listOf("Desmarcar todas", "Marcar todas"),
                            ) {
                                for (i in marcadas.indices) marcadas[i] = !todas && !repetidas[i]
                            }
                        }
                    }
                    itemsIndexed(musicas) { i, m ->
                        LinhaMarcavel(m, marcadas.getOrElse(i) { false }, repetidas[i], habilitada = !guardando && !repetidas[i]) { marcadas[i] = it }
                    }
                } else {
                    item {
                        BotaoCartao("Ver a lista", Modifier.fillMaxWidth(), altura = ALVO_MIN, fonte = 17, maxLinhas = 1, descricao = "Ver a lista das músicas") { verLista = true }
                    }
                }
            }
        },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (guardando) {
                    CarregandoOrfeu("Guardando as cifras…", compacto = true)
                } else {
                    if (novas > 0) {
                        // o rótulo muda a cada marca ("Guardar 9 músicas" → "Marque uma música"): a altura é a do maior,
                        // e o diálogo não cresce nem se mexe enquanto a pessoa marca
                        BotaoOuro(
                            textoGuardar(n), Modifier.fillMaxWidth(), habilitado = n > 0, icone = Icones.Cifra, maxLinhas = 3,
                            reservar = listOf(textoGuardar(0), textoGuardar(1), textoGuardar(novas)),
                        ) {
                            guardar(musicas.filterIndexed { i, _ -> marcadas.getOrElse(i) { false } })
                        }
                    }
                    BotaoCartao("Só abrir o PDF como está", Modifier.fillMaxWidth(), icone = Icones.Pdf, maxLinhas = 3, onClick = soAbrir)
                }
            }
        },
        containerColor = c.barra, titleContentColor = c.texto, textContentColor = c.texto,
        shape = RoundedCornerShape(RAIO_CARTAO),
    )
}

@Composable
private fun LinhaMarcavel(m: CifraDoPdf, marcada: Boolean, repetida: Boolean, habilitada: Boolean, mudar: (Boolean) -> Unit) {
    val c = LocalCores.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = ALVO_MIN)
            .toggleable(marcada, enabled = habilitada, role = Role.Checkbox, onValueChange = mudar)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Caixinha desenhada (no estilo do app): cheia de bronze com ✓ quando marcada.
        Box(
            Modifier.size(28.dp)
                .background(if (marcada) c.bronze else c.barra, RoundedCornerShape(RAIO_BOTAO / 2))
                .border(BORDA, if (habilitada || marcada) c.bronze else c.linha, RoundedCornerShape(RAIO_BOTAO / 2)),
            contentAlignment = Alignment.Center,
        ) {
            if (marcada) Text("✓", color = c.sobreBronze, fontWeight = FontWeight.Bold, fontSize = spAte(17f, 1f), lineHeight = spAte(17f, 1f))
        }
        Column(Modifier.weight(1f)) {
            Text(
                m.titulo, style = Tipo.corpoForte, color = if (repetida) c.apoio else c.texto,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            val info = when {
                repetida -> "Já está no repertório"
                else -> juntarInfo(listOf(m.artista, if (m.tom.isNotEmpty()) "Tom ${m.tom}" else ""))
            }
            if (info.isNotEmpty()) Text(info, style = Tipo.apoio, fontSize = 16.sp, color = c.apoio, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
