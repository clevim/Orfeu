package app.orfeu.tuner

import android.annotation.SuppressLint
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

    private val _mic = MutableStateFlow(Microfone.DESLIGADO)
    val mic: StateFlow<Microfone> = _mic

    val instrumento: Instrumento get() = INSTRUMENTOS[_leitura.value.instrumento]
    val afinacao: Afinacao get() = instrumento.afinacoes[_leitura.value.afinacao]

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
    @Volatile private var falouEm = 0L
    /** até quando a frase que está saindo deve durar (teto para ficar surdo se o motor de voz não avisar o fim) */
    @Volatile private var falaAte = 0L
    @Volatile private var ultimaDuracao = 0L
    /** até quando ignorar o microfone (voz ou nota de referência saindo pelo alto-falante) */
    @Volatile private var ignorarAte = 0L
    private var ultimoFalado: Estado? = null

    // Estado da análise (só na thread principal)
    private val historico = ArrayDeque<Double>()
    private var semNota = 0
    private var dentroDesde = 0L
    private var noPonto = false
    private var candidata = -1
    private var candidataVezes = 0
    private var estadoDesde = 0L
    private var tudoDesde = 0L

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
        // o eco da voz ainda chega ao microfone por um instante
        ignorarAte = maxOf(ignorarAte, SystemClock.elapsedRealtime() + 300)
    }

    private fun leituraInicial(): Leitura {
        val i = prefs.getInt("instrumento", 0).coerceIn(0, INSTRUMENTOS.size - 1)
        val a = prefs.getInt("afinacao", 0).coerceIn(0, INSTRUMENTOS[i].afinacoes.size - 1)
        return Leitura(instrumento = i, afinacao = a)
    }

    /** Ajustes que vêm da tela (lá de referência, voz, escolha automática da corda). */
    fun configurar(la: Int, voz: Boolean, automatico: Boolean) {
        if (automatico != this.automatico) { candidata = -1; candidataVezes = 0 }
        this.la = la
        this.automatico = automatico
        if (!voz && this.voz) calar()
        this.voz = voz
    }

    fun escolher(instIdx: Int, afIdx: Int) {
        val i = instIdx.coerceIn(0, INSTRUMENTOS.size - 1)
        val a = afIdx.coerceIn(0, INSTRUMENTOS[i].afinacoes.size - 1)
        val l = _leitura.value
        if (l.instrumento == i && l.afinacao == a) return
        // Cada instrumento guarda a sua afinação ("afinacao_viola", "afinacao_cavaco"): trocar para o violão
        // e voltar não perde o Cebolão nem a Natural. "afinacao" fica por compatibilidade.
        prefs.edit().putInt("instrumento", i).putInt("afinacao", a).putInt("afinacao_${INSTRUMENTOS[i].id}", a).apply()
        esquecer()
        avanco?.cancel()
        // a nota de referência que está tocando é do instrumento de antes
        nota?.cancel()
        _leitura.value = Leitura(instrumento = i, afinacao = a)
    }

    /** Afinação guardada para o instrumento [instIdx] (a última escolhida nele), para trocar de instrumento sem perdê-la. */
    fun afinacaoGuardada(instIdx: Int): Int {
        val i = instIdx.coerceIn(0, INSTRUMENTOS.size - 1)
        val l = _leitura.value
        val guardada = prefs.getInt("afinacao_${INSTRUMENTOS[i].id}", -1)
        val v = if (guardada >= 0) guardada else if (i == l.instrumento) l.afinacao else 0
        return v.coerceIn(0, INSTRUMENTOS[i].afinacoes.size - 1)
    }

    fun escolherCorda(i: Int) {
        avanco?.cancel()
        trocarCorda(i)
    }

    private fun trocarCorda(i: Int) {
        if (i !in afinacao.cordas.indices) return
        esquecer()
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
        _leitura.value = Leitura(instrumento = l.instrumento, afinacao = l.afinacao, festa = l.festa, tocandoNota = l.tocandoNota)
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
        historico.clear()
        semNota = 0
        dentroDesde = 0L
        noPonto = false
        candidata = -1
        candidataVezes = 0
    }

    // ---------------- Microfone ----------------

    fun iniciar() {
        if (gravando?.isActive == true) return
        val anterior = gravando
        gravando = viewModelScope.launch {
            // espera a gravação anterior soltar o microfone antes de abrir outra
            anterior?.cancelAndJoin()
            val canal = Channel<Double>(capacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
            launch(Dispatchers.IO) { ouvir(canal) }
            for (f in canal) processar(f)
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

    @SuppressLint("MissingPermission")
    private fun abrirMicrofone(taxa: Int, bytes: Int, fontes: IntArray): AudioRecord? {
        for (fonte in fontes) {
            val rec = try {
                AudioRecord(fonte, taxa, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bytes)
            } catch (e: Exception) {
                null
            } ?: continue
            if (rec.state == AudioRecord.STATE_INITIALIZED) return rec
            rec.release()
        }
        return null
    }

    /** Roda na thread de fundo: lê o microfone, filtra, detecta e manda a frequência (-1 sem nota, -2 ataque, NaN pausado). */
    private fun CoroutineScope.ouvir(saida: SendChannel<Double>) {
        var fontes = fontesDeAudio(getApplication<Application>())
        while (isActive) {
            val trocar = ouvirCom(saida, fontes)
            if (!trocar) return
            // a fonte só entregou silêncio: tenta a próxima da lista (por último, o microfone comum)
            fontes = fontes.copyOfRange(1, fontes.size)
        }
    }

    /** Devolve true quando a fonte só deu silêncio e vale tentar a próxima. */
    private fun CoroutineScope.ouvirCom(saida: SendChannel<Double>, fontes: IntArray): Boolean {
        val passo = 2048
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
            val ouvido = Ouvido(taxa, inst, laUsado)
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
                if (instrumento !== inst || la != laUsado) {
                    inst = instrumento
                    laUsado = la
                    ouvido.configurar(inst, laUsado)
                }
                val agora = SystemClock.elapsedRealtime()
                if (agora < ignorarAte || (falando && agora < falaAte)) {
                    // o que chega agora é o alto-falante; a janela guardada também tem esse som: começa de novo depois
                    if (!pausado) ouvido.esvaziar()
                    pausado = true
                    saida.trySend(Double.NaN)
                    continue
                }
                pausado = false
                val f = ouvido.ouvir(bloco, n, agora) ?: continue
                saida.trySend(f)
            }
        } catch (e: Exception) {
            falhou = true
        } finally {
            try { rec.stop() } catch (_: Exception) { }
            rec.release()
            if (!trocar) {
                _mic.value = if (falhou) Microfone.FALHOU else Microfone.DESLIGADO
                saida.close()
            }
        }
        return trocar
    }

    // ---------------- Análise (thread principal) ----------------

    private fun processar(f: Double) {
        val agora = SystemClock.elapsedRealtime()
        val atual = _leitura.value
        if (f.isNaN()) {
            esquecer()
            if (atual.soando) _leitura.value = atual.copy(soando = false)
            return
        }
        // deixa a festa de "tudo afinado" na tela um pouco antes de voltar a medir
        if (atual.estado == Estado.TUDO && agora - tudoDesde < 3500) return
        if (f == Acompanhador.ATAQUE) {
            // corda acabou de ser tocada: as leituras de antes não valem para a mediana (não apaga a tela)
            historico.clear()
            return
        }
        if (f <= 0) {
            // uma leitura falha no meio da nota não apaga a tela; só depois de ~0,2 s sem nota
            if (++semNota < 4) return
            esquecer()
            val e = if (atual.estado == Estado.AFINADO || atual.estado == Estado.TUDO) atual.estado else Estado.OUVINDO
            if (e != atual.estado || atual.soando) {
                if (e != atual.estado) estadoDesde = agora
                _leitura.value = atual.copy(estado = e, soando = false)
            }
            return
        }
        semNota = 0
        historico.addLast(f)
        while (historico.size > 5) historico.removeFirst()
        // espera algumas leituras: o ataque da corda engana o detector
        if (historico.size < 3) return
        val mediana = historico.sorted()[historico.size / 2]
        val cordas = afinacao.cordas
        val auto = automaticoAgora
        val av = avaliar(mediana, cordas, la, atual.corda, auto, atual.afinadas)
        if (av.corda != atual.corda) {
            // só troca de corda quando a mesma aparece 3 vezes seguidas
            if (av.corda == candidata) candidataVezes++ else { candidata = av.corda; candidataVezes = 1 }
            if (candidataVezes < 3) return
            dentroDesde = 0L
            noPonto = false
        }
        candidata = -1
        candidataVezes = 0

        val cents = av.cents
        var afinadas = atual.afinadas
        var festa = atual.festa
        val mesmaCorda = av.corda == atual.corda
        val estado: Estado
        if ((noPonto && mesmaCorda && abs(cents) <= 8.0) || (atual.estado == Estado.AFINADO && mesmaCorda && abs(cents) <= 5.0)) {
            // já confirmado no ponto: uma margem maior evita piscar entre afinado e não afinado
            noPonto = true
            estado = Estado.AFINADO
        } else if (abs(cents) <= 5.0) {
            noPonto = false
            if (dentroDesde == 0L) dentroDesde = agora
            if (agora - dentroDesde >= 450) {
                noPonto = true
                estado = Estado.AFINADO
                if (av.corda !in afinadas) {
                    afinadas = afinadas + av.corda
                    festa++
                }
            } else {
                estado = Estado.QUASE
            }
        } else {
            noPonto = false
            dentroDesde = 0L
            estado = if (cents < 0) Estado.GRAVE else Estado.AGUDO
        }
        val acabou = festa != atual.festa && afinadas.size >= cordas.size
        val fim = if (acabou) Estado.TUDO else estado
        if (fim != atual.estado) estadoDesde = agora
        if (acabou) tudoDesde = agora
        val nova = atual.copy(estado = fim, cents = cents, corda = av.corda, afinadas = afinadas, festa = festa, soando = true)
        _leitura.value = nova
        if (festa != atual.festa && !auto && !acabou) agendarAvanco()
        falarSobre(atual, nova, agora)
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
            dizer(Falas.proxima(cordas[prox], instrumento.emPares), agora = SystemClock.elapsedRealtime(), naFila = true)
        }
    }

    // ---------------- Voz ----------------

    private fun falarSobre(antes: Leitura, depois: Leitura, agora: Long) {
        if (!voz || !ttsPronto) return
        val cd = afinacao.cordas[depois.corda]
        val pares = instrumento.emPares
        when {
            depois.estado == Estado.TUDO && antes.estado != Estado.TUDO -> {
                dizer(Falas.TUDO, agora)
                ultimoFalado = Estado.TUDO
            }
            depois.festa != antes.festa -> {
                dizer(Falas.afinada(cd, pares), agora)
                ultimoFalado = Estado.AFINADO
            }
            depois.estado == Estado.GRAVE || depois.estado == Estado.AGUDO -> {
                // fala só quando a pessoa está há um tempo do mesmo lado, e sem repetir à toa
                if (agora - estadoDesde < 1500) return
                if (agora - falouEm < 3500) return
                if (depois.estado == ultimoFalado && agora - falouEm < 9000) return
                dizer(Falas.ajustar(depois.estado == Estado.GRAVE, cd, pares), agora)
                ultimoFalado = depois.estado
            }
            else -> {}
        }
    }

    private fun dizer(frase: String, agora: Long, naFila: Boolean = false) {
        if (!voz || !ttsPronto) return
        val t = tts ?: return
        falando = true
        ultimaDuracao = duracaoDaFala(frase)
        falaAte = if (naFila) maxOf(falaAte, agora) + ultimaDuracao else agora + ultimaDuracao
        falouEm = agora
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
    }

    // ---------------- Nota de referência ----------------

    /** Toca a nota da corda por 2 segundos, para afinar de ouvido. O microfone ignora o som enquanto isso. */
    fun tocarNota(i: Int) {
        val cordas = afinacao.cordas
        if (i !in cordas.indices) return
        val freq = frequencia(cordas[i].midi, la)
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
