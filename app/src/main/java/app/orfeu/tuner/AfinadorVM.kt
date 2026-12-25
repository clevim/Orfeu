package app.orfeu.tuner

import android.annotation.SuppressLint
import android.app.Application
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class Estado { OUVINDO, GRAVE, AGUDO, AFINADO, TUDO }

data class Leitura(
    val estado: Estado = Estado.OUVINDO,
    val cents: Double = 0.0,
    val corda: Int = 0,
    val afinadas: Set<Int> = emptySet(),
    /** muda a cada vez que uma corda acaba de afinar, para disparar as faíscas */
    val festa: Int = 0,
)

class AfinadorVM(app: Application) : AndroidViewModel(app) {
    private val _leitura = MutableStateFlow(Leitura())
    val leitura: StateFlow<Leitura> = _leitura

    var instrumento = INSTRUMENTOS[0]; private set
    var afinacao = instrumento.afinacoes[0]; private set
    var la = 440
    var automatico = true
    var voz = true

    private var gravando: Job? = null
    private var tts: TextToSpeech? = null
    private var ttsPronto = false
    private var ultimaFala = 0L
    private var ultimoEstadoFalado: Estado? = null
    private var dentroDesde = 0L
    private val historico = ArrayDeque<Double>()

    init {
        tts = TextToSpeech(app) { st ->
            if (st == TextToSpeech.SUCCESS) {
                tts?.setLanguage(Locale("pt", "BR"))
                ttsPronto = true
            }
        }
    }

    fun escolher(inst: Instrumento, af: Afinacao) {
        instrumento = inst; afinacao = af
        _leitura.value = Leitura()
        historico.clear()
    }

    fun escolherCorda(i: Int) {
        _leitura.value = _leitura.value.copy(corda = i, estado = Estado.OUVINDO)
        historico.clear()
    }

    fun recomecar() { _leitura.value = Leitura() }

    @SuppressLint("MissingPermission")
    fun iniciar() {
        if (gravando?.isActive == true) return
        gravando = viewModelScope.launch(Dispatchers.Default) {
            val taxa = 44100
            val tam = 4096
            val minBuf = AudioRecord.getMinBufferSize(taxa, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val rec = try {
                AudioRecord(MediaRecorder.AudioSource.MIC, taxa, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, tam * 2))
            } catch (e: Exception) { return@launch }
            if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); return@launch }
            val detector = Detector(taxa)
            val leituraCurta = ShortArray(tam / 2)
            val janela = FloatArray(tam)
            rec.startRecording()
            try {
                while (isActive) {
                    val n = rec.read(leituraCurta, 0, leituraCurta.size)
                    if (n <= 0) continue
                    System.arraycopy(janela, n, janela, 0, tam - n)
                    for (i in 0 until n) janela[tam - n + i] = leituraCurta[i] / 32768f
                    val vol = detector.volume(janela)
                    val f = if (vol > 0.008f) detector.detectar(janela) else -1.0
                    processar(f)
                }
            } finally {
                rec.stop(); rec.release()
            }
        }
    }

    fun parar() { gravando?.cancel(); gravando = null }

    private fun processar(f: Double) {
        val atual = _leitura.value
        if (atual.estado == Estado.TUDO) return
        val agora = System.currentTimeMillis()
        if (f <= 0) {
            historico.clear()
            if (atual.estado != Estado.AFINADO) _leitura.value = atual.copy(estado = Estado.OUVINDO)
            dentroDesde = 0
            return
        }
        historico.addLast(f)
        while (historico.size > 5) historico.removeFirst()
        val mediana = historico.sorted()[historico.size / 2]
        val cordas = afinacao.cordas
        val corda = if (automatico) cordaMaisProxima(mediana, cordas, la, instrumento.emPares, atual.corda) else atual.corda
        val cents = desvio(mediana, cordas[corda], la, instrumento.emPares)
        var afinadas = atual.afinadas
        var festa = atual.festa
        val estado = when {
            abs(cents) <= 5 -> {
                if (dentroDesde == 0L) dentroDesde = agora
                if (agora - dentroDesde > 450 && corda !in afinadas) { afinadas = afinadas + corda; festa++ }
                if (agora - dentroDesde > 450) Estado.AFINADO else if (cents < 0) Estado.GRAVE else Estado.AGUDO
            }
            cents < 0 -> { dentroDesde = 0; Estado.GRAVE }
            else -> { dentroDesde = 0; Estado.AGUDO }
        }
        val fim = afinadas.size == cordas.size
        _leitura.value = atual.copy(estado = if (fim) Estado.TUDO else estado, cents = cents, corda = corda, afinadas = afinadas, festa = festa)
        if (festa != atual.festa && !automatico && !fim) {
            viewModelScope.launch {
                delay(1400)
                val l = _leitura.value
                val prox = (1..cordas.size).map { (l.corda + it) % cordas.size }.firstOrNull { it !in l.afinadas }
                if (prox != null) escolherCorda(prox)
            }
        }
        falar(if (fim) Estado.TUDO else estado, cordas[corda].nome, agora)
    }

    private fun falar(e: Estado, nota: String, agora: Long) {
        if (!voz || !ttsPronto) return
        if (e == ultimoEstadoFalado && agora - ultimaFala < 4000) return
        if (agora - ultimaFala < 1800) return
        val frase = when (e) {
            Estado.GRAVE -> "Aperte um pouco a corda $nota"
            Estado.AGUDO -> "Afrouxe um pouco a corda $nota"
            Estado.AFINADO -> "Afinado"
            Estado.TUDO -> "Tudo afinado. Bom som!"
            Estado.OUVINDO -> return
        }
        ultimaFala = agora; ultimoEstadoFalado = e
        tts?.speak(frase, TextToSpeech.QUEUE_FLUSH, null, "orfeu")
    }

    /** Toca a nota da corda por 2 segundos, para afinar de ouvido. */
    fun tocarNota(i: Int) {
        val freq = frequencia(afinacao.cordas[i].midi, la)
        viewModelScope.launch(Dispatchers.Default) {
            val taxa = 44100
            val n = taxa * 2
            val dados = ShortArray(n)
            for (k in 0 until n) {
                val env = minOf(1.0, k / 2000.0) * minOf(1.0, (n - k) / 6000.0)
                val v = sin(2 * PI * freq * k / taxa) * 0.6 + sin(4 * PI * freq * k / taxa) * 0.2
                dados[k] = (v * env * 0.7 * Short.MAX_VALUE).toInt().toShort()
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(taxa).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(n * 2)
                .build()
            track.write(dados, 0, n)
            track.play()
            delay(2200)
            track.release()
        }
    }

    override fun onCleared() {
        parar()
        tts?.shutdown()
        super.onCleared()
    }
}
