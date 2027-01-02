package app.orfeu.ui.screens

import androidx.compose.ui.layout.onSizeChanged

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
import androidx.compose.runtime.SideEffect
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
import app.orfeu.learn.Acelerar
import app.orfeu.learn.Andamento
import app.orfeu.learn.Golpe
import app.orfeu.learn.Guardado
import app.orfeu.learn.GuardadoMemoria
import app.orfeu.learn.Laco
import app.orfeu.learn.Levada
import app.orfeu.learn.Levadas
import app.orfeu.learn.Licao
import app.orfeu.learn.Licoes
import app.orfeu.learn.Pergunta
import app.orfeu.learn.Progresso
import app.orfeu.learn.Quiz
import app.orfeu.learn.Recordes
import app.orfeu.learn.Sequencia
import app.orfeu.learn.Sequencias
import app.orfeu.learn.Som
import app.orfeu.learn.Sugestao
import app.orfeu.learn.Tocador
import app.orfeu.learn.Trocas
import app.orfeu.learn.Voz
import app.orfeu.tuner.notaVisivel
import app.orfeu.ui.components.Ajustador
import app.orfeu.ui.components.AlturaDoMaior
import app.orfeu.ui.components.PecaTexto
import app.orfeu.ui.components.ReservaDeTexto
import app.orfeu.ui.components.TextoEstavel
import app.orfeu.ui.components.numerosFixos
import app.orfeu.ui.components.estiloCota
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.random.Random

// =============================================================================================
// Aba "Aprender": exercícios curtos (batidas, trocar acordes, conhecer acordes, ouvido).
// A lógica fica em app.orfeu.learn (testada); aqui só as telas.
// =============================================================================================

/** Os exercícios, pela rota "exercicio?q=<id>" (com detalhe: "batidas:marcha", "trocas:2"). */
object Exercicios {
    const val BATIDAS = Licoes.BATIDAS
    const val TROCAS = Licoes.TROCAS
    const val ACORDES = Licoes.ACORDES
    const val TOCAR = Licoes.TOCAR
    const val OUVIDO = Licoes.OUVIDO
    const val SEQUENCIA = Licoes.SEQUENCIA
}

/**
 * A aba: a lição de hoje em cima (por onde começar, num toque), o instrumento (o mesmo dos desenhos da cifra)
 * e o passo a passo, do primeiro exercício para quem começa até o último, com "Feito hoje" no que já treinou.
 */
@Composable
fun AprenderTela(ajustes: Ajustes, mudar: ((Ajustes) -> Ajustes) -> Unit, abrir: (String) -> Unit) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val instIdx = ajustes.instrumentoAcordes
    val inst = ajustes.instrumentoDosAcordes
    val af = ajustes.afinacaoDosAcordes
    val guardado = remember(ctx) { guardadoDe(ctx) }
    val prog = remember(guardado) { Progresso(guardado) }
    val dia = hoje()
    val licao = Sugestao.licao(prog, Recordes(guardado), dia, instIdx, ajustes.afinacaoIndiceDosAcordes, ajustes.notasDosAcordes)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = MARGEM, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Titulo("Aprender")
        Text("Exercícios curtos para treinar um pouco todo dia.", style = Tipo.corpo, color = c.apoio)
        LicaoDoDia(licao, primeiraVez = prog.dias().isEmpty(), feitos = prog.feitosHoje(dia), seguidos = prog.diasSeguidos(dia)) { l ->
            abrir(Licoes.rota(l.exercicio, l.detalhe))
        }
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
        Cota("Passo a passo")
        Column {
            Licoes.CAMINHO.forEachIndexed { n, ex ->
                val feito = prog.feitoHoje(ex, dia)
                val sub = (if (feito) "✓ Feito hoje · " else "${n + 1}º passo · ") + when (ex) {
                    Licoes.ACORDES -> "Ver, ouvir e um jogo de adivinhar"
                    Licoes.TOCAR -> "O Orfeu pede, você toca e ele ouve se está certo"
                    Licoes.TROCAS -> "Um minuto trocando entre dois acordes"
                    Licoes.BATIDAS -> "Metrônomo e levadas para o ritmo"
                    Licoes.SEQUENCIA -> "Acordes um atrás do outro, como numa música"
                    else -> "Qual corda? Subiu ou desceu?"
                }
                val (icone, curto) = when (ex) {
                    Licoes.ACORDES -> Icones.Acorde to "Acordes"
                    Licoes.TOCAR -> Icones.Microfone to "Tocar"
                    Licoes.TROCAS -> Icones.Trocar to "Trocar"
                    Licoes.BATIDAS -> Icones.Metronomo to "Batidas"
                    Licoes.SEQUENCIA -> Icones.Sequencia to "Sequência"
                    else -> Icones.Ouvido to "Ouvido"
                }
                LinhaFerramenta(icone, Licoes.nome(ex), sub, tituloCurto = curto) { abrir(ex) }
            }
        }
    }
}

/**
 * "Comece por aqui" / "Lição de hoje": o que fazer agora, por quê (uma frase) e o botão grande que já abre o
 * exercício no ponto certo (o par, a levada, a sequência). Embaixo, o progresso do dia e os dias seguidos.
 */
@Composable
private fun LicaoDoDia(licao: Licao?, primeiraVez: Boolean, feitos: Int, seguidos: Int, abrir: (Licao) -> Unit) {
    val c = LocalCores.current
    Etiqueta {
        Cota(if (primeiraVez) "Comece por aqui" else "Lição de hoje", comFilete = false)
        Spacer(Modifier.height(6.dp))
        if (licao == null) {
            Text("Treino de hoje completo!", style = Tipo.tituloLinha.copy(fontSize = spAte(22f, 1.3f), lineHeight = spAte(28f, 1.3f)), color = c.texto)
            Text("Volte amanhã para não perder o ritmo. Se quiser tocar mais, escolha um passo aqui embaixo.", style = corpoAte(), color = c.apoio)
        } else {
            Text(licao.titulo, style = Tipo.tituloLinha.copy(fontSize = spAte(22f, 1.3f), lineHeight = spAte(28f, 1.3f)), color = c.texto)
            Text(licao.texto, style = corpoAte(), color = c.texto)
            Spacer(Modifier.height(10.dp))
            BotaoOuro("Começar", Modifier.fillMaxWidth(), altura = 60.dp, icone = Icones.Tocar, descricao = "Começar: ${licao.titulo}") { abrir(licao) }
        }
        val linha = listOfNotNull(
            if (feitos > 0) "Hoje: $feitos de ${Licoes.CAMINHO.size} passos" else null,
            if (seguidos >= 2) "$seguidos dias seguidos" else null,
        )
        if (linha.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(zeroLimpo(linha.joinToString(" · ")), style = corpoAte(forte = true), color = c.apoio)
        }
    }
}

/** Um exercício em tela cheia ("← Voltar" e "Início" em cima). [qual] pode trazer um detalhe: "batidas:marcha". */
@Composable
fun ExercicioTela(qual: String, ajustes: Ajustes, voltar: () -> Unit, inicio: () -> Unit) {
    val (ex, detalhe) = Licoes.ler(qual)
    when (ex) {
        Exercicios.TROCAS -> TrocasTela(ajustes, detalhe, voltar, inicio)
        Exercicios.ACORDES -> ConhecerTela(ajustes, voltar, inicio)
        Exercicios.TOCAR -> TocarAcordeTela(ajustes, voltar, inicio)
        Exercicios.OUVIDO -> OuvidoTela(ajustes, voltar, inicio)
        Exercicios.SEQUENCIA -> SequenciaTela(ajustes, detalhe, voltar, inicio)
        else -> BatidasTela(ajustes, detalhe, voltar, inicio)
    }
}

/** Texto corrido das partes novas: cresce com a letra do Android até 140% (com o dobro, a etiqueta virava uma coluna de palavras). */
@Composable
private fun corpoAte(forte: Boolean = false) =
    (if (forte) Tipo.corpoForte else Tipo.corpo).copy(fontSize = spAte(19f, 1.4f), lineHeight = spAte(26f, 1.4f))

/** O dia de hoje (para o progresso); sem relógio, o dia 0. */
private fun hoje(): Long = try { LocalDate.now().toEpochDay() } catch (e: Exception) { 0L }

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

/** O laço de compassos (batidas, sequência): para ao sair da tela e ao ir para o fundo, como o [lembrarTocador]. */
@Composable
private fun lembrarLaco(aoParar: () -> Unit = {}): Laco {
    val l = remember { Laco() }
    val ciclo = LocalLifecycleOwner.current
    DisposableEffect(ciclo) {
        val obs = LifecycleEventObserver { _, ev ->
            if (ev == Lifecycle.Event.ON_STOP) {
                l.parar()
                aoParar()
            }
        }
        ciclo.lifecycle.addObserver(obs)
        onDispose {
            ciclo.lifecycle.removeObserver(obs)
            l.parar()
        }
    }
    return l
}

/**
 * O que a thread do som lê a cada compasso (andamento, com ou sem as cordas...). A tela escreve depois de cada
 * composição; a mudança entra no compasso seguinte, sem parar o som.
 */
