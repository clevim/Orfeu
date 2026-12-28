package app.orfeu.ui.screens

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.disabled
import app.orfeu.ui.components.LinhaInterruptor
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.vector.ImageVector
import app.orfeu.ui.components.TextoBotao
import app.orfeu.ui.components.Icones
import app.orfeu.ui.components.spCifra
import app.orfeu.ui.components.spAte
import app.orfeu.ui.components.letraGrande
import app.orfeu.ui.components.juntarInfo
import app.orfeu.ui.components.CaixaAviso
import app.orfeu.ui.components.Ajustador
import app.orfeu.ui.components.BarraVoltarInicio
import app.orfeu.ui.components.RolarSozinho
import app.orfeu.ui.components.linhasPorMinuto
import app.orfeu.ui.theme.Atkinson
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orfeu.data.Ajustes
import app.orfeu.data.Fontes
import app.orfeu.data.Musica
import app.orfeu.data.Repertorio
import app.orfeu.data.Tamanhos
import app.orfeu.music.Acordes
import app.orfeu.music.Cifra
import app.orfeu.music.Formas
import app.orfeu.music.TipoLinha
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.ui.components.ALVO_MIN
import app.orfeu.ui.components.BotaoCartao
import app.orfeu.ui.components.CarregandoOrfeu
import app.orfeu.ui.components.EntradaSuave
import app.orfeu.ui.components.BotaoOuro
import app.orfeu.ui.components.Diagrama
import app.orfeu.ui.components.toqueVivo
import app.orfeu.ui.theme.AtkinsonMono
import app.orfeu.ui.theme.Cinzel
import app.orfeu.ui.theme.LocalCores
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Escolhas que valem enquanto o app está aberto: o próximo acorde abre com o mesmo instrumento. */
private object SessaoCifra {
    var instrumento = 0
    var afinacaoViola = 0
    /** Os desenhos dos acordes começam escondidos: a cifra é o principal. Liga no painel de ajustes. */
    var verAcordes = false
}

