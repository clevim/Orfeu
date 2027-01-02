package app.orfeu

import app.orfeu.tuner.Analisador
import app.orfeu.tuner.Estado
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.Leitura
import app.orfeu.tuner.Locutor
import app.orfeu.tuner.Ouvido
import app.orfeu.tuner.recadoDoAfinador
import app.orfeu.ui.screens.RecadoPossivel
import app.orfeu.ui.screens.recadoDasCordas
import app.orfeu.ui.screens.recadoLivre
import app.orfeu.ui.screens.recadosDasCordasPossiveis
import app.orfeu.ui.screens.recadosLivresPossiveis
import app.orfeu.ui.screens.reservaDoRecado
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ceil

/**
 * Quando a voz do afinador fala ([Locutor]) e a altura reservada para o recado (o texto que troca não empurra a tela).
 */
class AfinadorFalaTest {
    private val violao = INSTRUMENTOS.first { it.id == "violao" }
    private val cordas = violao.afinacoes[0].cordas
    private fun aperte(corda: Int = 1, faixa: Int = 1) = Locutor.Recado("ajuste|$corda|-1|$faixa", "Aperte a corda $corda ($faixa).", lado = -1)
    private fun solte(corda: Int = 1) = Locutor.Recado("ajuste|$corda|1|1", "Solte a corda $corda.", lado = 1)

    // ---------------- Locutor ----------------

    @Test fun naoFalaEnquantoACordaSoa() {
        val loc = Locutor()
        // a pessoa toca e gira a tarraxa por 10 s, sempre grave: nada sai enquanto soa
        for (t in 0L..10_000L step 21) assertNull(loc.leitura(soando = true, recado = aperte(), agora = t))
        // parou: fala depois de meio segundo de silêncio, uma vez
        val falas = (10_021L..12_000L step 21).mapNotNull { t -> loc.leitura(false, null, t)?.let { t to it } }
        assertEquals(listOf("Aperte a corda 1 (1)."), falas.map { it.second })
        val espera = falas[0].first - 10_021
        assertTrue("falou cedo demais ($espera ms)", espera >= Locutor.SILENCIO_MS)
        assertTrue("demorou demais ($espera ms)", espera <= Locutor.SILENCIO_MS + 50)
    }

    @Test fun naoRepeteOMesmoRecado() {
        val loc = Locutor()
        var falas = 0
        var t = 0L
        // cinco toques seguidos, todos "aperte um pouco" na mesma corda: fala só depois do primeiro
        repeat(5) {
            repeat(100) { if (loc.leitura(true, aperte(), t) != null) falas++; t += 21 }
            repeat(60) { if (loc.leitura(false, null, t) != null) falas++; t += 21 }
        }
        assertEquals(1, falas)
    }

    @Test fun falaDeNovoQuandoOEstadoMuda() {
        val loc = Locutor()
        var t = 0L
        fun toque(r: Locutor.Recado?): List<String> {
            val f = mutableListOf<String>()
            repeat(80) { loc.leitura(true, r, t)?.let { f += it }; t += 21 }
            repeat(60) { loc.leitura(false, null, t)?.let { f += it }; t += 21 }
            return f
        }
        assertEquals(listOf("Aperte a corda 1 (1)."), toque(aperte()))
        assertEquals(listOf("Solte a corda 1."), toque(solte()))
        // voltou para o grave: é mudança de novo (o último dito foi o "solte")
        assertEquals(listOf("Aperte a corda 1 (1)."), toque(aperte()))
        // chegou no ponto ("quase", sem recado): o "aperte" guardado no começo do toque some
        assertEquals(emptyList<String>(), toque(null))
    }

