package app.orfeu

import app.orfeu.ui.components.afinacaoDesenho
import app.orfeu.ui.components.juntarInfo
import app.orfeu.ui.components.tituloFaixaAcordes
import org.junit.Assert.assertEquals
import org.junit.Test

/** Correções finais, parte A (telas gerais): desenhos por afinação de cada instrumento e textos das fichas. */
class CorrecoesATest {

    @Test
    fun desenhosSeguemAAfinacaoDeCadaInstrumento() {
        // violão tem uma afinação só: qualquer índice dá a padrão
        assertEquals(listOf(40, 45, 50, 55, 59, 64), afinacaoDesenho(0, 2).cordas.map { it.midi })
        // viola: o índice escolhe a afinação
        assertEquals("Cebolão em Ré", afinacaoDesenho(1, 1).nome)
        // cavaquinho: 0 Padrão (Ré-Sol-Si-Ré), 1 Natural (Ré-Sol-Si-Mi) — antes o índice era ignorado fora da viola
        assertEquals(listOf(62, 67, 71, 74), afinacaoDesenho(2, 0).cordas.map { it.midi })
        assertEquals(listOf(62, 67, 71, 76), afinacaoDesenho(2, 1).cordas.map { it.midi })
        // índice fora da faixa não quebra: fica na última afinação
        assertEquals(afinacaoDesenho(2, 1).nome, afinacaoDesenho(2, 9).nome)
    }

    @Test
    fun tituloDaFaixaComAfinacaoDoCavaquinho() {
        assertEquals("Acordes para cavaquinho", tituloFaixaAcordes(2, 0))
        assertEquals("Acordes para cavaquinho · Natural (Ré-Sol-Si-Mi)", tituloFaixaAcordes(2, 1))
        assertEquals("Acordes para viola caipira · Cebolão em Mi", tituloFaixaAcordes(1, 0))
    }

    @Test
    fun cabecalhoDoVideoComCapotraste() {
        // o que o vídeo com a cifra escreve embaixo do nome: o tom que soa e a casa do capotraste
        val t = juntarInfo(listOf("Tom B (Si)", app.orfeu.music.Capotraste.descrever(2)))
        assertEquals("Tom B (Si) · capotraste na 2ª casa", t.replace('\u00A0', ' '))
    }
}
