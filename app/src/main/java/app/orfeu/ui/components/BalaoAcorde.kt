package app.orfeu.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.orfeu.learn.Quiz
import app.orfeu.learn.Som
import app.orfeu.learn.Tocador
import app.orfeu.music.Acordes
import app.orfeu.music.Extenso
import app.orfeu.music.Formas
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.ui.theme.AtkinsonMono
import app.orfeu.ui.theme.BORDA
import app.orfeu.ui.theme.FILETE
import app.orfeu.ui.theme.LocalCores
import app.orfeu.ui.theme.RAIO_ETIQUETA
import app.orfeu.ui.theme.Tipo
import kotlin.math.max
import kotlin.math.roundToInt

// =============================================================================================
// Balão do acorde: tocar num nome de acorde na cifra abre um balão apontando para ele, com o nome
// por extenso e o desenho no instrumento escolhido. A parte de cima deste arquivo não usa Compose
// (achar o acorde no toque, onde pôr o balão): é testada na JVM.
// =============================================================================================

/** Um acorde dentro de uma linha de acordes: colunas [inicio, fim) e o nome limpo ("[C]" vira "C"). */
data class FaixaAcorde(val inicio: Int, val fim: Int, val nome: String)

/**
 * Os acordes de uma linha da cifra, na coluna em que aparecem. Rótulos ("Intro:"), repetições ("2x")
 * e separadores ("|") ficam de fora. Palavra por palavra, sem expressão regular.
 */
fun acordesDaLinha(texto: String): List<FaixaAcorde> {
    val out = ArrayList<FaixaAcorde>()
    var i = 0
    while (i < texto.length) {
        if (texto[i].isWhitespace()) {
            i++
            continue
        }
        var j = i
        while (j < texto.length && !texto[j].isWhitespace()) j++
        val bruto = texto.substring(i, j)
        if (Acordes.ehAcorde(bruto)) {
            val limpo = Acordes.limparToken(bruto)
            val k = bruto.indexOf(limpo).coerceAtLeast(0)
            out += FaixaAcorde(i + k, i + k + limpo.length, limpo)
        }
        i = j
    }
    return out
}

/** Uma linha de acordes na tela, na medida da cifra (px, contados do alto do conteúdo que rola). */
class LinhaToque(val chave: String, val esquerda: Float, val topo: Float, val altura: Float, val texto: String, val larguraLetra: Float)

/** O acorde tocado: nome e onde ele está (px, no conteúdo que rola), para o balão apontar para ele. */
data class AcordeTocado(
    val chave: String,
    val nome: String,
    val inicio: Int,
    val esquerda: Float,
    val topo: Float,
    val direita: Float,
    val base: Float,
)

/**
 * Qual acorde foi tocado em ([x], [y])? Cada acorde vale um alvo de pelo menos [alvoMin] de altura e de largura
 * (o nome "G" tem 12 dp; o dedo precisa de mais), com [folga] a mais dos lados. Entre dois alvos que se cruzam
 * ganha o mais perto (a distância na vertical conta o dobro: o dedo erra mais para o lado do que de linha).
 * Fora de todos: null (o toque segue sendo um toque comum na cifra).
 */
fun acharAcordeNoToque(linhas: List<LinhaToque>, x: Float, y: Float, alvoMin: Float, folga: Float): AcordeTocado? {
    var melhor: AcordeTocado? = null
    var melhorNota = Float.MAX_VALUE
    for (l in linhas) {
        val base = l.topo + l.altura
        val extY = max(0f, (alvoMin - l.altura) / 2f)
        if (y < l.topo - extY || y > base + extY) continue
        val dy = when {
            y < l.topo -> l.topo - y
            y > base -> y - base
            else -> 0f
        }
        for (f in acordesDaLinha(l.texto)) {
            val e = l.esquerda + f.inicio * l.larguraLetra
            val d = l.esquerda + f.fim * l.larguraLetra
            val extX = max(folga, (alvoMin - (d - e)) / 2f)
            if (x < e - extX || x > d + extX) continue
            val dx = when {
                x < e -> e - x
                x > d -> x - d
                else -> 0f
            }
            val nota = dy * 2f + dx
            if (nota < melhorNota) {
                melhorNota = nota
                melhor = AcordeTocado(l.chave, f.nome, f.inicio, e, l.topo, d, base)
            }
        }
    }
    return melhor
}

