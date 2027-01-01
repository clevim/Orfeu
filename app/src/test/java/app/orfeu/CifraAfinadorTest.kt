package app.orfeu

import app.orfeu.data.Musica
import app.orfeu.data.Tamanhos
import app.orfeu.data.DoAfinador
import app.orfeu.data.afinacaoDosAcordes
import app.orfeu.data.instrumentoDosAcordes
import app.orfeu.data.notasDosAcordes
import app.orfeu.data.tituloDosAcordes
import app.orfeu.music.Capotraste
import app.orfeu.music.Cifra
import app.orfeu.music.Formas
import app.orfeu.music.TipoLinha
import app.orfeu.tuner.Falas
import app.orfeu.tuner.CAVACO_LIGADO
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.notaFalada
import app.orfeu.tuner.notaVisivel
import app.orfeu.tuner.ordinalMasculino
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rodada 4: capotraste sugerido, tamanho "Pequena", acorde órfão, nomes falados das notas. */
class CifraAfinadorTest {
    private val violao = Formas.VIOLAO_PADRAO

    // ---- Ajustes ----

    @Test fun tamanhoPequenaNaFrenteSemMudarONormal() {
        assertEquals(listOf(16, 18, 22, 26, 30), Tamanhos.cifraSp)
        assertEquals(18, Tamanhos.cifraSp[Tamanhos.FONTE_NORMAL])
        assertEquals("Normal", Tamanhos.nomes[Tamanhos.FONTE_NORMAL])
        assertEquals(Tamanhos.cifraSp.size, Tamanhos.nomes.size)
    }

    @Test fun indiceAntigoDaLetraAndaUmaCasa() {
        // nada gravado: Normal
        assertEquals(Tamanhos.FONTE_NORMAL, Tamanhos.fonteGravada(null, null))
        // gravado no formato antigo (0 = Normal 18, 3 = Enorme 30): continua no mesmo tamanho
        for (antigo in 0..3) {
            val novo = Tamanhos.fonteGravada(antigo, null)
            assertEquals(listOf(18, 22, 26, 30)[antigo], Tamanhos.cifraSp[novo])
        }
        // o índice novo vale sobre o antigo; fora da faixa, fica no limite
        assertEquals(0, Tamanhos.fonteGravada(2, 0))
        assertEquals(Tamanhos.cifraSp.size - 1, Tamanhos.fonteGravada(9, null))
    }

    @Test fun velocidadePadraoCinco() {
        assertEquals(5, app.orfeu.data.Ajustes().velocidade)
        assertEquals(Tamanhos.FONTE_NORMAL, app.orfeu.data.Ajustes().fonte)
        assertFalse(app.orfeu.data.Ajustes().verAcordes)
    }

    @Test fun instrumentoDosDesenhosVemDoAfinador() {
        assertEquals(0 to 0, DoAfinador.inicial(0, 0))
        assertEquals(1 to 2, DoAfinador.inicial(1, 2))
        // a afinação só vale para a viola; violão e cavaquinho têm uma só (cavaquinho desligado: cai no violão)
        assertEquals((if (CAVACO_LIGADO) 2 else 0) to 0, DoAfinador.inicial(2, 1))
        assertEquals(3 to 0, DoAfinador.inicial(3, 1))
        // valores fora da faixa (gravação antiga ou estragada) não quebram: violão
        assertEquals(0 to 0, DoAfinador.inicial(7, 5))
        assertEquals(0 to 0, DoAfinador.inicial(-1, 0))
        assertEquals(1 to 2, DoAfinador.inicial(1, 9))
        assertEquals(4, INSTRUMENTOS.size)
        assertEquals(3, INSTRUMENTOS[1].afinacoes.size)
    }

    @Test fun leituraDosDesenhosNosAjustes() {
        val a = app.orfeu.data.Ajustes(instrumentoAcordes = 1, afinacaoViola = 1)
        assertEquals("viola", a.instrumentoDosAcordes.id)
        assertEquals("Cebolão em Ré", a.afinacaoDosAcordes.nome)
        assertEquals(5, a.notasDosAcordes.size)
        assertEquals("Acordes para viola caipira · Cebolão em Ré", a.tituloDosAcordes)
        assertEquals("Acordes para violão", app.orfeu.data.Ajustes().tituloDosAcordes)
        // a afinação da viola não vale para o cavaquinho
        assertEquals("Padrão", app.orfeu.data.Ajustes(instrumentoAcordes = 2, afinacaoViola = 2).afinacaoDosAcordes.nome)
    }

    @Test fun capotrasteGuardadoNaMusica() {
        val m = Musica(titulo = "Asa Branca", fonte = "cifraclub", capotraste = 2)
        assertEquals(2, Musica.de(m.json()).capotraste)
        assertEquals(0, Musica.de(Musica(titulo = "x", fonte = "texto").json()).capotraste)
    }

    // ---- Capotraste ----

    @Test fun pestanaDeVerdade() {
        assertTrue(Capotraste.pedePestana(listOf(1, 3, 3, 2, 1, 1))) // F
        assertTrue(Capotraste.pedePestana(listOf(-1, 2, 4, 4, 3, 2))) // Bm
        assertFalse(Capotraste.pedePestana(listOf(-1, -1, 0, 2, 3, 2))) // D
        assertFalse(Capotraste.pedePestana(listOf(-1, 3, 2, 0, 1, 0))) // C
        assertFalse(Capotraste.pedePestana(listOf(0, 2, 2, 0, 0, 0))) // Em
    }

