package app.orfeu.tuner

import android.app.Application
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * OUVINDO: ainda sem som válido (nunca verde). QUASE: no ponto, esperando firmar.
 * AFINADO: ficou no ponto por um tempo. TUDO: todas as cordas afinadas.
 */
enum class Estado { OUVINDO, GRAVE, AGUDO, QUASE, AFINADO, TUDO }

enum class Microfone { DESLIGADO, LIGADO, FALHOU }

/** Taxas tentadas para o microfone, na ordem. */
internal val TAXAS = intArrayOf(48000, 44100)

/**
 * Fontes de áudio, na ordem de tentativa. UNPROCESSED (sem ganho automático, sem supressão de ruído, sem
 * "melhorias" de voz que cortam as cordas graves) quando o aparelho diz que tem; senão VOICE_RECOGNITION, que
 * costuma vir sem ganho automático. Por último o microfone comum (MIC), para quando as outras só dão silêncio.
 */
fun fontesDeAudio(ctx: Context): IntArray {
    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val semProcessar = try {
        am?.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
    } catch (e: Exception) {
        false
    }
    return fontesDeAudio(semProcessar)
}

fun fontesDeAudio(temUnprocessed: Boolean): IntArray =
    if (temUnprocessed) {
        intArrayOf(MediaRecorder.AudioSource.UNPROCESSED, MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC)
    } else {
        intArrayOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC)
    }

/**
 * Quanto tempo (ms) uma frase leva para ser falada (velocidade 0,9), com folga para o eco. Enquanto isso o
 * microfone é ignorado; o motor de voz avisa o fim antes, quando avisa. Antes o teto fixo era 8 s.
 */
fun duracaoDaFala(frase: String): Long = (700 + frase.length * 85L).coerceAtMost(6000)

/**
 * O que o "Desfazer" do Recomeçar traz de volta. Um segundo toque logo depois (dentro dos 6 s do aviso), sem nada
 * afinado no meio, não apaga o que o primeiro guardou: antes ele virava o "antes" e o Desfazer não trazia nada.
 */
internal fun antesParaDesfazer(atual: Leitura, guardado: Leitura?, agoraMs: Long, recomecouEmMs: Long): Leitura {
    val nada = atual.afinadas.isEmpty() && atual.estado != Estado.TUDO
    return if (nada && guardado != null && agoraMs - recomecouEmMs <= 6000) guardado else atual
}

/** O que a thread do microfone manda para a principal: a frequência (ou SEM_NOTA, ATAQUE, NaN) e se ela é firme. */
internal class Ouvida(val f: Double, val firme: Boolean, val nivel: Float = 0f)

data class Leitura(
    val estado: Estado = Estado.OUVINDO,
    val cents: Double = 0.0,
    val corda: Int = 0,
    val afinadas: Set<Int> = emptySet(),
    /** muda a cada vez que uma corda acaba de afinar, para disparar as faíscas */
    val festa: Int = 0,
    /** true enquanto chega uma nota clara pelo microfone (a corda desenhada vibra) */
    val soando: Boolean = false,
    val instrumento: Int = 0,
    val afinacao: Int = 0,
    /** corda cuja nota de referência está tocando agora, ou -1 */
    val tocandoNota: Int = -1,
    /**
     * Frequência ouvida, já na oitava do alvo (Hz), e a frequência certa da corda (Hz). As duas batem com [cents]:
     * hz = alvoHz × 2^(cents/1200). 0 quando não há nota.
     */
    val hz: Double = 0.0,
    val alvoHz: Double = 0.0,
    /** Nível do som na tela (0 a 1, [nivelNaTela]): quanto a corda desenhada vibra. */
    val nivel: Float = 0f,
    /** Modo livre: qualquer nota, de qualquer instrumento (sem cordas, sem "x de 6 afinadas"). */
    val livre: Boolean = false,
    /** No modo livre: a nota (MIDI) mais perto do que está soando, ou -1 antes da primeira. */
    val notaLivre: Int = -1,
)

/**
 * Afinador. A leitura do microfone e o detector rodam numa thread de fundo (Dispatchers.IO);
 * as frequências chegam por um canal e todo o estado é mexido só na thread principal,
 * então a tela, os toques e o áudio nunca disputam as mesmas variáveis.
 */
