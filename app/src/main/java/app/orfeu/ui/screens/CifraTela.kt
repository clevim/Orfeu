package app.orfeu.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.vector.ImageVector
import app.orfeu.ui.components.TextoBotao
import app.orfeu.ui.components.Icones
import app.orfeu.ui.components.spCifra
import app.orfeu.ui.components.spAte
import app.orfeu.ui.components.letraGrande
import app.orfeu.ui.components.juntarInfo
import app.orfeu.ui.components.CaixaAviso
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.runtime.withFrameNanos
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
import app.orfeu.ui.components.Voltar
import app.orfeu.ui.components.toqueVivo
import app.orfeu.ui.theme.AtkinsonMono
import app.orfeu.ui.theme.Cinzel
import app.orfeu.ui.theme.LocalCores
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Escolhas que valem enquanto o app está aberto: o próximo acorde abre com o mesmo instrumento. */
private object SessaoCifra {
    var instrumento = 0
    var afinacaoViola = 0
    var verAcordes = true
    /** com a letra maior (acima de 115%) os desenhos começam fechados (abertos, a cifra ficava sem espaço) */
    var verAcordesGrande = false
}

/** Linhas da cifra por minuto em cada velocidade (1 = bem devagar ... 6 = rápido). */
private val LINHAS_POR_MINUTO = listOf(8f, 12f, 17f, 23f, 30f, 38f)

private fun linhasPorMinuto(vel: Int): Float =
    LINHAS_POR_MINUTO[(vel - Tamanhos.VEL_MIN).coerceIn(0, LINHAS_POR_MINUTO.size - 1)]