/**
 * Onde fica o balão: [x], [y] do canto de cima (px, na área da cifra), [setaX] onde a seta encosta (contado da
 * esquerda do balão), [acima] se o balão fica em cima do acorde (seta para baixo), [cabe] se coube inteiro
 * daquele lado sem encostar no acorde.
 */
data class PosicaoBalao(val x: Float, val y: Float, val setaX: Float, val acima: Boolean, val cabe: Boolean)

/** O balão de [altura] cabe inteiro daquele lado do acorde ([topo] a [base], na área da cifra)? */
fun cabeDoLado(acima: Boolean, topo: Float, base: Float, altura: Float, alturaTela: Float, margem: Float, seta: Float): Boolean =
    if (acima) topo - seta - altura >= margem else base + seta + altura <= alturaTela - margem

/**
 * Põe o balão de [largura] × [altura] perto do acorde ([esquerda]..[direita], [topo]..[base], na área da cifra de
 * [larguraTela] × [alturaTela]), sem sair dela: centrado no acorde e encostado na borda quando não dá; do lado
 * preferido ([preferirAcima]) se couber, senão do outro, senão do lado com mais espaço (aí ele encosta na borda).
 * [ladoFixo] guarda o lado escolhido ao abrir (o balão não pula de lado enquanto a cifra rola).
 * A seta fica em cima do acorde, mas sem passar do canto arredondado ([canto]) mais meia seta ([meiaSeta]).
 */
fun posicionarBalao(
    esquerda: Float, topo: Float, direita: Float, base: Float,
    largura: Float, altura: Float, larguraTela: Float, alturaTela: Float,
    margem: Float, seta: Float, meiaSeta: Float, canto: Float,
    preferirAcima: Boolean = true, ladoFixo: Boolean? = null,
): PosicaoBalao {
    val centro = (esquerda + direita) / 2f
    val maxX = larguraTela - margem - largura
    val x = if (maxX < margem) ((larguraTela - largura) / 2f).coerceAtLeast(0f) else (centro - largura / 2f).coerceIn(margem, maxX)
    val cabeAcima = cabeDoLado(true, topo, base, altura, alturaTela, margem, seta)
    val cabeAbaixo = cabeDoLado(false, topo, base, altura, alturaTela, margem, seta)
    val acima = ladoFixo ?: when {
        preferirAcima && cabeAcima -> true
        !preferirAcima && cabeAbaixo -> false
        cabeAcima -> true
        cabeAbaixo -> false
        else -> topo > alturaTela - base
    }
    val ideal = if (acima) topo - seta - altura else base + seta
    val maxY = alturaTela - margem - altura
    val y = if (maxY < margem) margem.coerceAtMost(((alturaTela - altura) / 2f).coerceAtLeast(0f)) else ideal.coerceIn(margem, maxY)
    val minSeta = canto + meiaSeta
    val setaX = if (largura <= minSeta * 2) largura / 2f else (centro - x).coerceIn(minSeta, largura - minSeta)
    return PosicaoBalao(x, y, setaX, acima, if (acima) cabeAcima else cabeAbaixo)
}

/** O que o balão escreve: "G7", "Sol com sétima" e, com capotraste, o acorde que soa ("A7"). */
data class InfoBalao(val nome: String, val extenso: String, val soaComo: String?)

/**
 * O acorde como está na cifra ([acorde]: já no tom escolhido e na forma do capotraste) e, com o capotraste na
 * casa [capo], o nome do som de verdade ([bemolSom]: escrever com bemóis).
 */
fun infoDoBalao(acorde: String, capo: Int, bemolSom: Boolean): InfoBalao {
    val soa = if (capo > 0) Acordes.transpor(acorde, capo, bemolSom).takeIf { it != acorde } else null
    return InfoBalao(acorde, Extenso.acorde(acorde), soa)
}

/** O que o leitor de tela fala num acorde da cifra: "Acorde Sol com sétima, toque para ver o desenho". */
fun falaDoAcorde(acorde: String): String = "Acorde ${Extenso.acorde(acorde)}, toque para ver o desenho"

// ---------------------------------------------------------------------------------------------
// Mapa dos acordes na tela (o que liga o toque ao acorde)
// ---------------------------------------------------------------------------------------------

/**
 * Onde estão as linhas de acordes da cifra. Cada linha se registra ao ser posta na tela (uma vez; rolar não
 * registra nada) e o toque só calcula as posições na hora em que acontece: nada disto custa um quadro da rolagem.
 * [base] é o conteúdo que rola (o mesmo em que o toque chega).
 */