class AfinadorVM(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("afinador", Context.MODE_PRIVATE)

    private val _leitura = MutableStateFlow(leituraInicial())
    val leitura: StateFlow<Leitura> = _leitura

    /** Rastro do ponteiro (últimos ~3 s de desvio, com cortes), para o gráfico de baixo da roseta. */
    private val rastro = Rastro()
    private val _rastro = MutableStateFlow(FloatArray(0))
    val rastroPontos: StateFlow<FloatArray> = _rastro

    private val _mic = MutableStateFlow(Microfone.DESLIGADO)
    val mic: StateFlow<Microfone> = _mic

    val instrumento: Instrumento get() = INSTRUMENTOS[_leitura.value.instrumento.coerceIn(0, INSTRUMENTOS.size - 1)]
    val afinacao: Afinacao get() = instrumento.afinacoes[_leitura.value.afinacao.coerceIn(0, instrumento.afinacoes.size - 1)]

    @Volatile private var la = 440
    private var automatico = true

    /**
     * Acha a corda sozinho? Na viola, não: os pares repetem notas (Si no 5º e no 2º, Mi no 4º e no 1º) e o
     * afinador confundia um par com o outro. Lá começa no modo manual, que passa sozinho para o próximo par.
     */
    val automaticoAgora: Boolean get() = automatico && !instrumento.emPares

    /** Como estava antes do último "Recomeçar" (para o Desfazer). */
    private var antesDeRecomecar: Leitura? = null
    private var recomecouEm = 0L
    private var voz = true

    private var gravando: Job? = null
    private var avanco: Job? = null
    private var nota: Job? = null
    private var notaVez = 0

    // Voz
    private var tts: TextToSpeech? = null
    private var ttsPronto = false
    @Volatile private var falando = false
    /** até quando a frase que está saindo deve durar (teto para ficar surdo se o motor de voz não avisar o fim) */
    @Volatile private var falaAte = 0L
    @Volatile private var ultimaDuracao = 0L
    /** até quando ignorar o microfone (a nota de referência saindo pelo alto-falante) */
    @Volatile private var ignorarAte = 0L
    /** até quando o eco da voz ainda está na sala (o corte por cima continua valendo) */
    @Volatile private var vozEcoAte = 0L
    /** a fala foi cortada porque a pessoa tocou por cima: o aviso de fim do motor não traz o eco de volta */
    @Volatile private var cortou = false
    /** Quando falar: só com a corda parada, uma vez por mudança ([Locutor]). Só na thread principal. */
    private val locutor = Locutor()

    // Estado da análise (só na thread principal)
    private val analisador = Analisador()

    init {
        tts = TextToSpeech(app) { st ->
            if (st == TextToSpeech.SUCCESS) {
                val t = tts
                if (t != null) {
                    var r = t.setLanguage(Locale.forLanguageTag("pt-BR"))
                    if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) r = t.setLanguage(Locale.forLanguageTag("pt"))
                    ttsPronto = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
                    t.setSpeechRate(0.9f)
                    t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            falando = true
                            // o motor pode demorar a começar: a contagem vale a partir de quando a voz sai de fato
                            falaAte = maxOf(falaAte, SystemClock.elapsedRealtime() + ultimaDuracao)
                        }
                        override fun onDone(utteranceId: String?) { acabouDeFalar() }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) { acabouDeFalar() }
                        override fun onStop(utteranceId: String?, interrupted: Boolean) { acabouDeFalar() }
                    })
                }
            }
        }
    }

    private fun acabouDeFalar() {
        falando = false
        // o eco da voz ainda chega ao microfone por um instante (menos quando a pessoa já cortou a voz tocando)
        if (!cortou) vozEcoAte = maxOf(vozEcoAte, SystemClock.elapsedRealtime() + 300)
    }

    private fun leituraInicial(): Leitura {
        val gravado = prefs.getInt("instrumento", 0)
        // instrumento desligado (o cavaquinho, por enquanto) ou gravação estragada: abre no violão
        val i = instrumentoValido(gravado)
        val a = if (i == gravado) prefs.getInt("afinacao", 0) else prefs.getInt("afinacao_${INSTRUMENTOS[i].id}", 0)
        return Leitura(instrumento = i, afinacao = a.coerceIn(0, INSTRUMENTOS[i].afinacoes.size - 1), livre = prefs.getInt("livre", 0) == 1)
    }

    /** Ajustes que vêm da tela (lá de referência, voz, escolha automática da corda). */
    fun configurar(la: Int, voz: Boolean, automatico: Boolean) {
        if (automatico != this.automatico) analisador.esquecerCandidata()
        this.la = la
        this.automatico = automatico
        if (!voz && this.voz) { calar(); locutor.calar() }
        this.voz = voz
    }

    fun escolher(instIdx: Int, afIdx: Int) {
        val i = instrumentoValido(instIdx)
        val a = afIdx.coerceIn(0, INSTRUMENTOS[i].afinacoes.size - 1)
        val l = _leitura.value
        if (l.instrumento == i && l.afinacao == a && !l.livre) return
        // Cada instrumento guarda a sua afinação ("afinacao_viola", "afinacao_cavaco"): trocar para o violão
        // e voltar não perde o Cebolão nem a Natural. "afinacao" fica por compatibilidade.
        prefs.edit().putInt("instrumento", i).putInt("afinacao", a).putInt("afinacao_${INSTRUMENTOS[i].id}", a).putInt("livre", 0).apply()
        esquecer()
        avanco?.cancel()
        // a nota de referência que está tocando é do instrumento de antes
        nota?.cancel()
        _leitura.value = Leitura(instrumento = i, afinacao = a)
    }

    /**
     * Liga ou desliga o modo livre (qualquer nota). O instrumento e a afinação continuam guardados: ao desligar,
     * a tela volta para as mesmas cordas, sem as afinadas (podem ter sido mexidas no meio).
     */
    fun modoLivre(ligar: Boolean) {
        val l = _leitura.value
        if (l.livre == ligar) return
        prefs.edit().putInt("livre", if (ligar) 1 else 0).apply()
        esquecer()
        avanco?.cancel()
        nota?.cancel()
        _leitura.value = Leitura(instrumento = l.instrumento, afinacao = l.afinacao, livre = ligar)
    }

    /** Afinação guardada para o instrumento [instIdx] (a última escolhida nele), para trocar de instrumento sem perdê-la. */
    fun afinacaoGuardada(instIdx: Int): Int {
        val i = instrumentoValido(instIdx)
        val l = _leitura.value
        val guardada = prefs.getInt("afinacao_${INSTRUMENTOS[i].id}", -1)
        val v = if (guardada >= 0) guardada else if (i == l.instrumento) l.afinacao else 0
        return v.coerceIn(0, INSTRUMENTOS[i].afinacoes.size - 1)
    }

    fun escolherCorda(i: Int) {
        avanco?.cancel()
        locutor.esquecer()
        trocarCorda(i)
    }

    private fun trocarCorda(i: Int) {
        if (i !in afinacao.cordas.indices) return
        analisador.esquecer()
        rastro.limpar()
        _rastro.value = FloatArray(0)
        _leitura.value = _leitura.value.copy(corda = i, estado = Estado.OUVINDO, soando = false, cents = 0.0)
    }

    fun recomecar() {
        avanco?.cancel()
        esquecer()
        val l = _leitura.value
        // Dois toques seguidos no "Recomeçar" não apagam o que o Desfazer traz de volta: o segundo não tinha
        // nada afinado e virava o "antes".
        val agora = SystemClock.elapsedRealtime()
        antesDeRecomecar = antesParaDesfazer(l, antesDeRecomecar, agora, recomecouEm)
        recomecouEm = agora
        _leitura.value = Leitura(instrumento = l.instrumento, afinacao = l.afinacao, festa = l.festa, tocandoNota = l.tocandoNota, livre = l.livre)
    }

    /** Desfaz o último "Recomeçar": as cordas que já estavam afinadas voltam (só no mesmo instrumento). */
    fun desfazerRecomecar() {
        val a = antesDeRecomecar ?: return
        antesDeRecomecar = null
        val l = _leitura.value
        if (a.instrumento != l.instrumento || a.afinacao != l.afinacao) return
        esquecer()
        val tudo = a.afinadas.size >= afinacao.cordas.size
        _leitura.value = l.copy(
            afinadas = a.afinadas, corda = a.corda, estado = if (tudo) Estado.TUDO else Estado.OUVINDO, soando = false, cents = 0.0,
        )
    }

    private fun esquecer() {
        analisador.esquecer()
        locutor.esquecer()
        rastro.limpar()
        _rastro.value = FloatArray(0)
    }

    // ---------------- Microfone ----------------

    fun iniciar() {
        if (gravando?.isActive == true) return
        val anterior = gravando
        gravando = viewModelScope.launch {
            // espera a gravação anterior soltar o microfone antes de abrir outra
            anterior?.cancelAndJoin()
            val canal = Channel<Ouvida>(capacity = 32, onBufferOverflow = BufferOverflow.DROP_OLDEST)
            launch(Dispatchers.IO) { ouvir(canal) }
            for (o in canal) processar(o.f, o.firme, o.nivel)
        }
    }

    fun parar() {
        gravando?.cancel()
        avanco?.cancel()
        // a nota de referência não continua tocando depois de sair da aba ou de ir para o fundo
        nota?.cancel()
        calar()
        esquecer()
        val l = _leitura.value
        if (l.estado == Estado.GRAVE || l.estado == Estado.AGUDO || l.estado == Estado.QUASE || l.soando) {
            _leitura.value = l.copy(estado = if (l.estado == Estado.AFINADO || l.estado == Estado.TUDO) l.estado else Estado.OUVINDO, soando = false)
        }
    }

    /** Roda na thread de fundo: lê o microfone, filtra, detecta e manda a frequência (-1 sem nota, -2 ataque, NaN pausado). */
    private fun CoroutineScope.ouvir(saida: SendChannel<Ouvida>) {
        var fontes = fontesDeAudio(getApplication<Application>())
        while (isActive) {
            val trocar = ouvirCom(saida, fontes)
            if (!trocar) return
            // a fonte só entregou silêncio: tenta a próxima da lista (por último, o microfone comum)
            fontes = fontes.copyOfRange(1, fontes.size)
        }
    }

    /** Devolve true quando a fonte só deu silêncio e vale tentar a próxima. */
    private fun CoroutineScope.ouvirCom(saida: SendChannel<Ouvida>, fontes: IntArray): Boolean {
        // Uma leitura a cada 1024 amostras (~21 ms): a janela continua de ~85 ms, mas a primeira leitura chega
        // ~0,15 s depois do toque (com 2048 eram ~0,3 s) e o alisamento tem o dobro de leituras para trabalhar.
        val passo = 1024
        // 48 kHz é a taxa nativa da maioria dos celulares (sem reamostragem no caminho); 44,1 kHz de reserva
        var taxa = 0
        var rec: AudioRecord? = null
        for (t in TAXAS) {
            val minBuf = AudioRecord.getMinBufferSize(t, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (minBuf <= 0) continue
            rec = abrirMicrofone(t, maxOf(minBuf, t), fontes)
            if (rec != null) { taxa = t; break }
        }
        if (rec == null) {
            _mic.value = Microfone.FALHOU
            saida.close()
            return false
        }
        var falhou = false
        var trocar = false
        var pico = 0f
        val inicio = SystemClock.elapsedRealtime()
        val podeTrocar = fontes.size > 1
        try {
            rec.startRecording()
            if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                falhou = true
                return false
            }
            _mic.value = Microfone.LIGADO
            var inst = instrumento
            var laUsado = la
            var livreUsado = _leitura.value.livre
            val ouvido = Ouvido(taxa, inst, laUsado)
            val corte = CorteDaVoz(taxa)
            if (livreUsado) ouvido.configurar(faixaLivre(laUsado))
            val curta = ShortArray(passo)
            val bloco = FloatArray(passo)
            var erros = 0
            var pausado = false
            while (isActive) {
                val n = rec.read(curta, 0, passo)
                if (n <= 0) {
                    // erro do microfone (ou outro app tomou): não fica girando em vão
                    if (++erros >= 10) { falhou = true; break }
                    Thread.sleep(30)
                    continue
                }
                erros = 0
                for (i in 0 until n) {
                    bloco[i] = curta[i] / 32768f
                    val a = kotlin.math.abs(bloco[i])
                    if (a > pico) pico = a
                }
                // 2 s de silêncio absoluto (zeros) = a fonte não entrega áudio neste celular
                if (podeTrocar && pico < 0.0005f && SystemClock.elapsedRealtime() - inicio > 2000) { trocar = true; break }
                val livre = _leitura.value.livre
                if (instrumento !== inst || la != laUsado || livre != livreUsado) {
                    inst = instrumento
                    laUsado = la
                    livreUsado = livre
                    if (livre) ouvido.configurar(faixaLivre(laUsado)) else ouvido.configurar(inst, laUsado)
                }
                val agora = SystemClock.elapsedRealtime()
                // a nota de referência: surdo até ela acabar (a pessoa compara de ouvido)
                val nota = agora < ignorarAte
                // a voz: surdo só até a pessoa tocar por cima dela (o corte ouve o tempo todo, inclusive o ambiente)
                val vozSaindo = !nota && ((falando && agora < falaAte) || agora < vozEcoAte)
                val porCima = !nota && corte.ouvir(bloco, n, vozSaindo)
                if (porCima) cortarVoz()
                if (nota || (vozSaindo && !porCima)) {
                    // o que chega agora é o alto-falante; a janela guardada também tem esse som: começa de novo depois
                    if (!pausado) ouvido.esvaziar()
                    pausado = true
                    saida.trySend(Ouvida(Double.NaN, false))
                    continue
                }
                pausado = false
                val f = ouvido.ouvir(bloco, n, agora) ?: continue
                saida.trySend(Ouvida(f, ouvido.firme, nivelNaTela(ouvido.ultima.nivel)))
            }
        } catch (t: Throwable) {
            // o microfone pode falhar de jeitos que não são Exception (biblioteca do aparelho): nunca fecha o app,
            // como na escuta do "Tocar o acorde" (aqui não há ponto de suspensão, então não chega CancellationException)
            falhou = true
        } finally {
            try { rec.stop() } catch (_: Throwable) { }
            try { rec.release() } catch (_: Throwable) { }
            if (!trocar) {
                _mic.value = if (falhou) Microfone.FALHOU else Microfone.DESLIGADO
                saida.close()
            }
        }
        return trocar
    }

    // ---------------- Análise (thread principal) ----------------

    private fun processar(f: Double, firme: Boolean, nivel: Float) {
        val atual = _leitura.value
        val auto = automaticoAgora
        val agora = SystemClock.elapsedRealtime()
        val nova = analisador.passo(f, agora, atual, afinacao.cordas, la, auto, firme, nivel)
        if (nova != null) {
            _leitura.value = nova
            anotarRastro(atual, nova)
            if (nova.soando) {
                val acabou = nova.estado == Estado.TUDO && atual.estado != Estado.TUDO
                if (nova.festa != atual.festa && !auto && !acabou && !nova.livre) agendarAvanco()
            }
        }
        // a voz decide a cada leitura (também no silêncio, que é quando ela fala)
        falarSobre(atual, nova ?: atual, agora)
    }

    private fun anotarRastro(antes: Leitura, depois: Leitura) {
        if (!depois.soando) {
            if (rastro.quantos == 0) return
            rastro.cortar()
        } else {
            // outra corda (ou outra nota no modo livre): o traço não liga uma na outra
            if (antes.soando && (antes.corda != depois.corda || antes.notaLivre != depois.notaLivre)) rastro.cortar()
            rastro.anotar(depois.cents)
        }
        _rastro.value = rastro.copia()
    }

    /** No modo manual, depois de afinar uma corda, passa sozinho para a próxima que falta. */
    private fun agendarAvanco() {
        avanco?.cancel()
        val l0 = _leitura.value
        avanco = viewModelScope.launch {
            delay(1600)
            val l = _leitura.value
            if (l.instrumento != l0.instrumento || l.afinacao != l0.afinacao || l.corda != l0.corda) return@launch
            val cordas = afinacao.cordas
            val prox = (1..cordas.size).map { (l.corda + it) % cordas.size }.firstOrNull { it !in l.afinadas } ?: return@launch
            trocarCorda(prox)
            if (!voz || !ttsPronto) return@launch
            val agora = SystemClock.elapsedRealtime()
            val frase = locutor.juntar(
                Locutor.Recado("proxima|$prox", Falas.proxima(cordas[prox], instrumento.emPares), acontecimento = true), agora,
                podeFalar = !falandoAgora(agora),
            )
            if (frase != null) dizer(frase, agora)
        }
    }

    // ---------------- Voz ----------------

    private fun falandoAgora(agora: Long) = (falando && agora < falaAte) || agora < vozEcoAte

    /**
     * A voz: o [Locutor] guarda o recado enquanto a corda soa e fala só depois que ela parou (e uma vez por
     * mudança). Antes falava no meio do toque ("aperte" a cada 3,5 s) e o microfone ficava surdo a frase toda.
     */
    private fun falarSobre(antes: Leitura, depois: Leitura, agora: Long) {
        if (!voz || !ttsPronto) return
        val (recado, manter) = recadoDoAfinador(antes, depois, agora, analisador.estadoDesde, afinacao.cordas, instrumento.emPares)
        // enquanto a voz fala, conta como "soando": a próxima frase espera ela acabar e mais um silêncio
        val frase = locutor.leitura(depois.soando || falandoAgora(agora), recado, agora, manter) ?: return
        dizer(frase, agora)
    }

    /** A pessoa começou a tocar por cima da voz ([CorteDaVoz]): cala na hora e o microfone volta a ouvir já. */
    private fun cortarVoz() {
        cortou = true
        try { tts?.stop() } catch (_: Exception) { }
        falando = false
        falaAte = 0L
        vozEcoAte = 0L
    }

    private fun dizer(frase: String, agora: Long, naFila: Boolean = false) {
        if (!voz || !ttsPronto) return
        val t = tts ?: return
        cortou = false
        falando = true
        ultimaDuracao = duracaoDaFala(frase)
        falaAte = if (naFila) maxOf(falaAte, agora) + ultimaDuracao else agora + ultimaDuracao
        val r = try {
            t.speak(frase, if (naFila) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH, null, "orfeu-$agora")
        } catch (e: Exception) {
            TextToSpeech.ERROR
        }
        // A voz não saiu (motor de voz ocupado ou sem português): o microfone não pode ficar surdo 8 s à toa.
        if (r != TextToSpeech.SUCCESS) falando = false
    }

    private fun calar() {
        try { tts?.stop() } catch (_: Exception) { }
        falando = false
        falaAte = 0L
        vozEcoAte = 0L
    }

    // ---------------- Nota de referência ----------------

    /** Toca a nota da corda por 2 segundos, para afinar de ouvido. O microfone ignora o som enquanto isso. */
    fun tocarNota(i: Int) {
        val cordas = afinacao.cordas
        val livre = _leitura.value.livre
        // no modo livre, toca a última nota ouvida (i é ignorado)
        val midi = if (livre) _leitura.value.notaLivre else cordas.getOrNull(i)?.midi ?: return
        if (midi < 0) return
        val freq = frequencia(midi, la)
        val taxa = 44100
        val n = taxa * 2
        nota?.cancel()
        calar()
        val vez = ++notaVez
        ignorarAte = SystemClock.elapsedRealtime() + 2600
        esquecer()
        _leitura.value = _leitura.value.copy(tocandoNota = i, soando = false)
        nota = viewModelScope.launch {
            var track: AudioTrack? = null
            try {
                val dados = withContext(Dispatchers.Default) {
                    ShortArray(n) { k ->
                        val env = minOf(1.0, k / 2000.0) * minOf(1.0, (n - k) / 6000.0)
                        val v = sin(2 * PI * freq * k / taxa) * 0.6 + sin(4 * PI * freq * k / taxa) * 0.2
                        (v * env * 0.7 * Short.MAX_VALUE).toInt().toShort()
                    }
                }
                track = try {
                    AudioTrack.Builder()
                        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(taxa).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setBufferSizeInBytes(n * 2)
                        .build()
                } catch (e: Exception) {
                    null
                }
                if (track != null) {
                    try {
                        track.write(dados, 0, n)
                        track.play()
                    } catch (_: Exception) { }
                    delay(2200)
                }
            } finally {
                val t = track
                if (t != null) {
                    try { t.stop() } catch (_: Exception) { }
                    t.release()
                }
                if (notaVez == vez) _leitura.value = _leitura.value.copy(tocandoNota = -1)
            }
        }
    }

    override fun onCleared() {
        parar()
        nota?.cancel()
        tts?.shutdown()
        tts = null
        super.onCleared()
    }
}