/** Abaixo de tantas letras por linha a cifra quebra demais: aparece a dica de virar o celular. */
private const val COLUNAS_APERTADAS = 28

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CifraTela(
    url: String?,
    id: String?,
    ajustes: Ajustes,
    voltar: () -> Unit,
    ouvir: (Musica) -> Unit,
    inicio: () -> Unit = voltar,
    /** grava nos Ajustes (o tamanho da letra escolhido aqui vale para as próximas cifras) */
    mudarAjustes: ((Ajustes) -> Ajustes) -> Unit = {},
) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val densidade = LocalDensity.current
    val escopo = rememberCoroutineScope()
    var musica by remember { mutableStateOf<Musica?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    var podeTentar by remember { mutableStateOf(true) }
    var tentativa by remember { mutableIntStateOf(0) }
    var transp by remember { mutableIntStateOf(0) }
    var fonte by remember { mutableIntStateOf(ajustes.fonte.coerceIn(0, Tamanhos.cifraSp.size - 1)) }
    // velocidade escolhida para esta música (0 = segue a dos Ajustes)
    var velMusica by remember { mutableIntStateOf(0) }
    var rolar by remember { mutableStateOf(false) }
    var instDiag by remember { mutableIntStateOf(SessaoCifra.instrumento.coerceIn(0, INSTRUMENTOS.size - 1)) }
    var afinViola by remember { mutableIntStateOf(SessaoCifra.afinacaoViola) }
    var confirmarTirar by remember { mutableStateOf(false) }
    val grande = letraGrande()
    // Letra, desenhos, salvar e ouvir ficam no painel de ajustes; o tom fica também na barra de baixo.
    var ajustesAbertos by remember { mutableStateOf(false) }
    var verAcordes by remember { mutableStateOf(SessaoCifra.verAcordes) }
    val salvas by Repertorio.lista.collectAsState()
    val rolagem = rememberScrollState()
    val vel = (if (velMusica > 0) velMusica else ajustes.velocidade).coerceIn(Tamanhos.VEL_MIN, Tamanhos.VEL_MAX)

    // Tela sempre acesa enquanto a cifra está aberta (as mãos estão no instrumento). Fica em Midia.kt.
    ManterTelaAcesa()

    LaunchedEffect(url, id, tentativa) {
        erro = null
        val salva = id?.let { Repertorio.achar(it) } ?: url?.let { Repertorio.acharPorUrl(it) }
        // Cifra não salva: ao voltar do YouTube a tela abre de novo do zero. A última aberta (mesmo endereço)
        // guarda o id, o tom e a velocidade que a pessoa estava usando; sem isso o tom voltava ao original.
        val anterior = if (salva == null && url != null) Repertorio.ultima.value?.takeIf { it.url == url } else null
        val m: Musica? = when {
            salva != null && salva.texto.isNotEmpty() -> salva
            url != null -> try {
                val b = Fontes.baixar(url)
                salva?.copy(titulo = b.titulo, artista = b.artista, tom = b.tom, texto = b.texto)
                    ?: anterior?.copy(titulo = b.titulo, artista = b.artista, fonte = b.fonte, tom = b.tom, texto = b.texto)
                    ?: Musica(titulo = b.titulo, artista = b.artista, fonte = b.fonte, url = url, tom = b.tom, texto = b.texto)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                erro = Fontes.mensagemDeErro(e)
                podeTentar = true
                null
            }
            else -> {
                erro = "Esta cifra não está mais guardada no celular. Volte e abra de novo pela busca ou pelo repertório."
                podeTentar = false
                null
            }
        }
        if (m != null) {
            musica = m
            transp = Acordes.normalizarTransposicao(m.transposicao)
            velMusica = if (m.velocidade in Tamanhos.VEL_MIN..Tamanhos.VEL_MAX) m.velocidade else 0
            Repertorio.marcarUltima(ctx, m)
        }
    }

    fun salvaDe(m: Musica): Musica? = salvas.firstOrNull { it.id == m.id || (m.url.isNotEmpty() && it.url == m.url) }

    /** Se a música está no repertório, guarda nela o tom e a velocidade escolhidos agora. */
    fun lembrarEscolhas() {
        val m = musica ?: return
        val s = salvaDe(m) ?: return
        val t = transp
        val v = velMusica
        escopo.launch {
            val atual = Repertorio.achar(s.id) ?: return@launch
            if (atual.transposicao != t || atual.velocidade != v) Repertorio.salvar(atual.copy(transposicao = t, velocidade = v))
        }
    }

    fun mudarTom(d: Int) {
        transp = Acordes.normalizarTransposicao(transp + d)
        lembrarEscolhas()
    }

    fun mudarVelocidade(d: Int) {
        velMusica = (vel + d).coerceIn(Tamanhos.VEL_MIN, Tamanhos.VEL_MAX)
        lembrarEscolhas()
    }

    /** A+ / A−: muda na hora e grava nos Ajustes (antes voltava ao tamanho antigo na próxima cifra). */
    fun mudarFonte(d: Int) {
        val nova = (fonte + d).coerceIn(0, Tamanhos.cifraSp.size - 1)
        fonte = nova
        mudarAjustes { it.copy(fonte = nova) }
    }

    fun alternarRolagem() {
        if (!rolar && rolagem.maxValue > 0 && rolagem.value >= rolagem.maxValue) {
            // Chegou no fim: começa de novo lá de cima.
            escopo.launch {
                rolagem.scrollTo(0)
                rolar = true
            }
        } else {
            rolar = !rolar
        }
    }

    // Rolagem suave, quadro a quadro. Quando o dedo mexe na cifra, a rolagem espera e depois continua dali.
    val tamSp = Tamanhos.cifraSp[fonte.coerceIn(0, Tamanhos.cifraSp.size - 1)]
    // Tamanho de verdade na tela: o dos Ajustes, com o aumento do celular só até 130% (ver spCifra).
    val tam = spCifra(tamSp)
    val pxPorSegundo = with(densidade) { (tam * 1.3f).toPx() } * linhasPorMinuto(vel) / 60f
    RolarSozinho(rolar, rolagem, pxPorSegundo) { rolar = false }

    val m0 = musica
    val tomAtual = if (m0 != null && m0.tom.isNotEmpty()) Acordes.transpor(m0.tom, transp, Acordes.bemolPara(m0.tom, transp)) else ""
    // null no tom original: o resto da tela já trata assim (antes a barra de cima sempre dizia "tom original").
    val descTransp = if (transp == 0) null else Acordes.descreverTransposicao(transp)
    Column(Modifier.fillMaxSize()) {
        val m = musica
        // Barra de cima: "← Voltar" e "Início"; embaixo o nome da música e o tom (uma linha cada).
        Column(Modifier.fillMaxWidth().background(c.barra).padding(start = 8.dp, end = 12.dp, top = 2.dp, bottom = 6.dp)) {
            BarraVoltarInicio(voltar, inicio)
            if (m != null) {
                Text(
                    m.titulo, fontWeight = FontWeight.Bold, fontSize = spAte(19f, 1.3f), lineHeight = spAte(23f, 1.3f), color = c.texto,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp).semantics { heading() },
                )
                // Só o essencial: o tom (e quanto mudou). O artista sai daqui quando há tom (a linha era cortada no meio).
                val sub = if (tomAtual.isNotEmpty()) juntarInfo(listOfNotNull("Tom $tomAtual", descTransp)) else m.artista
                if (sub.isNotEmpty()) {
                    Text(sub, fontSize = spAte(15f, 1.3f), lineHeight = spAte(19f, 1.3f), color = c.apoio, maxLines = 2, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
        when {
            erro != null -> EntradaSuave {
                CaixaAviso(erro.orEmpty(), Modifier.padding(18.dp)) {
                    if (podeTentar) BotaoOuro("Tentar de novo", Modifier.fillMaxWidth()) { tentativa++ }
                    BotaoCartao("Voltar", Modifier.fillMaxWidth(), onClick = voltar)
                }
            }
            m == null -> Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                CarregandoOrfeu("Abrindo a cifra…")
            }
            else -> {
                val tomBase = remember(m.tom, m.texto) { m.tom.ifEmpty { Acordes.acordesDoTexto(m.texto, 0).firstOrNull().orEmpty() } }
                val bemol = Acordes.bemolPara(tomBase, transp)
                val medidor = rememberTextMeasurer()
                val larguraLetra = remember(tam, medidor, densidade) {
                    val estilo = TextStyle(fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = tam)
                    (medidor.measure(AnnotatedString("M".repeat(20)), estilo).size.width / 20f).coerceAtLeast(1f)
                }
                val margemPx = with(densidade) { 32.dp.toPx() }
                // a cifra aparece com um fade curto ao abrir (uma vez; nada anima enquanto ela rola)
                EntradaSuave(modifier = Modifier.weight(1f).fillMaxWidth()) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    // Quantas letras cabem numa linha: o que passar disso desce junto com o acorde de cima.
                    // Sem mínimo alto: com o mínimo 12 a letra enorme passava da borda e a palavra quebrava no meio.
                    val colunas = (((constraints.maxWidth - margemPx) / larguraLetra).toInt() - 1).coerceAtLeast(8)
                    val blocos = remember(m.texto, transp, bemol, colunas) { Cifra.agrupar(Cifra.montar(m.texto, transp, bemol, colunas)) }
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rolagem)
                            // tocar na cifra enquanto ela rola pausa a rolagem (e o leitor de tela ganha a ação com nome)
                            .pointerInput(rolar) { if (rolar) detectTapGestures(onTap = { rolar = false }) }
                            .semantics {
                                if (rolar) {
                                    onClick(label = "Parar a rolagem") {
                                        rolar = false
                                        true
                                    }
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        if (colunas < COLUNAS_APERTADAS) {
                            // Letra grande numa tela estreita: as frases quebram no meio. Deitado cabe mais.
                            Text(
                                "Vire o celular de lado para caber melhor.", fontSize = spAte(15f, 1.3f), lineHeight = spAte(19f, 1.3f),
                                color = c.apoio, modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                        blocos.forEach { bloco ->
                            val l = bloco.first()
                            when (l.tipo) {
                                TipoLinha.TAB -> {
                                    val tamTab = tam * 0.75f
                                    Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                                        Text(
                                            bloco.joinToString("\n") { it.texto }, fontFamily = AtkinsonMono, fontSize = tamTab,
                                            lineHeight = tamTab * 1.2f, color = c.texto, softWrap = false,
                                        )
                                    }
                                }
                                TipoLinha.ACORDES -> Text(
                                    l.texto, fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = tam,
                                    lineHeight = tam * 1.25f, color = c.acorde,
                                )
                                // Nome da parte sem colchetes, em destaque ("Primeira Parte", "Refrão").
                                TipoLinha.SECAO -> Text(
                                    l.texto, fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = tam,
                                    lineHeight = tam * 1.3f, color = c.ouro, modifier = Modifier.padding(top = 4.dp).semantics { heading() },
                                )
                                TipoLinha.VAZIA -> Spacer(Modifier.height(with(densidade) { (tam * 0.6f).toDp() }))
                                TipoLinha.LETRA -> Text(
                                    l.texto, fontFamily = AtkinsonMono, fontSize = tam, lineHeight = tam * 1.3f, color = c.texto,
                                )
                            }
                        }
                        Spacer(Modifier.height(80.dp))
                    }
                }
                }
                val acordes = remember(m.texto, transp, bemol) { Acordes.acordesDoTexto(m.texto, transp, bemol) }
                // Desenhos dos acordes: só quando ligados no painel, numa faixa baixa que rola de lado.
                if (verAcordes && acordes.isNotEmpty()) {
                    val inst = INSTRUMENTOS[instDiag.coerceIn(0, INSTRUMENTOS.size - 1)]
                    val afinacao = (if (inst.id == "viola") inst.afinacoes[afinViola.coerceIn(0, inst.afinacoes.size - 1)] else inst.afinacoes[0])
                    val notas = afinacao.cordas.map { it.midi }
                    Row(
                        Modifier.fillMaxWidth().background(c.barra).horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        acordes.forEach { a ->
                            Diagrama(a, remember(a, inst.id, notas) { Formas.forma(a, inst.id, notas) }, notas.size)
                        }
                    }
                }
                // Barra de baixo, perto do polegar: o tom à vista ("Tom − G +") com "Ajustes" ao lado,
                // e "Rolar" com a velocidade. Com a letra grande, a velocidade ganha uma linha só dela.
                // Enquanto rola os botões continuam inteiros (antes ficavam meio apagados e pareciam desligados).
                val tom: @Composable () -> Unit = {
                    Ajustador(
                        "Tom", tomAtual.ifEmpty { if (transp == 0) "—" else (if (transp > 0) "+$transp" else "$transp") },
                        descricao = if (tomAtual.isNotEmpty()) "Tom $tomAtual" + (descTransp?.let { ", $it" } ?: "") else "Tom",
                        menos = "Baixar meio tom", mais = "Subir meio tom", aoMenos = { mudarTom(-1) }, aoMais = { mudarTom(1) },
                    )
                }
                val velocidade: @Composable () -> Unit = {
                    Ajustador(
                        "Velocidade", "$vel", descricao = "Velocidade $vel de ${Tamanhos.VEL_MAX}", menos = "Mais devagar", mais = "Mais rápido",
                        podeMenos = vel > Tamanhos.VEL_MIN, podeMais = vel < Tamanhos.VEL_MAX,
                        aoMenos = { mudarVelocidade(-1) }, aoMais = { mudarVelocidade(1) },
                    )
                }
                Column(
                    Modifier.fillMaxWidth().background(c.barra).padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        tom()
                        BotaoAjustes(Modifier.weight(1f)) { ajustesAbertos = true }
                    }
                    if (grande) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { velocidade() }
                        BotaoRolar(rolar, Modifier.fillMaxWidth()) { alternarRolagem() }
                    } else {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BotaoRolar(rolar, Modifier.weight(1f)) { alternarRolagem() }
                            velocidade()
                        }
                    }
                }
            }
        }
    }

    // Painel de ajustes: sobe por baixo e fecha tocando fora (ou com o voltar do celular).
    val mp = musica
    if (ajustesAbertos && mp != null) {
        val estadoPainel = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { ajustesAbertos = false }, sheetState = estadoPainel,
            containerColor = c.barra, contentColor = c.texto,
        ) {
            val salva = salvaDe(mp)
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Ajustes da cifra", fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = spAte(22f, 1.4f), lineHeight = spAte(27f, 1.4f),
                    color = c.texto, modifier = Modifier.semantics { heading() },
                )
                GradeBotoes(
                    if (grande) 1 else 2,
                    listOf(
                        { mod ->
                            BotaoCartao(
                                if (salva != null) "Salvo" else "Salvar", mod, altura = 54.dp, fonte = 17,
                                descricao = if (salva != null) "Salvo no repertório. Tocar para remover" else "Salvar no repertório",
                                icone = if (salva != null) Icones.EstrelaCheia else Icones.Estrela,
                            ) {
                                if (salva != null) {
                                    confirmarTirar = true
                                } else {
                                    val nova = mp.copy(transposicao = transp, velocidade = velMusica)
                                    escopo.launch { Repertorio.salvar(nova) }
                                }
                            }
                        },
                        { mod ->
                            BotaoCartao("Vídeo + cifra", mod, altura = 54.dp, fonte = 17, descricao = "Ver o vídeo do YouTube com a cifra embaixo", icone = Icones.Tocar) {
                                rolar = false
                                ajustesAbertos = false
                                ouvir(mp.copy(transposicao = transp, velocidade = velMusica))
                            }
                        },
                    ),
                )
                RotuloPainel("TOM")
                Text(
                    juntarInfo(listOfNotNull(tomAtual.ifEmpty { null }?.let { "Tom $it (${Acordes.nomeTom(it)})" }, descTransp ?: "tom original")),
                    fontSize = 17.sp, lineHeight = 22.sp, color = c.texto,
                )
                Text("Cada toque muda meio tom.", fontSize = 16.sp, lineHeight = 21.sp, color = c.apoio)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BotaoBarra("Tom −", Modifier.weight(1f), descricao = "Baixar meio tom") { mudarTom(-1) }
                    BotaoBarra("Tom +", Modifier.weight(1f), descricao = "Subir meio tom") { mudarTom(1) }
                }
                // Voltar ao original é secundário: um botão de texto, não o dourado principal.
                if (transp != 0) {
                    TextButton(
                        onClick = { transp = 0; lembrarEscolhas() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = ALVO_MIN),
                    ) {
                        Icon(Icones.Recomecar, contentDescription = null, tint = c.ouro, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Voltar ao tom original", fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = c.ouro, textAlign = TextAlign.Center)
                    }
                }
                RotuloPainel("TAMANHO DA LETRA")
                Text(Tamanhos.nomes[fonte.coerceIn(0, Tamanhos.nomes.size - 1)] + " (fica guardado para as próximas cifras)", fontSize = 16.sp, lineHeight = 21.sp, color = c.apoio)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BotaoBarra(if (grande) "A−" else "A− Menor", Modifier.weight(1f), fonte = 17, descricao = "Letra menor", habilitado = fonte > 0) {
                        mudarFonte(-1)
                    }
                    BotaoBarra(if (grande) "A+" else "A+ Maior", Modifier.weight(1f), fonte = 17, descricao = "Letra maior", habilitado = fonte < Tamanhos.cifraSp.size - 1) {
                        mudarFonte(1)
                    }
                }
                if (mp.texto.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    LinhaInterruptor("Desenhos dos acordes", verAcordes) {
                        verAcordes = it
                        SessaoCifra.verAcordes = it
                    }
                    if (verAcordes) {
                        val inst = INSTRUMENTOS[instDiag.coerceIn(0, INSTRUMENTOS.size - 1)]
                        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            INSTRUMENTOS.forEachIndexed { i, ins ->
                                val curto = when (ins.id) {
                                    "violao" -> "Violão"
                                    "viola" -> "Viola"
                                    else -> "Cavaco"
                                }
                                val ativo = i == instDiag
                                Box(
                                    Modifier.weight(1f).heightIn(min = ALVO_MIN).toqueVivo()
                                        .background(if (ativo) c.ouro else c.cartao, RoundedCornerShape(12.dp))
                                        .selectable(selected = ativo, role = Role.Tab) {
                                            instDiag = i
                                            SessaoCifra.instrumento = i
                                        }
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) { Text(curto, fontSize = spAte(16f, 1.3f), fontWeight = FontWeight.Bold, color = if (ativo) c.sobreOuro else c.texto, maxLines = 1, softWrap = false) }
                            }
                        }
                        if (inst.id == "viola" && inst.afinacoes.size > 1) {
                            val afinacao = inst.afinacoes[afinViola.coerceIn(0, inst.afinacoes.size - 1)]
                            BotaoBarra("Afinação: ${afinacao.nome} (tocar para trocar)", Modifier.fillMaxWidth(), altura = 52.dp, fonte = 15) {
                                afinViola = (afinViola + 1) % inst.afinacoes.size
                                SessaoCifra.afinacaoViola = afinViola
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                // Um jeito claro de fechar (antes só tocando fora do painel).
                BotaoOuro("Pronto", Modifier.fillMaxWidth(), fonte = 19) {
                    escopo.launch { estadoPainel.hide() }.invokeOnCompletion { ajustesAbertos = false }
                }
            }
        }
    }

    if (confirmarTirar) {
        val m = musica
        val s = m?.let { salvaDe(it) }
        AlertDialog(
            onDismissRequest = { confirmarTirar = false },
            title = { Text("Remover do repertório?", fontSize = 22.sp, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (m?.fonte == "texto") "Esta cifra foi colada por você. Se remover, ela some do celular."
                    else "\"${m?.titulo.orEmpty()}\" sai da sua lista. Dá para salvar de novo depois.",
                    fontSize = 18.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmarTirar = false
                    if (s != null) escopo.launch { Repertorio.remover(s.id) }
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Remover", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.ouro) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarTirar = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancelar", fontSize = 18.sp, color = c.texto)
                }
            },
            containerColor = c.barra,
        )
    }
}

