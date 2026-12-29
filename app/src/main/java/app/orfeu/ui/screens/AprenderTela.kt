package app.orfeu.ui.screens

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.orfeu.data.Ajustes
import app.orfeu.data.afinacaoDosAcordes
import app.orfeu.data.afinacaoIndiceDosAcordes
import app.orfeu.data.comAfinacao
import app.orfeu.data.instrumentoDosAcordes
import app.orfeu.data.notasDosAcordes
import app.orfeu.data.tituloDosAcordes
import app.orfeu.learn.Andamento
import app.orfeu.learn.Golpe
import app.orfeu.learn.Guardado
import app.orfeu.learn.GuardadoMemoria
import app.orfeu.learn.Levada
import app.orfeu.learn.Levadas
import app.orfeu.learn.Pergunta
import app.orfeu.learn.Quiz
import app.orfeu.learn.Recordes
import app.orfeu.learn.Som
import app.orfeu.learn.Tocador
import app.orfeu.learn.Trocas
import app.orfeu.learn.Voz
import app.orfeu.tuner.notaVisivel
import app.orfeu.ui.components.Ajustador
import app.orfeu.ui.components.BarraVoltarInicio
import app.orfeu.ui.components.BotaoCartao
import app.orfeu.ui.components.BotaoOuro
import app.orfeu.ui.components.Chip
import app.orfeu.ui.components.Cota
import app.orfeu.ui.components.Diagrama
import app.orfeu.ui.components.Etiqueta
import app.orfeu.ui.components.Icones
import app.orfeu.ui.components.LinhaFerramenta
import app.orfeu.ui.components.LinhaInterruptor
import app.orfeu.ui.components.Titulo
import app.orfeu.ui.components.TituloTela
import app.orfeu.ui.components.animacoesLigadas
import app.orfeu.ui.components.fileteEmbaixo
import app.orfeu.ui.components.letraGrande
import app.orfeu.ui.components.spAte
import app.orfeu.ui.components.tamanhoIcone
import app.orfeu.ui.components.toqueVivo
import app.orfeu.ui.components.zeroLimpo
import app.orfeu.ui.theme.BORDA
import app.orfeu.ui.theme.BORDA_SELECAO
import app.orfeu.ui.theme.LocalCores
import app.orfeu.ui.theme.MARGEM
import app.orfeu.ui.theme.RAIO_BOTAO
import app.orfeu.ui.theme.Tipo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.random.Random

// =============================================================================================
// Aba "Aprender": exercícios curtos (batidas, trocar acordes, conhecer acordes, ouvido).
// A lógica fica em app.orfeu.learn (testada); aqui só as telas.
// =============================================================================================

/** Os exercícios, pela rota "exercicio?q=<id>". */
object Exercicios {
    const val BATIDAS = "batidas"
    const val TROCAS = "trocas"
    const val ACORDES = "acordes"
    const val OUVIDO = "ouvido"
}

/** A aba: instrumento no topo (troca rápida, o mesmo dos desenhos da cifra) e a lista de exercícios. */
@Composable
fun AprenderTela(ajustes: Ajustes, mudar: ((Ajustes) -> Ajustes) -> Unit, abrir: (String) -> Unit) {
    val c = LocalCores.current
    val instIdx = ajustes.instrumentoAcordes
    val inst = ajustes.instrumentoDosAcordes
    val af = ajustes.afinacaoDosAcordes
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = MARGEM, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Titulo("Aprender")
        Text("Exercícios curtos para treinar um pouco todo dia.", style = Tipo.corpo, color = c.apoio)
        Cota("Seu instrumento")
        SeletorInstrumentoCifra(instIdx) { i -> mudar { a -> a.copy(instrumentoAcordes = i) } }
        if (inst.afinacoes.size > 1) {
            BotaoCartao(
                "Afinação: ${af.nome}", Modifier.fillMaxWidth(), altura = 54.dp, fonte = 17,
                descricao = "Afinação ${af.nome}. Tocar para trocar",
            ) {
                val nova = (ajustes.afinacaoIndiceDosAcordes + 1) % inst.afinacoes.size
                mudar { a -> a.comAfinacao(instIdx, nova) }
            }
        }
        Spacer(Modifier.height(2.dp))
        Cota("Exercícios")
        Column {
            LinhaFerramenta(Icones.Metronomo, "Batidas", "Metrônomo e levadas para o ritmo") { abrir(Exercicios.BATIDAS) }
            LinhaFerramenta(Icones.Trocar, "Trocar acordes", "Um minuto trocando entre dois acordes", tituloCurto = "Trocar") { abrir(Exercicios.TROCAS) }
            LinhaFerramenta(Icones.Acorde, "Conhecer acordes", "Ver, ouvir e um jogo de adivinhar", tituloCurto = "Acordes") { abrir(Exercicios.ACORDES) }
            LinhaFerramenta(Icones.Ouvido, "Treinar o ouvido", "Qual corda? Subiu ou desceu?", tituloCurto = "Ouvido") { abrir(Exercicios.OUVIDO) }
        }
    }
}

/** Um exercício em tela cheia ("← Voltar" e "Início" em cima). */
@Composable
fun ExercicioTela(qual: String, ajustes: Ajustes, voltar: () -> Unit, inicio: () -> Unit) {
    when (qual) {
        Exercicios.TROCAS -> TrocasTela(ajustes, voltar, inicio)
        Exercicios.ACORDES -> ConhecerTela(ajustes, voltar, inicio)
        Exercicios.OUVIDO -> OuvidoTela(ajustes, voltar, inicio)
        else -> BatidasTela(ajustes, voltar, inicio)
    }
}

// ---------------------------------------------------------------------------------------------
// Peças comuns
// ---------------------------------------------------------------------------------------------