    @Test fun mesmoLadoSoDepoisDeUmTempo() {
        val loc = Locutor()
        var t = 0L
        fun toque(r: Locutor.Recado): List<String> {
            val f = mutableListOf<String>()
            repeat(40) { loc.leitura(true, r, t)?.let { f += it }; t += 21 }
            repeat(40) { loc.leitura(false, null, t)?.let { f += it }; t += 21 }
            return f
        }
        assertEquals(1, toque(aperte(faixa = 2)).size)
        // logo depois, do mesmo lado com outra faixa: a tela já mostra quanto falta, a voz não fala de novo
        assertEquals(0, toque(aperte(faixa = 1)).size)
        t += Locutor.MESMO_LADO_MS
        assertEquals(1, toque(aperte(faixa = 0)).size)
    }

    @Test fun afinadaEsperaOSilencioEJuntaAProxima() {
        val loc = Locutor()
        val afinada = Locutor.Recado("afinada|1|1", "Corda Lá afinada.", acontecimento = true)
        assertNull(loc.leitura(true, afinada, 0))
        // depois do "afinado" o ponteiro fica no ponto (sem recado): o acontecimento não some
        for (t in 21L..1500L step 21) assertNull(loc.leitura(true, null, t))
        // o avanço para a próxima corda chega com a corda ainda soando: vira uma frase só, dita no silêncio
        assertNull(loc.juntar(Locutor.Recado("proxima|2", "Agora, a quarta corda, Ré.", acontecimento = true), 1600))
        val falas = (1621L..3000L step 21).mapNotNull { loc.leitura(false, null, it) }
        assertEquals(listOf("Corda Lá afinada. Agora, a quarta corda, Ré."), falas)
    }

    @Test fun esquecerECalar() {
        val loc = Locutor()
        loc.leitura(true, aperte(), 0)
        loc.calar()
        assertTrue((21L..3000L step 21).all { loc.leitura(false, null, it) == null })
        // trocou de corda: tudo pode ser dito de novo
        loc.leitura(true, aperte(), 3100)
        assertEquals(1, (3121L..5000L step 21).count { loc.leitura(false, null, it) != null })
        loc.esquecer()
        loc.leitura(true, aperte(), 5100)
        assertEquals(1, (5121L..7000L step 21).count { loc.leitura(false, null, it) != null })
    }

    @Test fun recadoDoAfinadorPorEstado() {
        val base = Leitura(corda = 1, soando = true)
        // grave há pouco: ainda não vale (e o guardado fica)
        val (r0, manter0) = recadoDoAfinador(base, base.copy(estado = Estado.GRAVE, cents = -20.0), 1000, 900, cordas, false)
        assertNull(r0); assertTrue(manter0)
        val (r1, _) = recadoDoAfinador(base, base.copy(estado = Estado.GRAVE, cents = -20.0), 2000, 900, cordas, false)
        assertEquals("Aperte um pouco a corda Lá.", r1?.frase)
        val (r2, manter2) = recadoDoAfinador(base, base.copy(estado = Estado.QUASE, cents = 2.0), 2000, 900, cordas, false)
        assertNull(r2); assertEquals(false, manter2)
        val (r3, _) = recadoDoAfinador(base, base.copy(estado = Estado.AFINADO, festa = 1), 2000, 900, cordas, false)
        assertEquals("Corda Lá afinada.", r3?.frase); assertTrue(r3!!.acontecimento)
        val (r4, manter4) = recadoDoAfinador(base, base.copy(soando = false), 2000, 900, cordas, false)
        assertNull(r4); assertTrue(manter4)
    }