/** Botões em linhas de [porLinha]; a última linha divide a largura entre os que sobrarem. */
@Composable
private fun GradeBotoes(porLinha: Int, botoes: List<@Composable (Modifier) -> Unit>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        botoes.chunked(porLinha).forEach { linha ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                linha.forEach { b -> b(Modifier.weight(1f)) }
            }
        }
    }
}

/** Botão das barras da cifra: mesmo visual do BotaoCartao/BotaoOuro, com menos margem interna para caber 3 por linha. */
@Composable
private fun BotaoBarra(
    texto: String,
    modifier: Modifier = Modifier,
    ouro: Boolean = false,
    altura: Dp = 54.dp,
    fonte: Int = 17,
    habilitado: Boolean = true,
    descricao: String? = null,
    icone: ImageVector? = null,
    onClick: () -> Unit,
) {
    val c = LocalCores.current
    val fonteToque = remember { MutableInteractionSource() }
    val cores = if (ouro) {
        ButtonDefaults.buttonColors(containerColor = c.ouro, contentColor = c.sobreOuro, disabledContainerColor = c.linha, disabledContentColor = c.apoio)
    } else {
        ButtonDefaults.buttonColors(containerColor = c.cartao, contentColor = c.texto, disabledContainerColor = c.cartao, disabledContentColor = c.apoio.copy(alpha = 0.6f))
    }
    Button(
        onClick = onClick,
        modifier = modifier.toqueVivo(fonteToque).heightIn(min = maxOf(altura, ALVO_MIN)),
        enabled = habilitado,
        shape = RoundedCornerShape(if (ouro) 16.dp else 14.dp),
        colors = cores,
        border = if (ouro) null else BorderStroke(2.dp, c.linha),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        interactionSource = fonteToque,
    ) {
        if (icone != null) {
            TextoBotao(texto, fonte, descricao, icone)
        } else {
            Text(
                texto, fontWeight = FontWeight.Bold, fontSize = fonte.sp, lineHeight = (fonte + 3).sp, textAlign = TextAlign.Center,
                modifier = if (descricao != null) Modifier.clearAndSetSemantics { contentDescription = descricao } else Modifier,
            )
        }
    }
}

