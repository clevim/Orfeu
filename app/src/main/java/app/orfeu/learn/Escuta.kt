package app.orfeu.learn

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.os.SystemClock
import app.orfeu.tuner.TAXAS
import app.orfeu.tuner.abrirMicrofone
import app.orfeu.tuner.fontesDeAudio
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive

/** O que a escuta do "Toque o acorde" manda para a tela. */
sealed class Ouvir {
    /** O microfone abriu. */
    object Ligado : Ouvir()
    /** O microfone não abriu ou parou de entregar som (outro app tomou, a permissão foi tirada). */
    object Falhou : Ouvir()
    /** Nível do som (0 a 1, para a animação) e se um toque está sendo ouvido agora. */
    class Nivel(val nivel: Float, val toque: Boolean) : Ouvir()
    /** Um toque julgado contra o acorde [alvo] (o que estava pedido quando o toque acabou). */
    class Julgado(val alvo: String, val julgamento: Julgamento) : Ouvir()
}

/**
 * A escuta do exercício "Toque o acorde que eu pedir": abre o microfone como o afinador (mesmas fontes de áudio
 * e taxas, [abrirMicrofone]), passa o som pelo [OuvidoDeAcorde] e julga cada toque contra o acorde pedido
 * ([pedido], trocado pela tela). Roda numa corrotina de fundo até ser cancelada; solta o microfone ao sair.
 * Enquanto o app toca ou fala ([surdoAte], em SystemClock.elapsedRealtime), o som é jogado fora: o acorde
 * tocado pelo app não conta como acerto.
 */
class EscutaDeAcorde(private val ctx: Context) {
    /** O acorde pedido (cifra) e as notas do desenho dele (MIDI, as duas de cada par); null = nada pedido. */
    @Volatile var pedido: Pair<String, List<Int>?>? = null

    /** Até quando não ouvir (o som do app saindo pelo alto-falante). */
    @Volatile var surdoAte = 0L

    /**
     * A voz do app está saindo ([Voz.ocupada]). Lida na thread do microfone. Enquanto ela fala o toque não é julgado
     * (a voz não vira acorde), mas o [CorteDaVoz] fica ouvindo: se a pessoa começar a tocar por cima, chama
     * [aoTocarPorCima] (a tela cala a voz) e a escuta volta a julgar no mesmo bloco.
     */
    @Volatile var surdoSe: () -> Boolean = { false }

    /** A pessoa começou a tocar enquanto a voz falava. Chamado na thread do microfone: cale a voz ([Voz.parar]). */
    @Volatile var aoTocarPorCima: () -> Unit = {}

    private fun vozSaindo(): Boolean = try { surdoSe() } catch (_: Exception) { false }

    private fun surdo(): Boolean = SystemClock.elapsedRealtime() < surdoAte || vozSaindo()

    /** Fica surdo por [ms] a partir de agora, mais a folga do eco na sala. */
    fun ficarSurdo(ms: Long) {
        surdoAte = maxOf(surdoAte, SystemClock.elapsedRealtime() + ms + ECO_MS)
    }

    /** Lê o microfone até a corrotina ser cancelada. Chame de uma corrotina em Dispatchers.IO. */
    suspend fun ouvir(saida: SendChannel<Ouvir>) {
        var fontes = fontesDeAudio(ctx)
        try {
            while (currentCoroutineContext().isActive) {
                val trocar = try {
                    ouvirCom(saida, fontes)
                } catch (t: Throwable) {
                    // o microfone pode falhar de jeitos que não são Exception (biblioteca do aparelho): nunca fecha o app
                    if (t is CancellationException) throw t
                    saida.trySend(Ouvir.Falhou)
                    false
                }
                if (!trocar || fontes.size <= 1) break
                // a fonte só entregou silêncio: tenta a próxima (por último, o microfone comum)
                fontes = fontes.copyOfRange(1, fontes.size)
            }
        } finally {
            saida.close()
        }
    }