@Composable
private fun Folha(titulo: String, sub: String, voltar: () -> Unit, inicio: () -> Unit, conteudo: @Composable ColumnScope.() -> Unit) {
    val c = LocalCores.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = MARGEM, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BarraVoltarInicio(voltar, inicio)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            TituloTela(titulo)
            if (sub.isNotEmpty()) Text(sub, style = Tipo.apoio, color = c.apoio)
        }
        conteudo()
        Spacer(Modifier.height(8.dp))
    }
}

/**
 * O som dos exercícios: para quando a tela sai e quando o app vai para o fundo (ligação, tela apagada).
 * [aoParar] avisa a tela (o botão volta para "Começar").
 */
@Composable
private fun lembrarTocador(aoParar: () -> Unit = {}): Tocador {
    val t = remember { Tocador() }
    val ciclo = LocalLifecycleOwner.current
    DisposableEffect(ciclo) {
        val obs = LifecycleEventObserver { _, ev ->
            if (ev == Lifecycle.Event.ON_STOP) {
                t.parar()
                aoParar()
            }
        }
        ciclo.lifecycle.addObserver(obs)
        onDispose {
            ciclo.lifecycle.removeObserver(obs)
            t.parar()
        }
    }
    return t
}

/** A voz (liga no primeiro uso; cala ao ir para o fundo; desliga ao sair da tela). */
@Composable
private fun lembrarVoz(): Voz {
    val ctx = LocalContext.current
    val v = remember(ctx) { Voz(ctx) }
    val ciclo = LocalLifecycleOwner.current
    DisposableEffect(ciclo) {
        val obs = LifecycleEventObserver { _, ev -> if (ev == Lifecycle.Event.ON_STOP) v.calar() }
        ciclo.lifecycle.addObserver(obs)
        onDispose {
            ciclo.lifecycle.removeObserver(obs)
            v.desligar()
        }
    }
    return v
}

/** Recordes guardados no celular (SharedPreferences "aprender"); sem como guardar, ficam só na memória. */
private fun guardadoDe(ctx: Context): Guardado = try {
    val p = ctx.getSharedPreferences("aprender", Context.MODE_PRIVATE)
    object : Guardado {
        override fun ler(chave: String): String? = p.getString(chave, null)
        override fun gravar(chave: String, valor: String) { p.edit().putString(chave, valor).apply() }
    }
} catch (e: Exception) {
    GuardadoMemoria()
}

/** Acertou / errou: sempre com ícone e palavra (nunca só a cor). Lido na hora pelo leitor de tela. */
@Composable
private fun Resposta(certo: Boolean, texto: String) {
    val c = LocalCores.current
    val cor = if (certo) c.verde else c.agudo
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(tamanhoIcone(36.dp).coerceAtMost(48.dp)).border(BORDA_SELECAO, cor, CircleShape), contentAlignment = Alignment.Center) {
            Icon(if (certo) Icones.Check else Icones.Xis, contentDescription = null, tint = cor, modifier = Modifier.size(tamanhoIcone(22.dp).coerceAtMost(30.dp)))
        }
        Spacer(Modifier.width(10.dp))
        Text(texto, style = Tipo.instrucao, color = c.texto, modifier = Modifier.weight(1f))
    }
}

/** Dois modos no topo do exercício (Chip lado a lado; empilhados se não couberem). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Modos(opcoes: List<String>, atual: Int, escolher: (Int) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        opcoes.forEachIndexed { i, o -> Chip(o, i == atual) { escolher(i) } }
    }
}

/** "Acertos: 3 de 4". */
@Composable
private fun Placar(acertos: Int, total: Int) {
    if (total == 0) return
    val c = LocalCores.current
    Text(zeroLimpo("Acertos: $acertos de $total"), style = Tipo.corpoForte, color = c.apoio)
}

// ---------------------------------------------------------------------------------------------
// Batidas: metrônomo e levadas
// ---------------------------------------------------------------------------------------------

/** Andamento em palavras (para quem não pensa em "batidas por minuto"). */
private fun nomeAndamento(bpm: Int): String = when {
    bpm < 66 -> "devagar"
    bpm < 100 -> "médio"
    else -> "rápido"
}

