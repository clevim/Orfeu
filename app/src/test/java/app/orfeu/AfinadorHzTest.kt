package app.orfeu

import app.orfeu.tuner.Analisador
import app.orfeu.tuner.Estado
import app.orfeu.tuner.Falas
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.Leitura
import app.orfeu.tuner.Ouvido
import app.orfeu.tuner.Rastro
import app.orfeu.tuner.Tendencia
import app.orfeu.tuner.faixaLivre
import app.orfeu.tuner.frequencia
import app.orfeu.tuner.hzFalado
import app.orfeu.tuner.hzTexto
import app.orfeu.tuner.letraDaNota
import app.orfeu.tuner.medirAlvo
import app.orfeu.tuner.nivelNaTela
import app.orfeu.tuner.nomeDaNota
import app.orfeu.tuner.notaMaisPerto
import app.orfeu.tuner.oitavaDe
import app.orfeu.tuner.tendencia
import app.orfeu.ui.screens.recadoLivre
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

/** Analisador de Hz, modo livre (qualquer nota) e rastro do ponteiro (dez. 2026). */
class AfinadorHzTest {
    private val violao = INSTRUMENTOS.first { it.id == "violao" }
    private val viola = INSTRUMENTOS.first { it.id == "viola" }
    private fun cents(a: Double, b: Double) = 1200 * ln(a / b) / ln(2.0)
    private fun desvia(f: Double, c: Double) = f * 2.0.pow(c / 1200)

    /** Manda a mesma frequência ao Analisador a cada 21 ms por [ms] e devolve a última leitura. */
    private fun soar(an: Analisador, f: Double, l0: Leitura, ms: Int, cordas: List<app.orfeu.tuner.Corda>, auto: Boolean, t0: Long = 0L): Pair<Leitura, Long> {
        var l = l0
        var t = t0
        while (t - t0 < ms) {
            t += 21
            an.passo(f, t, l, cordas, 440, auto, true, 0.5f)?.let { l = it }
        }
        return l to t
    }

    @Test fun hzEscritoComVirgulaEFalado() {
        assertEquals("110,0 Hz", hzTexto(110.0))
        assertEquals("82,4 Hz", hzTexto(82.4069))
        assertEquals("1046,5 Hz", hzTexto(1046.502))
        assertEquals("— Hz", hzTexto(0.0))
        assertEquals("— Hz", hzTexto(Double.NaN))
        assertEquals("110 hertz", hzFalado(110.0))
        assertEquals("246 vírgula 9 hertz", hzFalado(246.94))
    }

    @Test fun notaMaisPertoEOitava() {
        assertEquals(69, notaMaisPerto(440.0).first)
        assertEquals(0.0, notaMaisPerto(440.0).second, 1e-9)
        val (m, c) = notaMaisPerto(445.0)
        assertEquals(69, m)
        assertEquals(19.56, c, 0.05)
        // perto do meio do caminho, a de cima
        assertEquals(70, notaMaisPerto(desvia(440.0, 51.0)).first)
        // Lá de referência 442: o Lá 442 Hz está no ponto
        assertEquals(0.0, notaMaisPerto(442.0, 442).second, 1e-9)
        assertEquals("Mi", nomeDaNota(40)); assertEquals("E", letraDaNota(40)); assertEquals(2, oitavaDe(40))
        assertEquals("Lá", nomeDaNota(69)); assertEquals(4, oitavaDe(69))
        assertEquals("Sol#", nomeDaNota(56)); assertEquals("Dó", nomeDaNota(60)); assertEquals(4, oitavaDe(60))
    }

    @Test fun nivelNaTelaVaiDeZeroAUm() {
        assertEquals(0f, nivelNaTela(0f), 0f)
        assertEquals(0f, nivelNaTela(0.0005f), 0f) // abaixo de −60 dB a corda não mexe
        assertEquals(1f, nivelNaTela(0.2f), 0f)
        val meio = nivelNaTela(0.01f) // −40 dB
        assertEquals(0.5f, meio, 0.01f)
    }

