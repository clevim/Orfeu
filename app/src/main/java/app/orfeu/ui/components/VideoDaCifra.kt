package app.orfeu.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.orfeu.data.Lrclib
import app.orfeu.data.Video
import app.orfeu.data.YouTube
import app.orfeu.music.RelogioDoVideo
import app.orfeu.ui.screens.tratarQuedaDoWebView
import app.orfeu.ui.theme.AtkinsonMono
import app.orfeu.ui.theme.BORDA
import app.orfeu.ui.theme.LocalCores
import app.orfeu.ui.theme.RAIO_BOTAO
import app.orfeu.ui.theme.Tipo
import app.orfeu.ui.theme.ilha
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

// =============================================================================================
// "Tocar com a música": o vídeo do YouTube dentro da própria cifra (etapa 3 da proposta).
// Regras do YouTube (ver PlayerYouTube.kt): o player fica inteiro à vista, no mínimo 200 × 200 dp (em pé, a
// largura toda: 360 × 203), nada do Orfeu por cima dele; a nossa barrinha fica logo embaixo, fora dele;
// esconder o vídeo = pausar (não existe "só o som"); no fundo ou com a tela apagada, nada toca.
// =============================================================================================

/** Em que pé está a letra com tempo da gravação que toca com a cifra. */
enum class EstadoLetra {
    /** procurando no LRCLIB (ou esperando saber a duração do vídeo) */
    PROCURANDO,

    /** a letra com tempo casou com a cifra: a linha que está tocando acende e a cifra segue a música */
    SEGUINDO,

    /** sem letra com tempo (ou não casou): a cifra desce no tempo da gravação (plano B, com "Acertar") */
    NO_TEMPO,

    /** sem internet para procurar: plano B também */
    SEM_INTERNET,
}

/**
 * O vídeo que toca junto com a cifra: a gravação, o player e o tempo. Fica com a tela da cifra (remember) e
 * sobrevive a esconder e mostrar (o player continua composto, com altura zero e pausado).
 * [escolhida]: a gravação escolhida no Ouvir junto da página da música ("" = a indicada pela cifra ou a
 * primeira da busca); [inicioEm]: onde a pessoa parou de ouvir essa gravação (segundos).
 */