private class ConfigLaco {
    @Volatile var bpm = Andamento.PADRAO
    @Volatile var comCordas = true
    @Volatile var acelerar = false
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
private fun BatidasTela(ajustes: Ajustes, detalhe: String, voltar: () -> Unit, inicio: () -> Unit) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val inicial = Levadas.porId(detalhe)
    var bpm by rememberSaveable { mutableIntStateOf(inicial?.andamento ?: Andamento.PADRAO) }
    var levadaId by rememberSaveable { mutableStateOf(inicial?.id) }
    var tocando by remember { mutableStateOf(false) }
    var comCordas by rememberSaveable { mutableStateOf(true) }
    var comVoz by rememberSaveable { mutableStateOf(false) }
    var acelerar by rememberSaveable { mutableStateOf(false) }
    var fatia by remember { mutableIntStateOf(-1) }
    // o tempo que soa (0, 1, 2...) e se é o compasso de entrada (só o clique, para a pessoa se preparar)
    var tempoAtual by remember { mutableIntStateOf(-1) }
    var entrada by remember { mutableStateOf(false) }
    // o andamento que está soando (com "acelerar", sobe aos poucos)
    var bpmOuvido by remember { mutableIntStateOf(0) }
    var recordeNovo by remember { mutableStateOf(false) }
    val levada = Levadas.porId(levadaId)
    val prog = remember(ctx) { Progresso(guardadoDe(ctx)) }
    var melhor by remember(levadaId) { mutableIntStateOf(levadaId?.let { prog.melhorAndamento(it) } ?: 0) }
    val laco = lembrarLaco { tocando = false }
    val voz = lembrarVoz()
    val anima = animacoesLigadas()
    val tempos = levada?.tempos ?: 4
    val subdiv = levada?.subdiv ?: 1
    // o acorde das batidas: o tom mais comum do instrumento (Sol no violão, o das cordas soltas na viola, Ré no cavaco)
    val notas = remember(ajustes.instrumentoAcordes, ajustes.afinacaoIndiceDosAcordes) {
        val cordas = ajustes.notasDosAcordes
        val a = Quiz.tonica(ajustes.instrumentoAcordes, ajustes.afinacaoIndiceDosAcordes)
        Quiz.desenho(a, ajustes.instrumentoAcordes, cordas)?.let { Quiz.notasDoDesenho(it, cordas) } ?: cordas
    }
    val cfg = remember { ConfigLaco() }
    SideEffect {
        cfg.bpm = bpm
        cfg.comCordas = comCordas
        cfg.acelerar = acelerar
    }
    if (tocando) ManterTelaAcesa()
    LaunchedEffect(tocando, levadaId) {
        if (!tocando) {
            laco.parar()
            fatia = -1
            tempoAtual = -1
            entrada = false
            return@LaunchedEffect
        }
        recordeNovo = false
        // com levada, um compasso só de clique antes ("1, 2, 3, 4"), como o professor conta antes de começar
        val entradas = if (levada != null) 1 else 0
        val inicioBpm = cfg.bpm
        val ok = laco.tocar { k ->
            val kk = k - entradas
            val b = if (cfg.acelerar) Acelerar.bpm(inicioBpm, kk) else cfg.bpm
            if (kk < 0) Som.compasso(null, b, notas, comClique = true, comGolpes = false, tempos = tempos) to b
            else Som.compasso(levada, b, notas, comClique = true, comGolpes = cfg.comCordas, tempos = tempos) to b
        }
        if (!ok) {
            tocando = false
            return@LaunchedEffect
        }
        var ultimoK = -1
        var ultimoTempo = -1
        var compassos = 0
        var noMesmo = 0
        var bpmContado = -1
        try {
            while (isActive) {
                withFrameNanos { }
                if (!laco.tocando) {
                    tocando = false
                    break
                }
                val p = laco.ponto ?: continue
                val ent = p.compasso < entradas
                val sub = if (ent) 1 else subdiv
                val f = (p.amostra / Andamento.amostrasPorFatia(p.bpm, sub, Som.TAXA)).coerceIn(0, tempos * sub - 1)
                if (p.compasso != ultimoK) {
                    ultimoK = p.compasso
                    entrada = ent
                    bpmOuvido = p.bpm
                    if (!ent) {
                        compassos++
                        if (p.bpm == bpmContado) noMesmo++ else { bpmContado = p.bpm; noMesmo = 1 }
                        // vale como treino depois de alguns compassos; o andamento vale se ficou firme nele
                        if (compassos == Progresso.COMPASSOS_PARA_VALER) prog.marcar(Licoes.BATIDAS, hoje())
                        if (levada != null && noMesmo == Progresso.COMPASSOS_PARA_VALER && prog.registrarAndamento(levada.id, p.bpm)) {
                            melhor = p.bpm
                            recordeNovo = true
                        }
                    }
                }
                fatia = if (ent) -1 else f
                val t = f / sub
                if (t != ultimoTempo) {
                    ultimoTempo = t
                    tempoAtual = t
                    if (comVoz && p.bpm <= Andamento.MAX_VOZ) voz.falar(Andamento.NUMEROS.getOrElse(t) { "" })
                }
            }
        } finally {
            laco.parar()
            // a contagem em voz alta não fala mais um número depois do Parar
            voz.calar()
        }
    }
    Folha("Batidas", "Toque junto com o clique, sem pressa: o ritmo firme vale mais que a velocidade.", voltar, inicio) {
        Ajustador(
            "Andamento", "$bpm", descricao = "Andamento: $bpm batidas por minuto, ${nomeAndamento(bpm)}",
            menos = "Mais devagar", mais = "Mais rápido", podeMenos = bpm > Andamento.MIN, podeMais = bpm < Andamento.MAX, largo = true,
            aoMenos = { bpm = Andamento.andar(bpm, -1) }, aoMais = { bpm = Andamento.andar(bpm, 1) },
        )
        // Esta linha troca sozinha enquanto toca ("agora 85 por minuto · meta 100"): reserva a altura da maior frase
        // possível e usa algarismos de largura fixa (antes empurrava a contagem e o botão quando quebrava a linha).
        val meta = Acelerar.meta(bpm)
        TextoEstavel(
            if (tocando && acelerar && bpmOuvido > 0) "agora $bpmOuvido por minuto · meta $meta" else "batidas por minuto · ${nomeAndamento(bpm)}",
            possiveis = listOf("devagar", "médio", "rápido").map { "batidas por minuto · $it" } + "agora ${"8".repeat("$meta".length)} por minuto · meta $meta",
            style = Tipo.apoio.numerosFixos(), color = c.apoio, textAlign = TextAlign.Center, esmaecer = false, alinhar = Alignment.TopCenter,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
        )
        Contagem(tempos, tempoAtual, anima)
        // Com levada, o compasso de entrada ("Prepare-se") aparece e some sozinho: a linha fica sempre no lugar,
        // com a altura da maior frase (antes empurrava o desenho da levada e o botão Parar a cada começo).
        if (levada != null) {
            val aviso = when {
                tocando && entrada -> "Prepare-se: comece no próximo 1."
                !tocando -> "O app conta um compasso antes de começar."
                else -> ""
            }
            TextoEstavel(
                aviso, possiveis = listOf("Prepare-se: comece no próximo 1.", "O app conta um compasso antes de começar."),
                style = corpoAte(forte = true), color = if (tocando) c.bronze else c.apoio, textAlign = TextAlign.Center, alinhar = Alignment.TopCenter,
                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (levada != null) DesenhoLevada(levada, fatia, melhor)
        BotaoOuro(
            if (tocando) "Parar" else "Começar", Modifier.fillMaxWidth(), altura = 64.dp, fonte = 21,
            icone = if (tocando) Icones.Pausar else Icones.Tocar,
        ) { tocando = !tocando }
        if (recordeNovo) Resposta(true, "Seu melhor nesta levada: $melhor por minuto!")
        Spacer(Modifier.height(2.dp))
        Cota("Escolha a levada")
        Column(Modifier.selectableGroup()) {
            OpcaoLevada("Só o clique", "Metrônomo: um clique por tempo.", levadaId == null) { levadaId = null }
            // sem as de instrumento desligado (o "Samba (cavaquinho)", por enquanto)
            Sugestao.levadasLigadas().forEach { l ->
                OpcaoLevada(l.nome, "${l.nomeNivel} · ${l.dica}", l.id == levadaId) {
                    levadaId = l.id
                    bpm = l.andamento
                }
            }
        }
        if (levada != null) LinhaInterruptor("Som das cordas", comCordas, "Ouvir a batida junto com o clique") { comCordas = it }
        LinhaInterruptor(
            "Acelerar aos poucos", acelerar,
            "Começa em $bpm e sobe ${Acelerar.PASSO} a cada ${Acelerar.CADA} compassos, até ${Acelerar.meta(bpm)}.",
        ) { acelerar = it }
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
 * A levada desenhada na etiqueta: um golpe por fatia, a contagem embaixo ("1 e 2 e", como o professor conta)
 * e um traste de bronze debaixo da fatia que está soando. Embaixo, a legenda só com os golpes que a levada usa,
 * o que ela treina e o melhor andamento da pessoa nela.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesenhoLevada(l: Levada, atual: Int, melhor: Int = 0) {
    val c = LocalCores.current
    Etiqueta(
        Modifier.semantics(mergeDescendants = true) {
            contentDescription = "Levada ${l.nome}, ${l.nomeNivel.lowercase()}. ${l.falado} ${l.treino}" +
                (if (melhor > 0) " Seu melhor: $melhor por minuto." else "")
        },
    ) {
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
                        // o número do tempo forte; o "e" do contratempo mais apagado (só cabe se a fatia tiver largura)
                        val conta = l.contagem(i).takeIf { inicioTempo || cada >= 22.dp }.orEmpty()
                        Text(
                            conta,
                            style = Tipo.cota, fontSize = spAte(if (inicioTempo) 15f else 13f, 1.2f), lineHeight = spAte(18f, 1.2f),
                            color = when {
                                aceso -> c.bronze
                                atual >= 0 && i / l.subdiv == atual / l.subdiv && inicioTempo -> c.texto
                                else -> c.apoio
                            },
                            fontWeight = if (inicioTempo) FontWeight.Bold else FontWeight.Normal, maxLines = 1,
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
        if (l.treino.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(l.treino, style = corpoAte(), color = c.texto, modifier = Modifier.clearAndSetSemantics { })
        }
        val onde = when (l.instrumento) {
            "viola" -> "Muito usada na viola caipira."
            "cavaco" -> "Feita para o cavaquinho."
            "violao" -> "Feita para o violão."
            else -> null
        }
        val linha = listOfNotNull(
            "Para começar: ${l.andamento} por minuto",
            if (melhor > 0) "seu melhor: $melhor" else null,
        ).joinToString(" · ")
        Spacer(Modifier.height(4.dp))
        // O "seu melhor" entra no meio do toque (recorde novo): a linha já reserva a altura com ele, e o botão
        // Parar embaixo não desce.
        val comMelhor = remember(l.andamento) { (l.andamento..Andamento.MAX).map { "Para começar: ${l.andamento} por minuto · seu melhor: $it" } }
        TextoEstavel(
            linha, possiveis = comMelhor,
            style = corpoAte(forte = true).numerosFixos(), color = c.apoio, modifier = Modifier.clearAndSetSemantics { },
        )
        if (onde != null && !l.treino.contains("viola")) Text(onde, style = Tipo.apoio, color = c.apoio, modifier = Modifier.clearAndSetSemantics { })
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
private fun TrocasTela(ajustes: Ajustes, detalhe: String, voltar: () -> Unit, inicio: () -> Unit) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val instIdx = ajustes.instrumentoAcordes
    val afIdx = ajustes.afinacaoIndiceDosAcordes
    val cordas = ajustes.notasDosAcordes
    val pares = remember(instIdx, afIdx) { Trocas.pares(instIdx, afIdx) }
    var fase by remember { mutableStateOf(FaseTroca.PRONTO) }
    var trocas by remember { mutableIntStateOf(0) }
    var inicioMs by remember { mutableStateOf(agoraMs()) }
    var restante by remember { mutableIntStateOf(Trocas.DURACAO_S) }
    var recorde by remember { mutableStateOf(false) }
    var versao by remember { mutableIntStateOf(0) }
    val recordes = remember(ctx) { Recordes(guardadoDe(ctx)) }
    val prog = remember(ctx) { Progresso(guardadoDe(ctx)) }
    // abre no par pedido pela lição; sem pedido, no primeiro par que ainda não chegou à meta
    var parIdx by rememberSaveable(instIdx, afIdx) {
        mutableIntStateOf(
            detalhe.toIntOrNull()?.coerceIn(0, pares.size - 1)
                ?: Trocas.parParaTreinar(pares) { recordes.melhor(Trocas.chave(instIdx, afIdx, it)) },
        )
    }
    val par = pares[parIdx.coerceIn(0, pares.size - 1)]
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
                if (trocas > 0) prog.marcar(Licoes.TROCAS, hoje())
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
        Text(
            "Troque de um acorde para o outro e toque as cordas. A cada troca, um toque no botão. Não precisa soar bonito: o importante é os dedos chegarem juntos.",
            style = Tipo.corpo, color = c.apoio,
        )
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
            Numero("Tempo", Trocas.relogio(restante), reservar = Trocas.relogio(Trocas.DURACAO_S))
            Numero("Trocas", "$trocas", reservar = "88")
        }
        // Quando o minuto acaba sozinho, "Troquei!" e "Parar" viram o resultado e "Mais uma vez": o bloco guarda a
        // altura que tinha enquanto corria, e "Seu progresso" embaixo não sobe de repente.
        val dens = LocalDensity.current
        var alturaCorrendo by remember { mutableIntStateOf(0) }
        Column(
            Modifier.fillMaxWidth()
                .heightIn(min = if (fase == FaseTroca.FIM) with(dens) { alturaCorrendo.toDp() } else 0.dp)
                .onSizeChanged { if (fase == FaseTroca.CORRENDO) alturaCorrendo = it.height },
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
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
                // chegou à meta: o próximo par fica a um toque
                if (melhor >= Trocas.META && parIdx < pares.lastIndex) {
                    val prox = pares[parIdx + 1]
                    BotaoCartao("Próximo par: ${prox.nome}", Modifier.fillMaxWidth(), icone = Icones.Seta, descricao = "Próximo par: ${Quiz.listaFalada(listOf(prox.a, prox.b))}") {
                        parIdx++
                        fase = FaseTroca.PRONTO
                        restante = Trocas.DURACAO_S
                        trocas = 0
                    }
                }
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
        Text(Trocas.frase(melhor), style = corpoAte(), color = if (melhor >= Trocas.META) c.texto else c.apoio)
    }
}

private fun agoraMs(): Long = System.nanoTime() / 1_000_000

@Composable
private fun Numero(rotulo: String, valor: String, reservar: String = valor) {
    val c = LocalCores.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(rotulo.uppercase(), style = Tipo.cota, fontSize = spAte(14f, 1.3f), color = c.apoio)
        // a largura do maior número (9 → 10 trocas): a coluna não cresce e os dois números não andam de lado
        TextoEstavel(
            valor, listOf(reservar), style = Tipo.numeroGrande.copy(fontSize = spAte(44f, 1.2f), lineHeight = spAte(50f, 1.2f)),
            color = c.texto, maxLinhas = 1, esmaecer = false, reservarLargura = true, alinhar = Alignment.TopCenter,
        )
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
    // do mais fácil para o mais difícil (menos dedos primeiro, pestana por último), só desenhos perto da cabeça do braço
    val lista = remember(instIdx, afIdx, cordas) { Quiz.paraConhecer(instIdx, afIdx, cordas) }
    var modo by rememberSaveable { mutableIntStateOf(0) }
    val tocador = lembrarTocador()
    val voz = lembrarVoz()
    val ctx = LocalContext.current
    val prog = remember(ctx) { Progresso(guardadoDe(ctx)) }
    val chave = Sugestao.chave(instIdx, afIdx)
    Folha("Conhecer acordes", ajustes.tituloDosAcordes, voltar, inicio) {
        Text("Comece pelos fáceis. Toque corda por corda: todas devem soar limpas.", style = Tipo.corpo, color = LocalCores.current.apoio)
        Modos(listOf("Ver os acordes", "Jogo: qual é?"), modo) { modo = it; tocador.parar(); voz.calar() }
        // sem nenhum desenho (não acontece com as afinações de hoje): um aviso em vez de fechar o app
        if (lista.isEmpty()) Text("Faltam desenhos para este instrumento.", style = Tipo.corpo, color = LocalCores.current.apoio)
        else if (modo == 0) CartoesAcordes(lista, instIdx, cordas, tocador, voz, prog, chave)
        else JogoAcordes(lista.take(maxOf(JOGO_MINIMO, prog.vistos(chave))), lista.size, instIdx, cordas, tocador, voz, prog)
    }
}

/** O jogo pergunta só os acordes que a pessoa já viu (no mínimo estes, para ter o que sortear). */
private const val JOGO_MINIMO = 4

@Composable
private fun CartoesAcordes(lista: List<String>, instIdx: Int, cordas: List<Int>, tocador: Tocador, voz: Voz, prog: Progresso, chave: String) {
    val c = LocalCores.current
    // abre no primeiro acorde que a pessoa ainda não viu (na primeira vez, no mais fácil)
    var i by rememberSaveable(lista) { mutableIntStateOf(prog.vistos(chave).coerceIn(0, lista.size - 1)) }
    val a = lista.getOrElse(i) { lista.first() }
    val forma = remember(a, instIdx, cordas) { Quiz.desenho(a, instIdx, cordas) }
    val nome = Quiz.nomeFalado(a)
    val dif = remember(forma) { forma?.let { Quiz.dificuldade(it) } }
    LaunchedEffect(i) { prog.verAcorde(chave, i + 1) }
    // Nome, dificuldade e pestana mudam de tamanho de um acorde para outro ("Dó" / "Lá menor com sétima"): o
    // cartão reserva a altura do maior da lista, e o "Próximo" não sai de baixo do dedo a cada toque.
    val estNome = Tipo.titulo28.copy(fontSize = spAte(28f, 1.3f), lineHeight = spAte(34f, 1.3f))
    val estCifra = Tipo.cota.copy(fontSize = spAte(15f, 1.3f))
    val estDif = corpoAte(forte = true)
    val textoPestana = "Pestana: o indicador deitado prende várias cordas de uma vez."
    val difs = remember(lista, instIdx, cordas) { lista.map { ac -> Quiz.desenho(ac, instIdx, cordas)?.let { Quiz.dificuldade(it) } } }
    Etiqueta {
        TextoEstavel(nome, lista.map { Quiz.nomeFalado(it) }, style = estNome, color = c.texto)
        TextoEstavel("NA CIFRA: $a", lista.map { "NA CIFRA: $it" }, style = estCifra, color = c.apoio, esmaecer = false)
        ReservaDeTexto(difs.map { d -> listOfNotNull(d?.let { PecaTexto(it.texto, estDif) }, if (d?.pestana == true) PecaTexto(textoPestana, Tipo.apoio) else null) }) {
            if (dif != null) Column {
                Text(zeroLimpo(dif.texto), style = estDif, color = c.texto)
                if (dif.pestana) Text(textoPestana, style = Tipo.apoio, color = c.apoio)
            }
        }
        Spacer(Modifier.height(8.dp))
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val base = if (letraGrande()) 1.4f else 1f
            val escala = ((maxWidth - 24.dp) / (96.dp * base)).coerceIn(1f, 2f)
            Diagrama(a, forma, cordas.size, escala = escala, mostrarNome = false)
        }
        Spacer(Modifier.height(8.dp))
        BotoesLado(
            listOf("Ouvir", "Dizer o nome"),
            {
                BotaoOuro("Ouvir", it, icone = Icones.Nota, descricao = "Ouvir o acorde $nome") {
                    voz.calar()
                    forma?.let { f -> tocador.tocar(Som.acorde(Quiz.notasDoDesenho(f, cordas))) }
                    prog.marcar(Licoes.ACORDES, hoje())
                }
            },
            { BotaoCartao("Dizer o nome", it, icone = Icones.Som, descricao = "Dizer o nome: $nome") { tocador.parar(); voz.falar(nome) } },
        )
    }
    // "Acorde 9 de 12" → "Acorde 10 de 12" quebrava a linha com a letra grande e o Próximo descia
    TextoEstavel(
        "Acorde ${i + 1} de ${lista.size}", listOf("Acorde ${"8".repeat("${lista.size}".length)} de ${lista.size}"),
        style = Tipo.corpoForte.numerosFixos().copy(textAlign = TextAlign.Center), color = c.apoio, esmaecer = false,
        alinhar = Alignment.TopCenter, modifier = Modifier.fillMaxWidth(),
    )
    BotoesLado(
        listOf("Anterior", "Próximo"),
        { BotaoCartao("Anterior", it, habilitado = i > 0, icone = Icones.Voltar, descricao = "Acorde anterior") { i--; tocador.parar(); voz.calar() } },
        { BotaoCartao("Próximo", it, habilitado = i < lista.lastIndex, icone = Icones.Seta, descricao = "Próximo acorde") { i++; tocador.parar(); voz.calar(); prog.marcar(Licoes.ACORDES, hoje()) } },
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
private fun JogoAcordes(lista: List<String>, todos: Int, instIdx: Int, cordas: List<Int>, tocador: Tocador, voz: Voz, prog: Progresso) {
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
    if (lista.size < todos) Text(zeroLimpo("As perguntas usam os ${lista.size} primeiros acordes. Veja mais em \"Ver os acordes\" e eles entram no jogo."), style = Tipo.apoio, color = c.apoio)
    // a pergunta com o nome mais comprido da lista reserva a altura (as opções não descem de uma pergunta para outra)
    TextoEstavel(
        "Qual destes é o $certo?", lista.map { "Qual destes é o ${Quiz.nomeFalado(it)}?" },
        style = Tipo.tituloLinha.copy(fontSize = spAte(22f, 1.5f), lineHeight = spAte(28f, 1.5f)), color = c.texto,
    )
    BotaoCartao("Ouvir a pergunta", Modifier.fillMaxWidth(), icone = Icones.Som) { voz.falar("Qual destes é o $certo?") }
    val base = if (letraGrande()) 1.4f else 1f
    val nomesResposta = remember(lista) { lista.flatMap { x -> listOf("Certo: ${Quiz.nomeFalado(x)}", "Este é ${Quiz.nomeFalado(x)}") }.map { listOf(PecaTexto(it, Tipo.corpoForte)) } }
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
                    if (total >= Progresso.RESPOSTAS_PARA_VALER) prog.marcar(Licoes.ACORDES, hoje())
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
            // depois de responder: o nome embaixo do desenho, com ✓ (a certa) ou ✗ (a escolhida errada). O lugar
            // já fica reservado antes (vazio): a opção tocada não cresce e as de baixo não descem.
            Spacer(Modifier.height(6.dp))
            val icone = tamanhoIcone(24.dp).coerceAtMost(32.dp)
            ReservaDeTexto(
                nomesResposta, Modifier.fillMaxWidth().heightIn(min = icone), descontar = icone + 6.dp, alinhar = Alignment.Center,
            ) {
                if (respondida && (eCerta || k == escolha)) {
                    Row(Modifier.clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(if (eCerta) Icones.Check else Icones.Xis, contentDescription = null, tint = corBorda, modifier = Modifier.size(icone))
                        Spacer(Modifier.width(6.dp))
                        Text(if (eCerta) "Certo: ${Quiz.nomeFalado(a)}" else "Este é ${Quiz.nomeFalado(a)}", style = Tipo.corpoForte, color = c.texto)
                    }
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
    val ctx = LocalContext.current
    val prog = remember(ctx) { Progresso(guardadoDe(ctx)) }
    var respostas by remember { mutableIntStateOf(0) }
    val contar = {
        respostas++
        if (respostas >= Progresso.RESPOSTAS_PARA_VALER) prog.marcar(Licoes.OUVIDO, hoje())
    }
    Folha("Treinar o ouvido", inst.nome + if (inst.afinacoes.size > 1) " · ${af.nome}" else "", voltar, inicio) {
        Text("Ouvir bem ajuda a afinar e a tocar junto com os outros.", style = Tipo.corpo, color = LocalCores.current.apoio)
        Modos(listOf("Qual corda?", "Subiu ou desceu?"), modo) { modo = it; tocador.parar(); voz.calar() }
        if (modo == 0) QualCorda(ajustes, tocador, voz, contar) else SubiuDesceu(ajustes, tocador, voz, contar)
    }
}

@Composable
private fun QualCorda(ajustes: Ajustes, tocador: Tocador, voz: Voz, contar: () -> Unit) {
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
                    contar()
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
private fun SubiuDesceu(ajustes: Ajustes, tocador: Tocador, voz: Voz, contar: () -> Unit) {
    val c = LocalCores.current
    val midis = ajustes.afinacaoDosAcordes.cordas.map { it.midi }
    val rnd = remember { Random(System.nanoTime()) }
    val grave = midis.min()
    val agudo = midis.max() + 5
    // começa fácil (notas longe uma da outra) e aproxima as notas a cada 5 acertos seguidos
    var nivel by rememberSaveable { mutableIntStateOf(0) }
    var seguidos by rememberSaveable { mutableIntStateOf(0) }
    var subiuNivel by remember { mutableStateOf(false) }
    // o primeiro sorteio sai junto com o estado (antes era escrito no meio da composição)
    val inicial = remember { Quiz.sortearSubida(grave, agudo, rnd, nivel) }
    var primeira by rememberSaveable { mutableIntStateOf(inicial.first) }
    var segunda by rememberSaveable { mutableIntStateOf(inicial.second) }
    var escolha by rememberSaveable { mutableIntStateOf(-1) }
    var acertos by rememberSaveable { mutableIntStateOf(0) }
    var total by rememberSaveable { mutableIntStateOf(0) }
    val subiu = segunda > primeira
    Text("Ouça duas notas. A segunda ficou mais fina (subiu) ou mais grossa (desceu)?", style = Tipo.corpo, color = c.apoio)
    // o nível sobe no meio do jogo: a linha tem a altura do nome de nível mais comprido (os botões não descem)
    TextoEstavel(
        "Nível ${nivel + 1} de ${Quiz.NIVEIS_OUVIDO}: ${Quiz.nomeNivelOuvido(nivel)}",
        (0 until Quiz.NIVEIS_OUVIDO).map { "Nível ${it + 1} de ${Quiz.NIVEIS_OUVIDO}: ${Quiz.nomeNivelOuvido(it)}" },
        style = corpoAte(forte = true), color = c.texto,
    )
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
            contar()
            subiuNivel = false
            if (sobe == subiu) {
                acertos++
                seguidos++
                if (seguidos >= Quiz.SEGUIDOS_PARA_SUBIR && nivel < Quiz.NIVEIS_OUVIDO - 1) {
                    nivel++
                    seguidos = 0
                    subiuNivel = true
                }
            } else {
                seguidos = 0
            }
            voz.falar(if (sobe == subiu) "Acertou!" else if (subiu) "Não foi. Subiu." else "Não foi. Desceu.")
        }
    }
    BotoesLado(listOf("Subiu", "Desceu"), { Opcao(0, it) }, { Opcao(1, it) })
    if (escolha >= 0) {
        val ok = (escolha == 0) == subiu
        Resposta(ok, if (ok) "Acertou!" else if (subiu) "Não foi: subiu." else "Não foi: desceu.")
        if (subiuNivel) Text("Muito bem! Agora com ${Quiz.nomeNivelOuvido(nivel)}.", style = Tipo.corpoForte, color = c.bronze)
        Placar(acertos, total)
        BotaoOuro("Outra vez", Modifier.fillMaxWidth(), altura = 60.dp, icone = Icones.Seta) {
            val (a, b) = Quiz.sortearSubida(grave, agudo, rnd, nivel)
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
        val ladoIcone = tamanhoIcone(24.dp).coerceAtMost(32.dp)
        if (ic != null) {
            Icon(ic, contentDescription = null, tint = if (marca != null) cor else c.texto, modifier = Modifier.size(ladoIcone))
            Spacer(Modifier.width(6.dp))
        }
        // Sem ícone ("Qual corda?"), o ✓/✗ entra ao responder e tira largura do texto: a altura já é a do texto
        // com o ícone (antes "6ª · Mi" quebrava em duas linhas na hora e as linhas de botões pulavam).
        val estilo = Tipo.botao.copy(fontSize = spAte(19f, 1.3f), lineHeight = spAte(23f, 1.3f), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        ReservaDeTexto(listOf(listOf(PecaTexto(texto, estilo))), descontar = if (ic == null) ladoIcone + 6.dp else 0.dp, alinhar = Alignment.Center) {
            Text(texto, style = estilo, color = c.texto, modifier = Modifier.clearAndSetSemantics { })
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Tocar uma sequência: os acordes um atrás do outro, com a levada, como numa música
// ---------------------------------------------------------------------------------------------

/** A voz só avisa o próximo acorde até este andamento (mais rápido, o nome chega atrasado). */
private const val MAX_VOZ_ACORDE = 110

@Composable
private fun SequenciaTela(ajustes: Ajustes, detalhe: String, voltar: () -> Unit, inicio: () -> Unit) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val instIdx = ajustes.instrumentoAcordes
    val afIdx = ajustes.afinacaoIndiceDosAcordes
    val cordas = ajustes.notasDosAcordes
    val seqs = remember(instIdx, afIdx) { Sequencias.de(instIdx, afIdx) }
    var seqId by rememberSaveable(instIdx, afIdx) { mutableStateOf(seqs.firstOrNull { it.id == detalhe }?.id ?: seqs.first().id) }
    val seq = seqs.firstOrNull { it.id == seqId } ?: seqs.first()
    val levada = seq.levadaDela
    var bpm by rememberSaveable(seqId) { mutableIntStateOf(Sequencias.andamento(seq)) }
    var porAcorde by rememberSaveable { mutableIntStateOf(Sequencias.DURACAO_PADRAO) }
    var tocando by remember { mutableStateOf(false) }
    var comCordas by rememberSaveable { mutableStateOf(true) }
    var comVoz by rememberSaveable { mutableStateOf(true) }
    var atual by remember { mutableIntStateOf(0) }
    var faltam by remember { mutableIntStateOf(0) }
    var tempo by remember { mutableIntStateOf(-1) }
    var entrada by remember { mutableStateOf(false) }
    var voltas by remember { mutableIntStateOf(0) }
    val formas = remember(seq, instIdx, cordas) { seq.acordes.map { Quiz.desenho(it, instIdx, cordas) } }
    val notasDe = remember(formas, cordas) { formas.map { f -> f?.let { Quiz.notasDoDesenho(it, cordas) } ?: cordas } }
    val laco = lembrarLaco { tocando = false }
    val voz = lembrarVoz()
    val prog = remember(ctx) { Progresso(guardadoDe(ctx)) }
    val anima = animacoesLigadas()
    val cfg = remember { ConfigLaco() }
    SideEffect {
        cfg.bpm = bpm
        cfg.comCordas = comCordas
    }
    if (tocando) ManterTelaAcesa()
    LaunchedEffect(tocando, seqId, porAcorde) {
        if (!tocando) {
            laco.parar()
            tempo = -1
            entrada = false
            atual = 0
            faltam = 0
            return@LaunchedEffect
        }
        voltas = 0
        val cache = HashMap<String, ShortArray>()
        // a thread do som lê só valores fixos (mudar a duração recomeça o laço)
        val pa = porAcorde
        val ok = laco.tocar { k ->
            val b = cfg.bpm
            // o compasso 0 é a entrada: só o clique ("1, 2, 3, 4") para a pessoa pôr a mão no primeiro acorde
            if (k == 0) return@tocar Som.compasso(null, b, cordas, comClique = true, comGolpes = false, tempos = levada.tempos) to b
            val i = Sequencias.acordeNoCompasso(seq, k - 1, pa)
            val cc = cfg.comCordas
            if (cache.size > 24) cache.clear()
            cache.getOrPut("$i|$b|$cc") { Som.compasso(levada, b, notasDe[i], comClique = true, comGolpes = cc, tempos = levada.tempos) } to b
        }
        if (!ok) {
            tocando = false
            return@LaunchedEffect
        }
        val volta = Sequencias.volta(seq, porAcorde)
        var ultimoK = -1
        var ultimoTempo = -1
        try {
            while (isActive) {
                withFrameNanos { }
                if (!laco.tocando) {
                    tocando = false
                    break
                }
                val p = laco.ponto ?: continue
                val ent = p.compasso == 0
                val kk = p.compasso - 1
                val t = (p.amostra / Andamento.amostrasPorFatia(p.bpm, 1, Som.TAXA)).coerceIn(0, levada.tempos - 1)
                if (p.compasso != ultimoK) {
                    ultimoK = p.compasso
                    entrada = ent
                    if (ent) {
                        atual = 0
                        faltam = 1
                    } else {
                        atual = Sequencias.acordeNoCompasso(seq, kk, porAcorde)
                        faltam = Sequencias.compassosAteTrocar(kk, porAcorde)
                        // uma volta inteira tocada: conta o treino do dia
                        val v = kk / volta
                        if (v > voltas) {
                            voltas = v
                            prog.marcar(Licoes.SEQUENCIA, hoje())
                            prog.marcarFeito("seq|${Sugestao.chave(instIdx, afIdx)}|${seq.id}")
                        }
                    }
                }
                if (t != ultimoTempo) {
                    ultimoTempo = t
                    tempo = t
                    // no último compasso do acorde, dois tempos antes da troca, a voz diz o próximo
                    if (comVoz && p.bpm <= MAX_VOZ_ACORDE && faltam == 1 && t == (levada.tempos - 2).coerceAtLeast(0)) {
                        val prox = if (ent) 0 else (atual + 1) % seq.acordes.size
                        voz.falar(Quiz.nomeCurto(seq.acordes[prox]))
                    }
                }
            }
        } finally {
            laco.parar()
            voz.calar()
        }
    }
    Folha("Tocar uma sequência", ajustes.tituloDosAcordes, voltar, inicio) {
        Text(
            "Toque junto e troque quando o app avisar. Se errar, siga em frente.",
            style = corpoAte(), color = c.apoio,
        )
        PainelSequencia(seq, formas, cordas.size, atual, faltam, tempo, entrada, tocando, anima)
        BotaoOuro(
            if (tocando) "Parar" else "Começar", Modifier.fillMaxWidth(), altura = 64.dp, fonte = 21,
            icone = if (tocando) Icones.Pausar else Icones.Tocar,
        ) { tocando = !tocando }
        // "Uma volta inteira!" chega no meio do toque e convida a subir o andamento: enquanto toca, o lugar já fica
        // reservado (com a altura da frase maior), e o Andamento embaixo não desce na hora de tocar no +.
        if (tocando || voltas > 0) {
            val frases = listOf("Uma volta inteira! Continue ou suba o andamento.", "88 voltas inteiras!", "00 voltas inteiras!")
            val icone = tamanhoIcone(36.dp).coerceAtMost(48.dp)
            ReservaDeTexto(frases.map { listOf(PecaTexto(it, Tipo.instrucao)) }, Modifier.fillMaxWidth().heightIn(min = icone), descontar = icone + 10.dp) {
                if (voltas > 0) Resposta(true, if (voltas == 1) frases[0] else "$voltas voltas inteiras!")
            }
        }
        Ajustador(
            "Andamento", "$bpm", descricao = "Andamento: $bpm batidas por minuto, ${nomeAndamento(bpm)}",
            menos = "Mais devagar", mais = "Mais rápido", podeMenos = bpm > Andamento.MIN, podeMais = bpm < Andamento.MAX, largo = true,
            aoMenos = { bpm = Andamento.andar(bpm, -1) }, aoMais = { bpm = Andamento.andar(bpm, 1) },
        )
        Cota("Tempo em cada acorde")
        Modos(Sequencias.DURACOES.map { if (it == 1) "1 compasso" else "$it compassos" }, Sequencias.DURACOES.indexOf(porAcorde)) {
            porAcorde = Sequencias.DURACOES[it]
        }
        Text("Mais compassos dão mais tempo para trocar. Comece com 4 se a troca ainda demora.", style = Tipo.apoio, color = c.apoio)
        Cota("Escolha a sequência")
        Column(Modifier.selectableGroup()) {
            seqs.forEach { s ->
                OpcaoLevada(s.nome, "${s.dica} Levada: ${s.levadaDela.nome.substringBefore(" (")}.", s.id == seqId) { seqId = s.id }
            }
        }
        LinhaInterruptor("Som das cordas", comCordas, "O app toca a levada junto com você") { comCordas = it }
        LinhaInterruptor("Dizer o próximo acorde", comVoz, "A voz avisa o nome antes da troca") { comVoz = it }
    }
}

/** O aviso embaixo do acorde da sequência: antes de começar, no compasso de entrada, perto da troca e longe dela. */
internal fun avisoDaSequencia(tocando: Boolean, entrada: Boolean, faltam: Int, prox: String): String = when {
    !tocando -> "O app conta um compasso antes de começar."
    entrada -> "Prepare-se: comece no próximo 1."
    faltam <= 1 -> "Prepare a troca: ${Quiz.nomeCurto(prox)}"
    else -> "Troca em $faltam compassos"
}

/** Todos os avisos que a sequência [seq] pode mostrar (cada próximo acorde, cada "Troca em N compassos"). */
internal fun avisosDaSequenciaPossiveis(seq: Sequencia): List<String> {
    val r = LinkedHashSet<String>()
    val maxFaltam = Sequencias.DURACOES.maxOrNull() ?: 4
    for (tocando in listOf(false, true)) for (entrada in listOf(false, true)) for (f in 0..maxFaltam) for (p in seq.acordes) {
        r += avisoDaSequencia(tocando, entrada, f, p)
    }
    return r.toList()
}

/**
 * O acorde de agora, grande (nome e desenho), o próximo e quanto falta para a troca; os tempos do compasso
 * acendendo; embaixo, a sequência inteira com o acorde de agora marcado.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PainelSequencia(
    seq: Sequencia,
    formas: List<app.orfeu.music.Forma?>,
    nCordas: Int,
    atual: Int,
    faltam: Int,
    tempo: Int,
    entrada: Boolean,
    tocando: Boolean,
    anima: Boolean,
) {
    val c = LocalCores.current
    val i = atual.coerceIn(0, seq.acordes.size - 1)
    val a = seq.acordes[i]
    val prox = seq.acordes[(i + 1) % seq.acordes.size]
    val nome = Quiz.nomeFalado(a)
    val aviso = avisoDaSequencia(tocando, entrada, faltam, prox)
    val urgente = tocando && (entrada || faltam <= 1)
    // Tudo aqui troca sozinho a cada compasso (o acorde, "Prepare a troca: Lá m", "Troca em 3 compassos"): cada
    // texto reserva a altura do maior possível nesta sequência, e a contagem, os acordes e o botão Parar
    // embaixo não pulam (antes subiam e desciam a cada troca).
    val estNome = Tipo.titulo28.copy(fontSize = spAte(28f, 1.3f), lineHeight = spAte(34f, 1.3f))
    val estAviso = corpoAte(forte = true)
    val avisos = remember(seq) { avisosDaSequenciaPossiveis(seq) }
    Etiqueta(Modifier.semantics(mergeDescendants = true) { contentDescription = "Agora: $nome. $aviso" }) {
        Column(Modifier.clearAndSetSemantics { }) {
            val estCota = estiloCota()
            ReservaDeTexto(listOf(listOf(PecaTexto("AGORA", estCota)), listOf(PecaTexto("PRIMEIRO ACORDE", estCota)))) {
                Cota(if (tocando && !entrada) "Agora" else "Primeiro acorde", comFilete = false)
            }
            TextoEstavel(nome, seq.acordes.map { Quiz.nomeFalado(it) }, style = estNome, color = c.texto)
            Spacer(Modifier.height(6.dp))
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val base = if (letraGrande()) 1.4f else 1f
                val escala = ((maxWidth - 24.dp) / (96.dp * base)).coerceIn(1f, 1.8f)
                Diagrama(a, formas.getOrNull(i), nCordas, escala = escala, mostrarNome = false, falado = "")
            }
            Spacer(Modifier.height(6.dp))
            TextoEstavel(aviso, avisos, style = estAviso, color = if (urgente) c.bronze else c.apoio)
            Spacer(Modifier.height(8.dp))
            Contagem(seq.levadaDela.tempos, tempo, anima)
            Spacer(Modifier.height(10.dp))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                seq.acordes.forEachIndexed { k, ac ->
                    val marcado = tocando && !entrada && k == i
                    Text(
                        ac, style = Tipo.acorde, fontSize = spAte(20f, 1.3f), lineHeight = spAte(26f, 1.3f),
                        color = if (marcado) c.sobreBronze else c.texto, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(2.dp)).background(if (marcado) c.bronze else Color.Transparent)
                            .border(if (marcado) BORDA_SELECAO else BORDA, if (marcado) c.bronze else c.filete, RoundedCornerShape(2.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Tocar o acorde pedido: o Orfeu fala um acorde, a pessoa toca e ele ouve se soou certo
// ---------------------------------------------------------------------------------------------

/** Em que pé está o acorde pedido. */
private enum class FaseAcorde { OUVINDO, CERTO, QUASE, NAO_OUVI }

/** O microfone do exercício. */
private enum class MicAcorde { ESPERANDO, LIGADO, FALHOU }

/** O pedido de permissão do microfone (como no afinador): ajuda a achar a Activity para saber se foi negado de vez. */
private fun Context.atividadeAprender(): android.app.Activity? {
    var x: Context? = this
    while (x is android.content.ContextWrapper) {
        if (x is android.app.Activity) return x
        x = x.baseContext
    }
    return null
}

private fun abrirAjustesDoAppAprender(ctx: Context) {
    val i = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", ctx.packageName, null))
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    try { ctx.startActivity(i) } catch (_: Exception) { }
}

/**
 * "Tocar o acorde pedido": o Orfeu mostra e fala um acorde (dos fáceis, dos que a pessoa já viu), mostra o desenho
 * e ouve pelo microfone. Depois do toque, diz "Certo!" ou "Quase" com a dica da corda, ou pede para tocar de novo
 * quando não ouviu direito. O som do próprio app (a voz e o "Ouvir como soa") não conta: a escuta fica surda
 * enquanto ele sai. Microfone, som e voz param ao sair da tela, ao ir para o fundo e sem a permissão.
 */
@Composable
private fun TocarAcordeTela(ajustes: Ajustes, voltar: () -> Unit, inicio: () -> Unit) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val ciclo = LocalLifecycleOwner.current
    val instIdx = ajustes.instrumentoAcordes
    val afIdx = ajustes.afinacaoIndiceDosAcordes
    val cordas = ajustes.notasDosAcordes
    val afinacao = ajustes.afinacaoDosAcordes
    val emPares = ajustes.instrumentoDosAcordes.emPares
    val prog = remember(ctx) { Progresso(guardadoDe(ctx)) }
    val chave = Sugestao.chave(instIdx, afIdx)
    // os fáceis primeiro, só os que a pessoa já viu em "Conhecer acordes" (no mínimo quatro)
    val lista = remember(instIdx, afIdx, cordas) { Quiz.paraConhecer(instIdx, afIdx, cordas) }
    val pool = remember(lista) { lista.take(maxOf(JOGO_MINIMO, prog.vistos(chave))).ifEmpty { lista } }
    val rnd = remember { Random(System.nanoTime()) }
    var idx by rememberSaveable(pool) { mutableIntStateOf(0) }
    var fase by remember(pool) { mutableStateOf(FaseAcorde.OUVINDO) }
    var julgamento by remember { mutableStateOf<app.orfeu.learn.Julgamento?>(null) }
    var acertos by rememberSaveable { mutableIntStateOf(0) }
    var total by rememberSaveable { mutableIntStateOf(0) }
    var nivel by remember { mutableStateOf(0f) }
    var toque by remember { mutableStateOf(false) }
    var mic by remember { mutableStateOf(MicAcorde.ESPERANDO) }
    // "Tentar de novo" depois que o microfone falhou (antes só saindo e voltando para a tela)
    var tentativa by remember { mutableIntStateOf(0) }
    fun temPermissao() = androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED
    var permitido by remember { mutableStateOf(temPermissao()) }
    var negado by rememberSaveable { mutableStateOf(false) }
    var negadoDeVez by rememberSaveable { mutableStateOf(false) }
    // o microfone só fica aberto com a tela à vista
    var visivel by remember { mutableStateOf(true) }
    val escuta = remember(ctx) { app.orfeu.learn.EscutaDeAcorde(ctx) }
    val tocador = lembrarTocador()
    val voz = lembrarVoz()
    // a voz do app não vira toque: enquanto ela fala (ou espera o motor ligar), o microfone não julga; mas se a
    // pessoa começar a tocar por cima, a voz se cala na hora e o toque é ouvido
    SideEffect {
        escuta.surdoSe = { voz.ocupada }
        escuta.aoTocarPorCima = { voz.parar() }
    }
    val pedir = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        permitido = ok
        if (ok) { negado = false; negadoDeVez = false } else {
            negado = true
            val act = ctx.atividadeAprender()
            negadoDeVez = act != null && !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(act, android.Manifest.permission.RECORD_AUDIO)
        }
    }
    DisposableEffect(ciclo) {
        val obs = LifecycleEventObserver { _, ev ->
            when (ev) {
                // ao voltar (inclusive dos ajustes do celular), confere a permissão de novo
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> { permitido = temPermissao(); visivel = true }
                Lifecycle.Event.ON_STOP -> { visivel = false; nivel = 0f; toque = false }
                else -> {}
            }
        }
        ciclo.lifecycle.addObserver(obs)
        onDispose {
            ciclo.lifecycle.removeObserver(obs)
            escuta.pedido = null
        }
    }
    if (pool.isEmpty()) {
        Folha("Tocar o acorde pedido", ajustes.tituloDosAcordes, voltar, inicio) {
            Text("Faltam desenhos para este instrumento.", style = Tipo.corpo, color = c.apoio)
        }
        return
    }
    val alvo = pool[idx.coerceIn(0, pool.size - 1)]
    val nome = Quiz.nomeFalado(alvo)
    val forma = remember(alvo, instIdx, cordas) { Quiz.desenho(alvo, instIdx, cordas) }
    val notasOuvir = remember(forma, afinacao) { forma?.let { app.orfeu.learn.Reconhecer.notasDoDesenho(it, afinacao.cordas) } }
    val pedido = "Toque $nome."
    // o que a escuta (lá na corrotina do microfone) precisa do acorde de agora
    val alvoAtual by androidx.compose.runtime.rememberUpdatedState(alvo)
    val formaAtual by androidx.compose.runtime.rememberUpdatedState(forma)
    val cordasAtuais by androidx.compose.runtime.rememberUpdatedState(cordas)
    val afinacaoAtual by androidx.compose.runtime.rememberUpdatedState(afinacao)
    val emParesAtual by androidx.compose.runtime.rememberUpdatedState(emPares)

    fun falar(frase: String) {
        tocador.parar()
        // enquanto a voz fala a escuta não julga ([Voz.ocupada]); sem voz neste celular, nada sai e ela segue ouvindo.
        // Antes ficava surda pelo tempo da frase inteira, mesmo com a pessoa já tocando por cima.
        voz.falar(frase)
    }
    fun ouvirComoSoa() {
        val f = forma ?: return
        voz.calar()
        val pcm = Som.acorde(Quiz.notasDoDesenho(f, cordas))
        if (tocador.tocar(pcm)) escuta.ficarSurdo(pcm.size * 1000L / Som.TAXA)
    }
    fun proximo(contar: Boolean) {
        if (contar) total++
        tocador.parar()
        idx = if (pool.size <= 1) 0 else {
            var n: Int
            do { n = rnd.nextInt(pool.size) } while (n == idx)
            n
        }
        fase = FaseAcorde.OUVINDO
        julgamento = null
    }

    // o que a escuta julga: o acorde de agora (só enquanto espera o toque)
    SideEffect { escuta.pedido = if (fase == FaseAcorde.CERTO) null else alvo to notasOuvir }
    // acorde novo: fala o pedido
    LaunchedEffect(alvo, permitido) { if (permitido) falar(pedido) }
    val ativo = visivel && permitido
    LaunchedEffect(ativo, tentativa) {
        mic = MicAcorde.ESPERANDO
        if (!ativo) return@LaunchedEffect
        val canal = kotlinx.coroutines.channels.Channel<app.orfeu.learn.Ouvir>(64, kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)
        kotlinx.coroutines.coroutineScope {
            launch(Dispatchers.IO) { escuta.ouvir(canal) }
            for (ev in canal) when (ev) {
                is app.orfeu.learn.Ouvir.Ligado -> mic = MicAcorde.LIGADO
                is app.orfeu.learn.Ouvir.Falhou -> { mic = MicAcorde.FALHOU; nivel = 0f; toque = false }
                is app.orfeu.learn.Ouvir.Nivel -> { nivel = ev.nivel; toque = ev.toque }
                is app.orfeu.learn.Ouvir.Julgado -> {
                    if (ev.alvo != alvoAtual || fase == FaseAcorde.CERTO) continue
                    val j = ev.julgamento
                    julgamento = j
                    fase = when (j.resultado) {
                        app.orfeu.learn.Resultado.CERTO -> FaseAcorde.CERTO
                        app.orfeu.learn.Resultado.QUASE -> FaseAcorde.QUASE
                        app.orfeu.learn.Resultado.NAO_OUVI -> FaseAcorde.NAO_OUVI
                    }
                    if (fase == FaseAcorde.CERTO) {
                        acertos++
                        total++
                        if (acertos >= Progresso.ACORDES_CERTOS_PARA_VALER) prog.marcar(Licoes.TOCAR, hoje())
                    }
                    val (_, falado) = app.orfeu.learn.FrasesDoAcorde.frase(j, alvoAtual, formaAtual, cordasAtuais) { i -> nomeDaCorda(afinacaoAtual.cordas, i, emParesAtual) }
                    falar(falado)
                }
            }
        }
    }
    if (ativo) ManterTelaAcesa()

    Folha("Tocar o acorde pedido", ajustes.tituloDosAcordes, voltar, inicio) {
        Text(
            "Faça o desenho, toque todas as cordas de uma vez e deixe soar. O Orfeu ouve e diz se está certo.",
            style = corpoAte(), color = c.apoio,
        )
        if (!permitido) {
            CartaoMicrofoneAprender(negadoDeVez = negado && negadoDeVez, aoPermitir = { pedir.launch(android.Manifest.permission.RECORD_AUDIO) }, aoAjustes = { abrirAjustesDoAppAprender(ctx) })
        }
        Etiqueta {
            Cota("Toque agora", comFilete = false)
            // o nome mais comprido dos acordes sorteados reserva a altura: o painel e os botões não pulam a cada acorde
            TextoEstavel(
                nome, pool.map { Quiz.nomeFalado(it) }, style = Tipo.titulo28.copy(fontSize = spAte(30f, 1.3f), lineHeight = spAte(36f, 1.3f)), color = c.texto,
                textModifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite; contentDescription = "Toque $nome" },
            )
            TextoEstavel("NA CIFRA: $alvo", pool.map { "NA CIFRA: $it" }, style = Tipo.cota.copy(fontSize = spAte(15f, 1.3f)), color = c.apoio, esmaecer = false)
            Spacer(Modifier.height(8.dp))
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val base = if (letraGrande()) 1.4f else 1f
                val escala = ((maxWidth - 24.dp) / (96.dp * base)).coerceIn(1f, 1.8f)
                Diagrama(alvo, forma, cordas.size, escala = escala, mostrarNome = false)
            }
            Spacer(Modifier.height(8.dp))
            BotoesLado(
                listOf("Ouvir como soa", "Repetir o pedido"),
                { BotaoCartao("Ouvir como soa", it, icone = Icones.Nota, descricao = "Ouvir como soa o $nome") { ouvirComoSoa() } },
                { BotaoCartao("Repetir o pedido", it, icone = Icones.Som, descricao = "Repetir o pedido: $nome") { falar(pedido) } },
            )
        }
        if (permitido) {
            val (texto, _) = julgamento?.let { j -> app.orfeu.learn.FrasesDoAcorde.frase(j, alvo, forma, cordas) { i -> nomeDaCorda(afinacao.cordas, i, emPares) } }
                ?: ("" to "")
            val possiveis = remember(alvo, forma, cordas, afinacao, emPares, pool) {
                recadosDaEscutaPossiveis(alvo, forma, cordas, pool) { i -> nomeDaCorda(afinacao.cordas, i, emPares) }
            }
            PainelEscuta(fase, mic, nivel, toque, texto, possiveis)
            if (mic == MicAcorde.FALHOU) BotaoOuro("Tentar de novo", Modifier.fillMaxWidth(), icone = Icones.Microfone, descricao = "Tentar ligar o microfone de novo") { tentativa++ }
        }
        // "Pular" vira "Próximo acorde" sozinho quando soa certo: os dois ocupam a altura do maior (o placar não pula)
        AlturaDoMaior(2, if (fase == FaseAcorde.CERTO) 0 else 1, Modifier.fillMaxWidth()) { v ->
            if (v == 0) BotaoOuro("Próximo acorde", Modifier.fillMaxWidth(), altura = 64.dp, fonte = 21, icone = Icones.Seta) { proximo(contar = false) }
            else BotaoCartao("Pular este acorde", Modifier.fillMaxWidth(), altura = 64.dp, icone = Icones.Seta, descricao = "Pular o $nome e ir para outro") { proximo(contar = true) }
        }
        Placar(acertos, total)
        if (acertos in 1 until Progresso.ACORDES_CERTOS_PARA_VALER) {
            val faltam = Progresso.ACORDES_CERTOS_PARA_VALER - acertos
            Text(zeroLimpo(if (faltam == 1) "Mais um certo e o treino de hoje conta." else "Mais $faltam certos e o treino de hoje conta."), style = Tipo.apoio.copy(fontSize = spAte(16f, 1.4f), lineHeight = spAte(22f, 1.4f)), color = c.apoio)
        }
        Cota("Dicas")
        Text(
            "Deixe o celular perto do instrumento (um palmo da boca). Toque firme e espere um segundo com as cordas soando.",
            style = corpoAte(), color = c.apoio,
        )
    }
}

/** Como a tela e a voz chamam a corda [i] do desenho: "1ª corda" / "primeira corda", ou na viola "1º par" / "primeiro par". */
private fun nomeDaCorda(cordas: List<app.orfeu.tuner.Corda>, i: Int, emPares: Boolean): Pair<String, String> {
    val cd = cordas.getOrNull(i) ?: return "corda" to "corda"
    return if (emPares) {
        cd.numero.replace("ª", "º") + " par" to app.orfeu.tuner.ordinalMasculino(cd.numero) + " par"
    } else {
        cd.numero + " corda" to app.orfeu.tuner.ordinal(cd.numero) + " corda"
    }
}

/** O título e o texto do painel da escuta (a tela e a reserva de altura usam a mesma conta). */
private fun textosDaEscuta(fase: FaseAcorde, mic: MicAcorde, toque: Boolean, resultado: String): Pair<String, String> {
    val titulo = when {
        mic == MicAcorde.FALHOU -> "O microfone não respondeu"
        fase == FaseAcorde.CERTO -> "Certo!"
        fase == FaseAcorde.QUASE -> "Quase"
        fase == FaseAcorde.NAO_OUVI -> "Não ouvi direito"
        toque -> "Ouvindo o acorde…"
        mic == MicAcorde.LIGADO -> "Estou ouvindo"
        else -> "Ligando o microfone…"
    }
    val texto = when {
        mic == MicAcorde.FALHOU -> "Feche outros apps que usam o microfone (gravador, chamada) e toque em Tentar de novo."
        fase == FaseAcorde.OUVINDO -> if (toque) "Deixe as cordas soarem." else "Toque quando quiser."
        // o título já diz "Certo!", "Quase" ou "Não ouvi direito": o texto segue dali, sem repetir
        fase == FaseAcorde.CERTO -> resultado.removePrefix("Certo! ")
        fase == FaseAcorde.QUASE -> resultado.removePrefix("Quase: ").replaceFirstChar { it.uppercase() } + " Toque de novo quando quiser."
        else -> resultado.removePrefix("Não ouvi direito. ")
    }
    return titulo to texto
}

/**
 * Tudo o que o painel da escuta pode mostrar para o acorde [alvo] (ouvindo, certo, não ouvi e os "quase" com cada
 * nota que falta ou sobra, parecendo cada acorde de [parecidos]). O microfone que falhou fica de fora: ele já
 * traz o botão "Tentar de novo" e muda a tela de qualquer jeito.
 */
internal fun recadosDaEscutaPossiveis(
    alvo: String, forma: app.orfeu.music.Forma?, cordas: List<Int>, parecidos: List<String>, nomeCorda: (Int) -> Pair<String, String>,
): List<Pair<String, String>> {
    val r = LinkedHashSet<Pair<String, String>>()
    for (mic in listOf(MicAcorde.ESPERANDO, MicAcorde.LIGADO)) for (toque in listOf(false, true)) r += textosDaEscuta(FaseAcorde.OUVINDO, mic, toque, "")
    val j = mutableListOf(app.orfeu.learn.Julgamento(app.orfeu.learn.Resultado.CERTO), app.orfeu.learn.Julgamento(app.orfeu.learn.Resultado.NAO_OUVI))
    // só os nomes mais compridos contam para a maior frase ("Parece Lá menor com sétima. ...")
    val longos = parecidos.filter { it != alvo }.map { app.orfeu.learn.Quiz.nomeFalado(it) to it }.sortedByDescending { it.first.length }.take(2).map { it.second }
    for (p in listOf<String?>(null) + longos) {
        j += app.orfeu.learn.Julgamento(app.orfeu.learn.Resultado.QUASE, parece = p)
        for (n in 0 until 12) {
            j += app.orfeu.learn.Julgamento(app.orfeu.learn.Resultado.QUASE, parece = p, faltam = listOf(n))
            j += app.orfeu.learn.Julgamento(app.orfeu.learn.Resultado.QUASE, parece = p, sobram = listOf(n))
        }
    }
    for (x in j) {
        val fase = when (x.resultado) {
            app.orfeu.learn.Resultado.CERTO -> FaseAcorde.CERTO
            app.orfeu.learn.Resultado.QUASE -> FaseAcorde.QUASE
            app.orfeu.learn.Resultado.NAO_OUVI -> FaseAcorde.NAO_OUVI
        }
        val (tela, _) = app.orfeu.learn.FrasesDoAcorde.frase(x, alvo, forma, cordas, nomeCorda)
        r += textosDaEscuta(fase, MicAcorde.LIGADO, false, tela)
    }
    return r.toList()
}

/**
 * O que o Orfeu está fazendo: ouvindo (círculos que respiram com o som), ouvindo um toque, certo (o círculo fica
 * verde e o ✓ aparece crescendo um pouco), quase ou não ouvi. Sempre com ícone e palavra, nunca só a cor; o
 * leitor de tela lê a mudança na hora.
 */
@Composable
private fun PainelEscuta(fase: FaseAcorde, mic: MicAcorde, nivel: Float, toque: Boolean, resultado: String, possiveis: List<Pair<String, String>> = emptyList()) {
    val c = LocalCores.current
    val anima = animacoesLigadas()
    val cor = when (fase) {
        FaseAcorde.CERTO -> c.verde
        FaseAcorde.QUASE -> c.agudo
        else -> c.bronze
    }
    val nivelSuave by androidx.compose.animation.core.animateFloatAsState(if (anima) nivel else 0f, androidx.compose.animation.core.tween(120), label = "nivel")
    val marca by androidx.compose.animation.core.animateFloatAsState(
        if (fase == FaseAcorde.CERTO) 1f else 0f,
        if (anima) androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 380f) else androidx.compose.animation.core.snap(),
        label = "marca",
    )
    val (titulo, texto) = textosDaEscuta(fase, mic, toque, resultado)
    val forma = RoundedCornerShape(RAIO_BOTAO)
    val dens = LocalDensity.current
    BoxWithConstraints(
        Modifier.fillMaxWidth().border(BORDA, if (fase == FaseAcorde.OUVINDO) c.filete else cor, forma).padding(14.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        // com letra grande em tela estreita, o texto vai para baixo do sinal (ao lado, virava uma coluna de palavras)
        val empilhar = maxWidth < 240.dp * dens.fontScale.coerceIn(1f, 1.6f)
        val lado = if (empilhar) 52.dp else tamanhoIcone(64.dp).coerceAtMost(84.dp)
        val sinal: @Composable () -> Unit = {
            Box(Modifier.size(lado).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2
                    // círculos do som: crescem com o nível (sem animação, ficam parados)
                    if (fase != FaseAcorde.CERTO) {
                        for (k in 0 until 3) {
                            val f = (0.55f + 0.15f * k + 0.3f * nivelSuave * (1 + k * 0.4f)).coerceAtMost(1f)
                            drawCircle(cor.copy(alpha = (0.55f - k * 0.15f) * (0.5f + nivelSuave)), radius = r * f, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
                        }
                    } else {
                        drawCircle(cor.copy(alpha = 0.18f * marca), radius = r * (0.7f + 0.3f * marca))
                        drawCircle(cor, radius = r * 0.92f, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx()))
                    }
                }
                val icone = when {
                    fase == FaseAcorde.CERTO -> Icones.Check
                    fase == FaseAcorde.QUASE || mic == MicAcorde.FALHOU -> Icones.Xis
                    else -> Icones.Microfone
                }
                val escalaIcone = if (fase == FaseAcorde.CERTO) 0.6f + 0.4f * marca else 1f
                Icon(icone, contentDescription = null, tint = cor, modifier = Modifier.size(lado * 0.42f * escalaIcone))
            }
        }
        val estiloTitulo = Tipo.instrucao.copy(fontSize = spAte(22f, 1.4f), lineHeight = spAte(28f, 1.4f))
        val estiloTexto = corpoAte()
        // "Estou ouvindo" ↔ "Ouvindo o acorde…" troca a cada som, e "Quase: ..." pode ter três linhas: o painel
        // reserva a altura do maior recado possível deste acorde (antes empurrava os botões e o placar a cada toque).
        val todos = remember(possiveis, titulo, texto) { (possiveis + (titulo to texto)).distinct() }
        val soTitulos = remember(todos, estiloTitulo) { todos.map { it.first }.distinct().map { listOf(PecaTexto(it, estiloTitulo)) } }
        val soTextos = remember(todos, estiloTexto) { todos.map { it.second }.distinct().map { listOf(PecaTexto(it, estiloTexto)) } }
        val blocos = remember(todos, estiloTitulo, estiloTexto) { todos.map { (t, x) -> listOf(PecaTexto(t, estiloTitulo), PecaTexto(x, estiloTexto)) } }
        if (empilhar) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    sinal()
                    Spacer(Modifier.width(10.dp))
                    ReservaDeTexto(soTitulos, Modifier.weight(1f), alinhar = Alignment.CenterStart) {
                        Text(titulo, style = estiloTitulo, color = c.texto)
                    }
                }
                ReservaDeTexto(soTextos, Modifier.fillMaxWidth()) {
                    if (texto.isNotBlank()) Text(texto, style = estiloTexto, color = c.texto)
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                sinal()
                Spacer(Modifier.width(12.dp))
                ReservaDeTexto(blocos, Modifier.weight(1f), alinhar = Alignment.CenterStart) {
                    Column {
                        Text(titulo, style = estiloTitulo, color = c.texto)
                        if (texto.isNotBlank()) Text(texto, style = estiloTexto, color = c.texto)
                    }
                }
            }
        }
    }
}

/** O pedido do microfone, como no afinador: o botão primeiro, a explicação depois. */
@Composable
private fun CartaoMicrofoneAprender(negadoDeVez: Boolean, aoPermitir: () -> Unit, aoAjustes: () -> Unit) {
    val c = LocalCores.current
    Etiqueta {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icones.Microfone, contentDescription = null, tint = c.bronze, modifier = Modifier.size(tamanhoIcone(26.dp).coerceAtMost(34.dp)))
            Spacer(Modifier.width(10.dp))
            Text("Deixe o Orfeu ouvir", style = Tipo.instrucao.copy(fontSize = spAte(22f, 1.3f), lineHeight = spAte(28f, 1.3f)), color = c.texto)
        }
        Spacer(Modifier.height(10.dp))
        if (negadoDeVez) {
            BotaoOuro("Abrir os ajustes do celular", Modifier.fillMaxWidth(), onClick = aoAjustes)
            Spacer(Modifier.height(8.dp))
            Text("O celular bloqueou o microfone para o Orfeu. Abra os ajustes, toque em Permissões e ligue o Microfone.", style = corpoAte(), color = c.texto)
        } else {
            BotaoOuro("Permitir o microfone", Modifier.fillMaxWidth(), onClick = aoPermitir)
            Spacer(Modifier.height(8.dp))
            Text("Para saber se o acorde soou certo, o Orfeu escuta pelo microfone. Nada é gravado nem enviado.", style = corpoAte(), color = c.texto)
        }
        Spacer(Modifier.height(6.dp))
        Text("Sem o microfone, use \u201cOuvir como soa\u201d e compare de ouvido.", style = Tipo.apoio.copy(fontSize = spAte(16f, 1.4f), lineHeight = spAte(22f, 1.4f)), color = c.apoio)
    }
}
