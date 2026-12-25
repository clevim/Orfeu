package app.orfeu.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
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
    Text(texto, modifier = modifier, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 27.sp, color = c.texto, lineHeight = 31.sp)
}

@Composable
fun Voltar(texto: String = "Voltar", onClick: () -> Unit) {
    val c = LocalCores.current
    Row(
        Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = c.ouro)
        Spacer(Modifier.width(6.dp))
        Text(texto, color = c.ouro, fontWeight = FontWeight.Bold, fontSize = 19.sp)
    }
}

@Composable
fun BotaoOuro(texto: String, modifier: Modifier = Modifier, altura: Dp = 58.dp, fonte: Int = 19, onClick: () -> Unit) {
    val c = LocalCores.current
    Button(
        onClick = onClick, modifier = modifier.heightIn(min = altura), shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = c.ouro, contentColor = c.sobreOuro),
    ) { Text(texto, fontWeight = FontWeight.Bold, fontSize = fonte.sp, textAlign = TextAlign.Center) }
}

@Composable
fun BotaoCartao(texto: String, modifier: Modifier = Modifier, altura: Dp = 56.dp, fonte: Int = 18, onClick: () -> Unit) {
    val c = LocalCores.current
    OutlinedButton(
        onClick = onClick, modifier = modifier.heightIn(min = altura), shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, c.linha),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = c.cartao, contentColor = c.texto),
    ) { Text(texto, fontWeight = FontWeight.Bold, fontSize = fonte.sp, textAlign = TextAlign.Center) }
}

@Composable
fun CartaoAcao(icone: ImageVector, titulo: String, sub: String, onClick: () -> Unit) {
    val c = LocalCores.current
    Row(
        Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(20.dp)).border(1.dp, c.linha, RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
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
        Modifier.heightIn(min = 44.dp)
            .background(if (ativo) c.ouro else Color.Transparent, RoundedCornerShape(999.dp))
            .border(1.dp, if (ativo) c.ouro else c.linha, RoundedCornerShape(999.dp))
            .clickable(role = Role.Tab, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(texto, color = if (ativo) c.sobreOuro else c.texto, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
}

@Composable
fun LinhaInterruptor(titulo: String, ligado: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalCores.current
    Row(
        Modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(18.dp)).border(1.dp, c.linha, RoundedCornerShape(18.dp))
            .clickable(role = Role.Switch) { onChange(!ligado) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = c.texto)
            Text(if (ligado) "Ligado" else "Desligado", fontSize = 16.sp, color = c.apoio)
        }
        Switch(
            checked = ligado, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = c.ouro, checkedThumbColor = Color.White),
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
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(96.dp)) {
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
                drawLine(if (forma.base == 1) c.ouro else c.linha, Offset(xs.first(), topo), Offset(xs.last(), topo), strokeWidth = if (forma.base == 1) 4.dp.toPx() else 1.5.dp.toPx())
                for (k in 1..4) drawLine(c.linha, Offset(xs.first(), topo + k * alt), Offset(xs.last(), topo + k * alt), strokeWidth = 1.dp.toPx())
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
