package app.orfeu

import app.orfeu.data.Ajustes
import app.orfeu.data.DoAfinador
import app.orfeu.data.Fontes
import app.orfeu.data.Versao
import app.orfeu.data.afinacaoDosAcordes
import app.orfeu.data.afinacaoIndiceDosAcordes
import app.orfeu.data.comAfinacao
import app.orfeu.data.indiceAfinacao
import app.orfeu.data.instrumentoDosAcordes
import app.orfeu.data.notasDosAcordes
import app.orfeu.data.tituloDosAcordes
import app.orfeu.learn.Quiz
import app.orfeu.learn.Sequencias
import app.orfeu.learn.Sugestao
import app.orfeu.learn.Trocas
import app.orfeu.music.Acordes
import app.orfeu.music.Formas
import app.orfeu.tuner.CAVACO_LIGADO
import app.orfeu.tuner.Falas
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.INSTRUMENTOS_VISIVEIS
import app.orfeu.tuner.avaliar
import app.orfeu.tuner.faixaDe
import app.orfeu.tuner.frequencia
import app.orfeu.tuner.instrumentoValido
import app.orfeu.tuner.ligado
import app.orfeu.tuner.nomesDosInstrumentos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ukulele (afinador, desenhos, Aprender, versões) e o interruptor do cavaquinho. */
class UkuleleTest {
    private val uke = INSTRUMENTOS.indexOfFirst { it.id == "ukulele" }
    private val padrao = INSTRUMENTOS[uke].afinacoes[0].cordas.map { it.midi }
    private val solGrave = INSTRUMENTOS[uke].afinacoes[1].cordas.map { it.midi }

    // ------------------------------------------------------------------ índices guardados e interruptor

    @Test fun ordemDosInstrumentosNaoMuda() {
        // o afinador e os Ajustes guardam o índice: o cavaquinho continua no 2 e o ukulele entrou no fim
        assertEquals(listOf("violao", "viola", "cavaco", "ukulele"), INSTRUMENTOS.map { it.id })
        assertEquals(3, uke)
        assertEquals(DoAfinador.UKULELE, uke)
        assertEquals(DoAfinador.CAVACO, INSTRUMENTOS.indexOfFirst { it.id == "cavaco" })
        assertEquals(INSTRUMENTOS.size, DoAfinador.N_INSTRUMENTOS)
        assertEquals(INSTRUMENTOS[uke].afinacoes.size, DoAfinador.N_AFINACOES_UKULELE)
    }

    @Test fun cavaquinhoGuardadoCaiNoViolaoENuncaNoUkulele() {
        assertEquals(0, instrumentoValido(0))
        assertEquals(1, instrumentoValido(1))
        assertEquals(3, instrumentoValido(3))
        assertEquals(if (CAVACO_LIGADO) 2 else 0, instrumentoValido(2))
        // gravação estragada
        assertEquals(0, instrumentoValido(-1))
        assertEquals(0, instrumentoValido(4))
        assertEquals(0, instrumentoValido(Int.MAX_VALUE))
        // o que aparece na tela
        if (!CAVACO_LIGADO) {
            assertEquals(listOf(0, 1, 3), INSTRUMENTOS_VISIVEIS)
            assertFalse(INSTRUMENTOS[2].ligado)
            assertEquals("Violão, viola caipira ou ukulele", nomesDosInstrumentos())
        } else {
            assertEquals(listOf(0, 1, 2, 3), INSTRUMENTOS_VISIVEIS)
        }
        assertTrue(INSTRUMENTOS_VISIVEIS.all { instrumentoValido(it) == it })
        // o afinador gravou o cavaquinho: os desenhos começam no violão
        assertEquals((if (CAVACO_LIGADO) 2 else 0) to 0, DoAfinador.inicial(2, 1))
        assertEquals(3 to 0, DoAfinador.inicial(3, 1))
    }