    @Test fun sugereCasaQueTiraAsPestanas() {
        // Tom de Lá com F#m e Bm: com o capotraste na 2ª casa vira G, Em, Am, D (sem pestana)
        val acordes = listOf("A", "F#m", "Bm", "E")
        assertTrue(Capotraste.pestanas(acordes, 0, "violao", violao) >= 2)
        assertEquals(2, Capotraste.sugerir(acordes, "violao", violao))
        assertEquals(0, Capotraste.pestanas(acordes, 2, "violao", violao))
    }

    @Test fun naoSugereQuandoNaoPrecisa() {
        assertEquals(0, Capotraste.sugerir(listOf("G", "C", "D7", "Em"), "violao", violao))
        assertEquals(0, Capotraste.sugerir(emptyList(), "violao", violao))
        assertEquals("capotraste na 2ª casa", Capotraste.descrever(2))
    }

    @Test fun empateFicaComACasaMaisBaixa() {
        // F e Bb: a 1ª casa já deixa E e A (sem pestana); casas mais altas não ganham
        assertEquals(1, Capotraste.sugerir(listOf("F", "Bb"), "violao", violao))
    }

    // ---- Cifra ----

    @Test fun acordeOrfaoGanhaLinhaDeLetraVazia() {
        val texto = "G      D7         G\nLeva junto"
        val l = Cifra.montar(texto, 0, false, 14)
        // o último G passou do fim da letra e da largura: desce sozinho, com uma linha de letra vazia embaixo
        assertEquals(listOf(TipoLinha.ACORDES, TipoLinha.LETRA, TipoLinha.ACORDES, TipoLinha.LETRA), l.map { it.tipo })
        assertEquals("Leva junto", l[1].texto)
        assertEquals("G", l[2].texto)
        assertEquals("", l[3].texto)
        // sem quebra, a letra não ganha espaços no fim
        assertEquals("Leva junto", Cifra.montar(texto, 0, false, 40)[1].texto)
    }

    @Test fun acordesSemLetraNaoGanhamLinhaVazia() {
        val l = Cifra.montar("Intro:  G  C  G  D7  G  C  G  D7", 0, false, 12)
        assertTrue(l.all { it.tipo == TipoLinha.ACORDES })
    }

    @Test fun rotuloNoComecoDaLinhaDeAcordes() {
        assertEquals("Intro:".length, Cifra.rotuloDaLinha("Intro:  G  C"))
        assertEquals("Solo:".length, Cifra.rotuloDaLinha("Solo: Am  G"))
        assertEquals("Final:".length, Cifra.rotuloDaLinha("Final: C"))
        assertEquals(0, Cifra.rotuloDaLinha("G  C  D"))
        // a linha que sai do Cifra.montar com "[Intro]" também tem o rótulo
        val l = Cifra.montar("[Intro] G  C", 0, false, 40)
        assertEquals("Intro:", l[0].texto.take(Cifra.rotuloDaLinha(l[0].texto)))
    }

    @Test fun acordeComBaixoTemDesenho() {
        val f = Formas.forma("E/G#", "violao", violao)
        assertTrue(f != null)
        // o baixo (Sol sustenido) é a nota mais grave do desenho
        val casas = f!!.casas
        val i = casas.indexOfFirst { it >= 0 }
        assertEquals(8, (violao[i] + casas[i]) % 12)
    }

    // ---- Afinador: nomes falados ----

    @Test fun nomesDasNotas() {
        assertEquals("Sol sustenido", notaFalada("Sol#"))
        assertEquals("Fá sustenido", notaFalada("Fá#"))
        assertEquals("Si bemol", notaFalada("Sib"))
        assertEquals("Mi", notaFalada("Mi"))
        assertEquals("Sol♯", notaVisivel("Sol#"))
        assertEquals("terceiro", ordinalMasculino("3ª"))
        assertEquals("quinto", ordinalMasculino("5ª"))
    }

    @Test fun frasesDaVozSemCerquilha() {
        val viola = INSTRUMENTOS[1].afinacoes[0]
        val par3 = viola.cordas[2]
        assertEquals("Aperte um pouco o terceiro par, Sol sustenido.", Falas.ajustar(true, par3, true))
        assertEquals("Solte um pouco o terceiro par, Sol sustenido.", Falas.ajustar(false, par3, true))
        assertEquals("O terceiro par, Sol sustenido, afinado.", Falas.afinada(par3, true))
        assertEquals("Agora, o quinto par, Si.", Falas.proxima(viola.cordas[0], true))
        val violao = INSTRUMENTOS[0].afinacoes[0]
        assertEquals("Solte um pouco a corda Mi.", Falas.ajustar(false, violao.cordas[0], false))
        assertEquals("Corda Sol afinada.", Falas.afinada(violao.cordas[3], false))
        assertEquals("Agora, a quinta corda, Lá.", Falas.proxima(violao.cordas[1], false))
        for (af in INSTRUMENTOS.flatMap { it.afinacoes }) for (cd in af.cordas) {
            for (f in listOf(Falas.ajustar(true, cd, true), Falas.afinada(cd, false), Falas.proxima(cd, true))) {
                assertFalse(f, f.contains('#'))
                assertFalse(f, f.contains("Afrouxe"))
            }
        }
    }

    @Test fun violaRepeteNotasEntrePares() {
        // por isso a viola começa no modo manual (AfinadorVM.automaticoAgora)
        for (af in INSTRUMENTOS[1].afinacoes) {
            val nomes = af.cordas.map { it.nome }
            assertTrue(af.nome, nomes.size > nomes.toSet().size)
        }
        assertTrue(INSTRUMENTOS[1].emPares)
        assertFalse(INSTRUMENTOS[0].emPares || INSTRUMENTOS[2].emPares)
    }
}
