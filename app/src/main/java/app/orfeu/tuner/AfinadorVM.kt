package app.orfeu.tuner

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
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

    private var la = 440
    private var automatico = true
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
                        override fun onStart(utteranceId: String?) { falando = true }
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
        prefs.edit().putInt("instrumento", i).putInt("afinacao", a).apply()
        esquecer()
        avanco?.cancel()
        _leitura.value = Leitura(instrumento = i, afinacao = a)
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
        _leitura.value = Leitura(instrumento = l.instrumento, afinacao = l.afinacao, festa = l.festa)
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

    /** Roda na thread de fundo: lê o microfone, filtra, detecta e manda a frequência (-1 sem nota, NaN pausado). */
    private fun CoroutineScope.ouvir(saida: SendChannel<Double>) {
        val taxa = 44100
        val minBuf = AudioRecord.getMinBufferSize(taxa, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        // VOICE_RECOGNITION costuma vir sem controle automático de ganho e sem redução de ruído,
        // mas em alguns celulares ela entrega só silêncio: aí o laço reabre com o microfone comum (MIC).
        var fontes = intArrayOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC)
        while (isActive) {
            val trocar = ouvirCom(saida, taxa, minBuf, fontes)
            if (!trocar) return
            fontes = intArrayOf(MediaRecorder.AudioSource.MIC)
        }
    }

    /** Devolve true quando a fonte só deu silêncio e vale tentar o microfone comum. */
    private fun CoroutineScope.ouvirCom(saida: SendChannel<Double>, taxa: Int, minBuf: Int, fontes: IntArray): Boolean {
        val tam = 4096
        val passo = 2048
        val rec = if (minBuf > 0) abrirMicrofone(taxa, maxOf(minBuf, taxa), fontes) else null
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
            val detector = Detector(taxa)
            val filtro = Filtro(taxa)
            val curta = ShortArray(passo)
            val bloco = FloatArray(passo)
            val janela = FloatArray(tam)
            var cheio = 0
            var ruido = 0.002f
            var erros = 0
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
                filtro.aplicar(bloco, n)
                System.arraycopy(janela, n, janela, 0, tam - n)
                System.arraycopy(bloco, 0, janela, tam - n, n)
                cheio = minOf(tam, cheio + n)
                if (cheio < tam) continue
                val agora = SystemClock.elapsedRealtime()
                if (agora < ignorarAte || (falando && agora - falouEm < 8000)) {
                    saida.trySend(Double.NaN)
                    continue
                }
                val vol = detector.volume(janela, tam - n, tam)
                val f = if (vol > maxOf(0.004f, ruido * 2.5f)) detector.detectar(janela) else -1.0
                // nível do ruído do ambiente: desce rápido, sobe devagar e só quando não há nota
                if (f <= 0) ruido = if (vol < ruido) vol else ruido * 0.97f + vol * 0.03f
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
        val av = avaliar(mediana, cordas, la, atual.corda, automatico, atual.afinadas)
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
        if (festa != atual.festa && !automatico && !acabou) agendarAvanco()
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
            val cd = cordas[prox]
            dizer("Agora, a ${ordinal(cd.numero)} corda, ${cd.nome}.", agora = SystemClock.elapsedRealtime(), naFila = true)
        }
    }

    // ---------------- Voz ----------------

    private fun falarSobre(antes: Leitura, depois: Leitura, agora: Long) {
        if (!voz || !ttsPronto) return
        val nome = afinacao.cordas[depois.corda].nome
        when {
            depois.estado == Estado.TUDO && antes.estado != Estado.TUDO -> {
                dizer("Tudo afinado. Bom som!", agora)
                ultimoFalado = Estado.TUDO
            }
            depois.festa != antes.festa -> {
                dizer("Corda $nome afinada.", agora)
                ultimoFalado = Estado.AFINADO
            }
            depois.estado == Estado.GRAVE || depois.estado == Estado.AGUDO -> {
                // fala só quando a pessoa está há um tempo do mesmo lado, e sem repetir à toa
                if (agora - estadoDesde < 1500) return
                if (agora - falouEm < 3500) return
                if (depois.estado == ultimoFalado && agora - falouEm < 9000) return
                dizer(if (depois.estado == Estado.GRAVE) "Aperte um pouco a corda $nome." else "Afrouxe um pouco a corda $nome.", agora)
                ultimoFalado = depois.estado
            }
            else -> {}
        }
    }

    private fun dizer(frase: String, agora: Long, naFila: Boolean = false) {
        if (!voz || !ttsPronto) return
        val t = tts ?: return
        falando = true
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