@Stable
class VideoDaCifra(
    val escolhida: String,
    val inicioEm: Float,
    val consulta: String,
    val indicada: String,
    val tituloMusica: String,
) {
    var player by mutableStateOf<YouTubePlayer?>(null)
    var videos by mutableStateOf<List<Video>>(emptyList())
    var atual by mutableStateOf<Video?>(null)
    val falhos = mutableStateListOf<String>()

    /** Tocando (ou carregando depois do toque em Começar): o botão grande diz "Pausar". */
    var tocando by mutableStateOf(false)

    /** O vídeo carregado agora já chegou a tocar (se não chegar em 10 s depois do toque, passa para o próximo). */
    var comecou by mutableStateOf(false)

    /** Já tocou alguma vez nesta tela (antes disso o botão diz "Começar"; depois, "Continuar"). */
    var jaTocou by mutableStateOf(false)
    var escondido by mutableStateOf(false)
    var paradoEm by mutableFloatStateOf(0f)

    /** Duração do vídeo em segundos (0: ainda não sei). Vem do player; antes dele, da busca ("3:12"). */
    var duracao by mutableFloatStateOf(0f)

    /** O segundo do vídeo, a cada ~100 ms. Leia só em peças pequenas (a barrinha), nunca na cifra inteira. */
    val segundo = mutableFloatStateOf(0f)
    var erro by mutableStateOf<String?>(null)
    var aviso by mutableStateOf<String?>(null)
    var procurando by mutableStateOf(false)

    /** Muda quando o WebView do player cai: a vista é trocada por uma nova (ver tratarQuedaDoWebView). */
    internal var vidaPlayer by mutableIntStateOf(0)
    internal var carga by mutableIntStateOf(0)
    internal var pedidoTocar by mutableIntStateOf(0)
    internal var tocarAoMostrar = false
    internal var inicioPendente = inicioEm > 0f
    internal var vista: YouTubePlayerView? = null

    /** O tempo para a rolagem quadro a quadro (fora do estado do Compose: ler não recompõe nada). */
    val relogio = RelogioDoVideo()

    val pronto: Boolean get() = player != null && atual != null

    /** Começar / Continuar: toca o vídeo (escondido, primeiro mostra o vídeo inteiro e só então toca). */
    fun tocar() {
        if (escondido) {
            mostrar(true)
            return
        }
        val p = player ?: return
        if (atual == null) return
        tocando = true
        pedidoTocar++
        p.play()
    }

    fun pausar() {
        player?.pause()
        tocando = false
        relogio.andando = false
    }

    fun alternar() = if (tocando) pausar() else tocar()

    /** Pula o vídeo para [seg] (a cifra vai junto, porque tudo sai do tempo do vídeo). */
    fun irPara(seg: Float) {
        val fim = if (duracao > 1f) duracao - 1f else Float.MAX_VALUE
        val s = seg.coerceIn(0f, fim)
        player?.seekTo(s)
        segundo.floatValue = s
        relogio.chegou(s, System.nanoTime())
    }

    fun voltar10() = irPara(segundo.floatValue - 10f)

    /** Esconde o vídeo: a música para junto (as regras do YouTube não deixam tocar com o player escondido). */
    fun esconder() {
        player?.pause()
        tocando = false
        relogio.andando = false
        paradoEm = segundo.floatValue
        tocarAoMostrar = false
        escondido = true
    }

    /** Mostra o vídeo inteiro de novo e, com [ouvir], continua de onde parou quando ele já estiver todo à vista. */
    fun mostrar(ouvir: Boolean) {
        tocarAoMostrar = ouvir
        escondido = false
    }

    /** Troca a gravação (a lista do Ajustar, ou a próxima quando uma não toca). */
    fun trocar(v: Video) {
        aviso = null
        erro = null
        atual = v
        carga++
        duracao = Lrclib.segundosDe(v.duracao).toFloat()
        segundo.floatValue = 0f
        relogio.chegou(0f, System.nanoTime())
        relogio.andando = false
    }

    /** Este vídeo não toca: passa para a próxima gravação da lista (ou avisa, se não sobrar nenhuma). */
    fun pularAtual() {
        val v = atual ?: return
        if (v.id !in falhos) falhos += v.id
        val prox = videos.firstOrNull { it.id !in falhos }
        if (prox != null) {
            trocar(prox)
            aviso = "Essa gravação não tocou dentro do Orfeu. Passei para outra."
        } else {
            tocando = false
            erro = "Nenhuma gravação toca dentro do Orfeu. No Ajustar, use \"Abrir no app do YouTube\"."
        }
    }

    /** A gravação escolhida (ou a indicada pela cifra) vem primeiro; a busca traz as outras. */
    internal suspend fun procurar() {
        val primeiro = escolhida.ifBlank { indicada }
        if (primeiro.isNotBlank() && atual == null) {
            val x = Video(primeiro, tituloMusica.ifBlank { "Gravação escolhida" }, "")
            videos = listOf(x)
            trocar(x)
        }
        if (consulta.isBlank()) {
            if (atual == null) erro = "Não achei a música no YouTube."
            return
        }
        procurando = true
        val achados = try {
            YouTube.buscar(consulta)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // Throwable: um erro grave ao ler a resposta vira aviso (num launch solto ele fechava o app).
            null
        } finally {
            procurando = false
        }
        val lista = if (primeiro.isBlank()) {
            achados.orEmpty()
        } else {
            listOf(achados?.firstOrNull { it.id == primeiro } ?: videos.first()) + achados.orEmpty().filter { it.id != primeiro }
        }
        if (lista.isEmpty()) {
            if (atual == null) erro = if (achados == null) "Não consegui falar com o YouTube. Confira a internet." else "Não achei a música no YouTube."
            return
        }
        videos = lista
        val a = atual
        if (a == null) {
            trocar(lista.first())
        } else {
            // a mesma gravação, agora com o nome e a duração da busca (o id não muda: o vídeo não recarrega)
            lista.firstOrNull { it.id == a.id }?.let { achado ->
                atual = achado
                if (duracao <= 0f) duracao = Lrclib.segundosDe(achado.duracao).toFloat()
            }
        }
    }
}

