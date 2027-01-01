package app.orfeu.tuner

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord

/**
 * Abre o microfone (mono, PCM 16 bits, [taxa] Hz, [bytes] de buffer) tentando as [fontes] na ordem
 * ([fontesDeAudio]); devolve o primeiro que abriu, ou null. Quem chama precisa da permissão RECORD_AUDIO
 * e solta o AudioRecord no fim. O mesmo do afinador e do "Toque o acorde" (Aprender).
 */
@SuppressLint("MissingPermission")
fun abrirMicrofone(taxa: Int, bytes: Int, fontes: IntArray): AudioRecord? {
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
