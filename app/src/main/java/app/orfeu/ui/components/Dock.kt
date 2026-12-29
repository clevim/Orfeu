package app.orfeu.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.orfeu.data.Tamanhos
import app.orfeu.ui.theme.LocalCores
import app.orfeu.ui.theme.RAIO_BOTAO
import app.orfeu.ui.theme.Tipo

// =============================================================================================
// Peças do dock de baixo (cifra e vídeo com a cifra): o mesmo visual nas duas telas.
// =============================================================================================

/**
 * "TOM / [−] G [+]": o nome em cota em cima e o valor grande em mono entre os dois botões redondos.
 * O valor novo entra de baixo (+) ou de cima (−), como um contador, em 160 ms (sem animação quando o
 * celular pede para reduzir). [embaixo]: algo pequeno debaixo do número (a escada de trastes da velocidade).
 */
@Composable
fun DockAjustador(
    rotulo: String,
    valor: String,
    descricao: String,
    menos: String,
    mais: String,
    podeMenos: Boolean = true,
    podeMais: Boolean = true,
    corValor: Color = Color.Unspecified,
    aoMenos: () -> Unit,
    aoMais: () -> Unit,
    embaixo: (@Composable () -> Unit)? = null,
) {
    val c = LocalCores.current
    val anima = animacoesLigadas()
    var subiu by remember { mutableStateOf(true) }
    Column {
        Text(
            rotulo.uppercase(), style = estiloCota(14f, 1.15f), color = c.apoio,
            maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 2.dp, bottom = 2.dp).clearAndSetSemantics { },
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            BotaoRedondo("−", menos, podeMenos) { subiu = false; aoMenos() }
            Column(
                Modifier.widthIn(min = 48.dp).clearAndSetSemantics { contentDescription = descricao },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AnimatedContent(
                    valor, Modifier.clipToBounds(), label = "valorDock",
                    transitionSpec = {
                        if (!anima) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            val d = if (subiu) 1 else -1
                            (slideInVertically(tween(160)) { it * d } + fadeIn(tween(160))) togetherWith
                                (slideOutVertically(tween(160)) { -it * d } + fadeOut(tween(120)))
                        }
                    },
                ) { v ->
                    val tam = spAte(if (v.length > 3) 24f else 30f, 1.15f)
                    Text(
                        zeroLimpo(v), style = Tipo.numeroGrande.copy(fontSize = tam, lineHeight = tam * 1.1f),
                        color = if (corValor == Color.Unspecified) c.texto else corValor, maxLines = 1, softWrap = false,
                    )
                }
                embaixo?.invoke()
            }
            BotaoRedondo("+", mais, podeMais) { subiu = true; aoMais() }
        }
    }
}

/** A escada de trastes embaixo da velocidade: um traste aceso por degrau, cada vão ~0,84 do anterior. */
@Composable
fun DockEscada(vel: Int) {
    val c = LocalCores.current
    val anima = animacoesLigadas()
    val haptico = LocalHapticFeedback.current
    var antes by remember { mutableIntStateOf(vel) }
    LaunchedEffect(vel) {
        if (vel != antes) haptico.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        antes = vel
    }
    val total = Tamanhos.VEL_MAX
    val cores = (1..total).map { k ->
        animateColorAsState(if (k <= vel) c.bronze else c.filete, if (anima) tween(120) else snap(), label = "trasteDock$k").value
    }
    Canvas(Modifier.padding(top = 3.dp).width(60.dp).height(10.dp).clearAndSetSemantics { }) {
        val px = 1.dp.toPx()
        // com 16 trastes os vãos encolhem menos que num braço de verdade, para o último não colar no vizinho
        val razao = 0.94f
        var soma = 0f
        var e = 1f
        repeat(total - 1) { soma += e; e *= razao }
        val util = size.width - 3 * px
        var x = 0f
        var vao = util / soma
        for (k in 0 until total) {
            drawRect(cores[k], Offset(x, 0f), Size(3 * px, size.height))
            x += vao
            vao *= razao
        }
    }
}

/**
 * Botão principal do dock: "▶ Rolar" / "⏸ Pausar" em bronze. Nunca vira "R…": se o nome com o ícone ao lado
 * não couber na largura, o ícone vai para cima e o nome embaixo. [descricao] é o que o leitor de tela lê.
 */
@Composable
fun DockBotaoRolar(rolando: Boolean, descricao: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalCores.current
    val fonteToque = remember { MutableInteractionSource() }
    val estilo = Tipo.botao.copy(fontSize = spAte(19f, 1.3f), lineHeight = spAte(23f, 1.3f))
    val nome = if (rolando) "Pausar" else "Rolar"
    val medidor = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val precisa = remember(nome, estilo) { medidor.measure(nome, estilo, maxLines = 1, softWrap = false).size.width } +
            with(LocalDensity.current) { (22 + 6 + 16 + 4).dp.toPx() }
        val empilhado = precisa > constraints.maxWidth
        Button(
            onClick = onClick,
            modifier = Modifier.toqueVivo(fonteToque).heightIn(min = 60.dp).then(if (constraints.hasBoundedWidth) Modifier.width(maxWidth) else Modifier)
                .clearAndSetSemantics {
                    contentDescription = descricao
                    onClick { onClick(); true }
                },
            shape = RoundedCornerShape(RAIO_BOTAO),
            colors = ButtonDefaults.buttonColors(containerColor = c.bronze, contentColor = c.sobreBronze),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            interactionSource = fonteToque,
        ) {
            val icone = if (rolando) Icones.Pausar else Icones.Tocar
            if (empilhado) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(icone, contentDescription = null, modifier = Modifier.size(22.dp))
                    Text(nome, style = estilo, maxLines = 1, softWrap = false)
                }
            } else {
                Icon(icone, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(6.dp))
                Text(nome, style = estilo, maxLines = 1, softWrap = false)
            }
        }
    }
}