/**
 * O player do YouTube da cifra. Ocupa a largura que chega e a altura de [alturaDoPlayer] (nunca menos de 200 dp);
 * escondido, continua composto com altura zero e pausado (o vídeo não recomeça do zero ao mostrar).
 * Nada do Orfeu é desenhado por cima dele: enquanto não há vídeo, o quadro mostra o aviso no lugar do player.
 */
@Composable
fun PlayerDaCifra(v: VideoDaCifra, modifier: Modifier = Modifier) {
    val c = LocalCores.current
    val dono = LocalLifecycleOwner.current
    val anima = animacoesLigadas()
    val ouvinte = remember(v) {
        object : AbstractYouTubePlayerListener() {
            override fun onReady(youTubePlayer: YouTubePlayer) {
                v.player = youTubePlayer
            }

            override fun onStateChange(youTubePlayer: YouTubePlayer, state: PlayerConstants.PlayerState) {
                when (state) {
                    // escondido o player não toca (nem o que começou sozinho ao carregar)
                    PlayerConstants.PlayerState.PLAYING -> if (v.escondido) {
                        youTubePlayer.pause()
                    } else {
                        v.tocando = true
                        v.comecou = true
                        v.jaTocou = true
                        v.relogio.andando = true
                    }
                    PlayerConstants.PlayerState.BUFFERING -> v.relogio.andando = false
                    // o play/pause do próprio player também vale: o botão e a cifra ficam em sintonia
                    PlayerConstants.PlayerState.PAUSED,
                    PlayerConstants.PlayerState.ENDED,
                    PlayerConstants.PlayerState.VIDEO_CUED -> {
                        v.tocando = false
                        v.relogio.andando = false
                    }
                    else -> Unit
                }
            }

            // Qualquer erro do player passa para a próxima gravação (os erros 152/153 chegam como UNKNOWN).
            override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) = v.pularAtual()

            override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
                v.segundo.floatValue = second
                v.relogio.chegou(second, System.nanoTime())
            }

            override fun onVideoDuration(youTubePlayer: YouTubePlayer, duration: Float) {
                if (duration > 0f) v.duracao = duration
            }
        }
    }
    // O player pausa quando o app sai da frente. O ON_DESTROY não é repassado: quem libera é o onRelease, uma vez só.
    DisposableEffect(dono, v) {
        val obs = LifecycleEventObserver { origem, evento ->
            if (evento == Lifecycle.Event.ON_RESUME || evento == Lifecycle.Event.ON_STOP) v.vista?.onStateChanged(origem, evento)
            if (evento == Lifecycle.Event.ON_STOP) v.pausar()
        }
        dono.lifecycle.addObserver(obs)
        onDispose { dono.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(v) { v.procurar() }
    // Deixa o vídeo pronto, sem tocar (nada toca antes do toque em Começar); a próxima gravação, depois de um
    // Começar, já toca. A escolhida na página continua de onde a pessoa parou (uma vez só).
    val idAtual = v.atual?.id
    LaunchedEffect(idAtual, v.carga, v.player) {
        val id = idAtual ?: return@LaunchedEffect
        val p = v.player ?: return@LaunchedEffect
        v.comecou = false
        val de = if (v.inicioPendente && id == v.escolhida) v.inicioEm else 0f
        v.inicioPendente = false
        v.segundo.floatValue = de
        v.relogio.chegou(de, System.nanoTime())
        if (v.tocando && !v.escondido) p.loadVideo(id, de) else p.cueVideo(id, de)
    }
    // Pediu para tocar e em 10 s não começou (travado, ou bloqueado sem avisar): próxima gravação.
    LaunchedEffect(v.pedidoTocar, idAtual) {
        if (v.pedidoTocar == 0) return@LaunchedEffect
        delay(10_000)
        if (v.tocando && !v.comecou && v.atual?.id == idAtual) v.pularAtual()
    }
    val mostra by animateFloatAsState(if (v.escondido) 0f else 1f, tween(if (anima) 220 else 0), label = "mostraVideo")
    LaunchedEffect(v.escondido) {
        if (!v.escondido && v.tocarAoMostrar) {
            // espera o player aparecer inteiro antes de tocar
            delay(if (anima) 260 else 0)
            v.tocarAoMostrar = false
            v.tocar()
        }
    }
    Box(
        modifier.fillMaxWidth().clipToBounds().tamanhoDoPlayer(mostra).background(c.ilha().boca)
            .then(if (v.escondido) Modifier.clearAndSetSemantics { } else Modifier),
    ) {
        if (v.atual == null) {
            AvisoPlayer(
                when {
                    v.erro != null -> "Nenhum vídeo para mostrar"
                    else -> "Procurando a gravação…"
                },
                Modifier.fillMaxSize(),
            )
        } else key(v.vidaPlayer) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { contexto ->
                    YouTubePlayerView(contexto).also { vista ->
                        vista.addYouTubePlayerListener(ouvinte)
                        v.vista = vista
                        vista.tratarQuedaDoWebView {
                            // o player antigo não pode mais ser chamado; o novo deixa o mesmo vídeo pronto
                            if (v.vista === vista) v.vista = null
                            v.player = null
                            v.tocando = false
                            v.relogio.andando = false
                            v.vidaPlayer++
                        }
                    }
                },
                onRelease = { vista ->
                    if (v.vista === vista) v.vista = null
                    v.player = null
                    vista.removeYouTubePlayerListener(ouvinte)
                    vista.release()
                },
            )
        }
    }
}

