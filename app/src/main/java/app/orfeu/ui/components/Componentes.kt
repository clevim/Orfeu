package app.orfeu.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import app.orfeu.music.Cifra
import app.orfeu.music.TipoLinha
import app.orfeu.ui.theme.AtkinsonMono
import app.orfeu.ui.theme.Atkinson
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orfeu.music.Forma
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import app.orfeu.data.Tamanhos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import app.orfeu.ui.theme.Cinzel
import app.orfeu.ui.theme.LocalCores

// ---------------------------------------------------------------------------------------------
// Letra grande do celular
// ---------------------------------------------------------------------------------------------

/**
 * Verdadeiro quando a letra do celular (com o aumento dos Ajustes) está bem grande (a partir de 145%).
 * As telas trocam então para arranjos empilhados: lado a lado, as palavras quebravam no meio.
 * No Android 14 ou mais novo a letra cresce menos que a escala (não linear), então isto é cauteloso.
 */
@Composable
fun letraGrande(): Boolean = LocalDensity.current.fontScale >= 1.45f

/**
 * Tamanho de letra que acompanha a letra do celular só até [maxEscala].
 * Para rótulos que precisam caber numa linha (abas, logotipo, rótulos de botão pequenos).
 */
@Composable
fun spAte(sp: Float, maxEscala: Float = 1.3f): TextUnit {
    val e = LocalDensity.current.fontScale
    return if (e > maxEscala) (sp * maxEscala / e).sp else sp.sp
}

/**
 * Tamanho da letra da cifra: o tamanho escolhido nos Ajustes do Orfeu, com o aumento do celular só até 130%.
 * Com a letra do celular no dobro, os acordes já não cabiam em cima da sílaba e as palavras quebravam no meio;
 * quem quer maior usa o "A+" da própria cifra.
 */
@Composable
fun spCifra(tamSp: Int): TextUnit = spAte(tamSp.toFloat(), 1.3f)

/**
 * Junta informações curtas com " · ". As partes curtas não quebram no meio
 * ("4 versões", "Cifra Club"); as compridas ("Ultimate Guitar", nome de cantor) quebram entre as palavras.
 */
fun juntarInfo(partes: List<String>): String =
    partes.map { it.trim() }.filter { it.isNotEmpty() }
        .joinToString(" · ") { if (it.length <= 11) it.replace(' ', '\u00A0') else it }

@Composable
fun Titulo(texto: String, modifier: Modifier = Modifier) {
    val c = LocalCores.current
    // Até 140%: em Cinzel (maiúsculas largas) "REPERTÓRIO" quebrava no meio com a letra no dobro.
    val tam = spAte(27f, 1.4f)
    Text(texto, modifier = modifier.semantics { heading() }, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = tam, color = c.texto, lineHeight = tam * 1.15f)
}

/** "← Voltar": sempre a seta com a palavra (só a seta não dizia o que fazia). */
@Composable
fun Voltar(texto: String = "Voltar", modifier: Modifier = Modifier, maxEscala: Float = 1.5f, onClick: () -> Unit) {
    val c = LocalCores.current
    Row(
        modifier.heightIn(min = ALVO_MIN).toqueVivo().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick)
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = c.ouro)
        Spacer(Modifier.width(6.dp))
        Text(texto, color = c.ouro, fontWeight = FontWeight.Bold, fontSize = spAte(19f, maxEscala), lineHeight = spAte(23f, maxEscala))
    }
}

