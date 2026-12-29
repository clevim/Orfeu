package app.orfeu

import app.orfeu.data.Achado
import app.orfeu.data.Fontes
import app.orfeu.data.Musica
import app.orfeu.ui.components.fichaDoRepertorio
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

/** Revisão de telas e fluxos (busca, repertório) antes do teste no celular. */
class RevisaoR1Test {
    @Test fun nadaAchadoFicaGuardadoParaVoltarSemBuscarDeNovo() = runBlocking {
        val vazia: suspend (String) -> List<Achado> = { emptyList() }
        val envios = Fontes.buscarAosPoucos("xyzw qwerty", listOf(vazia, vazia)).toList()
        assertEquals(emptyList<Achado>(), envios.last().achados)
        // Ao voltar para a aba Cifras a tela mostra "Não achei" (lista vazia guardada), e não "Procurando…" de novo.
        assertEquals(emptyList<Achado>(), Fontes.buscaGuardada("xyzw qwerty"))
    }

    @Test fun semInternetNaoFicaGuardado() = runBlocking {
        val sem: suspend (String) -> List<Achado> = { throw IOException("sem rede") }
        Fontes.buscarAosPoucos("musica sem rede aqui", listOf(sem, sem)).toList()
        // sem internet a próxima vez procura de novo
        assertNull(Fontes.buscaGuardada("musica sem rede aqui"))
    }

    @Test fun fichaDoRepertorioNaoPoeOTomEmCaixaAlta() {
        val bm = Musica(titulo = "Romaria", artista = "Renato Teixeira", fonte = "cifraclub", tom = "Bm")
        assertEquals("TOM\u00A0Bm · CIFRA\u00A0CLUB", fichaDoRepertorio(bm))
        // G subindo meio tom vira Lá bemol: "Ab", e não "AB"
        val ab = bm.copy(tom = "G", transposicao = 1)
        assertEquals("TOM\u00A0Ab · CIFRA\u00A0CLUB", fichaDoRepertorio(ab))
        assertEquals("PDF", fichaDoRepertorio(Musica(titulo = "x", fonte = "pdf")))
    }
}