    @Test fun alvoEDaNotaDoParQueSoa() {
        // 3º par da viola (Sol♯ grosso 208 Hz e fino 415 Hz): o alvo é o do que soa
        val par = viola.afinacoes[0].cordas[2]
        assertEquals(68, medirAlvo(frequencia(68) * 1.003, par, 440).midi)
        assertEquals(56, medirAlvo(frequencia(56) * 0.997, par, 440).midi)
    }

    @Test fun hzOuvidoEAlvoBatemComOsCents() {
        val cordas = violao.afinacoes[0].cordas
        val an = Analisador()
        val (l, _) = soar(an, desvia(110.0, -22.0), Leitura(corda = 1), 600, cordas, auto = false)
        assertEquals(Estado.GRAVE, l.estado)
        assertEquals(110.0, l.alvoHz, 1e-6)
        assertEquals(desvia(110.0, -22.0), l.hz, 0.05)
        assertEquals(cents(l.hz, l.alvoHz), l.cents, 1e-6)
        assertEquals(0.5f, l.nivel, 0f)
    }

    @Test fun oitavaDeCimaDaCordaGraveMostraOsHzDaCorda() {
        // o detector leu 164 Hz na 6ª corda (82,4 Hz): a tela mostra 82,0 Hz, não 164 (senão "164 Hz, alvo 82,4"
        // com o ponteiro quase no meio confundia)
        val cordas = violao.afinacoes[0].cordas
        val (l, _) = soar(Analisador(), 164.0, Leitura(corda = 0), 600, cordas, auto = false)
        assertEquals(frequencia(40), l.alvoHz, 1e-6)
        assertEquals(82.0, l.hz, 0.05)
    }

    @Test fun livreAchaQualquerNotaSemMexerNasCordas() {
        val cordas = violao.afinacoes[0].cordas
        val an = Analisador()
        var (l, t) = soar(an, desvia(220.0, 14.0), Leitura(livre = true), 500, cordas, auto = true)
        assertEquals(57, l.notaLivre)
        assertEquals(Estado.AGUDO, l.estado)
        assertEquals(14.0, l.cents, 0.5)
        assertEquals(220.0, l.alvoHz, 1e-6)
        // outra nota bem no ponto: troca de nota e firma, com festa; nada de "x de 6 afinadas"
        val festa = l.festa
        val r = soar(an, 466.1638, l, 1500, cordas, auto = true, t0 = t)
        l = r.first; t = r.second
        assertEquals(70, l.notaLivre)
        assertEquals(Estado.AFINADO, l.estado)
        assertEquals(festa + 1, l.festa)
        assertTrue(l.afinadas.isEmpty())
        assertTrue(l.livre)
    }

    @Test fun livreNaoPulaDeNotaNaBeirada() {
        val cordas = violao.afinacoes[0].cordas
        val an = Analisador()
        val (l, t) = soar(an, 220.0, Leitura(livre = true), 500, cordas, auto = true)
        assertEquals(57, l.notaLivre)
        // a +55 cents (já mais perto do Lá♯), a nota que estava valendo continua: o nome não fica trocando
        val (l2, _) = soar(an, desvia(220.0, 55.0), l, 400, cordas, auto = true, t0 = t)
        assertEquals(57, l2.notaLivre)
        assertEquals(55.0, l2.cents, 1.0)
        assertEquals(Estado.AGUDO, l2.estado)
    }