    /**
     * O caminho inteiro, como no app: a corda sintética (a tarraxa girando: o ponteiro andando) passa pelo [Ouvido] e
     * pelo [Analisador], e a voz decide a cada leitura. Enquanto a corda soa e o ponteiro anda, nada é dito; quando o som
     * acaba, um recado só; um segundo toque igual não repete.
     */
    @Test fun caminhoInteiroNaoFalaComOPonteiroAndando() {
        val taxa = 48000
        val bloco = 1024
        val la = cordas[1]
        fun toque(semente: Int, desvio: Double) = CordaSintetica.gerar(
            taxa, app.orfeu.tuner.frequencia(la.midi) * Math.pow(2.0, desvio / 1200), 0.05, 0.0004, 3.5, semente,
            antes = 0.3, sustento = 0.7, tarraxa = { t -> 6.0 * t },
        )
        // dois toques, cada um com 3,5 s (o som some antes do fim), a tarraxa subindo 6 cents por segundo
        val som = toque(1, -25.0) + toque(2, -24.0)
        val ouvido = Ouvido(taxa, violao)
        val an = Analisador()
        val loc = Locutor()
        var l = Leitura(corda = 1)
        val falas = mutableListOf<Pair<Long, String>>()
        val soandoEm = mutableListOf<Long>()
        var i = 0
        while (i + bloco <= som.size) {
            val agora = (i + bloco) * 1000L / taxa
            val f = ouvido.ouvir(som.copyOfRange(i, i + bloco), bloco, agora)
            i += bloco
            if (f == null) continue
            val antes = l
            val nova = an.passo(f, agora, l, cordas, 440, false, ouvido.firme)
            if (nova != null) l = nova
            if (l.soando) soandoEm += agora
            val (r, manter) = recadoDoAfinador(antes, l, agora, an.estadoDesde, cordas, false)
            loc.leitura(l.soando, r, agora, manter)?.let { falas += agora to it }
        }
        assertTrue("a corda precisa ter soado", soandoEm.size > 50)
        // nenhuma fala com a corda soando (ponteiro andando)
        for ((t, f) in falas) assertTrue("falou \"$f\" em $t ms com a corda soando", soandoEm.none { kotlin.math.abs(it - t) <= 30 })
        assertEquals("falas: $falas", 1, falas.size)
        assertTrue(falas[0].second.startsWith("Aperte"))
    }

    // ---------------- Altura reservada do recado ----------------

    @Test fun reservaCobreTodoRecadoQuePodeAparecer() {
        for ((ii, inst) in INSTRUMENTOS.withIndex()) for (af in inst.afinacoes) for (cd in af.cordas) for (auto in listOf(false, true)) {
            val possiveis = recadosDasCordasPossiveis(auto, inst.emPares, cd, af.cordas)
            val chaves = possiveis.map { it.frase to it.sub }.toSet()
            for (e in Estado.entries) for (faixa in 0..2) for (tocando in listOf(false, true)) for (semSom in listOf(false, true)) for (todas in listOf(false, true)) {
                for (outra in af.cordas) {
                    val r = recadoDasCordas(e, faixa, tocando, semSom, auto, inst.emPares, cd, outra.nome, todas)
                    assertTrue("instrumento $ii ${af.nome} ${cd.numero}: $r fora da reserva", r in chaves)
                }
            }
        }
        val livres = recadosLivresPossiveis().map { it.frase to it.sub }.toSet()
        val notas = listOf<String?>(null) + listOf("Dó", "Dó#", "Ré", "Ré#", "Mi", "Fá", "Fá#", "Sol", "Sol#", "Lá", "Lá#", "Si")
        for (e in Estado.entries) for (faixa in 0..2) for (tocando in listOf(false, true)) for (semSom in listOf(false, true)) for (n in notas) {
            assertTrue("livre $e $n", recadoLivre(e, n, faixa, tocando, semSom) in livres)
        }
    }

    @Test fun reservaEhADoMaiorRecado() {
        val cd = cordas[1]
        val possiveis = recadosDasCordasPossiveis(true, false, cd, cordas)
        // "medidor" de mentira: linhas de N letras, 28 px por linha de frase, 23 por linha de explicação, 30 da "ouvindo…"
        for (porLinha in listOf(12, 18, 26, 40)) {
            fun medir(p: RecadoPossivel) = 28 * ceil(p.frase.length / porLinha.toDouble()).toInt() + 23 * ceil(p.sub.length / porLinha.toDouble()).toInt() + if (p.comOuvindo) 30 else 0
            val reserva = reservaDoRecado(possiveis, ::medir)
            assertEquals(possiveis.maxOf(::medir), reserva)
            for (p in possiveis) assertTrue(medir(p) <= reserva)
        }
        assertEquals(0, reservaDoRecado(emptyList()) { 10 })
    }
}