/**
 * A barrinha logo embaixo do player (fora dele): voltar 10 s, o tempo (agora e total, com a linha do andamento)
 * e Esconder. Só o tempo recompõe (uma vez por segundo); a linha do andamento só se redesenha.
 */
@Composable
fun BarrinhaDoVideo(v: VideoDaCifra, modifier: Modifier = Modifier) {
    val c = LocalCores.current
    val letra130 = LocalDensity.current.fontScale >= 1.3f
    Row(
        modifier.fillMaxWidth().background(c.sup)
            .drawBehind { drawLine(c.filete, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx()) }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BotaoVoltar10(v.pronto) { v.voltar10() }
        TempoDoVideo(v, Modifier.weight(1f))
        BotaoCartao(
            "Esconder", altura = ALVO_VIDEO, fonte = 17, maxLinhas = 1, icone = if (letra130) null else Icones.Abaixo,
            descricao = "Esconder o vídeo. A música para.",
        ) { v.esconder() }
    }
}

/** Alvo de toque dos botões novos da cifra com vídeo (barrinha, Acertar, faixa escondida). */
val ALVO_VIDEO = 56.dp

@Composable
private fun BotaoVoltar10(habilitado: Boolean, onClick: () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(RAIO_BOTAO)
    val cor = if (habilitado) c.texto else c.apoio.copy(alpha = 0.6f)
    Column(
        Modifier.size(ALVO_VIDEO).toqueVivo().clip(forma).border(BORDA, c.linha, forma)
            .clickable(enabled = habilitado, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = "Voltar 10 segundos"
                role = Role.Button
                if (!habilitado) disabled()
                onClick { onClick(); true }
            },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icones.Recomecar, contentDescription = null, tint = cor, modifier = Modifier.size(22.dp))
        // rótulo de ícone: não cresce com a letra do celular (o botão é quadrado, de tamanho fixo)
        Text("10 s", style = Tipo.botao.copy(fontSize = spAte(13f, 1f), lineHeight = spAte(15f, 1f)), color = cor, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun TempoDoVideo(v: VideoDaCifra, modifier: Modifier) {
    val c = LocalCores.current
    // recompõe uma vez por segundo (o segundo chega a cada 100 ms)
    val agora by remember(v) { derivedStateOf { v.segundo.floatValue.toInt() } }
    val total = v.duracao
    // até 115%: com a letra grande, "1:12" e "3:12" encostavam um no outro em 320 dp
    val estilo = TextStyle(fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = spAte(17f, 1.15f), lineHeight = spAte(21f, 1.15f)).numerosFixos()
    val bronze = c.bronze
    val trilho = c.filete
    Column(
        modifier.clearAndSetSemantics {
            contentDescription = if (total > 0f) "Música em ${textoTempoVideo(agora.toFloat())} de ${textoTempoVideo(total)}" else "Música em ${textoTempoVideo(agora.toFloat())}"
            if (total > 0f) progressBarRangeInfo = ProgressBarRangeInfo((agora / total).coerceIn(0f, 1f), 0f..1f)
        },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val medidor = rememberTextMeasurer()
        val dens = LocalDensity.current
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // o tempo total só entra se couber com folga ao lado do de agora (senão, a linha do andamento já diz)
            val precisa = remember(estilo, total) {
                val t = if (total >= 3600f) "0:00:00" else "00:00"
                2 * medidor.measure(t, estilo, maxLines = 1, softWrap = false).size.width + with(dens) { 10.dp.roundToPx() }
            }
            val cabeTotal = total > 0f && precisa <= constraints.maxWidth
            Row(Modifier.fillMaxWidth()) {
                Text(textoTempoVideo(agora.toFloat()), style = estilo, color = c.texto, maxLines = 1, softWrap = false)
                Spacer(Modifier.weight(1f))
                if (cabeTotal) Text(textoTempoVideo(total), style = estilo, color = c.apoio, maxLines = 1, softWrap = false)
            }
        }
        // a linha do andamento lê o segundo só ao desenhar: anda a cada 100 ms sem recompor
        Canvas(Modifier.fillMaxWidth().height(12.dp)) {
            val y = size.height / 2f
            val w = 3.dp.toPx()
            drawLine(trilho, Offset(0f, y), Offset(size.width, y), w, StrokeCap.Round)
            val d = v.duracao
            val f = if (d > 0f) (v.segundo.floatValue / d).coerceIn(0f, 1f) else 0f
            val x = f * size.width
            drawLine(bronze, Offset(0f, y), Offset(x, y), w, StrokeCap.Round)
            drawCircle(bronze, 5.dp.toPx(), Offset(x.coerceIn(5.dp.toPx(), size.width - 5.dp.toPx()), y))
        }
    }
}

/**
 * No lugar do vídeo escondido: "Mostrar e ouvir" (o vídeo volta inteiro e a música continua de onde parou),
 * onde ela parou e o ✕ que fecha o vídeo de vez (desliga o Ouvir junto).
 */
@Composable
fun FaixaVideoEscondido(v: VideoDaCifra, fechar: () -> Unit, modifier: Modifier = Modifier, estreita: Boolean = true) {
    val c = LocalCores.current
    // Com a letra a partir de 130% numa tela estreita, o botão fica numa linha só com o ✕ e o "parada em" desce
    // para baixo dele (lado a lado, "Mostrar e ouvir" quebrava no meio da palavra em 320 dp).
    val empilhar = estreita && LocalDensity.current.fontScale >= 1.3f
    val parada = "em ${textoTempoVideo(v.paradoEm)}"
    val forma = RoundedCornerShape(RAIO_BOTAO)
    val botao: @Composable (Modifier) -> Unit = { mod ->
        BotaoOuro(
            "Mostrar e ouvir", mod, ALVO_VIDEO, 18, icone = if (empilhar) null else Icones.Acima, maxLinhas = if (empilhar) 1 else 2,
            descricao = "Mostrar o vídeo e continuar a música de ${textoTempoVideo(v.paradoEm)}",
        ) { v.mostrar(true) }
    }
    val xis: @Composable () -> Unit = {
        Box(
            Modifier.size(ALVO_VIDEO).toqueVivo().clip(forma).border(BORDA, c.linha, forma)
                .clickable(role = Role.Button, onClick = fechar)
                .semantics { contentDescription = "Fechar o vídeo. Desliga o Ouvir junto." },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icones.Xis, contentDescription = null, tint = c.texto, modifier = Modifier.size(26.dp))
        }
    }
    Column(
        modifier.fillMaxWidth().background(c.barra)
            .drawBehind { drawLine(c.filete, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx()) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            botao(Modifier.weight(1f))
            if (!empilhar) {
                Column(Modifier.clearAndSetSemantics { }) {
                    Text("PARADA", style = estiloCota(13f, 1.15f), color = c.apoio, maxLines = 1, softWrap = false)
                    Text(
                        parada, style = Tipo.apoio.copy(fontSize = spAte(18f, 1.15f), lineHeight = spAte(22f, 1.15f)).numerosFixos(),
                        color = c.texto, maxLines = 1, softWrap = false,
                    )
                }
            }
            xis()
        }
        if (empilhar) {
            Text(
                "A música está parada $parada.", style = Tipo.apoio.copy(fontSize = spAte(16f, 1.3f), lineHeight = spAte(21f, 1.3f)),
                color = c.apoio, modifier = Modifier.clearAndSetSemantics { },
            )
        }
    }
}