    @Test fun versoesDeCavaquinhoSomemComOInterruptor() {
        val vs = listOf(
            Versao("cifraclub", "https://www.cifraclub.com.br/a/m/", "Principal"),
            Versao("cifraclub", "https://www.cifraclub.com.br/a/m/cavaquinho.html", "Cavaquinho"),
            Versao("cifrascombr", "https://www.cifras.com.br/cifra-cavaco/a/m", "Cavaco"),
            Versao("cifraclub", "https://www.cifraclub.com.br/a/m/ukulele.html", "Ukulele"),
        )
        val visiveis = Fontes.versoesVisiveis(vs)
        if (CAVACO_LIGADO) assertEquals(vs, visiveis) else assertEquals(listOf(vs[0], vs[3]), visiveis)
        // a versão aberta fica, mesmo sendo de cavaquinho (a página precisa dela)
        assertTrue(vs[1] in Fontes.versoesVisiveis(vs, manter = vs[1].url))
        // a versão para ukulele é achada pelo nome ou pelo endereço
        assertEquals(vs[3], Fontes.versaoParaInstrumento(vs, uke, emptyMap()))
        assertEquals("Tem versão para ukulele", Fontes.avisoVersaoInstrumento(vs, uke, emptyMap()))
        assertTrue(Fontes.versaoDoInstrumento(Versao("cifraclub", "https://x/a/m/ukulele.html", "Outra"), "ukulele"))
        assertNull(Fontes.versaoParaInstrumento(vs.take(3), uke, emptyMap()))
        assertEquals("Ukulele", Fontes.rotuloDoArquivo("ukulele"))
    }

    // ------------------------------------------------------------------ afinador

    @Test fun afinacoesDoUkulele() {
        val ins = INSTRUMENTOS[uke]
        assertEquals("Ukulele", ins.nome)
        assertFalse(ins.emPares)
        // Sol agudo (reentrante) e Sol grave (Low G), as duas na ordem do braço: 4ª, 3ª, 2ª, 1ª
        assertEquals(listOf(67, 60, 64, 69), padrao)
        assertEquals(listOf(55, 60, 64, 69), solGrave)
        assertEquals(listOf("4ª", "3ª", "2ª", "1ª"), ins.afinacoes[0].cordas.map { it.numero })
        assertEquals(listOf("Sol", "Dó", "Mi", "Lá"), ins.afinacoes[0].cordas.map { it.nome })
        assertEquals(392.0, frequencia(67), 0.01)
        assertEquals(196.0, frequencia(55), 0.01)
        val f = faixaDe(ins)
        assertTrue(f.minHz < 196.0 && f.maxHz >= 879.0)
        assertTrue(f.corteHz < 196.0 * 0.9)
    }

    @Test fun automaticoAchaACordaCertaComOSolAgudo() {
        for (af in INSTRUMENTOS[uke].afinacoes) {
            val cordas = af.cordas
            for (atual in cordas.indices) for ((i, cd) in cordas.withIndex()) {
                for (desvio in listOf(-30.0, 0.0, 30.0)) {
                    val hz = frequencia(cd.midi) * Math.pow(2.0, desvio / 1200)
                    val av = avaliar(hz, cordas, 440, atual, automatico = true)
                    assertEquals("${af.nome}: corda $i (${cd.nome}) com a $atual escolhida, $desvio cents", i, av.corda)
                    assertEquals(desvio, av.cents, 0.5)
                }
            }
            // detector leu uma oitava acima (fundamental fraca): continua sendo a mesma corda
            for ((i, cd) in cordas.withIndex()) {
                val av = avaliar(frequencia(cd.midi) * 2, cordas, 440, i, automatico = true)
                assertEquals("${af.nome}: oitava acima da corda $i", i, av.corda)
            }
        }
        // o Sol agudo (392 Hz) não é confundido com o Dó (262 Hz), que é a corda mais grave do Padrão
        assertEquals(0, avaliar(frequencia(67), INSTRUMENTOS[uke].afinacoes[0].cordas, 440, atual = 1, automatico = true).corda)
        assertEquals(1, avaliar(frequencia(60), INSTRUMENTOS[uke].afinacoes[0].cordas, 440, atual = 0, automatico = true).corda)
    }

