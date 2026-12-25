package app.orfeu.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orfeu.music.Forma
import app.orfeu.ui.theme.Cinzel
import app.orfeu.ui.theme.LocalCores

@Composable
fun Titulo(texto: String, modifier: Modifier = Modifier) {
    val c = LocalCores.current
    Text(texto, modifier = modifier.semantics { heading() }, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 27.sp, color = c.texto, lineHeight = 31.sp)
}

@Composable
fun Voltar(texto: String = "Voltar", onClick: () -> Unit) {
    val c = LocalCores.current
    Row(
        Modifier.heightIn(min = ALVO_MIN).clickable(role = Role.Button, onClick = onClick).padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = c.ouro)
        Spacer(Modifier.width(6.dp))
        Text(texto, color = c.ouro, fontWeight = FontWeight.Bold, fontSize = 19.sp)
    }
}

/** Menor alvo de toque do app (o Material pede 48 dp; para pessoas mais velhas usamos 52). */
val ALVO_MIN = 52.dp

/**
 * Recuo interno dos botões: o padrão do Material (24 dp de cada lado) quebrava palavras no meio
 * a 360 dp de largura com letra grande.
 */
val RECUO_BOTAO = PaddingValues(horizontal = 10.dp, vertical = 8.dp)

/** Texto do botão; com [descricao], o leitor de tela lê a descrição no lugar dos símbolos (★ ▶ − A+). */
@Composable
private fun TextoBotao(texto: String, fonte: Int, descricao: String?) {
    Text(
        texto, fontWeight = FontWeight.Bold, fontSize = fonte.sp, lineHeight = (fonte + 4).sp, textAlign = TextAlign.Center,
        modifier = if (descricao != null) Modifier.clearAndSetSemantics { contentDescription = descricao } else Modifier,
    )
}

@Composable
fun BotaoOuro(
    texto: String,
    modifier: Modifier = Modifier,
    altura: Dp = 58.dp,
    fonte: Int = 19,
    habilitado: Boolean = true,
    descricao: String? = null,
    onClick: () -> Unit,
) {
    val c = LocalCores.current
    val fonteToque = remember { MutableInteractionSource() }
    Button(
        onClick = onClick, modifier = modifier.toqueVivo(fonteToque).heightIn(min = maxOf(altura, ALVO_MIN)), enabled = habilitado, shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = c.ouro, contentColor = c.sobreOuro,
            disabledContainerColor = c.linha, disabledContentColor = c.apoio,
        ),
        contentPadding = RECUO_BOTAO,
        interactionSource = fonteToque,
    ) { TextoBotao(texto, fonte, descricao) }
}

@Composable
fun BotaoCartao(
    texto: String,
    modifier: Modifier = Modifier,
    altura: Dp = 56.dp,
    fonte: Int = 18,
    habilitado: Boolean = true,
    descricao: String? = null,
    onClick: () -> Unit,
) {
    val c = LocalCores.current
    val fonteToque = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick, modifier = modifier.toqueVivo(fonteToque).heightIn(min = maxOf(altura, ALVO_MIN)), enabled = habilitado, shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, if (habilitado) c.linha else c.linha.copy(alpha = 0.5f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = c.cartao, contentColor = c.texto,
            disabledContainerColor = c.cartao, disabledContentColor = c.apoio.copy(alpha = 0.6f),
        ),
        contentPadding = RECUO_BOTAO,
        interactionSource = fonteToque,
    ) { TextoBotao(texto, fonte, descricao) }
}

@Composable
fun CartaoAcao(icone: ImageVector, titulo: String, sub: String, onClick: () -> Unit) {
    val c = LocalCores.current
    Row(
        Modifier.fillMaxWidth().toqueVivo().clip(RoundedCornerShape(20.dp)).background(c.cartao).border(2.dp, c.linha, RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick).heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(50.dp).border(2.dp, c.ouro, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icone, contentDescription = null, tint = c.ouro, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, fontWeight = FontWeight.Bold, fontSize = 21.sp, color = c.texto)
            if (sub.isNotEmpty()) Text(sub, fontSize = 17.sp, color = c.apoio)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = c.ouro)
    }
}

@Composable
fun Chip(texto: String, ativo: Boolean, onClick: () -> Unit) {
    val c = LocalCores.current
    Box(
        Modifier.heightIn(min = ALVO_MIN).toqueVivo()
            .clip(RoundedCornerShape(999.dp))
            .background(if (ativo) c.ouro else Color.Transparent)
            .border(2.dp, if (ativo) c.ouro else c.linha, RoundedCornerShape(999.dp))
            .selectable(selected = ativo, role = Role.Tab, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(texto, color = if (ativo) c.sobreOuro else c.texto, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
}

@Composable
fun LinhaInterruptor(titulo: String, ligado: Boolean, explicacao: String = "", onChange: (Boolean) -> Unit) {
    val c = LocalCores.current
    Row(
        // A linha inteira liga e desliga (alvo grande); o leitor de tela lê o título e o estado juntos.
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.cartao).border(2.dp, c.linha, RoundedCornerShape(18.dp))
            .toggleable(value = ligado, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = c.texto)
            if (explicacao.isNotEmpty()) Text(explicacao, fontSize = 16.sp, color = c.apoio)
            Text(if (ligado) "Ligado" else "Desligado", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (ligado) c.ouro else c.apoio)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = ligado, onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = c.ouro, checkedThumbColor = c.sobreOuro, checkedBorderColor = c.ouro,
                uncheckedTrackColor = c.fundo, uncheckedThumbColor = c.apoio, uncheckedBorderColor = c.apoio,
            ),
        )
    }
}

