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

/**
 * A voz do app (nome do acorde, contagem "um, dois, três"). O motor de voz só liga no primeiro uso
 * (abrir a tela não custa nada) e em português do Brasil.
 */
class Voz(private val ctx: Context) {
    private var tts: TextToSpeech? = null
    private var pronta = false
    private var pendente: String? = null

    fun falar(texto: String, juntar: Boolean = false) {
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
            t.speak(texto, if (juntar) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH, null, "aprender")
        } catch (_: Exception) { }
    }

    private fun ligar() {
        tts = try {
            TextToSpeech(ctx.applicationContext) { st ->
                val t = tts
                if (st == TextToSpeech.SUCCESS && t != null) {
                    var r = t.setLanguage(Locale.forLanguageTag("pt-BR"))
                    if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) r = t.setLanguage(Locale.forLanguageTag("pt"))
                    pronta = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
                    t.setSpeechRate(1.0f)
                    pendente?.let { p -> pendente = null; if (pronta) falar(p) }
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    fun calar() {
        pendente = null
        try { tts?.stop() } catch (_: Exception) { }
    }

    fun desligar() {
        calar()
        try { tts?.shutdown() } catch (_: Exception) { }
        tts = null
        pronta = false
    }
}