    @Test fun livreOuveDoBaixoAoViolino() {
        // a faixa do violão começa em ~65 Hz; o modo livre ouve o Lá do baixo (55 Hz) e o Mi do violino (659 Hz)
        val taxa = 48000
        for (midi in listOf(33, 40, 57, 76, 84)) {
            val o = Ouvido(taxa, violao)
            o.configurar(faixaLivre())
            val som = CordaSintetica.gerar(taxa, frequencia(midi), 0.05, 0.0003, 1.5, midi)
            val lidas = mutableListOf<Double>()
            var i = 0
            while (i + 1024 <= som.size) {
                val f = o.ouvir(som.copyOfRange(i, i + 1024), 1024, (i + 1024) * 1000L / taxa)
                if (f != null && f > 0) lidas += f
                i += 1024
            }
            assertTrue("midi $midi: poucas leituras (${lidas.size})", lidas.size >= 20)
            val perto = lidas.count { abs(cents(it, frequencia(midi))) < 30 }
            assertTrue("midi $midi: só $perto de ${lidas.size} perto da nota", perto >= lidas.size * 0.9)
        }
    }

    @Test fun faixaLivreCobreDoBaixoAoAgudo() {
        val f = faixaLivre()
        assertTrue(f.minHz < 41.2) // Mi do baixo
        assertTrue(f.maxHz > 1046.0) // Dó6
        assertTrue(f.corteHz < f.minHz)
    }

    @Test fun rastroGuardaOsUltimosComCortes() {
        val r = Rastro(5)
        r.cortar() // não começa com corte
        assertEquals(0, r.quantos)
        for (c in listOf(-60.0, -10.0, -5.0)) r.anotar(c)
        r.cortar(); r.cortar() // dois cortes seguidos viram um
        assertEquals(4, r.quantos)
        r.anotar(1.0); r.anotar(2.0) // passa da capacidade: o mais velho sai
        val p = r.copia()
        assertEquals(5, p.size)
        assertEquals(-10f, p[0], 0f)
        assertTrue(p[2].isNaN())
        assertEquals(2f, p[4], 0f)
        // limita à escala da roseta
        r.anotar(80.0)
        assertEquals(50f, r.copia().last(), 0f)
    }

    @Test fun tendenciaDizSeANotaEstaFirmeOuAndando() {
        fun pontos(vararg trechos: FloatArray) = trechos.reduce { a, b -> a + b }
        val firme = FloatArray(40) { 1f + if (it % 2 == 0) 0.6f else -0.6f }
        val sobe = FloatArray(40) { -30f + it * 0.6f }
        val desce = FloatArray(40) { 10f - it * 0.6f }
        val balanca = FloatArray(40) { if (it % 2 == 0) -6f else 6f }
        assertEquals(Tendencia.FIRME, tendencia(firme))
        assertEquals(Tendencia.SUBINDO, tendencia(sobe))
        assertEquals(Tendencia.DESCENDO, tendencia(desce))
        assertEquals(Tendencia.BALANCA, tendencia(balanca))
        assertEquals(Tendencia.POUCO, tendencia(FloatArray(5) { 0f }))
        // vale o pedaço depois do último corte; com a corda acabando de parar, o de antes do corte
        assertEquals(Tendencia.POUCO, tendencia(pontos(sobe, floatArrayOf(Float.NaN), FloatArray(4) { 0f })))
        assertEquals(Tendencia.SUBINDO, tendencia(pontos(firme, floatArrayOf(Float.NaN), sobe, floatArrayOf(Float.NaN))))
    }

    @Test fun recadoEFalasDoModoLivre() {
        assertEquals("Toque uma nota", recadoLivre(Estado.OUVINDO, null, 0, false, false).first)
        assertTrue(recadoLivre(Estado.OUVINDO, null, 0, false, true).second.contains("mais perto"))
        assertEquals("Solte um pouco", recadoLivre(Estado.AGUDO, "Lá", 1, false, false).first)
        val afinado = recadoLivre(Estado.AFINADO, "Sol#", 0, false, false).second
        assertTrue(afinado, afinado.contains("Sol sustenido (Sol♯)"))
        assertFalse(Falas.ajustarLivre(true, "Fá#").contains("#"))
        assertEquals("Lá sustenido afinado.", Falas.afinadaLivre("Lá#"))
    }
}