/** Ramo de louros desenhado, usado como divisor. */
@Composable
fun Louro(largura: Dp = 160.dp, cor: Color = LocalCores.current.ouro) {
    Canvas(Modifier.width(largura).height(22.dp)) {
        val cy = size.height / 2
        val cx = size.width / 2
        for (lado in listOf(-1f, 1f)) {
            val x0 = cx + lado * 10.dp.toPx()
            val x1 = cx + lado * (size.width / 2 - 4.dp.toPx())
            drawLine(cor, Offset(x0, cy), Offset(x1, cy), strokeWidth = 1.6.dp.toPx())
            val n = ((size.width / 2 - 20.dp.toPx()) / 16.dp.toPx()).toInt().coerceAtLeast(3)
            for (i in 0 until n) {
                val x = x0 + lado * (10.dp.toPx() + i * ((kotlin.math.abs(x1 - x0) - 14.dp.toPx()) / n))
                val s = 1 - i * 0.5f / n
                for (cima in listOf(-1f, 1f)) {
                    val y = cy + cima * 4.5.dp.toPx() * s
                    rotate(lado * -30f * cima, Offset(x, y)) {
                        drawOval(cor, topLeft = Offset(x - 6.dp.toPx() * s, y - 2.6.dp.toPx() * s), size = Size(12.dp.toPx() * s, 5.2.dp.toPx() * s))
                    }
                }
            }
        }
        drawCircle(cor, radius = 3.5.dp.toPx(), center = Offset(cx, cy))
    }
}

/** Diagrama de acorde: cordas na vertical, casas na horizontal. */
@Composable
fun Diagrama(nome: String, forma: Forma?, cordas: Int) {
    val c = LocalCores.current
    val falado = remember(nome, forma, cordas) { descreverAcorde(nome, forma, cordas) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(96.dp).clearAndSetSemantics { contentDescription = falado },
    ) {
        Text(nome, color = c.acorde, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        if (forma == null) {
            Box(Modifier.height(86.dp), contentAlignment = Alignment.Center) {
                Text("sem desenho", fontSize = 15.sp, color = c.apoio, textAlign = TextAlign.Center)
            }
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (forma.base > 1) Text("${forma.base}ª", fontSize = 13.sp, color = c.apoio, modifier = Modifier.padding(end = 2.dp))
            Canvas(Modifier.width((cordas * 13).dp).height(86.dp)) {
                val esp = size.width / cordas
                val topo = 16.dp.toPx()
                val alt = (size.height - topo) / 4
                val xs = (0 until cordas).map { esp / 2 + it * esp }
                // pestana (ou capotraste), casas e cordas
                // traços em c.apoio: com c.linha eles quase sumiam no fundo
                drawLine(if (forma.base == 1) c.ouro else c.apoio, Offset(xs.first(), topo), Offset(xs.last(), topo), strokeWidth = if (forma.base == 1) 4.dp.toPx() else 1.5.dp.toPx())
                for (k in 1..4) drawLine(c.apoio.copy(alpha = 0.8f), Offset(xs.first(), topo + k * alt), Offset(xs.last(), topo + k * alt), strokeWidth = 1.2.dp.toPx())
                xs.forEach { drawLine(c.apoio, Offset(it, topo), Offset(it, size.height), strokeWidth = 1.4.dp.toPx()) }
                forma.casas.forEachIndexed { i, casa ->
                    if (i >= cordas) return@forEachIndexed
                    val x = xs[i]
                    when {
                        casa < 0 -> {
                            val r = 4.dp.toPx(); val y = 7.dp.toPx()
                            drawLine(c.apoio, Offset(x - r, y - r), Offset(x + r, y + r), strokeWidth = 1.5.dp.toPx())
                            drawLine(c.apoio, Offset(x - r, y + r), Offset(x + r, y - r), strokeWidth = 1.5.dp.toPx())
                        }
                        casa == 0 -> drawCircle(c.apoio, radius = 4.dp.toPx(), center = Offset(x, 7.dp.toPx()), style = Stroke(1.5.dp.toPx()))
                        else -> {
                            val rel = casa - forma.base + 1
                            if (rel in 1..4) drawCircle(c.ouro, radius = 5.5.dp.toPx(), center = Offset(x, topo + (rel - 0.5f) * alt))
                        }
                    }
                }
            }
        }
    }
}

/**
 * O desenho do acorde em palavras, para o leitor de tela. As cordas vão da mais grave (a da esquerda)
 * para a mais aguda: "Acorde C. 6ª corda não toca, 5ª corda casa 3, ..., 1ª corda solta."
 */
fun descreverAcorde(nome: String, forma: Forma?, cordas: Int): String {
    val falado = nome.replace("#", " sustenido").replace(Regex("(?<=[A-G])b"), " bemol")
    if (forma == null) return "Acorde $falado, sem desenho"
    val partes = forma.casas.take(cordas).mapIndexed { i, casa ->
        val n = cordas - i
        when {
            casa < 0 -> "${n}ª corda não toca"
            casa == 0 -> "${n}ª corda solta"
            else -> "${n}ª corda casa $casa"
        }
    }
    return "Acorde $falado. " + partes.joinToString(", ") + "."
}