class MapaDeAcordes {
    var base: LayoutCoordinates? = null
    private class Registro(val coords: LayoutCoordinates, val texto: String, val larguraLetra: Float)
    private val linhas = HashMap<String, Registro>()

    fun registrar(chave: String, coords: LayoutCoordinates, texto: String, larguraLetra: Float) {
        linhas[chave] = Registro(coords, texto, larguraLetra)
    }

    private fun atuais(): List<LinhaToque> {
        val b = base?.takeIf { it.isAttached } ?: return emptyList()
        val out = ArrayList<LinhaToque>(linhas.size)
        val mortas = ArrayList<String>()
        for ((k, r) in linhas) {
            if (!r.coords.isAttached) {
                mortas += k
                continue
            }
            val p = try { b.localPositionOf(r.coords, Offset.Zero) } catch (_: Exception) { continue }
            out += LinhaToque(k, p.x, p.y, r.coords.size.height.toFloat(), r.texto, r.larguraLetra)
        }
        mortas.forEach { linhas.remove(it) }
        return out
    }

    /** O acorde no toque [p] (no conteúdo que rola), ou null. */
    fun achar(p: Offset, alvoMin: Float, folga: Float): AcordeTocado? = acharAcordeNoToque(atuais(), p.x, p.y, alvoMin, folga)

    /** O acorde que começa na coluna [inicio] da linha [chave] (o leitor de tela abre o balão por aqui). */
    fun daFaixa(chave: String, inicio: Int): AcordeTocado? {
        val l = atuais().firstOrNull { it.chave == chave } ?: return null
        val f = acordesDaLinha(l.texto).firstOrNull { it.inicio == inicio } ?: return null
        val e = l.esquerda + f.inicio * l.larguraLetra
        return AcordeTocado(chave, f.nome, f.inicio, e, l.topo, l.esquerda + f.fim * l.larguraLetra, l.topo + l.altura)
    }

    /** Todos os acordes na tela, de cima para baixo. */
    fun todos(): List<AcordeTocado> = atuais().sortedWith(compareBy({ it.topo }, { it.esquerda })).flatMap { l ->
        acordesDaLinha(l.texto).map { f ->
            AcordeTocado(l.chave, f.nome, f.inicio, l.esquerda + f.inicio * l.larguraLetra, l.topo, l.esquerda + f.fim * l.larguraLetra, l.topo + l.altura)
        }
    }
}

/** Uma linha de acordes que abre o balão: o mapa, a chave da linha, a largura de uma letra e o que fazer ao tocar. */
class ToqueAcordes(val mapa: MapaDeAcordes, val chave: String, val larguraLetra: Float, val aoTocar: (AcordeTocado) -> Unit)

/**
 * Texto de uma linha de acordes. Com [toque], a linha se registra no mapa (o toque no acorde é visto pela cifra,
 * que já cuida do toque curto e do longo) e cada acorde vira, para o leitor de tela, um botão
 * "Acorde Sol com sétima, toque para ver o desenho". A linha desenhada é a mesma de antes.
 */
