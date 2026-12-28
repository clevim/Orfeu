package app.orfeu.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.orfeu.ui.theme.BORDA
import app.orfeu.ui.theme.FILETE
import app.orfeu.ui.theme.LocalCores
import app.orfeu.ui.theme.RAIO_ETIQUETA
import app.orfeu.ui.theme.Tipo
import kotlinx.coroutines.delay

// =============================================================================================
// Peças da "Bancada": cota, filete, etiqueta do luthier e linha de ferramenta.
// Cada detalhe de ofício tem uma função: a cota nomeia a seção, o filete separa, a etiqueta marca a música.
// =============================================================================================

/**
 * Progresso do "traço a lápis": na primeira vez que a peça aparece, a linha se desenha da esquerda para
 * a direita (280 ms, 40 ms depois do texto). Depois fica parada. Sem animações, já vem desenhada.
 */
@Composable
fun tracoLapis(atraso: Int = 40): Float {
    val anima = animacoesLigadas()
    var feito by rememberSaveable { mutableStateOf(!anima) }
    val p = remember { Animatable(if (feito) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (feito) {
            p.snapTo(1f)
            return@LaunchedEffect
        }
        delay(atraso.toLong())
        p.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
        feito = true
    }
    return p.value
}

/**
 * Estilo da cota (mono em caixa-alta espaçada) no tamanho [sp] crescendo até [maxEscala].
 * Nunca fica abaixo de 14 sp de verdade e, com a letra grande, o espaçamento entre as letras diminui
 * (0,10 em → 0,05 em) para a palavra caber sem ficar miúda.
 */
@Composable
fun estiloCota(sp: Float = 14f, maxEscala: Float = 1.25f): TextStyle {
    val e = LocalDensity.current.fontScale
    val tam = spAte(sp.coerceAtLeast(14f), maxEscala)
    val espaco = when {
        e >= 1.45f -> 0.05.em
        e >= 1.15f -> 0.08.em
        else -> 0.1.em
    }
    return Tipo.cota.copy(fontSize = tam, lineHeight = tam * 1.28f, letterSpacing = espaco)
}

/**
 * Cota: o rótulo de seção da planta do luthier. Mono em caixa-alta espaçada, em [LocalCores].apoio,
 * com a linha de cota indo até a margem e um tique na ponta. O leitor de tela lê como título de seção.
 * [comFilete] false: só o rótulo (quando já há um filete logo embaixo).
 * Se o rótulo não deixa ao menos 28 dp para a linha, a linha some e o rótulo usa a largura toda
 * (antes sobrava um risquinho ao lado do texto quebrado).
 */
@Composable
fun Cota(texto: String, modifier: Modifier = Modifier, comFilete: Boolean = true, cor: Color = Color.Unspecified) {
    val c = LocalCores.current
    val corTexto = if (cor == Color.Unspecified) c.apoio else cor
    val estilo = estiloCota()
    val medidor = rememberTextMeasurer()
    val rotulo = texto.uppercase()
    BoxWithConstraints(modifier.fillMaxWidth().semantics { heading() }) {
        val larguraTexto = remember(rotulo, estilo) { medidor.measure(rotulo, estilo, maxLines = 1, softWrap = false).size.width }
        val folga = constraints.maxWidth - larguraTexto - with(LocalDensity.current) { 38.dp.toPx() }
        val comLinha = comFilete && folga >= 0
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(rotulo, style = estilo, color = corTexto, modifier = if (comLinha) Modifier else Modifier.weight(1f, fill = false))
            if (comLinha) {
                val p = tracoLapis()
                val filete = c.filete
                Spacer(Modifier.width(10.dp))
                Canvas(Modifier.weight(1f).height(14.dp)) {
                    val y = size.height / 2f - 3.dp.toPx()
                    val fim = size.width * p
                    val w = FILETE.toPx()
                    drawLine(filete, Offset(0f, y), Offset(fim, y), strokeWidth = w)
                    if (p >= 1f) drawLine(filete, Offset(size.width - w / 2, y), Offset(size.width - w / 2, y + 7.dp.toPx()), strokeWidth = w)
                }
            }
        }
    }
}

