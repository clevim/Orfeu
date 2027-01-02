package app.orfeu.learn

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Toca o PCM feito pelo [Som] com um AudioTrack estático (o compasso inteiro de uma vez, em laço exato:
 * o metrônomo não escorrega). Um som por vez: tocar outro para o anterior. Sempre na thread principal.
 */
class Tocador {
    private var faixa: AudioTrack? = null
    private var tamanho = 1

    /** Toca [pcm]; com [laco], repete sem parar até [parar]. Devolve false se o celular recusou o som. */
    fun tocar(pcm: ShortArray, laco: Boolean = false): Boolean {
        parar()
        if (pcm.isEmpty()) return false
        val t = try {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(Som.TAXA).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
        } catch (e: Exception) {
            return false
        }
        return try {
            t.write(pcm, 0, pcm.size)
            if (laco) t.setLoopPoints(0, pcm.size, -1)
            t.play()
            faixa = t
            tamanho = pcm.size
            true
        } catch (e: Exception) {
            try { t.release() } catch (_: Exception) { }
            false
        }
    }

    /** Amostras tocadas desde o começo do laço (para acender a fatia certa na tela); -1 se nada toca. */
    val posicao: Long
        get() {
            val t = faixa ?: return -1
            return try {
                (t.playbackHeadPosition.toLong() and 0xFFFFFFFFL) % tamanho
            } catch (e: Exception) {
                -1
            }
        }

    val tocando: Boolean get() = faixa != null

    fun parar() {
        val t = faixa ?: return
        faixa = null
        try { t.pause(); t.flush(); t.stop() } catch (_: Exception) { }
        try { t.release() } catch (_: Exception) { }
    }
}

/** Um ponto do que está soando no laço: o compasso [compasso] (contado de 0), a [amostra] dentro dele e o [bpm] dele. */
data class Ponto(val compasso: Int, val amostra: Int, val bpm: Int)

/**
 * A agenda do [Laco]: onde começa cada compasso já mandado para o som (em amostras desde o começo).
 * Os compassos podem ter tamanhos diferentes (o andamento sobe aos poucos), por isso se anota um por um.
 * Só contas (testada sem Android); usada por duas threads, por isso tudo sincronizado.
 */
class Agenda {
    private val itens = ArrayDeque<LongArray>()

    @Synchronized
    fun anotar(compasso: Int, inicio: Long, tamanho: Int, bpm: Int) {
        itens.addLast(longArrayOf(compasso.toLong(), inicio, tamanho.toLong(), bpm.toLong()))
        while (itens.size > GUARDA) itens.removeFirst()
    }

    /** O que soa na amostra [amostra] (contada desde o começo); null antes do primeiro ou depois do último anotado. */
    @Synchronized
    fun onde(amostra: Long): Ponto? {
        for (i in itens.indices.reversed()) {
            val e = itens[i]
            if (amostra >= e[1]) return if (amostra - e[1] < e[2]) Ponto(e[0].toInt(), (amostra - e[1]).toInt(), e[3].toInt()) else null
        }
        return null
    }

    private companion object {
        const val GUARDA = 32
    }
}

/**
 * Laço de compassos que podem mudar no caminho (o acorde troca, o andamento sobe): uma thread escreve compasso
 * depois de compasso num AudioTrack em fluxo, pedindo cada um a [fonte] na hora (um pouco antes de tocar). Assim a
 * troca de acorde e o andamento novo entram no compasso seguinte, sem parar o som. Um laço por vez: tocar de novo
 * para o anterior. A escrita nunca bloqueia (WRITE_NON_BLOCKING), então [parar] cala na hora e a thread sai sozinha.
 */
class Laco {
    private class Corrida(val faixa: AudioTrack, val agenda: Agenda) {
        @Volatile var viva = true
    }

    private var atual: Corrida? = null
    private val trava = Any()

    /**
     * Começa a tocar. [fonte] recebe o número do compasso (0, 1, 2...) e devolve o compasso e o andamento dele;
     * é chamada na thread do som. Devolve false se o celular recusou o som.
     */
    fun tocar(fonte: (Int) -> Pair<ShortArray, Int>): Boolean {
        parar()
        val minimo = AudioTrack.getMinBufferSize(Som.TAXA, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        // 0,3 s de folga: dá tempo de montar o próximo compasso sem o som falhar, e a mudança entra logo
        val bytes = maxOf(minimo, Som.TAXA * 2 * 3 / 10)
        val t = try {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(Som.TAXA).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bytes)
                .build()
        } catch (e: Exception) {
            return false
        }
        val c = Corrida(t, Agenda())
        try {
            t.play()
        } catch (e: Exception) {
            try { t.release() } catch (_: Exception) { }
            return false
        }
        atual = c
        Thread({ escrever(c, fonte) }, "orfeu-laco").apply { isDaemon = true; start() }
        return true
    }

    private fun escrever(c: Corrida, fonte: (Int) -> Pair<ShortArray, Int>) {
        var k = 0
        var escrito = 0L
        try {
            while (c.viva) {
                val (pcm, bpm) = fonte(k)
                if (pcm.isEmpty()) break
                c.agenda.anotar(k, escrito, pcm.size, bpm)
                var feito = 0
                while (c.viva && feito < pcm.size) {
                    val n = synchronized(trava) { if (c.viva) c.faixa.write(pcm, feito, pcm.size - feito, AudioTrack.WRITE_NON_BLOCKING) else -1 }
                    if (n < 0) return
                    if (n == 0) Thread.sleep(6) else feito += n
                }
                escrito += pcm.size
                k++
            }
        } catch (_: Exception) {
        } finally {
            synchronized(trava) {
                c.viva = false
                try { c.faixa.pause(); c.faixa.flush() } catch (_: Exception) { }
                try { c.faixa.release() } catch (_: Exception) { }
            }
        }
    }

