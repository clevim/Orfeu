package app.orfeu

import app.orfeu.music.Cifra
import app.orfeu.music.TipoLinha
import app.orfeu.ui.screens.indiceTessela
import app.orfeu.ui.screens.juntarPares
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bancada: peças da cifra (linha atual) e a escala de tesselas da roseta do afinador. */
class BancadaCifraAfinadorTest {

    @Test fun acordeComLetraViraUmaPecaSo() {
        val texto = "[Intro] G  C  G\n\n[Primeira Parte]\nG              C\nQuando a chuva demora\nD7\nNo sertão\n"
        val itens = juntarPares(Cifra.agrupar(Cifra.montar(texto, 0, false, 80)))
        val pares = itens.filter { it.linhas.size == 2 }
        assertEquals(2, pares.size)
        pares.forEach {
            assertEquals(TipoLinha.ACORDES, it.linhas[0].tipo)
            assertEquals(TipoLinha.LETRA, it.linhas[1].tipo)
            assertTrue(it.marcavel)
        }
        // a introdução (só acordes) e o nome da parte não viram "linha atual"
        val intro = itens.first { it.linhas.first().tipo == TipoLinha.ACORDES && it.linhas.size == 1 }
        assertFalse(intro.marcavel)
        assertFalse(itens.first { it.linhas.first().tipo == TipoLinha.SECAO }.marcavel)
    }

    @Test fun tablaturaContinuaJunta() {
        val texto = "[Solo]\nE|---3---|\nB|---0---|\nG|---0---|\n"
        val itens = juntarPares(Cifra.agrupar(Cifra.montar(texto, 0, false, 80)))
        val tab = itens.first { it.linhas.first().tipo == TipoLinha.TAB }
        assertEquals(3, tab.linhas.size)
        assertFalse(tab.marcavel)
    }

    @Test fun tesselasCobremDeMenos50AMais50() {
        assertEquals(0f, indiceTessela(-50f), 0.001f)
        assertEquals(10f, indiceTessela(0f), 0.001f)
        assertEquals(20f, indiceTessela(50f), 0.001f)
        // fora da escala fica na ponta
        assertEquals(0f, indiceTessela(-90f), 0.001f)
        assertEquals(20f, indiceTessela(300f), 0.001f)
        // cada tessela vale 5 cents
        assertEquals(11f, indiceTessela(5f), 0.001f)
    }
}

/** As peças da tela (linha atual) têm exatamente as mesmas linhas que Cifra.montar, em qualquer largura e tom. */
class BancadaPecasIguaisTest {
    private val textos = listOf(
        "[Intro] G  C  G  D7  G\n\n[Primeira Parte]\nG                    C\n  Quando a chuva demora a cair no sertão\nG          D7         G\n  O povo olha o céu e reza com o coração\n",
        "Am7         D7(9)          G7M     C7M\nE eu te quero assim, linda como a lua cheia que clareia o mar\n\n\nSó letra sem acorde nenhum aqui nesta linha comprida de verdade\n",
        "[Solo] G  D  Em  C\nE|-----3-----2-----0---|\nB|---3-----3-----0-----|\n\nC          D         G     Em\n  Minha mulher de quarenta\nD7                                   G\nCurta\n",
    )

    @Test fun mesmasLinhasQueMontar() {
        for (t in textos) for (col in listOf(0, 12, 18, 24, 31, 40, 80)) for (s in listOf(0, 2, -3)) for (b in listOf(false, true)) {
            val esperado = Cifra.montar(t, s, b, col)
            val pecas = app.orfeu.ui.screens.montarPecas(t, s, b, col).flatMap { it.linhas }
            assertEquals("col=$col s=$s", esperado, pecas)
        }
    }
}