/** "Início" com a casinha: das telas cheias (música, cifra, PDF, ajustes) volta direto para a tela inicial. */
@Composable
fun BotaoInicio(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalCores.current
    Row(
        modifier.heightIn(min = ALVO_MIN).toqueVivo().clip(RoundedCornerShape(12.dp)).border(1.5.dp, c.linha, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClickLabel = "Ir para a tela inicial", onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icones.Casa, contentDescription = null, tint = c.ouro, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        Text("Início", color = c.texto, fontWeight = FontWeight.Bold, fontSize = spAte(17f, 1.3f), lineHeight = spAte(21f, 1.3f), maxLines = 1, softWrap = false)
    }
}

/** Linha de cima das telas cheias: "← Voltar" à esquerda e "Início" à direita. */
@Composable
fun BarraVoltarInicio(voltar: () -> Unit, inicio: () -> Unit, modifier: Modifier = Modifier, textoVoltar: String = "Voltar") {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Voltar(textoVoltar, Modifier.weight(1f, fill = false), maxEscala = 1.3f, onClick = voltar)
        BotaoInicio(inicio, Modifier.padding(start = 8.dp))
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
internal fun TextoBotao(texto: String, fonte: Int, descricao: String?, icone: ImageVector? = null) {
    val sem = if (descricao != null) Modifier.clearAndSetSemantics { contentDescription = descricao } else Modifier
    if (icone == null) {
        Text(texto, fontWeight = FontWeight.Bold, fontSize = fonte.sp, lineHeight = (fonte + 4).sp, textAlign = TextAlign.Center, modifier = sem)
    } else {
        // Ícone desenhado no lugar de "▶" e "■": o caractere virava emoji colorido em alguns celulares.
        Row(sem, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icone, contentDescription = null, modifier = Modifier.size(if (texto.isEmpty()) 28.dp else 22.dp))
            if (texto.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Text(texto, fontWeight = FontWeight.Bold, fontSize = fonte.sp, lineHeight = (fonte + 4).sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun BotaoOuro(
    texto: String,
    modifier: Modifier = Modifier,
    altura: Dp = 58.dp,
    fonte: Int = 19,
    habilitado: Boolean = true,
    descricao: String? = null,
    icone: ImageVector? = null,
    onClick: () -> Unit,
) {
    val c = LocalCores.current
    val fonteToque = remember { MutableInteractionSource() }
    Button(
        onClick = onClick, modifier = modifier.toqueVivo(fonteToque).heightIn(min = maxOf(altura, ALVO_MIN)), enabled = habilitado, shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = c.ouro, contentColor = c.sobreOuro,
            // Apagado continua dourado (mais claro): o roxo de antes parecia um botão quebrado.
            disabledContainerColor = c.ouro.copy(alpha = 0.30f), disabledContentColor = c.texto.copy(alpha = 0.6f),
        ),
        contentPadding = RECUO_BOTAO,
        interactionSource = fonteToque,
    ) { TextoBotao(texto, fonte, descricao, icone) }
}

@Composable
fun BotaoCartao(
    texto: String,
    modifier: Modifier = Modifier,
    altura: Dp = 56.dp,
    fonte: Int = 18,
    habilitado: Boolean = true,
    descricao: String? = null,
    icone: ImageVector? = null,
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
    ) { TextoBotao(texto, fonte, descricao, icone) }
}

@Composable
fun CartaoAcao(icone: ImageVector, titulo: String, sub: String, onClick: () -> Unit) {
    val c = LocalCores.current
    val grande = letraGrande()
    val base = Modifier.fillMaxWidth().toqueVivo().clip(RoundedCornerShape(20.dp)).background(c.cartao).border(2.dp, c.linha, RoundedCornerShape(20.dp))
        .clickable(role = Role.Button, onClick = onClick).heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 14.dp)
    val circulo: @Composable () -> Unit = {
        Box(Modifier.size(50.dp).border(2.dp, c.ouro, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icone, contentDescription = null, tint = c.ouro, modifier = Modifier.size(26.dp))
        }
    }
    if (grande) {
        // Letra grande: o ícone vai para cima e o texto ganha a largura toda (ao lado, "instrumento" quebrava no meio).
        Column(base, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                circulo()
                Spacer(Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = c.ouro, modifier = Modifier.size(32.dp))
            }
            Text(titulo, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 26.sp, color = c.texto)
            // Altura de linha justa: a do tema (bem alta) deixava um vão grande entre as linhas do subtítulo.
            if (sub.isNotEmpty()) Text(sub, fontSize = 17.sp, lineHeight = 22.sp, color = c.apoio)
        }
    } else {
        Row(base, verticalAlignment = Alignment.CenterVertically) {
            circulo()
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(titulo, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 26.sp, color = c.texto)
                if (sub.isNotEmpty()) Text(sub, fontSize = 17.sp, lineHeight = 22.sp, color = c.apoio)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = c.ouro)
        }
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
        // Numa linha só: "E/G#" quebrava em duas com a letra grande e empurrava o desenho para baixo.
        Text(nome, color = c.acorde, fontWeight = FontWeight.Bold, fontSize = spAte(20f, 1.25f), maxLines = 1, softWrap = false)
        if (forma == null) {
            Box(Modifier.height(86.dp), contentAlignment = Alignment.Center) {
                Text("sem desenho", fontSize = spAte(15f, 1.3f), lineHeight = spAte(19f, 1.3f), color = c.apoio, textAlign = TextAlign.Center)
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

// ---------------------------------------------------------------------------------------------
// Cifra desenhada pelo motor do Orfeu (página da música e "Tocar junto")
// ---------------------------------------------------------------------------------------------

/**
 * A cifra no motor do Orfeu: acordes em ouro em cima da sílaba, letra embaixo, linhas compridas
 * quebradas junto com o acorde de cima (a quebra comum separava o acorde da sílaba dele).
 * [tamSp] é o tamanho dos Ajustes; o aumento do celular entra só até 130% (ver [spCifra]).
 */
@Composable
fun CifraDesenhada(texto: String, transposicao: Int, bemol: Boolean, tamSp: Int, modifier: Modifier = Modifier) {
    val c = LocalCores.current
    CifraSemCaixa(texto, transposicao, bemol, tamSp, modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(16.dp)).padding(14.dp))
}

/** A mesma cifra do [CifraDesenhada], sem o cartão em volta (a cifra solta na página, com a largura toda). */
@Composable
fun CifraSemCaixa(texto: String, transposicao: Int, bemol: Boolean, tamSp: Int, modifier: Modifier = Modifier) {
    val c = LocalCores.current
    val tam = spCifra(tamSp)
    val medidor = rememberTextMeasurer()
    val densidade = LocalDensity.current
    val larguraLetra = remember(tam, medidor, densidade) {
        val estilo = TextStyle(fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = tam)
        (medidor.measure(AnnotatedString("M".repeat(20)), estilo).size.width / 20f).coerceAtLeast(1f)
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Uma coluna de folga; sem mínimo alto (com mínimo 12 a letra enorme passava da borda e quebrava no meio).
        val colunas = ((constraints.maxWidth / larguraLetra).toInt() - 1).coerceAtLeast(8)
        val blocos = remember(texto, transposicao, bemol, colunas) { Cifra.agrupar(Cifra.montar(texto, transposicao, bemol, colunas)) }
        Column {
            blocos.forEach { bloco ->
                val l = bloco.first()
                when (l.tipo) {
                    TipoLinha.TAB -> Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        val t = tam * 0.75f
                        Text(bloco.joinToString("\n") { it.texto }, fontFamily = AtkinsonMono, fontSize = t, lineHeight = t * 1.2f, color = c.texto, softWrap = false)
                    }
                    TipoLinha.ACORDES -> Text(l.texto, fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = tam, lineHeight = tam * 1.25f, color = c.acorde)
                    TipoLinha.SECAO -> Text(l.texto, fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = tam, lineHeight = tam * 1.3f, color = c.ouro, modifier = Modifier.padding(top = 4.dp))
                    TipoLinha.VAZIA -> Spacer(Modifier.height(with(densidade) { (tam * 0.6f).toDp() }))
                    TipoLinha.LETRA -> Text(l.texto, fontFamily = AtkinsonMono, fontSize = tam, lineHeight = tam * 1.3f, color = c.texto)
                }
            }
        }
    }
}

/** Os acordes da música como fichas douradas que quebram em linhas (antes era um texto solto com espaços). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FichasAcordes(acordes: List<String>, modifier: Modifier = Modifier) {
    val c = LocalCores.current
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        acordes.forEach { a ->
            Box(
                Modifier.heightIn(min = 40.dp).background(c.ouro.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                    .border(1.dp, c.ouro.copy(alpha = 0.45f), RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) { Text(a, fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = spAte(20f, 1.5f), color = c.acorde, maxLines = 1, softWrap = false) }
        }
    }
}

/** Aviso de erro com cara de cartão (antes era só um texto solto na tela). */
@Composable
fun CaixaAviso(texto: String, modifier: Modifier = Modifier, acoes: @Composable () -> Unit = {}) {
    val c = LocalCores.current
    Column(
        modifier.fillMaxWidth().background(c.cartao, RoundedCornerShape(18.dp)).border(2.dp, c.ouro.copy(alpha = 0.45f), RoundedCornerShape(18.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.size(30.dp).border(2.dp, c.ouro, CircleShape), contentAlignment = Alignment.Center) {
                // Altura de linha igual à letra: a altura padrão (28 sp) crescia com a letra do celular e empurrava o "!" para fora do círculo.
                Text("!", color = c.ouro, fontWeight = FontWeight.Bold, fontSize = spAte(17f, 1f), lineHeight = spAte(17f, 1f), maxLines = 1)
            }
            Spacer(Modifier.width(12.dp))
            Text(texto, fontSize = 19.sp, lineHeight = 26.sp, color = c.texto, modifier = Modifier.weight(1f))
        }
        acoes()
    }
}

/** Aviso por cima do player do YouTube enquanto ainda não há vídeo (antes era só um retângulo preto). */
@Composable
fun AvisoPlayer(texto: String, modifier: Modifier = Modifier) {
    val c = LocalCores.current
    Column(
        modifier.background(Color(0xFF05091A)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(56.dp).border(2.dp, c.ouro.copy(alpha = 0.7f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icones.Tocar, contentDescription = null, tint = c.ouro, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(texto, color = Color(0xFFDCE2F2), fontSize = spAte(17f, 1.3f), textAlign = TextAlign.Center, maxLines = 3)
    }
}

/**
 * Botão só com ícone, do tamanho mínimo de toque (52 dp). [descricao] é o nome lido pelo leitor de tela.
 * [contorno] desenha um aro fino (para não parecer um enfeite solto); [ativo] pinta de dourado.
 */
@Composable
fun BotaoIcone(
    icone: ImageVector,
    descricao: String,
    modifier: Modifier = Modifier,
    contorno: Boolean = false,
    ativo: Boolean = false,
    tamanhoIcone: Dp = 26.dp,
    onClick: () -> Unit,
) {
    val c = LocalCores.current
    Box(
        modifier.size(ALVO_MIN).toqueVivo().clip(CircleShape)
            .background(if (ativo) c.ouro else Color.Transparent)
            .then(if (contorno && !ativo) Modifier.border(1.5.dp, c.linha, CircleShape) else Modifier)
            .clickable(role = Role.Button, onClickLabel = null, onClick = onClick)
            .semantics { contentDescription = descricao },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icone, contentDescription = null, tint = if (ativo) c.sobreOuro else c.ouro, modifier = Modifier.size(tamanhoIcone))
    }
}

// ---------------------------------------------------------------------------------------------
// Rolagem automática e os ajustes de tom/velocidade (tela da cifra e "Tocar junto")
// ---------------------------------------------------------------------------------------------

/** Linhas da cifra por minuto em cada velocidade (1 = bem devagar ... 6 = rápido). */
private val LINHAS_POR_MINUTO = listOf(8f, 12f, 17f, 23f, 30f, 38f)

fun linhasPorMinuto(vel: Int): Float =
    LINHAS_POR_MINUTO[(vel - Tamanhos.VEL_MIN).coerceIn(0, LINHAS_POR_MINUTO.size - 1)]

/**
 * Rola [rolagem] sozinha, quadro a quadro, enquanto [ativo]. Quando o dedo mexe na tela a rolagem
 * espera e depois continua dali. Chegando no fim, chama [aoChegarNoFim].
 */
@Composable
fun RolarSozinho(ativo: Boolean, rolagem: ScrollState, pxPorSegundo: Float, aoChegarNoFim: () -> Unit) {
    LaunchedEffect(ativo, pxPorSegundo) {
        if (!ativo) return@LaunchedEffect
        var antes = withFrameNanos { it }
        while (isActive) {
            val agora = withFrameNanos { it }
            val dt = ((agora - antes) / 1_000_000_000f).coerceIn(0f, 0.1f)
            antes = agora
            if (rolagem.isScrollInProgress) continue
            if (rolagem.value >= rolagem.maxValue) {
                aoChegarNoFim()
                break
            }
            try {
                rolagem.scrollBy(pxPorSegundo * dt)
            } catch (e: CancellationException) {
                // o dedo do usuário tomou a rolagem: só seguimos se a tela ainda está rolando
                if (!isActive) throw e
            }
        }
    }
}

/** Botão redondo de 52 dp com um sinal ("−" / "+"), para o tom e a velocidade. */
@Composable
fun BotaoRedondo(sinal: String, descricao: String, habilitado: Boolean, onClick: () -> Unit) {
    val c = LocalCores.current
    Box(
        Modifier.size(ALVO_MIN).toqueVivo().clip(CircleShape).background(c.cartao)
            .border(1.5.dp, if (habilitado) c.linha else c.linha.copy(alpha = 0.4f), CircleShape)
            .clickable(enabled = habilitado, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = descricao
                if (habilitado) onClick { onClick(); true } else disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            sinal, fontSize = spAte(26f, 1f), lineHeight = spAte(26f, 1f), fontWeight = FontWeight.Bold,
            color = if (habilitado) c.texto else c.apoio.copy(alpha = 0.5f), maxLines = 1,
        )
    }
}

/**
 * "[−] Tom G [+]" / "[−] Velocidade 2 [+]": o nome em cima do valor, entre os dois botões redondos.
 * O nome cresce com a letra do celular só até 115% para caber em 320 dp.
 */
@Composable
fun Ajustador(
    rotulo: String,
    valor: String,
    descricao: String,
    menos: String,
    mais: String,
    podeMenos: Boolean = true,
    podeMais: Boolean = true,
    aoMenos: () -> Unit,
    aoMais: () -> Unit,
) {
    val c = LocalCores.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        BotaoRedondo("−", menos, podeMenos, aoMenos)
        Column(
            Modifier.widthIn(min = 44.dp).clearAndSetSemantics { contentDescription = descricao },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(rotulo, fontSize = spAte(13f, 1.15f), lineHeight = spAte(15f, 1.15f), fontWeight = FontWeight.Bold, color = c.apoio, maxLines = 1, softWrap = false)
            Text(valor, fontSize = spAte(22f, 1.2f), lineHeight = spAte(25f, 1.2f), fontWeight = FontWeight.Bold, color = c.texto, maxLines = 1, softWrap = false)
        }
        BotaoRedondo("+", mais, podeMais, aoMais)
    }
}