@Composable
fun TextoDeAcordes(texto: AnnotatedString, estilo: TextStyle, toque: ToqueAcordes?, modifier: Modifier = Modifier) {
    val faixas = remember(texto.text) { acordesDaLinha(texto.text) }
    if (toque == null || faixas.isEmpty()) {
        Text(texto, style = estilo, modifier = modifier)
        return
    }
    val falas = remember(faixas) { faixas.map { falaDoAcorde(it.nome) } }
    // o rótulo da linha ("Intro:") continua sendo lido; os acordes são lidos um a um pelos botões
    val rotulo = remember(texto.text, faixas) { texto.text.take(faixas.first().inicio).trim().takeIf { r -> r.any { it.isLetter() } } }
    val aoTocar by rememberUpdatedState(toque.aoTocar)
    val mapa = toque.mapa
    val chave = toque.chave
    val largura = toque.larguraLetra
    Layout(
        content = {
            Text(
                texto, style = estilo,
                modifier = Modifier
                    .onPlaced { mapa.registrar(chave, it, texto.text, largura) }
                    .clearAndSetSemantics { if (rotulo != null) contentDescription = rotulo },
            )
            faixas.forEachIndexed { i, f ->
                Box(
                    Modifier.semantics {
                        contentDescription = falas[i]
                        role = Role.Button
                        onClick(label = "Ver o desenho") {
                            mapa.daFaixa(chave, f.inicio)?.let { aoTocar(it) }
                            true
                        }
                    },
                )
            }
        },
        modifier = modifier,
    ) { medidas, c ->
        val t = medidas[0].measure(c)
        val botoes = faixas.mapIndexed { i, f ->
            val w = ((f.fim - f.inicio) * largura).roundToInt().coerceAtLeast(1)
            medidas[i + 1].measure(Constraints.fixed(w, t.height.coerceAtLeast(1)))
        }
        layout(t.width, t.height) {
            t.place(0, 0)
            botoes.forEachIndexed { i, b -> b.place((faixas[i].inicio * largura).roundToInt(), 0) }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// O balão
// ---------------------------------------------------------------------------------------------

/**
 * O balão do acorde [alvo], por cima da cifra (área de [larguraTela] × [alturaTela] px, que rola por [rolagem]).
 * Segue o acorde quando a cifra rola (só a posição muda: nada é recomposto a cada quadro) e pede para fechar
 * ([fechar]) quando o acorde sai da área ou o balão deixa de caber do lado em que abriu.
 * No estilo da Etiqueta (filete duplo bronze), com uma seta apontando para o acorde.
 * [preferirAcima]: parado, o balão prefere ficar em cima do acorde (a mão que tocou cobre o que está embaixo);
 * rolando, prefere embaixo (a cifra sobe e o balão dura mais antes de bater no alto).
 * [ajustarRolagem]: parado e sem lugar de nenhum lado (tela baixa, letra grande), a cifra anda um pouco para o
 * balão caber sem cobrir o acorde. Rolando, a cifra não é mexida (o balão encosta na borda).
 */
@Composable
fun BalaoDoAcorde(
    alvo: AcordeTocado,
    rolagem: ScrollState,
    larguraTela: Int,
    alturaTela: Int,
    instrumento: Int,
    afinacao: Int,
    capo: Int,
    bemolSom: Boolean,
    preferirAcima: Boolean,
    ajustarRolagem: Boolean = preferirAcima,
    fechar: () -> Unit,
) {
    val c = LocalCores.current
    val d = LocalDensity.current
    val anima = animacoesLigadas()
    val margem = with(d) { 8.dp.toPx() }
    val seta = with(d) { 11.dp.toPx() }
    val meiaSeta = with(d) { 11.dp.toPx() }
    val canto = with(d) { (RAIO_ETIQUETA + 6.dp).toPx() }
    val fecharAgora by rememberUpdatedState(fechar)
    // lado escolhido ao abrir e se coube ali (guardados sem estado: o balão não pula de lado ao rolar)
    val lado = remember(alvo) { arrayOfNulls<Boolean>(2) }
    val alturaMedida = remember(alvo) { mutableIntStateOf(0) }
    val entrada = remember(alvo) { Animatable(if (anima) 0f else 1f) }
    LaunchedEffect(alvo) { if (anima) entrada.animateTo(1f, tween(170, easing = FastOutSlowInEasing)) }

    // Fecha quando o acorde sai da área da cifra ou o balão não cabe mais do lado dele (lido a cada quadro,
    // mas só recompõe quando muda de "cabe" para "não cabe").
    val fora by remember(alvo, alturaTela) {
        derivedStateOf {
            val h = alturaMedida.intValue
            val v = rolagem.value
            val topo = alvo.topo - v
            val base = alvo.base - v
            val acima = lado[0]
            when {
                base < 0f || topo > alturaTela -> true
                h == 0 || acima == null -> false
                lado[1] == true -> !cabeDoLado(acima, topo, base, h.toFloat(), alturaTela.toFloat(), margem, seta)
                else -> false
            }
        }
    }
    LaunchedEffect(fora) { if (fora) fecharAgora() }

    // Não coube de nenhum lado: anda a cifra o mínimo para caber de um lado (o que pede menos e é possível).
    LaunchedEffect(alvo, alturaMedida.intValue) {
        val h = alturaMedida.intValue.toFloat()
        if (!ajustarRolagem || h <= 0f || lado[1] != false) return@LaunchedEffect
        val v = rolagem.value
        val topo = alvo.topo - v
        val base = alvo.base - v
        val precisaAcima = (margem + seta + h) - topo // rolar para cima (valor negativo)
        val precisaAbaixo = (base + seta + h) - (alturaTela - margem) // rolar para baixo
        val podeAcima = precisaAcima <= v && margem + seta + h + (base - topo) <= alturaTela
        val podeAbaixo = precisaAbaixo <= rolagem.maxValue - v && margem + seta + h + (base - topo) <= alturaTela
        val acima = when {
            podeAcima && podeAbaixo -> precisaAcima <= precisaAbaixo
            podeAcima -> true
            podeAbaixo -> false
            else -> return@LaunchedEffect
        }
        val delta = if (acima) -precisaAcima else precisaAbaixo
        lado[0] = acima
        if (anima) rolagem.animateScrollBy(delta, tween(220, easing = FastOutSlowInEasing)) else rolagem.scrollBy(delta)
        lado[1] = true
    }

    val bronze = c.bronze
    val fundo = c.sup
    Layout(
        content = {
            CorpoBalao(alvo.nome, instrumento, afinacao, capo, bemolSom, fechar)
            // seta para baixo (balão em cima do acorde) e para cima (balão embaixo); só uma é posta
            Canvas(Modifier.width(with(d) { (meiaSeta * 2).toDp() }).height(with(d) { (seta + 2f).toDp() })) {
                val p = Path().apply { moveTo(0f, 0f); lineTo(size.width / 2f, size.height - 1f); lineTo(size.width, 0f); close() }
                drawPath(p, fundo)
                val borda = Path().apply { moveTo(0f, 0f); lineTo(size.width / 2f, size.height - 1f); lineTo(size.width, 0f) }
                drawPath(borda, bronze, style = Stroke(BORDA.toPx(), join = StrokeJoin.Round))
            }
            Canvas(Modifier.width(with(d) { (meiaSeta * 2).toDp() }).height(with(d) { (seta + 2f).toDp() })) {
                val p = Path().apply { moveTo(0f, size.height); lineTo(size.width / 2f, 1f); lineTo(size.width, size.height); close() }
                drawPath(p, fundo)
                val borda = Path().apply { moveTo(0f, size.height); lineTo(size.width / 2f, 1f); lineTo(size.width, size.height) }
                drawPath(borda, bronze, style = Stroke(BORDA.toPx(), join = StrokeJoin.Round))
            }
        },
    ) { medidas, _ ->
        val maxL = (larguraTela - 2 * margem).roundToInt().coerceAtLeast(1)
        val maxA = (alturaTela - 2 * margem - seta).roundToInt().coerceAtLeast(1)
        val corpo = medidas[0].measure(Constraints(maxWidth = maxL, maxHeight = maxA))
        val baixo = medidas[1].measure(Constraints())
        val cima = medidas[2].measure(Constraints())
        if (alturaMedida.intValue != corpo.height) alturaMedida.intValue = corpo.height
        // a posição acompanha a rolagem: lida aqui (na hora de posicionar), a cifra não é recomposta
        val v = rolagem.value
        val pos = posicionarBalao(
            alvo.esquerda, alvo.topo - v, alvo.direita, alvo.base - v,
            corpo.width.toFloat(), corpo.height.toFloat(), larguraTela.toFloat(), alturaTela.toFloat(),
            margem, seta, meiaSeta, canto, preferirAcima, lado[0],
        )
        if (lado[0] == null) {
            lado[0] = pos.acima
            lado[1] = pos.cabe
        }
        layout(larguraTela.coerceAtLeast(0), alturaTela.coerceAtLeast(0)) {
            val x = pos.x.roundToInt()
            val y = pos.y.roundToInt()
            val origemX = (pos.setaX / corpo.width.coerceAtLeast(1)).coerceIn(0f, 1f)
            val camada: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit = {
                val p = entrada.value
                alpha = p
                val e = 0.94f + 0.06f * p
                scaleX = e
                scaleY = e
                transformOrigin = TransformOrigin(origemX, if (pos.acima) 1f else 0f)
            }
            corpo.placeWithLayer(x, y, layerBlock = camada)
            // a seta só aparece quando o balão está do lado certo do acorde (encostado na borda, ela apontaria errado)
            if (pos.cabe || pos.acima && y + corpo.height <= alvo.topo - v || !pos.acima && y >= alvo.base - v) {
                val sx = (x + pos.setaX - meiaSeta).roundToInt()
                if (pos.acima) {
                    baixo.placeWithLayer(sx, y + corpo.height - with(d) { BORDA.toPx() }.roundToInt() - 1) { alpha = entrada.value }
                } else {
                    cima.placeWithLayer(sx, y - cima.height + with(d) { BORDA.toPx() }.roundToInt() + 1) { alpha = entrada.value }
                }
            }
        }
    }
}

/** O conteúdo do balão: nome e nome por extenso, o X, o desenho (ou as notas) e o "Ouvir". */
@Composable
private fun CorpoBalao(acorde: String, instrumento: Int, indiceAfinacao: Int, capo: Int, bemolSom: Boolean, fechar: () -> Unit) {
    val c = LocalCores.current
    val inst = INSTRUMENTOS[instrumento.coerceIn(0, INSTRUMENTOS.size - 1)]
    val afin = afinacaoDesenho(instrumento, indiceAfinacao)
    val notas = afin.cordas.map { it.midi }
    val forma = remember(acorde, inst.id, notas) { Formas.forma(acorde, inst.id, notas) }
    val info = remember(acorde, capo, bemolSom) { infoDoBalao(acorde, capo, bemolSom) }
    val tocador = remember { Tocador() }
    DisposableEffect(Unit) { onDispose { tocador.parar() } }
    val forma0 = RoundedCornerShape(RAIO_ETIQUETA)
    Column(
        Modifier.widthIn(max = 340.dp)
            .background(c.sup, forma0).border(BORDA, c.bronze, forma0)
            .padding(4.dp).border(FILETE, c.filete, RoundedCornerShape(2.dp))
            // o toque dentro do balão não passa para a cifra (não abre a barra nem fecha o balão)
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } }
            .verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val titulo = buildAnnotatedString {
                withStyle(SpanStyle(color = c.bronze, fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = spAte(24f, 1.3f))) { append(info.nome) }
                withStyle(SpanStyle(color = c.apoio)) { append("  ·  ") }
                withStyle(SpanStyle(color = c.texto, fontWeight = FontWeight.Bold)) { append(info.extenso) }
            }
            Text(
                titulo, style = Tipo.corpoForte.copy(fontSize = spAte(18f, 1.4f), lineHeight = spAte(25f, 1.4f)),
                modifier = Modifier.weight(1f).padding(top = 8.dp, bottom = 4.dp).semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = "Acorde ${info.extenso}"
                },
            )
            BotaoIcone(Icones.Xis, "Fechar o desenho do acorde", tamanhoIcone = 22.dp, onClick = fechar)
        }
        Filete(Modifier.padding(end = 10.dp))
        Spacer(Modifier.height(8.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().padding(end = 10.dp)) {
            val lado = maxWidth >= 250.dp
            val desenho: @Composable () -> Unit = {
                if (forma != null) {
                    Diagrama(acorde, forma, notas.size, mostrarNome = false)
                } else {
                    // sem desenho conhecido: as notas do acorde
                    val ns = remember(acorde) { Extenso.notas(acorde) }
                    Column(Modifier.widthIn(min = 96.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("NOTAS", style = estiloCota(14f, 1.2f), color = c.apoio)
                        Text(
                            if (ns.isEmpty()) "sem desenho" else ns.joinToString(" · "),
                            style = Tipo.corpoForte.copy(fontSize = spAte(19f, 1.4f), lineHeight = spAte(25f, 1.4f)),
                            color = c.texto,
                            modifier = Modifier.semantics { contentDescription = if (ns.isEmpty()) "Sem desenho" else "Notas do acorde: " + ns.joinToString(", ") },
                        )
                    }
                }
            }
            val apoio: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        (if (forma == null) "Sem desenho para ${inst.nome.lowercase()}" else tituloFaixaAcordes(instrumento, indiceAfinacao)),
                        style = Tipo.apoio.copy(fontSize = spAte(15f, 1.3f), lineHeight = spAte(20f, 1.3f)), color = c.apoio,
                    )
                    info.soaComo?.let {
                        Text(
                            "Com o capotraste na ${capo}ª casa, soa como $it.",
                            style = Tipo.apoio.copy(fontSize = spAte(15f, 1.3f), lineHeight = spAte(20f, 1.3f)), color = c.apoio,
                        )
                    }
                    if (forma != null) {
                        BotaoCartao(
                            "Ouvir", Modifier.widthIn(min = 112.dp), altura = 52.dp, fonte = 17, icone = Icones.Som, maxLinhas = 1,
                            descricao = "Ouvir o acorde ${info.extenso}",
                        ) {
                            val midis = Quiz.notasDoDesenho(forma, notas).map { it + capo }
                            if (midis.isNotEmpty()) tocador.tocar(Som.acorde(midis, passoMs = 70))
                        }
                    }
                }
            }
            if (lado) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    desenho()
                    Box(Modifier.weight(1f)) { apoio() }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { desenho() }
                    apoio()
                }
            }
        }
    }
}
