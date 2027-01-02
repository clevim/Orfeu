package app.orfeu.ui.components

import androidx.compose.ui.unit.Dp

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
import androidx.compose.ui.semantics.disabled
import androidx.compose.foundation.BorderStroke
import app.orfeu.ui.theme.BORDA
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
 * A largura mínima da coluna do número do dock: 48 dp ou a do maior de [possiveis] (no tamanho em que cada um
 * aparece: com mais de 3 letras a letra diminui). "Em" → "F#m" não empurra mais o + e o botão ao lado.
 */
@Composable
fun larguraMinimaDoValor(possiveis: List<String>): Dp {
    if (possiveis.isEmpty()) return 48.dp
    val medidor = rememberTextMeasurer()
    val dens = LocalDensity.current
    val pequeno = spAte(24f, 1.15f)
    val grande = spAte(30f, 1.15f)
    return remember(possiveis, pequeno, grande, dens) {
        val maior = larguraDoMaiorTexto(medidor, possiveis.map { v ->
            val tam = if (v.length > 3) pequeno else grande
            PecaTexto(v, Tipo.numeroGrande.copy(fontSize = tam, lineHeight = tam * 1.1f), 1)
        })
        maxOf(48.dp, with(dens) { maior.toDp() })
    }
}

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
    /** os valores que podem aparecer: a coluna do número tem a largura do maior ([larguraMinimaDoValor]) */
    possiveis: List<String> = emptyList(),
    embaixo: (@Composable () -> Unit)? = null,
) {
    val c = LocalCores.current
    val anima = animacoesLigadas()
    var subiu by remember { mutableStateOf(true) }
    val larguraValor = larguraMinimaDoValor(possiveis)
    Column {
        Text(
            rotulo.uppercase(), style = estiloCota(14f, 1.15f), color = c.apoio,
            maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 2.dp, bottom = 2.dp).clearAndSetSemantics { },
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            BotaoRedondo("−", menos, podeMenos) { subiu = false; aoMenos() }
            Column(
                Modifier.widthIn(min = larguraValor).clearAndSetSemantics { contentDescription = descricao },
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

/**
 * Onde desenhar os [total] trastes da escada da velocidade numa faixa de [largura] px: a largura de cada traste e
 * o x de cada um. Os vãos encolhem da esquerda para a direita como num braço de violão, mas o menor vão ainda
 * deixa [folgaMin] px de fundo entre dois trastes. Com 16 velocidades, a conta antiga (traste de 3 dp e cada vão
 * 0,94 do anterior, em 60 dp) deixava os últimos seis vãos menores que o próprio traste: eles se encostavam e a
 * ponta da escada virava um bloco só, sem dar para contar os degraus.
 */
fun trastesDaEscada(total: Int, largura: Float, barraMax: Float, folgaMin: Float): Pair<Float, FloatArray> {
    if (total <= 0 || largura <= 0f) return 0f to FloatArray(0)
    if (total == 1) return minOf(barraMax, largura) to floatArrayOf(0f)
    // traste fino o bastante para sobrar fundo entre todos (no máximo [barraMax])
    val barra = minOf(barraMax, largura / (total * 2f)).coerceAtLeast(0.5f)
    val util = largura - barra
    // a razão mais perto de um braço de verdade (0,9) que ainda deixa o último vão com a folga
    var razao = 0.9f
    while (razao < 1f) {
        var soma = 0f
        var e = 1f
        repeat(total - 1) { soma += e; e *= razao }
        val ultimo = util / soma * e / razao
        if (ultimo >= barra + folgaMin) break
        razao += 0.005f
    }
    razao = razao.coerceAtMost(1f)
    var soma = 0f
    var e = 1f
    repeat(total - 1) { soma += e; e *= razao }
    val xs = FloatArray(total)
    var x = 0f
    var vao = util / soma
    for (k in 0 until total) {
        xs[k] = x
        x += vao
        vao *= razao
    }
    return barra to xs
}

/** A escada de trastes embaixo da velocidade: um traste aceso por degrau, os vãos encolhendo como no braço. */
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
        val (barra, xs) = trastesDaEscada(total, size.width, 3 * px, px)
        for (k in 0 until total) drawRect(cores[k], Offset(xs[k], 0f), Size(barra, size.height))
    }
}

/**
 * Botão principal do dock: "▶ Rolar" / "⏸ Pausar" em bronze. Nunca vira "R…": se o nome com o ícone ao lado
 * não couber na largura, o ícone vai para cima e o nome embaixo. [descricao] é o que o leitor de tela lê.
 * Com o vídeo na cifra: [nome] "Começar", "Continuar" ou "Pausar" ([reservar]: todos os nomes que ele pode ter).
 */
@Composable
fun DockBotaoRolar(
    rolando: Boolean,
    descricao: String,
    modifier: Modifier = Modifier,
    nome: String = if (rolando) "Pausar" else "Rolar",
    reservar: List<String> = listOf("Pausar", "Rolar"),
    habilitado: Boolean = true,
    onClick: () -> Unit,
) {
    val c = LocalCores.current
    val fonteToque = remember { MutableInteractionSource() }
    val estilo = Tipo.botao.copy(fontSize = spAte(19f, 1.3f), lineHeight = spAte(23f, 1.3f))
    val medidor = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        // mede com o mais largo dos nomes: trocar Rolar por Pausar não muda o botão de jeito (nem de altura)
        val precisa = remember(estilo, reservar) { (reservar + nome).maxOf { medidor.measure(it, estilo, maxLines = 1, softWrap = false).size.width } } +
            with(LocalDensity.current) { (22 + 6 + 16 + 4).dp.toPx() }
        val empilhado = precisa > constraints.maxWidth
        Button(
            onClick = onClick,
            enabled = habilitado,
            modifier = Modifier.toqueVivo(fonteToque).heightIn(min = 60.dp).then(if (constraints.hasBoundedWidth) Modifier.width(maxWidth) else Modifier)
                .clearAndSetSemantics {
                    contentDescription = descricao
                    if (!habilitado) disabled()
                    onClick { onClick(); true }
                },
            shape = RoundedCornerShape(RAIO_BOTAO),
            colors = ButtonDefaults.buttonColors(
                containerColor = c.bronze, contentColor = c.sobreBronze,
                disabledContainerColor = Color.Transparent, disabledContentColor = c.apoio.copy(alpha = 0.6f),
            ),
            border = if (habilitado) null else BorderStroke(BORDA, c.linha),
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