/**
 * A linha de estado logo embaixo da barrinha: se a cifra segue a letra ("✓ Seguindo a música"), se desce no
 * tempo da gravação ("No tempo da gravação"), se ainda procura, o erro do vídeo; e o "Acertar" (tocar nele e
 * depois na linha que está tocando agora). [acertando]: esperando o toque na linha (o botão fica aceso).
 */
@Composable
fun LinhaDeEstado(
    v: VideoDaCifra,
    estado: EstadoLetra,
    acertando: Boolean,
    aoAcertar: () -> Unit,
    aoFechar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCores.current
    val erro = v.erro
    val preparando = erro == null && (v.atual == null || v.player == null || (v.tocando && !v.comecou))
    val texto = when {
        erro != null -> erro
        preparando -> "Preparando o vídeo…"
        estado == EstadoLetra.PROCURANDO -> "Procurando a letra com tempo…"
        estado == EstadoLetra.SEGUINDO -> "Seguindo a música"
        else -> "No tempo da gravação"
    }
    val possiveis = listOf("Preparando o vídeo…", "Procurando a letra com tempo…", "Seguindo a música", "No tempo da gravação")
    val seguindo = erro == null && !preparando && estado == EstadoLetra.SEGUINDO
    val emCota = erro == null
    val estCota = estiloCota(14f, 1.2f)
    val estiloErro = Tipo.apoio.copy(fontSize = spAte(16f, 1.3f), lineHeight = spAte(21f, 1.3f))
    Row(
        modifier.fillMaxWidth().background(c.fundo)
            .drawBehind { drawLine(c.filete, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx()) }
            .heightIn(min = ALVO_VIDEO + 12.dp).padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (emCota) {
                val cor = if (seguindo) c.afinado else c.apoio
                Icon(if (seguindo) Icones.Check else Icones.Alvo, contentDescription = null, tint = cor, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                TextoEstavel(
                    texto.uppercase(), possiveis.map { it.uppercase() }, style = estCota, color = cor, maxLinhas = 2,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Text(texto, style = estiloErro, color = c.texto, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }
        if (erro != null) {
            BotaoCartao("Fechar", altura = ALVO_VIDEO, fonte = 17, maxLinhas = 1, descricao = "Fechar o vídeo", onClick = aoFechar)
        } else {
            BotaoAcertar(acertando, habilitado = !preparando && estado != EstadoLetra.PROCURANDO, onClick = aoAcertar)
        }
    }
}

/** "◎ Acertar": aceso (bronze cheio) enquanto espera o toque na linha; outro toque cancela. */
@Composable
private fun BotaoAcertar(acertando: Boolean, habilitado: Boolean, onClick: () -> Unit) {
    val c = LocalCores.current
    val forma = RoundedCornerShape(RAIO_BOTAO)
    val letra130 = LocalDensity.current.fontScale >= 1.3f
    val cor = when {
        !habilitado -> c.apoio.copy(alpha = 0.6f)
        acertando -> c.sobreBronze
        else -> c.texto
    }
    Row(
        Modifier.heightIn(min = ALVO_VIDEO).toqueVivo().clip(forma)
            .background(if (acertando) c.bronze else androidx.compose.ui.graphics.Color.Transparent)
            .border(BORDA, if (acertando) c.bronze else c.linha, forma)
            .clickable(enabled = habilitado, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = if (acertando) "Acertar: toque na linha que está tocando agora. Tocar aqui cancela." else "Acertar a cifra com a música"
                role = Role.Button
                if (!habilitado) disabled()
                onClick { onClick(); true }
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!letra130) {
            Icon(Icones.Alvo, contentDescription = null, tint = cor, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text("Acertar", style = Tipo.botao.copy(fontSize = spAte(18f, 1.3f), lineHeight = spAte(22f, 1.3f)), color = cor, maxLines = 1, softWrap = false)
    }
}