@Composable
fun CifraTela(url: String?, id: String?, ajustes: Ajustes, voltar: () -> Unit, ouvir: (Musica) -> Unit) {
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
    // Com a letra maior, os botões de tom e letra ficam guardados atrás de um botão "Tom e letra".
    // A partir de 115% as palavras "Mais devagar" e "Mais rápido" já não cabiam nos botões de baixo,
    // e com os botões de tom e os desenhos abertos sobrava pouco mais de uma linha de cifra.
    val compacto = LocalDensity.current.fontScale > 1.15f
    var painel by remember(compacto) { mutableStateOf(!compacto) }
    var verAcordes by remember(compacto) { mutableStateOf(if (compacto) SessaoCifra.verAcordesGrande else SessaoCifra.verAcordes) }
    val salvas by Repertorio.lista.collectAsState()
    val rolagem = rememberScrollState()
    val vel = (if (velMusica > 0) velMusica else ajustes.velocidade).coerceIn(Tamanhos.VEL_MIN, Tamanhos.VEL_MAX)

    // Tela sempre acesa enquanto a cifra está aberta (as mãos estão no instrumento). Fica em Midia.kt.
    ManterTelaAcesa()

    LaunchedEffect(url, id, tentativa) {
        erro = null
        val salva = id?.let { Repertorio.achar(it) } ?: url?.let { Repertorio.acharPorUrl(it) }
        val m: Musica? = when {
            salva != null && salva.texto.isNotEmpty() -> salva
            url != null -> try {
                val b = Fontes.baixar(url)
                salva?.copy(titulo = b.titulo, artista = b.artista, tom = b.tom, texto = b.texto)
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
    LaunchedEffect(rolar, pxPorSegundo) {
        if (!rolar) return@LaunchedEffect
        var antes = withFrameNanos { it }
        while (isActive) {
            val agora = withFrameNanos { it }
            val dt = ((agora - antes) / 1_000_000_000f).coerceIn(0f, 0.1f)
            antes = agora
            if (rolagem.isScrollInProgress) continue
            if (rolagem.value >= rolagem.maxValue) {
                rolar = false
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

    Column(Modifier.fillMaxSize()) {
        val m = musica
        Column(Modifier.fillMaxWidth().background(c.barra).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Voltar(onClick = voltar)
                Spacer(Modifier.weight(1f))
                if (m != null) {
                    val salva = salvaDe(m)
                    // Com a letra grande fica só a estrela (com nome para o leitor de tela): "Ouvir" quebrava letra por letra.
                    BotaoCartao(
                        when {
                            grande -> if (salva != null) "★" else "☆"
                            salva != null -> "★ Salva"
                            else -> "☆ Salvar"
                        },
                        altura = 52.dp, fonte = if (grande) 22 else 16,
                        descricao = if (salva != null) "Salva no repertório. Tocar para tirar" else "Salvar no repertório",
                    ) {
                        if (salva != null) {
                            confirmarTirar = true
                        } else {
                            val nova = m.copy(transposicao = transp, velocidade = velMusica)
                            escopo.launch { Repertorio.salvar(nova) }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    BotaoOuro(if (grande) "" else "Ouvir", altura = 52.dp, fonte = 16, descricao = "Ouvir a música", icone = Icones.Tocar) {
                        rolar = false
                        ouvir(m.copy(transposicao = transp, velocidade = velMusica))
                    }
                }
            }
            if (m != null) {
                Text(
                    m.titulo, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = spAte(24f, 1.4f), color = c.texto, lineHeight = spAte(28f, 1.4f),
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                val tomAtual = if (m.tom.isNotEmpty()) Acordes.transpor(m.tom, transp, Acordes.bemolPara(m.tom, transp)) else ""
                Text(
                    juntarInfo(
                        listOfNotNull(
                            m.artista.ifEmpty { null },
                            if (tomAtual.isNotEmpty()) "Tom $tomAtual (${Acordes.nomeTom(tomAtual)})" else null,
                            Acordes.descreverTransposicao(transp),
                        ),
                    ),
                    fontSize = spAte(17f, 1.4f), lineHeight = spAte(22f, 1.4f), color = c.apoio,
                )
                if (compacto && !rolar) {
                    BotaoBarra(
                        if (painel) "Fechar ▴" else "Tom e letra ▾", Modifier.fillMaxWidth(), fonte = 16,
                        descricao = if (painel) "Fechar os botões de tom e tamanho da letra" else "Abrir os botões de tom e tamanho da letra",
                    ) { painel = !painel }
                }
                // Enquanto rola, os botões de tom e letra somem para a cifra ganhar espaço.
                AnimatedVisibility(visible = !rolar && painel) {
                    // Três por linha; com a letra grande, dois (três quebravam "origin-al", "Escond-er").
                    val porLinha = if (grande) 2 else 3
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GradeBotoes(
                            porLinha,
                            run {
                                val menos: @Composable (Modifier) -> Unit = { mod -> BotaoBarra("Tom −", mod, descricao = "Baixar meio tom") { mudarTom(-1) } }
                                val mais: @Composable (Modifier) -> Unit = { mod -> BotaoBarra("Tom +", mod, descricao = "Subir meio tom") { mudarTom(1) } }
                                val original: @Composable (Modifier) -> Unit = { mod ->
                                    BotaoBarra("Tom original", mod, ouro = transp == 0, fonte = 15) {
                                        transp = 0
                                        lembrarEscolhas()
                                    }
                                }
                                // Em duas colunas, "−" e "+" ficam juntos em cima e o "original" embaixo.
                                if (porLinha == 2) listOf(menos, mais, original) else listOf(menos, original, mais)
                            },
                        )
                        GradeBotoes(
                            porLinha,
                            run {
                                val menor: @Composable (Modifier) -> Unit = { mod ->
                                    BotaoBarra("A− Letra menor", mod, fonte = 15, descricao = "Letra menor", habilitado = fonte > 0) { fonte = (fonte - 1).coerceAtLeast(0) }
                                }
                                val maior: @Composable (Modifier) -> Unit = { mod ->
                                    BotaoBarra("A+ Letra maior", mod, fonte = 15, descricao = "Letra maior", habilitado = fonte < Tamanhos.cifraSp.size - 1) {
                                        fonte = (fonte + 1).coerceAtMost(Tamanhos.cifraSp.size - 1)
                                    }
                                }
                                val acordesBotao: @Composable (Modifier) -> Unit = { mod ->
                                    BotaoBarra(if (verAcordes) "Esconder acordes" else "Ver acordes", mod, fonte = 15) {
                                        verAcordes = !verAcordes
                                        if (compacto) SessaoCifra.verAcordesGrande = verAcordes else SessaoCifra.verAcordes = verAcordes
                                    }
                                }
                                if (m.texto.isNotBlank()) listOf(menor, maior, acordesBotao) else listOf(menor, maior)
                            },
                        )
                    }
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
                val margemPx = with(densidade) { 36.dp.toPx() }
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
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                    ) {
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
                                TipoLinha.SECAO -> Text(
                                    l.texto, fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = tam,
                                    lineHeight = tam * 1.3f, color = c.ouro,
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
                if (verAcordes && acordes.isNotEmpty()) {
                    val inst = INSTRUMENTOS[instDiag.coerceIn(0, INSTRUMENTOS.size - 1)]
                    val afinacao = (if (inst.id == "viola") inst.afinacoes[afinViola.coerceIn(0, inst.afinacoes.size - 1)] else inst.afinacoes[0])
                    val notas = afinacao.cordas.map { it.midi }
                    Column(Modifier.fillMaxWidth().background(c.barra).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                        .padding(horizontal = 6.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) { Text(curto, fontSize = spAte(16f, 1.3f), fontWeight = FontWeight.Bold, color = if (ativo) c.sobreOuro else c.texto, maxLines = 1, softWrap = false) }
                            }
                        }
                        if (inst.id == "viola" && inst.afinacoes.size > 1) {
                            BotaoBarra(
                                "Afinação: ${afinacao.nome} (tocar para trocar)", Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                altura = 52.dp, fonte = 15,
                            ) {
                                afinViola = (afinViola + 1) % inst.afinacoes.size
                                SessaoCifra.afinacaoViola = afinViola
                            }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            acordes.forEach { a ->
                                Diagrama(a, remember(a, inst.id, notas) { Formas.forma(a, inst.id, notas) }, notas.size)
                            }
                        }
                    }
                }
                // Rolagem automática: sempre à mão, embaixo, perto do polegar.
                val menos: @Composable (Modifier) -> Unit = { mod ->
                    // Com a letra maior, "−" e "+" grandes no lugar das palavras ("Mais devaga-r" quebrava no meio).
                    BotaoBarra(
                        if (compacto) "−" else "Mais\ndevagar", mod, fonte = if (compacto) 26 else 15, habilitado = vel > Tamanhos.VEL_MIN,
                        descricao = "Mais devagar",
                    ) { mudarVelocidade(-1) }
                }
                val mais: @Composable (Modifier) -> Unit = { mod ->
                    BotaoBarra(
                        if (compacto) "+" else "Mais\nrápido", mod, fonte = if (compacto) 26 else 15, habilitado = vel < Tamanhos.VEL_MAX,
                        descricao = "Mais rápido",
                    ) { mudarVelocidade(1) }
                }
                val mostrador: @Composable () -> Unit = {
                    Column(
                        Modifier.widthIn(min = 64.dp).clearAndSetSemantics { contentDescription = "Velocidade $vel de ${Tamanhos.VEL_MAX}" },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Velocidade", fontSize = spAte(14f, 1.15f), color = c.apoio, maxLines = 1, softWrap = false)
                        Text("$vel", fontSize = spAte(26f, 1.3f), fontWeight = FontWeight.Bold, color = c.texto, maxLines = 1)
                    }
                }
                val rolarBotao: @Composable (Modifier) -> Unit = { mod ->
                    BotaoBarra(
                        if (rolar) "Parar" else "Rolar", mod, ouro = true, fonte = if (grande) 17 else 18,
                        icone = if (rolar) Icones.Pausar else Icones.Tocar,
                        descricao = if (rolar) "Parar a rolagem" else "Rolar a cifra sozinha",
                    ) { alternarRolagem() }
                }
                if (grande) {
                    // Letra grande: velocidade numa linha e o "Rolar" inteiro embaixo (na mesma linha ficava "Rola-r").
                    Column(
                        Modifier.fillMaxWidth().background(c.barra).padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            menos(Modifier.weight(1f))
                            mostrador()
                            mais(Modifier.weight(1f))
                        }
                        rolarBotao(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().background(c.barra).padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        menos(Modifier.weight(if (compacto) 0.8f else 1f))
                        mostrador()
                        mais(Modifier.weight(if (compacto) 0.8f else 1f))
                        rolarBotao(Modifier.weight(if (compacto) 1.7f else 1.3f))
                    }
                }
            }
        }
    }

    if (confirmarTirar) {
        val m = musica
        val s = m?.let { salvaDe(it) }
        AlertDialog(
            onDismissRequest = { confirmarTirar = false },
            title = { Text("Tirar do repertório?", fontSize = 22.sp, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (m?.fonte == "texto") "Esta cifra foi colada por você. Se tirar, ela some do celular."
                    else "\"${m?.titulo.orEmpty()}\" sai da sua lista. Dá para salvar de novo depois.",
                    fontSize = 18.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmarTirar = false
                    if (s != null) escopo.launch { Repertorio.remover(s.id) }
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Tirar", fontSize = 18.sp, color = c.ouro) }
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