@Composable
private fun BatidasTela(ajustes: Ajustes, voltar: () -> Unit, inicio: () -> Unit) {
    val c = LocalCores.current
    var bpm by rememberSaveable { mutableIntStateOf(Andamento.PADRAO) }
    var levadaId by rememberSaveable { mutableStateOf<String?>(null) }
    var tocando by remember { mutableStateOf(false) }
    var comCordas by rememberSaveable { mutableStateOf(true) }
    var comVoz by rememberSaveable { mutableStateOf(false) }
    var fatia by remember { mutableIntStateOf(-1) }
    val levada = Levadas.porId(levadaId)
    val tocador = lembrarTocador { tocando = false }
    val voz = lembrarVoz()
    val anima = animacoesLigadas()
    val tempos = levada?.tempos ?: 4
    val subdiv = levada?.subdiv ?: 1
    // o acorde das batidas: o primeiro da lista do instrumento (Dó no violão, o tom das cordas soltas na viola, Ré no cavaco)
    val notas = remember(ajustes.instrumentoAcordes, ajustes.afinacaoIndiceDosAcordes) {
        val cordas = ajustes.notasDosAcordes
        val a = Quiz.acordes(ajustes.instrumentoAcordes, ajustes.afinacaoIndiceDosAcordes).first()
        Quiz.desenho(a, ajustes.instrumentoAcordes, cordas)?.let { Quiz.notasDoDesenho(it, cordas) } ?: cordas
    }
    if (tocando) ManterTelaAcesa()
    LaunchedEffect(tocando, bpm, levadaId, comCordas, notas) {
        if (!tocando) {
            tocador.parar()
            fatia = -1
            return@LaunchedEffect
        }
        val pcm = withContext(Dispatchers.Default) { Som.compasso(levada, bpm, notas, comClique = true, comGolpes = comCordas, tempos = tempos) }
        if (!tocador.tocar(pcm, laco = true)) {
            tocando = false
            return@LaunchedEffect
        }
        val porFatia = Andamento.amostrasPorFatia(bpm, subdiv, Som.TAXA)
        var ultima = -1
        try {
            while (isActive) {
                withFrameNanos { }
                val pos = tocador.posicao
                if (pos < 0) continue
                val f = Andamento.fatiaNaAmostra(pos, porFatia, tempos * subdiv)
                if (f != ultima) {
                    ultima = f
                    fatia = f
                    if (comVoz && bpm <= Andamento.MAX_VOZ && f % subdiv == 0) voz.falar(Andamento.NUMEROS.getOrElse(f / subdiv) { "" })
                }
            }
        } finally {
            tocador.parar()
            // a contagem em voz alta não fala mais um número depois do Parar
            voz.calar()
        }
    }
    Folha("Batidas", "Toque junto com o clique, sem pressa.", voltar, inicio) {
        Ajustador(
            "Andamento", "$bpm", descricao = "Andamento: $bpm batidas por minuto, ${nomeAndamento(bpm)}",
            menos = "Mais devagar", mais = "Mais rápido", podeMenos = bpm > Andamento.MIN, podeMais = bpm < Andamento.MAX, largo = true,
            aoMenos = { bpm = Andamento.andar(bpm, -1) }, aoMais = { bpm = Andamento.andar(bpm, 1) },
        )
        Text(
            "batidas por minuto · ${nomeAndamento(bpm)}", style = Tipo.apoio, color = c.apoio, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
        )
        Contagem(tempos, if (fatia >= 0) fatia / subdiv else -1, anima)
        if (levada != null) DesenhoLevada(levada, fatia)
        BotaoOuro(
            if (tocando) "Parar" else "Começar", Modifier.fillMaxWidth(), altura = 64.dp, fonte = 21,
            icone = if (tocando) Icones.Pausar else Icones.Tocar,
        ) { tocando = !tocando }
        Spacer(Modifier.height(2.dp))
        Cota("Escolha a levada")
        Column(Modifier.selectableGroup()) {
            OpcaoLevada("Só o clique", "Metrônomo: um clique por tempo.", levadaId == null) { levadaId = null }
            Levadas.TODAS.forEach { l ->
                OpcaoLevada(l.nome, l.dica, l.id == levadaId) {
                    levadaId = l.id
                    bpm = l.andamento
                }
            }
        }
        if (levada != null) LinhaInterruptor("Som das cordas", comCordas, "Ouvir a batida junto com o clique") { comCordas = it }
        LinhaInterruptor(
            "Contar em voz alta", comVoz,
            if (bpm > Andamento.MAX_VOZ) "A voz conta até ${Andamento.MAX_VOZ} por minuto. Mais rápido, fica só o clique." else "A voz conta um, dois, três…",
        ) { comVoz = it }
    }
}