    /** Devolve true quando a fonte só deu silêncio e vale tentar a próxima. */
    private suspend fun ouvirCom(saida: SendChannel<Ouvir>, fontes: IntArray): Boolean {
        var taxa = 0
        var rec: AudioRecord? = null
        for (t in TAXAS) {
            val minBuf = try {
                AudioRecord.getMinBufferSize(t, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            } catch (e: Exception) {
                -1
            }
            if (minBuf <= 0) continue
            rec = abrirMicrofone(t, maxOf(minBuf, t), fontes)
            if (rec != null) { taxa = t; break }
        }
        if (rec == null) {
            saida.trySend(Ouvir.Falhou)
            return false
        }
        var trocar = false
        try {
            rec.startRecording()
            if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                saida.trySend(Ouvir.Falhou)
                return false
            }
            saida.trySend(Ouvir.Ligado)
            val ouvido = OuvidoDeAcorde(taxa)
            val corte = app.orfeu.tuner.CorteDaVoz(taxa)
            val passo = 1024
            val curta = ShortArray(passo)
            val bloco = FloatArray(passo)
            var erros = 0
            var pico = 0f
            var blocos = 0
            val inicio = SystemClock.elapsedRealtime()
            var pausado = false
            while (currentCoroutineContext().isActive) {
                val n = rec.read(curta, 0, passo)
                if (n <= 0) {
                    if (++erros >= 10) { saida.trySend(Ouvir.Falhou); break }
                    Thread.sleep(30)
                    continue
                }
                erros = 0
                for (i in 0 until n) {
                    bloco[i] = curta[i] / 32768f
                    val a = kotlin.math.abs(bloco[i])
                    if (a > pico) pico = a
                }
                // 2 s de zeros: esta fonte não entrega áudio neste celular
                if (fontes.size > 1 && pico < 0.0005f && SystemClock.elapsedRealtime() - inicio > 2000) { trocar = true; break }
                // o som do próprio app (o acorde do "Ouvir como soa") deixa surdo até acabar; a voz, só até a pessoa
                // começar a tocar por cima dela
                val somDoApp = SystemClock.elapsedRealtime() < surdoAte
                val voz = !somDoApp && vozSaindo()
                val porCima = corte.ouvir(bloco, n, voz && pedido != null)
                if (porCima) {
                    try { aoTocarPorCima() } catch (_: Exception) { }
                }
                if (!porCima && (somDoApp || voz || pedido == null)) {
                    if (!pausado) ouvido.esvaziar()
                    pausado = true
                    if (++blocos % 4 == 0) saida.trySend(Ouvir.Nivel(0f, false))
                    continue
                }
                val voltou = pausado
                pausado = false
                val e = ouvido.ouvir(bloco, n)
                // cortou a voz: o toque começou neste bloco (a subida ficou na parte surda, então começa a juntar já)
                if (porCima && voltou) ouvido.comecarAgora()
                if (++blocos % 4 == 0) saida.trySend(Ouvir.Nivel(app.orfeu.tuner.nivelNaTela(ouvido.nivel), ouvido.ouvindoToque))
                if (e != null) {
                    val p = pedido ?: continue
                    // as contas do julgamento (FFT, mínimos quadrados) ficam aqui, fora da tela
                    val j = try {
                        Reconhecer.julgar(e, p.first, p.second)
                    } catch (t: Throwable) {
                        if (t is CancellationException) throw t
                        Julgamento(Resultado.NAO_OUVI)
                    }
                    // o app pode ter começado a tocar enquanto as contas rodavam: esse toque não vale
                    if (SystemClock.elapsedRealtime() >= surdoAte && pedido?.first == p.first) saida.trySend(Ouvir.Julgado(p.first, j))
                }
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            saida.trySend(Ouvir.Falhou)
        } finally {
            try { rec.stop() } catch (_: Exception) { }
            try { rec.release() } catch (_: Exception) { }
        }
        return trocar
    }

    private companion object {
        const val ECO_MS = 400L
    }
}