    /** O que está soando agora; null se nada toca (ou o som ainda não começou). */
    val ponto: Ponto?
        get() {
            val c = atual ?: return null
            if (!c.viva) return null
            val pos = try {
                synchronized(trava) { if (c.viva) c.faixa.playbackHeadPosition.toLong() and 0xFFFFFFFFL else -1L }
            } catch (e: Exception) {
                -1L
            }
            return if (pos < 0) null else c.agenda.onde(pos)
        }

    val tocando: Boolean get() = atual?.viva == true

    /** Cala na hora; a thread do som sai sozinha e solta o AudioTrack. */
    fun parar() {
        val c = atual ?: return
        atual = null
        synchronized(trava) {
            c.viva = false
            try { c.faixa.pause(); c.faixa.flush() } catch (_: Exception) { }
        }
    }
}

/**
 * A voz do app (nome do acorde, contagem "um, dois, três"). O motor de voz só liga no primeiro uso
 * (abrir a tela não custa nada) e em português do Brasil.
 */
class Voz(private val ctx: Context) {
    private var tts: TextToSpeech? = null
    private var pronta = false
    @Volatile private var pendente: String? = null
    @Volatile private var falandoAgora = false
    @Volatile private var acabouEm = 0L
    /** Teto para "falando" (se o motor de voz não avisar o fim) e para a espera do motor ligar. */
    @Volatile private var teto = 0L
    /**
     * A fala foi cortada por [parar] (a pessoa começou a tocar): o aviso de fim que o motor manda depois não traz de
     * volta os 0,4 s de eco (o microfone já está ouvindo a pessoa), e um começo atrasado não marca "falando".
     */
    @Volatile private var cortada = false

    /**
     * Este celular não tem voz em português (o motor não ligou ou não tem a língua). Sem isso, cada [falar]
     * deixava a frase "pendente" para sempre e [ocupada] ficava true até o teto (4 s + o dobro da frase): o
     * "Tocar o acorde pedido" ficava surdo uns 8 a 13 s depois de cada pedido ou dica.
     */
    @Volatile var muda = false
        private set

    /**
     * A voz está falando, vai falar (esperando o motor ligar) ou acabou de falar (o eco ainda está na sala, 0,4 s).
     * O "Tocar o acorde pedido" não ouve o microfone enquanto isso: a voz do app não vira toque.
     */
    val ocupada: Boolean
        get() {
            val agora = android.os.SystemClock.elapsedRealtime()
            return ((pendente != null || falandoAgora) && agora < teto) || agora - acabouEm < 400
        }

    fun falar(texto: String, juntar: Boolean = false) {
        if (muda) return
        cortada = false
        // a frase leva ~85 ms por letra; o dobro de folga (e 4 s para o motor ligar na primeira vez)
        teto = android.os.SystemClock.elapsedRealtime() + 4000 + app.orfeu.tuner.duracaoDaFala(texto) * 2
        val t = tts
        if (t == null) {
            pendente = texto
            ligar()
            return
        }
        if (!pronta) {
            pendente = texto
            return
        }
        try {
            // marca já aqui: o motor avisa o começo só um pouco depois, e nesse meio o microfone não deve ouvir
            falandoAgora = true
            if (t.speak(texto, if (juntar) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH, null, "aprender") != TextToSpeech.SUCCESS) parou()
        } catch (_: Exception) {
            parou()
        }
    }

    private fun ligar() {
        tts = try {
            TextToSpeech(ctx.applicationContext) { st ->
                val t = tts
                if (st == TextToSpeech.SUCCESS && t != null) {
                    var r = t.setLanguage(Locale.forLanguageTag("pt-BR"))
                    if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) r = t.setLanguage(Locale.forLanguageTag("pt"))
                    pronta = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
                    if (!pronta) muda = true
                    t.setSpeechRate(1.0f)
                    try {
                        t.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) { if (!cortada) falandoAgora = true }
                            override fun onDone(utteranceId: String?) { parou() }
                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) { parou() }
                            override fun onStop(utteranceId: String?, interrupted: Boolean) { parou() }
                        })
                    } catch (_: Exception) { }
                    val p = pendente
                    pendente = null
                    if (p != null && pronta) falar(p)
                } else {
                    // sem voz neste celular: nada fica esperando (e o microfone não fica surdo à toa)
                    muda = true
                    pendente = null
                }
            }
        } catch (e: Exception) {
            muda = true
            pendente = null
            null
        }
    }

    private fun parou() {
        falandoAgora = false
        if (!cortada) acabouEm = android.os.SystemClock.elapsedRealtime()
    }

    /**
     * Cala na hora, porque a pessoa começou a tocar por cima (pode vir da thread do microfone). Diferente de [calar],
     * não deixa os 0,4 s de eco: [ocupada] fica false já, e o microfone volta a ouvir no mesmo bloco.
     */
    fun parar() {
        cortada = true
        pendente = null
        falandoAgora = false
        acabouEm = 0L
        teto = 0L
        try { tts?.stop() } catch (_: Exception) { }
    }

    fun calar() {
        pendente = null
        try { tts?.stop() } catch (_: Exception) { }
        if (falandoAgora) parou()
    }

    fun desligar() {
        calar()
        try { tts?.shutdown() } catch (_: Exception) { }
        tts = null
        pronta = false
        muda = false
    }
}