/** Os tempos do compasso em círculos numerados; o tempo que soa acende em bronze, como o traste da barra. */
@Composable
private fun Contagem(tempos: Int, atual: Int, anima: Boolean) {
    val c = LocalCores.current
    BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Contagem de $tempos tempos" }) {
        val vao = 10.dp
        val lado = ((maxWidth - vao * (tempos - 1)) / tempos).coerceAtMost(72.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(vao, Alignment.CenterHorizontally)) {
            for (t in 0 until tempos) {
                val aceso = t == atual
                // com animação, o tempo aceso cresce um pouco; sem, só muda a cor e o contorno
                val tam = if (aceso && anima) lado else lado * 0.9f
                Box(Modifier.size(lado), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(tam).clip(CircleShape).background(if (aceso) c.bronze else Color.Transparent)
                            .border(if (aceso) BORDA_SELECAO else BORDA, if (aceso) c.bronze else c.filete, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${t + 1}", style = Tipo.numeroGrande, fontSize = spAte(30f, 1.2f), lineHeight = spAte(34f, 1.2f),
                            color = if (aceso) c.sobreBronze else c.texto, maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** Uma escolha da lista de levadas: ✓ na escolhida (não depende só da cor), nome e dica. */
@Composable
private fun OpcaoLevada(nome: String, dica: String, ativo: Boolean, escolher: () -> Unit) {
    val c = LocalCores.current
    Row(
        Modifier.fillMaxWidth().fileteEmbaixo(c.filete).toqueVivo()
            .selectable(selected = ativo, role = Role.RadioButton, onClick = escolher)
            .heightIn(min = 64.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(28.dp).border(if (ativo) BORDA_SELECAO else BORDA, if (ativo) c.bronze else c.filete, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (ativo) Icon(Icones.Check, contentDescription = null, tint = c.bronze, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(nome, style = Tipo.corpoForte, color = c.texto)
            Text(dica, style = Tipo.apoio, color = c.apoio)
        }
    }
}

/** O desenho de um golpe: setas e "x" desenhados (o mesmo traço dos ícones); polegar "P", dedos "D". */
@Composable
private fun GolpeDesenho(g: Golpe, cor: Color, lado: Dp) {
    when (g) {
        Golpe.POLEGAR, Golpe.DEDOS -> Text(
            g.simbolo, style = Tipo.numero, fontSize = spAte(22f, 1.2f), lineHeight = spAte(24f, 1.2f), color = cor, maxLines = 1,
        )
        else -> Canvas(Modifier.size(lado)) {
            val w = 2.4.dp.toPx()
            val cx = size.width / 2
            val m = size.width * 0.18f
            when (g) {
                Golpe.BAIXO, Golpe.CIMA -> {
                    val baixo = g == Golpe.BAIXO
                    val ponta = if (baixo) size.height - m else m
                    val cauda = if (baixo) m else size.height - m
                    val volta = if (baixo) -size.width * 0.28f else size.width * 0.28f
                    drawLine(cor, Offset(cx, cauda), Offset(cx, ponta), w, StrokeCap.Square)
                    drawLine(cor, Offset(cx, ponta), Offset(cx - size.width * 0.28f, ponta + volta), w, StrokeCap.Square)
                    drawLine(cor, Offset(cx, ponta), Offset(cx + size.width * 0.28f, ponta + volta), w, StrokeCap.Square)
                }
                Golpe.ABAFA -> {
                    drawLine(cor, Offset(m * 1.4f, m * 1.4f), Offset(size.width - m * 1.4f, size.height - m * 1.4f), w, StrokeCap.Square)
                    drawLine(cor, Offset(size.width - m * 1.4f, m * 1.4f), Offset(m * 1.4f, size.height - m * 1.4f), w, StrokeCap.Square)
                }
                else -> drawCircle(cor, radius = 2.2.dp.toPx(), center = Offset(cx, size.height / 2))
            }
        }
    }
}

/**
 * A levada desenhada na etiqueta: um golpe por fatia, o número do tempo embaixo e um traste de bronze
 * debaixo da fatia que está soando. Embaixo, a legenda só com os golpes que a levada usa.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesenhoLevada(l: Levada, atual: Int) {
    val c = LocalCores.current
    Etiqueta(Modifier.semantics(mergeDescendants = true) { contentDescription = "Levada ${l.nome}. ${l.falado}" }) {
        // até 130%: com a letra no dobro em 320 dp "Samba (cavaquinho)" quebrava no meio da palavra ("ca / vaquinho")
        Text(l.nome, style = Tipo.tituloLinha.copy(fontSize = spAte(22f, 1.3f), lineHeight = spAte(28f, 1.3f)), color = c.texto, modifier = Modifier.clearAndSetSemantics { })
        Spacer(Modifier.height(10.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
            val cada = maxWidth / l.fatias
            val lado = cada.coerceIn(20.dp, 34.dp)
            Row(Modifier.fillMaxWidth()) {
                l.golpes.forEachIndexed { i, g ->
                    val aceso = i == atual
                    val inicioTempo = i % l.subdiv == 0
                    Column(
                        Modifier.width(cada).then(
                            // o começo de cada tempo tem um filete à esquerda (como a barra do compasso)
                            if (inicioTempo && i > 0) Modifier.fileteEsquerda(c.filete) else Modifier,
                        ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.height(lado + 4.dp), contentAlignment = Alignment.Center) {
                            GolpeDesenho(g, if (aceso) c.bronze else c.texto, lado)
                        }
                        Box(Modifier.width(cada * 0.7f).height(4.dp).background(if (aceso) c.bronze else Color.Transparent))
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (inicioTempo) "${i / l.subdiv + 1}" else "",
                            style = Tipo.cota, fontSize = spAte(15f, 1.2f), lineHeight = spAte(18f, 1.2f),
                            color = if (atual >= 0 && i / l.subdiv == atual / l.subdiv) c.texto else c.apoio, maxLines = 1,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        val usados = Golpe.entries.filter { it != Golpe.PAUSA && it in l.golpes }
        FlowRow(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            usados.forEach { g ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GolpeDesenho(g, c.apoio, 20.dp)
                    Spacer(Modifier.width(4.dp))
                    Text(legenda(g), style = Tipo.apoio, color = c.apoio)
                }
            }
        }
    }
}

private fun legenda(g: Golpe) = when (g) {
    Golpe.BAIXO -> "desce"
    Golpe.CIMA -> "sobe"
    Golpe.ABAFA -> "abafa"
    Golpe.POLEGAR -> "polegar"
    Golpe.DEDOS -> "dedos"
    Golpe.PAUSA -> "espera"
}

private fun Modifier.fileteEsquerda(cor: Color): Modifier =
    drawBehind { drawLine(cor, Offset(0f, 0f), Offset(0f, size.height), 1.dp.toPx()) }

// ---------------------------------------------------------------------------------------------
// Trocar acordes: um minuto
// ---------------------------------------------------------------------------------------------

private enum class FaseTroca { PRONTO, CORRENDO, FIM }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrocasTela(ajustes: Ajustes, voltar: () -> Unit, inicio: () -> Unit) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val instIdx = ajustes.instrumentoAcordes
    val afIdx = ajustes.afinacaoIndiceDosAcordes
    val cordas = ajustes.notasDosAcordes
    val pares = remember(instIdx, afIdx) { Trocas.pares(instIdx, afIdx) }
    var parIdx by rememberSaveable(instIdx, afIdx) { mutableIntStateOf(0) }
    val par = pares[parIdx.coerceIn(0, pares.size - 1)]
    var fase by remember { mutableStateOf(FaseTroca.PRONTO) }
    var trocas by remember { mutableIntStateOf(0) }
    var inicioMs by remember { mutableStateOf(agoraMs()) }
    var restante by remember { mutableIntStateOf(Trocas.DURACAO_S) }
    var recorde by remember { mutableStateOf(false) }
    var versao by remember { mutableIntStateOf(0) }
    val recordes = remember(ctx) { Recordes(guardadoDe(ctx)) }
    val chave = Trocas.chave(instIdx, afIdx, par)
    val melhor = remember(chave, versao) { recordes.melhor(chave) }
    val historico = remember(chave, versao) { recordes.historico(chave) }
    // ao ir para o fundo no meio do minuto, o treino para sem contar (não vale um minuto pela metade)
    val tocador = lembrarTocador { if (fase == FaseTroca.CORRENDO) { fase = FaseTroca.PRONTO; restante = Trocas.DURACAO_S } }
    val voz = lembrarVoz()
    if (fase == FaseTroca.CORRENDO) ManterTelaAcesa()
    LaunchedEffect(fase) {
        if (fase != FaseTroca.CORRENDO) return@LaunchedEffect
        while (isActive) {
            restante = Trocas.restante(inicioMs, agoraMs())
            if (restante <= 0) {
                recorde = recordes.registrar(chave, trocas)
                versao++
                fase = FaseTroca.FIM
                tocador.tocar(Som.paraPcm(Som.clique(true)))
                voz.falar(if (trocas == 1) "Acabou! Uma troca." else "Acabou! $trocas trocas.")
                break
            }
            delay(200)
        }
    }
    Folha("Trocar acordes", ajustes.tituloDosAcordes, voltar, inicio) {
        Text("Troque de um acorde para o outro e toque as cordas. A cada troca, um toque no botão.", style = Tipo.corpo, color = c.apoio)
        Cota("Escolha os dois acordes")
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            pares.forEachIndexed { i, p ->
                Chip(p.nome, i == parIdx) {
                    if (fase != FaseTroca.CORRENDO) {
                        parIdx = i
                        fase = FaseTroca.PRONTO
                        restante = Trocas.DURACAO_S
                    }
                }
            }
        }
        DoisDesenhos(par, instIdx, cordas)
        // relógio e contador grandes
        Row(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) { },
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
        ) {
            Numero("Tempo", Trocas.relogio(restante))
            Numero("Trocas", "$trocas")
        }
        when (fase) {
            FaseTroca.PRONTO -> BotaoOuro("Começar", Modifier.fillMaxWidth(), altura = 64.dp, fonte = 21, icone = Icones.Tocar, descricao = "Começar um minuto") {
                trocas = 0
                recorde = false
                inicioMs = agoraMs()
                restante = Trocas.DURACAO_S
                fase = FaseTroca.CORRENDO
            }
            FaseTroca.CORRENDO -> {
                BotaoTroquei { trocas++ }
                BotaoCartao("Parar", Modifier.fillMaxWidth(), icone = Icones.Pausar) {
                    fase = FaseTroca.PRONTO
                    restante = Trocas.DURACAO_S
                }
            }
            FaseTroca.FIM -> {
                Resposta(true, if (recorde) "Recorde novo: $trocas trocas!" else if (trocas == 1) "Você trocou 1 vez." else "Você trocou $trocas vezes.")
                BotaoOuro("Mais uma vez", Modifier.fillMaxWidth(), altura = 60.dp, icone = Icones.Recomecar) {
                    trocas = 0
                    recorde = false
                    inicioMs = agoraMs()
                    restante = Trocas.DURACAO_S
                    fase = FaseTroca.CORRENDO
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Cota("Seu progresso")
        if (historico.isEmpty()) {
            Text("Ainda não treinou ${par.nome}. Quando terminar um minuto, o resultado aparece aqui.", style = Tipo.corpo, color = c.apoio)
        } else {
            Text(zeroLimpo("Seu melhor em ${par.nome}: $melhor trocas"), style = Tipo.corpoForte, color = c.texto)
            Barras(historico)
        }
    }
}

private fun agoraMs(): Long = System.nanoTime() / 1_000_000

@Composable
private fun Numero(rotulo: String, valor: String) {
    val c = LocalCores.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(rotulo.uppercase(), style = Tipo.cota, fontSize = spAte(14f, 1.3f), color = c.apoio)
        Text(zeroLimpo(valor), style = Tipo.numeroGrande, fontSize = spAte(44f, 1.2f), lineHeight = spAte(50f, 1.2f), color = c.texto, maxLines = 1)
    }
}

/** Os dois acordes do par, grandes, lado a lado (empilhados se não couberem) com a seta de troca no meio. */
@Composable
private fun DoisDesenhos(par: app.orfeu.learn.Par, instIdx: Int, cordas: List<Int>) {
    val c = LocalCores.current
    val fa = remember(par, instIdx, cordas) { Quiz.desenho(par.a, instIdx, cordas) }
    val fb = remember(par, instIdx, cordas) { Quiz.desenho(par.b, instIdx, cordas) }
    val base = if (letraGrande()) 1.4f else 1f
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val escala = (((maxWidth - 40.dp) / 2) / (96.dp * base)).coerceIn(0.9f, 1.6f)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Diagrama(par.a, fa, cordas.size, escala = escala)
            Icon(Icones.Trocar, contentDescription = null, tint = c.apoio, modifier = Modifier.padding(horizontal = 4.dp).size(28.dp))
            Diagrama(par.b, fb, cordas.size, escala = escala)
        }
    }
}

/** O botão grande "Troquei!": metade de baixo da tela, fácil de acertar sem olhar. */
@Composable
private fun BotaoTroquei(aoTocar: () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(RAIO_BOTAO)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 140.dp).toqueVivo().clip(forma).background(c.bronze)
            .clickable(role = Role.Button, onClickLabel = "Contar uma troca", onClick = aoTocar),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(12.dp)) {
            Text("Troquei!", style = Tipo.titulo28, fontSize = spAte(36f, 1.3f), lineHeight = spAte(42f, 1.3f), color = c.sobreBronze, textAlign = TextAlign.Center)
            Text("toque a cada troca", style = Tipo.apoio, color = c.sobreBronze, textAlign = TextAlign.Center)
        }
    }
}

/** Os últimos resultados em barras (o mais novo à direita), com o número em cima de cada uma. */
@Composable
private fun Barras(valores: List<Int>) {
    val c = LocalCores.current
    val maior = (valores.maxOrNull() ?: 1).coerceAtLeast(1)
    Row(
        Modifier.fillMaxWidth().height(120.dp).clearAndSetSemantics {
            contentDescription = "Últimos resultados: " + valores.joinToString(", ") + ". O último foi ${valores.last()}."
        },
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom,
    ) {
        valores.forEachIndexed { i, v ->
            val ultimo = i == valores.lastIndex
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(zeroLimpo("$v"), style = Tipo.numero, fontSize = spAte(17f, 1.2f), lineHeight = spAte(20f, 1.2f), color = if (ultimo) c.texto else c.apoio, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Box(
                    Modifier.fillMaxWidth().height((80f * v / maior).coerceAtLeast(4f).dp)
                        .background(if (ultimo) c.bronze else c.sup2).border(1.dp, if (ultimo) c.bronze else c.filete),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Conhecer acordes: cartões e jogo "qual é?"
// ---------------------------------------------------------------------------------------------

@Composable
private fun ConhecerTela(ajustes: Ajustes, voltar: () -> Unit, inicio: () -> Unit) {
    val instIdx = ajustes.instrumentoAcordes
    val afIdx = ajustes.afinacaoIndiceDosAcordes
    val cordas = ajustes.notasDosAcordes
    val lista = remember(instIdx, afIdx) { Quiz.acordes(instIdx, afIdx).filter { Quiz.desenho(it, instIdx, cordas) != null } }
    var modo by rememberSaveable { mutableIntStateOf(0) }
    val tocador = lembrarTocador()
    val voz = lembrarVoz()
    Folha("Conhecer acordes", ajustes.tituloDosAcordes, voltar, inicio) {
        Modos(listOf("Ver os acordes", "Jogo: qual é?"), modo) { modo = it; tocador.parar(); voz.calar() }
        // sem nenhum desenho (não acontece com as afinações de hoje): um aviso em vez de fechar o app
        if (lista.isEmpty()) Text("Faltam desenhos para este instrumento.", style = Tipo.corpo, color = LocalCores.current.apoio)
        else if (modo == 0) CartoesAcordes(lista, instIdx, cordas, tocador, voz) else JogoAcordes(lista, instIdx, cordas, tocador, voz)
    }
}

@Composable
private fun CartoesAcordes(lista: List<String>, instIdx: Int, cordas: List<Int>, tocador: Tocador, voz: Voz) {
    val c = LocalCores.current
    var i by rememberSaveable(lista) { mutableIntStateOf(0) }
    val a = lista.getOrElse(i) { lista.first() }
    val forma = remember(a, instIdx, cordas) { Quiz.desenho(a, instIdx, cordas) }
    val nome = Quiz.nomeFalado(a)
    Etiqueta {
        Text(nome, style = Tipo.titulo28, fontSize = spAte(28f, 1.3f), lineHeight = spAte(34f, 1.3f), color = c.texto)
        Text("NA CIFRA: $a", style = Tipo.cota, fontSize = spAte(15f, 1.3f), color = c.apoio)
        Spacer(Modifier.height(8.dp))
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val base = if (letraGrande()) 1.4f else 1f
            val escala = ((maxWidth - 24.dp) / (96.dp * base)).coerceIn(1f, 2f)
            Diagrama(a, forma, cordas.size, escala = escala, mostrarNome = false)
        }
        Spacer(Modifier.height(8.dp))
        BotoesLado(
            listOf("Ouvir", "Dizer o nome"),
            { BotaoOuro("Ouvir", it, icone = Icones.Nota, descricao = "Ouvir o acorde $nome") { forma?.let { f -> tocador.tocar(Som.acorde(Quiz.notasDoDesenho(f, cordas))) } } },
            { BotaoCartao("Dizer o nome", it, icone = Icones.Som, descricao = "Dizer o nome: $nome") { voz.falar(nome) } },
        )
    }
    Text(zeroLimpo("Acorde ${i + 1} de ${lista.size}"), style = Tipo.corpoForte, color = c.apoio, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    BotoesLado(
        listOf("Anterior", "Próximo"),
        { BotaoCartao("Anterior", it, habilitado = i > 0, icone = Icones.Voltar, descricao = "Acorde anterior") { i--; tocador.parar() } },
        { BotaoCartao("Próximo", it, habilitado = i < lista.lastIndex, icone = Icones.Seta, descricao = "Próximo acorde") { i++; tocador.parar() } },
    )
}

/**
 * Dois botões lado a lado, se os dois rótulos ([textos], com ícone) couberem inteiros em meia largura;
 * senão um embaixo do outro (nunca "Anteri-or" quebrado no meio da palavra).
 */
@Composable
private fun BotoesLado(textos: List<String>, a: @Composable (Modifier) -> Unit, b: @Composable (Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (cabeLado(textos, (maxWidth - 8.dp) / 2)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                a(Modifier.weight(1f))
                b(Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                a(Modifier.fillMaxWidth())
                b(Modifier.fillMaxWidth())
            }
        }
    }
}

/** Cada rótulo cabe numa linha num botão de [largura] (texto do botão, ícone de 22 dp crescendo com a letra e as margens)? */
@Composable
private fun cabeLado(textos: List<String>, largura: Dp): Boolean {
    val medidor = androidx.compose.ui.text.rememberTextMeasurer()
    val dens = LocalDensity.current
    val icone = 22.dp * dens.fontScale.coerceIn(1f, 1.6f)
    return remember(textos, largura, dens) {
        val livre = with(dens) { (largura - icone - 8.dp - 20.dp - 8.dp).toPx() }
        textos.all { medidor.measure(it, Tipo.botao, maxLines = 1, softWrap = false).size.width <= livre }
    }
}

@Composable
private fun JogoAcordes(lista: List<String>, instIdx: Int, cordas: List<Int>, tocador: Tocador, voz: Voz) {
    val c = LocalCores.current
    val rnd = remember { Random(System.nanoTime()) }
    fun nova(anterior: String?): Pergunta<String>? = Quiz.sortear(lista, anterior, rnd) { Quiz.desenho(it, instIdx, cordas) }
    var pergunta by remember(lista) { mutableStateOf(nova(null)) }
    var escolha by remember(lista) { mutableIntStateOf(-1) }
    var acertos by rememberSaveable { mutableIntStateOf(0) }
    var total by rememberSaveable { mutableIntStateOf(0) }
    val p = pergunta ?: run {
        Text("Faltam desenhos para este instrumento.", style = Tipo.corpo, color = c.apoio)
        return
    }
    val certo = Quiz.nomeFalado(p.resposta)
    Text("Qual destes é o $certo?", style = Tipo.tituloLinha.copy(fontSize = spAte(22f, 1.5f), lineHeight = spAte(28f, 1.5f)), color = c.texto)
    BotaoCartao("Ouvir a pergunta", Modifier.fillMaxWidth(), icone = Icones.Som) { voz.falar("Qual destes é o $certo?") }
    val base = if (letraGrande()) 1.4f else 1f
    p.opcoes.forEachIndexed { k, a ->
        val forma = remember(a, instIdx, cordas) { Quiz.desenho(a, instIdx, cordas) }
        val respondida = escolha >= 0
        val eCerta = k == p.certa
        val corBorda = when {
            respondida && eCerta -> c.verde
            respondida && k == escolha -> c.agudo
            else -> c.filete
        }
        val forma2 = RoundedCornerShape(RAIO_BOTAO)
        Column(
            Modifier.fillMaxWidth().toqueVivo().clip(forma2)
                .border(if (respondida && (eCerta || k == escolha)) 3.dp else BORDA, corBorda, forma2)
                .clickable(enabled = !respondida, role = Role.Button, onClickLabel = "Escolher a opção ${k + 1}") {
                    escolha = k
                    total++
                    if (k == p.certa) {
                        acertos++
                        voz.falar("Acertou!")
                    } else {
                        voz.falar("Não foi. Este é o ${Quiz.nomeFalado(a)}.")
                    }
                    forma?.let { f -> tocador.tocar(Som.acorde(Quiz.notasDoDesenho(f, cordas), passoMs = 90)) }
                }
                .semantics(mergeDescendants = true) {
                    contentDescription = if (respondida) "Opção ${k + 1}: ${Quiz.nomeFalado(a)}" + (if (eCerta) ", a certa" else "") else "Opção ${k + 1}"
                }
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("${k + 1}", style = Tipo.numero, color = c.apoio, modifier = Modifier.fillMaxWidth().clearAndSetSemantics { })
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val escala = ((maxWidth - 16.dp) / (96.dp * base)).coerceIn(0.9f, 1.5f)
                Diagrama(a, forma, cordas.size, escala = escala, mostrarNome = false, falado = "")
            }
            // depois de responder: o nome embaixo do desenho, com ✓ (a certa) ou ✗ (a escolhida errada)
            if (respondida && (eCerta || k == escolha)) {
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Icon(if (eCerta) Icones.Check else Icones.Xis, contentDescription = null, tint = corBorda, modifier = Modifier.size(tamanhoIcone(24.dp).coerceAtMost(32.dp)))
                    Spacer(Modifier.width(6.dp))
                    Text(if (eCerta) "Certo: ${Quiz.nomeFalado(a)}" else "Este é ${Quiz.nomeFalado(a)}", style = Tipo.corpoForte, color = c.texto)
                }
            }
        }
    }
    if (escolha >= 0) {
        Resposta(escolha == p.certa, if (escolha == p.certa) "Acertou!" else "Não foi dessa vez.")
        Placar(acertos, total)
        BotaoOuro("Próxima pergunta", Modifier.fillMaxWidth(), altura = 60.dp, icone = Icones.Seta) {
            tocador.parar()
            pergunta = nova(p.resposta)
            escolha = -1
        }
    } else {
        Placar(acertos, total)
    }
}

// ---------------------------------------------------------------------------------------------
// Ouvido: qual corda? subiu ou desceu?
// ---------------------------------------------------------------------------------------------

@Composable
private fun OuvidoTela(ajustes: Ajustes, voltar: () -> Unit, inicio: () -> Unit) {
    var modo by rememberSaveable { mutableIntStateOf(0) }
    val tocador = lembrarTocador()
    val voz = lembrarVoz()
    val inst = ajustes.instrumentoDosAcordes
    val af = ajustes.afinacaoDosAcordes
    Folha("Treinar o ouvido", inst.nome + if (inst.afinacoes.size > 1) " · ${af.nome}" else "", voltar, inicio) {
        Modos(listOf("Qual corda?", "Subiu ou desceu?"), modo) { modo = it; tocador.parar(); voz.calar() }
        if (modo == 0) QualCorda(ajustes, tocador, voz) else SubiuDesceu(ajustes, tocador, voz)
    }
}

@Composable
private fun QualCorda(ajustes: Ajustes, tocador: Tocador, voz: Voz) {
    val c = LocalCores.current
    val inst = ajustes.instrumentoDosAcordes
    val cordas = ajustes.afinacaoDosAcordes.cordas
    val rnd = remember { Random(System.nanoTime()) }
    var certa by rememberSaveable(cordas) { mutableIntStateOf(Quiz.sortearCorda(cordas.size, -1, rnd)) }
    var escolha by rememberSaveable(cordas) { mutableIntStateOf(-1) }
    var acertos by rememberSaveable { mutableIntStateOf(0) }
    var total by rememberSaveable { mutableIntStateOf(0) }
    // a voz da resposta anterior ("Não foi. Era a quinta corda...") não fala por cima da nota que é a pergunta
    fun tocar() { voz.calar(); tocador.tocar(Som.notas(cordas[certa].alvos)) }
    /** "a 1ª corda, Mi" / "o 5º par, Si" (resposta na tela e na voz). */
    fun frase(i: Int): String {
        val cd = cordas[i]
        return if (inst.emPares) "o ${cd.numero.replace('ª', 'º')} par, ${notaVisivel(cd.nome)}" else "a ${cd.numero} corda, ${notaVisivel(cd.nome)}"
    }
    fun nome(i: Int): String {
        val cd = cordas[i]
        return if (inst.emPares) "${cd.numero.replace('ª', 'º')} par · ${notaVisivel(cd.nome)}" else "${cd.numero} · ${notaVisivel(cd.nome)}"
    }
    Text("Toque para ouvir uma ${if (inst.emPares) "dupla de cordas" else "corda solta"}. Depois escolha qual é.", style = Tipo.corpo, color = c.apoio)
    BotaoOuro("Ouvir a nota", Modifier.fillMaxWidth(), altura = 64.dp, fonte = 21, icone = Icones.Som) { tocar() }
    Cota(if (inst.emPares) "Qual par?" else "Qual corda?")
    // duas colunas; os pares da viola ("5º par · Si") com a letra grande vão numa coluna só (não quebram)
    val colunas = if (inst.emPares && LocalDensity.current.fontScale >= 1.25f) 1 else 2
    cordas.indices.toList().chunked(colunas).forEach { linha ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            linha.forEach { i ->
                val respondida = escolha >= 0
                val certaAqui = Quiz.mesmaCorda(i, certa, cordas)
                BotaoResposta(
                    nome(i), Modifier.weight(1f),
                    marca = when {
                        respondida && certaAqui -> true
                        respondida && i == escolha -> false
                        else -> null
                    },
                    habilitado = !respondida,
                ) {
                    escolha = i
                    total++
                    val ok = Quiz.mesmaCorda(i, certa, cordas)
                    if (ok) acertos++
                    voz.falar(if (ok) "Acertou!" else "Não foi. Era " + (if (inst.emPares) app.orfeu.tuner.cordaFalada(cordas[certa], true) else "a ${app.orfeu.tuner.ordinal(cordas[certa].numero)} corda, ${app.orfeu.tuner.notaFalada(cordas[certa].nome)}") + ".")
                }
            }
            if (linha.size < colunas) Spacer(Modifier.weight(1f))
        }
    }
    if (escolha >= 0) {
        val ok = Quiz.mesmaCorda(escolha, certa, cordas)
        Resposta(ok, if (ok) "Acertou!" else "Era ${frase(certa)}.")
        Placar(acertos, total)
        BotaoOuro("Outra nota", Modifier.fillMaxWidth(), altura = 60.dp, icone = Icones.Seta) {
            certa = Quiz.sortearCorda(cordas.size, certa, rnd)
            escolha = -1
            tocar()
        }
    } else {
        Placar(acertos, total)
    }
}

@Composable
private fun SubiuDesceu(ajustes: Ajustes, tocador: Tocador, voz: Voz) {
    val c = LocalCores.current
    val midis = ajustes.afinacaoDosAcordes.cordas.map { it.midi }
    val rnd = remember { Random(System.nanoTime()) }
    val grave = midis.min()
    val agudo = midis.max() + 5
    // o primeiro sorteio sai junto com o estado (antes era escrito no meio da composição)
    val inicial = remember { Quiz.sortearSubida(grave, agudo, rnd) }
    var primeira by rememberSaveable { mutableIntStateOf(inicial.first) }
    var segunda by rememberSaveable { mutableIntStateOf(inicial.second) }
    var escolha by rememberSaveable { mutableIntStateOf(-1) }
    var acertos by rememberSaveable { mutableIntStateOf(0) }
    var total by rememberSaveable { mutableIntStateOf(0) }
    val subiu = segunda > primeira
    Text("Ouça duas notas. A segunda ficou mais fina (subiu) ou mais grossa (desceu)?", style = Tipo.corpo, color = c.apoio)
    BotaoOuro("Ouvir as duas notas", Modifier.fillMaxWidth(), altura = 64.dp, fonte = 21, icone = Icones.Som) { voz.calar(); tocador.tocar(Som.duasNotas(primeira, segunda)) }
    @Composable
    fun Opcao(k: Int, mod: Modifier) {
        val sobe = k == 0
        val respondida = escolha >= 0
        BotaoResposta(
            if (sobe) "Subiu" else "Desceu", mod, icone = if (sobe) Icones.Aperte else Icones.Afrouxe, alto = true,
            marca = when {
                respondida && sobe == subiu -> true
                respondida && k == escolha -> false
                else -> null
            },
            habilitado = !respondida,
        ) {
            escolha = k
            total++
            if (sobe == subiu) acertos++
            voz.falar(if (sobe == subiu) "Acertou!" else if (subiu) "Não foi. Subiu." else "Não foi. Desceu.")
        }
    }
    BotoesLado(listOf("Subiu", "Desceu"), { Opcao(0, it) }, { Opcao(1, it) })
    if (escolha >= 0) {
        val ok = (escolha == 0) == subiu
        Resposta(ok, if (ok) "Acertou!" else if (subiu) "Não foi: subiu." else "Não foi: desceu.")
        Placar(acertos, total)
        BotaoOuro("Outra vez", Modifier.fillMaxWidth(), altura = 60.dp, icone = Icones.Seta) {
            val (a, b) = Quiz.sortearSubida(grave, agudo, rnd)
            primeira = a
            segunda = b
            escolha = -1
            voz.calar()
            tocador.tocar(Som.duasNotas(a, b))
        }
    } else {
        Placar(acertos, total)
    }
}

/**
 * Botão de resposta: contorno de filete; depois de responder, a certa ganha ✓ e contorno verde grosso e
 * a escolhida errada ganha ✗ e contorno vermelhão (ícone e palavra, nunca só a cor).
 */
@Composable
private fun BotaoResposta(
    texto: String,
    modifier: Modifier = Modifier,
    icone: androidx.compose.ui.graphics.vector.ImageVector? = null,
    alto: Boolean = false,
    marca: Boolean? = null,
    habilitado: Boolean = true,
    onClick: () -> Unit,
) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(RAIO_BOTAO)
    val cor = when (marca) { true -> c.verde; false -> c.agudo; null -> c.filete }
    Row(
        modifier.heightIn(min = if (alto) 72.dp else 56.dp).toqueVivo().clip(forma)
            .border(if (marca != null) 3.dp else BORDA, cor, forma)
            .clickable(enabled = habilitado, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = texto.replace(" · ", ", ") + when (marca) { true -> ", certo"; false -> ", errado"; null -> "" }
            }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        val ic = when (marca) { true -> Icones.Check; false -> Icones.Xis; null -> icone }
        if (ic != null) {
            Icon(ic, contentDescription = null, tint = if (marca != null) cor else c.texto, modifier = Modifier.size(tamanhoIcone(24.dp).coerceAtMost(32.dp)))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            texto, style = Tipo.botao, fontSize = spAte(19f, 1.3f), lineHeight = spAte(23f, 1.3f), color = c.texto,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.clearAndSetSemantics { },
        )
    }
}