/** Rótulo pequeno das seções do painel de ajustes. */
@Composable
private fun RotuloPainel(texto: String) {
    val c = LocalCores.current
    Text(
        texto, fontSize = spAte(14f, 1.4f), fontWeight = FontWeight.Bold, color = c.ouro,
        modifier = Modifier.padding(top = 6.dp).semantics { heading() },
    )
}

/** Botão principal da barra de baixo: "Rolar" / "Pausar". O rótulo cresce com a letra do celular só até 130%. */
@Composable
private fun BotaoRolar(rolando: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalCores.current
    val fonteToque = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        modifier = modifier.toqueVivo(fonteToque).heightIn(min = ALVO_MIN)
            .clearAndSetSemantics {
                contentDescription = if (rolando) "Pausar a rolagem" else "Rolar a cifra sozinha"
                onClick { onClick(); true }
            },
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = c.ouro, contentColor = c.sobreOuro),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        interactionSource = fonteToque,
    ) {
        Icon(if (rolando) Icones.Pausar else Icones.Tocar, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            if (rolando) "Pausar" else "Rolar", fontWeight = FontWeight.Bold, fontSize = spAte(18f, 1.3f), lineHeight = spAte(22f, 1.3f),
            maxLines = 1, softWrap = false,
        )
    }
}

/** "Ajustes" com a engrenagem e a palavra (antes era só a engrenagem, sem nome). */
@Composable
private fun BotaoAjustes(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalCores.current
    val fonteToque = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        modifier = modifier.toqueVivo(fonteToque).heightIn(min = ALVO_MIN),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = c.cartao, contentColor = c.texto),
        border = BorderStroke(2.dp, c.linha),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        interactionSource = fonteToque,
    ) {
        Icon(Icones.Engrenagem, contentDescription = null, tint = c.ouro, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        Text("Ajustes", fontWeight = FontWeight.Bold, fontSize = spAte(17f, 1.3f), lineHeight = spAte(21f, 1.3f), maxLines = 1, softWrap = false)
    }
}