/** Filete: linha de 1 dp que separa itens e grupos (no lugar do cartão com borda). */
@Composable
fun Filete(modifier: Modifier = Modifier, lapis: Boolean = false) {
    val c = LocalCores.current
    val p = if (lapis) tracoLapis() else 1f
    val cor = c.filete
    Canvas(modifier.fillMaxWidth().height(FILETE)) {
        drawLine(cor, Offset(0f, size.height / 2), Offset(size.width * p, size.height / 2), strokeWidth = size.height)
    }
}

/** Desenha um filete embaixo do elemento (linhas de lista). */
fun Modifier.fileteEmbaixo(cor: Color, topo: Boolean = false): Modifier = drawBehind {
    val w = FILETE.toPx()
    drawLine(cor, Offset(0f, size.height - w / 2), Offset(size.width, size.height - w / 2), strokeWidth = w)
    if (topo) drawLine(cor, Offset(0f, w / 2), Offset(size.width, w / 2), strokeWidth = w)
}

/**
 * Etiqueta do luthier: a única moldura do app, para a coisa mais importante da tela (a música).
 * Filete duplo como o binding de um violão: 1,5 dp de bronze por fora e 1 dp de filete por dentro, com 4 dp de folga.
 * Fundo [sup] (Jacarandá / papel), cantos de 4 dp.
 */
@Composable
fun Etiqueta(modifier: Modifier = Modifier, conteudo: @Composable ColumnScope.() -> Unit) {
    val c = LocalCores.current
    val fora = RoundedCornerShape(RAIO_ETIQUETA)
    Column(
        modifier.fillMaxWidth().clip(fora).background(c.sup).border(BORDA, c.bronze, fora)
            .padding(4.dp).border(FILETE, c.filete, RoundedCornerShape(2.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        content = conteudo,
    )
}

/** Peça pequena de papel com um valor em mono ("Tom G"): contorno de filete, cantos vivos. */
@Composable
fun Peca(texto: String, modifier: Modifier = Modifier) {
    val c = LocalCores.current
    Text(
        zeroLimpo(texto), style = Tipo.cota, fontSize = spAte(15f, 1.4f), lineHeight = spAte(19f, 1.4f), color = c.texto,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.border(FILETE, c.filete, RoundedCornerShape(2.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/**
 * Linha de ferramenta (Início, Repertório): ícone do ofício em bronze, título forte, apoio embaixo,
 * filete embaixo e "›" no fim. Ocupa metade da altura de um cartão. A linha inteira é um botão (72 dp ou mais).
 * O título fica sempre numa linha: se não couber, usa [tituloCurto] ("Afinar"); nunca parte uma palavra
 * ("instrument/o"). O leitor de tela lê o título inteiro.
 */
@Composable
fun LinhaFerramenta(
    icone: ImageVector,
    titulo: String,
    sub: String = "",
    modifier: Modifier = Modifier,
    icTam: Dp = 30.dp,
    tituloCurto: String? = null,
    onClick: () -> Unit,
) {
    val c = LocalCores.current
    Row(
        modifier.fillMaxWidth().toqueVivo().fileteEmbaixo(c.filete)
            .clickable(role = Role.Button, onClickLabel = null, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = if (sub.isEmpty()) titulo else "$titulo. $sub" }
            .heightIn(min = 74.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(44.dp), contentAlignment = Alignment.CenterStart) {
            Icon(icone, contentDescription = null, tint = c.bronze, modifier = Modifier.size(tamanhoIcone(icTam).coerceAtMost(40.dp)))
        }
        Spacer(Modifier.width(6.dp))
        BoxWithConstraints(Modifier.weight(1f)) {
            val medidor = rememberTextMeasurer()
            val estilo = Tipo.corpoForte
            val cabe = remember(titulo, estilo, constraints.maxWidth) {
                medidor.measure(titulo, estilo, maxLines = 1, softWrap = false).size.width <= constraints.maxWidth
            }
            val mostrado = if (cabe || tituloCurto == null) titulo else tituloCurto
            Column(Modifier.fillMaxWidth().clearAndSetSemantics { }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(zeroLimpo(mostrado), style = estilo, color = c.texto, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                if (sub.isNotEmpty()) Text(zeroLimpo(sub), style = Tipo.apoio, color = c.apoio)
            }
        }
        Icon(Icones.Seta, contentDescription = null, tint = c.apoio, modifier = Modifier.size(22.dp))
    }
}