    @Test fun vozDoUkulele() {
        val cd = INSTRUMENTOS[uke].afinacoes[0].cordas
        assertEquals("Agora, a quarta corda, Sol.", Falas.proxima(cd[0], false))
        assertEquals("Agora, a terceira corda, Dó.", Falas.proxima(cd[1], false))
        assertEquals("Corda Lá afinada.", Falas.afinada(cd[3], false))
        assertEquals("Aperte um pouco a corda Mi.", Falas.ajustar(true, cd[2], false, 1))
    }

    // ------------------------------------------------------------------ desenhos dos acordes

    /** Os desenhos dos quadros de ukulele (Sol-Dó-Mi-Lá, 4ª para 1ª). */
    private val conhecidos = mapOf(
        "C" to "0003", "G" to "0232", "Am" to "2000", "F" to "2010", "D" to "2220", "Em" to "0432",
        "A" to "2100", "Dm" to "2210", "E7" to "1202", "G7" to "0212", "C7" to "0001", "A7" to "0100",
        "Bb" to "3211", "A#" to "3211", "Am7" to "0000", "Fm" to "1013", "Gm" to "0231", "E" to "1402",
        "Bm" to "4222", "B7" to "2322", "D7" to "2223", "Cm" to "0333", "F7M" to "2413", "C7M" to "0002",
    )

    @Test fun desenhosConhecidosNasDuasAfinacoes() {
        for (af in listOf(padrao, solGrave)) for ((a, d) in conhecidos) {
            assertEquals("ukulele $a em $af", d, Formas.forma(a, "ukulele", af)!!.casas.joinToString(""))
        }
        // o baixo não muda o desenho no ukulele
        assertEquals("2220", Formas.forma("D/F#", "ukulele", padrao)!!.casas.joinToString(""))
        assertEquals("0232", Formas.forma("G/B", "ukulele", padrao)!!.casas.joinToString(""))
    }

    /** Toda nota que soa é do acorde e as notas que fazem o acorde estão lá (a quinta justa pode faltar em acorde de 4 notas). */
    private fun confere(acorde: String, casas: List<Int>, cordas: List<Int>): String? {
        val an = Acordes.analisar(acorde) ?: return "sem análise"
        if (casas.size != 4) return "não tem 4 cordas"
        // só o acorde de duas notas (Si♭5) pode deixar a 4ª corda sem tocar
        if (casas.any { it < 0 } && (an.tipo != "5" || casas.drop(1).any { it < 0 })) return "corda abafada"
        val notas = an.intervalos.map { (an.raiz + it) % 12 }.toSet()
        val soam = casas.mapIndexedNotNull { i, c -> if (c < 0) null else (cordas[i] + c) % 12 }.toSet()
        if (!notas.containsAll(soam)) return "nota fora do acorde: $soam em $notas"
        val quinta = (an.raiz + 7) % 12
        val precisa = if (notas.size >= 4 && quinta in notas) notas - quinta else notas
        if (!soam.containsAll(precisa)) return "falta nota: $soam sem ${precisa - soam}"
        val presas = casas.filter { it > 0 }
        if (presas.isNotEmpty() && presas.max() - presas.min() > 3) return "abertura grande"
        if ((presas.maxOrNull() ?: 0) > 12) return "casa alta"
        return null
    }

    @Test fun qualquerAcordeDaCifraTemDesenhoCertoNoUkulele() {
        val tipos = listOf("", "m", "7", "m7", "7M", "sus4", "sus2", "6", "m6", "º", "m7(b5)", "+", "7sus4", "9", "5")
        var total = 0
        for (af in listOf(padrao, solGrave)) for (raiz in Acordes.NOTAS + listOf("Db", "Eb", "Gb", "Ab", "Bb")) for (t in tipos) {
            val a = raiz + t
            val f = Formas.forma(a, "ukulele", af)
            assertNotNull("ukulele sem desenho para $a", f)
            val erro = confere(a, f!!.casas, af)
            assertNull("ukulele $a ${f.casas}: $erro", erro)
            total++
        }
        assertTrue(total > 300)
    }

    // ------------------------------------------------------------------ Ajustes

    @Test fun ajustesGuardamAAfinacaoDoUkulele() {
        val a = Ajustes(instrumentoAcordes = uke, afinacaoUkulele = 1, afinacaoCavaco = 1, afinacaoViola = 2)
        assertEquals("ukulele", a.instrumentoDosAcordes.id)
        assertEquals(1, a.afinacaoIndiceDosAcordes)
        assertEquals("Sol grave (Low G)", a.afinacaoDosAcordes.nome)
        assertEquals(solGrave, a.notasDosAcordes)
        assertEquals("Acordes para ukulele · Sol grave (Low G)", a.tituloDosAcordes)
        assertEquals("Acordes para ukulele", Ajustes(instrumentoAcordes = uke).tituloDosAcordes)
        // cada instrumento com a sua
        assertEquals(0, a.comAfinacao(uke, 0).afinacaoUkulele)
        assertEquals(1, a.comAfinacao(uke, 0).afinacaoCavaco)
        assertEquals(2, a.comAfinacao(uke, 0).afinacaoViola)
        assertEquals(1, a.indiceAfinacao(uke))
        // gravação do afinador para o ukulele
        assertEquals(1, DoAfinador.afinacaoDoInstrumento(DoAfinador.UKULELE, uke, 1, null))
        assertEquals(1, DoAfinador.afinacaoDoInstrumento(DoAfinador.UKULELE, 0, 0, 1))
        assertEquals(1, DoAfinador.afinacaoDoInstrumento(DoAfinador.UKULELE, 0, 0, 9))
        assertEquals(0, DoAfinador.afinacaoDoInstrumento(DoAfinador.UKULELE, 1, 2, null))
    }

    // ------------------------------------------------------------------ Aprender

    @Test fun aprenderComUkulele() {
        for (afi in 0..1) {
            val notas = INSTRUMENTOS[uke].afinacoes[afi].cordas.map { it.midi }
            val lista = Quiz.paraConhecer(uke, afi, notas)
            assertEquals("todos os acordes do ukulele têm desenho de quem começa", Quiz.acordes(uke, afi).size, lista.size)
            // o mais fácil primeiro: Dó (um dedo)
            assertEquals("C", lista.first())
            assertEquals("C", Quiz.tonica(uke, afi))
            for (p in Trocas.pares(uke, afi)) {
                assertNotNull(Quiz.desenho(p.a, uke, notas))
                assertNotNull(Quiz.desenho(p.b, uke, notas))
            }
            val seqs = Sequencias.de(uke, afi)
            assertTrue(seqs.size >= 4)
            assertEquals(seqs.size, seqs.map { it.id }.toSet().size)
            for (s in seqs) for (a in s.acordes) assertNotNull("${s.id} $a", Quiz.desenho(a, uke, notas))
        }
        // os tons fáceis do ukulele: Dó, Sol, Fá e Lá menor
        val todos = Sequencias.de(uke, 0).flatMap { it.acordes }.toSet()
        assertTrue(todos.containsAll(listOf("C", "G", "F", "Am")))
        // levadas: nada de samba (cavaquinho) nem bossa (violão)
        val ls = Sugestao.levadas(uke).map { it.id }
        assertFalse("samba" in ls)
        assertFalse("bossa" in ls)
        assertTrue("pop" in ls && "marcha" in ls)
        // o recorde do ukulele não se mistura com o do violão
        assertTrue(Trocas.chave(uke, 0, Trocas.pares(uke, 0)[0]).startsWith("troca|ukulele|"))
        assertEquals("ukulele|1", Sugestao.chave(uke, 1))
    }
}
