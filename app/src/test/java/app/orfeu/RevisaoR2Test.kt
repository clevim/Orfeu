package app.orfeu

import app.orfeu.learn.Andamento
import app.orfeu.learn.Levadas
import app.orfeu.learn.Quiz
import app.orfeu.learn.Som
import app.orfeu.tuner.Estado
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.Leitura
import app.orfeu.tuner.antesParaDesfazer
import app.orfeu.ui.screens.rolarDoComeco
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/** Revisão de telas e fluxos (cifra, afinador, aprender) antes do teste no celular. */
class RevisaoR2Test {
    @Test fun rolarNoFimRecomecaMesmoComABarraDeCimaDeVolta() {
        // A rolagem sozinha parou no fim (1000 px). Parada, a barra de cima volta e o máximo sobe para 1150:
        // o "Rolar" ainda vale como "do começo" (antes rolava 150 px e parava de novo).
        assertTrue(rolarDoComeco(valor = 1000, maximo = 1150, fimEm = 1000))
        assertTrue(rolarDoComeco(valor = 1150, maximo = 1150, fimEm = -1))
        // A pessoa subiu com o dedo depois do fim: rola dali.
        assertFalse(rolarDoComeco(valor = 600, maximo = 1150, fimEm = 1000))
        // No meio da música, sem ter chegado ao fim.
        assertFalse(rolarDoComeco(valor = 500, maximo = 1150, fimEm = -1))
        // Cifra que cabe na tela inteira: não há "fim" para recomeçar.
        assertFalse(rolarDoComeco(valor = 0, maximo = 0, fimEm = 0))
    }

    @Test fun doisToquesNoRecomecarNaoApagamODesfazer() {
        val tresAfinadas = Leitura(estado = Estado.AFINADO, corda = 2, afinadas = setOf(0, 1, 2), festa = 3)
        val zerada = Leitura(festa = 3)
        // primeiro toque: guarda as três cordas
        val primeiro = antesParaDesfazer(tresAfinadas, null, agoraMs = 10_000, recomecouEmMs = 0)
        assertSame(tresAfinadas, primeiro)
        // segundo toque 1 s depois, sem nada afinado no meio: continua guardando as três
        assertSame(tresAfinadas, antesParaDesfazer(zerada, primeiro, agoraMs = 11_000, recomecouEmMs = 10_000))
        // muito depois (o aviso com o Desfazer já sumiu): o "antes" passa a ser o de agora
        assertSame(zerada, antesParaDesfazer(zerada, primeiro, agoraMs = 30_000, recomecouEmMs = 10_000))
        // afinou uma corda depois do primeiro: o segundo toque guarda essa
        val uma = Leitura(estado = Estado.AFINADO, afinadas = setOf(0), festa = 4)
        assertSame(uma, antesParaDesfazer(uma, primeiro, agoraMs = 12_000, recomecouEmMs = 10_000))
    }

    @Test fun todasAsLevadasEmTodosOsAndamentosTocamSemEstourar() {
        val cordas = listOf(48, 52, 55, 60, 64)
        for (l in Levadas.TODAS) {
            var bpm = Andamento.MIN
            while (bpm <= Andamento.MAX) {
                val pcm = Som.compasso(l, bpm, cordas, comClique = true, comGolpes = true)
                val porFatia = Andamento.amostrasPorFatia(bpm, l.subdiv, Som.TAXA)
                assertEquals("${l.id} a $bpm", porFatia * l.fatias, pcm.size)
                assertTrue(pcm.maxOf { abs(it.toInt()) } <= (Short.MAX_VALUE * Som.PICO).toInt() + 1)
                // a última amostra do laço cai na última fatia (a fatia acesa nunca passa do desenho)
                assertEquals(l.fatias - 1, Andamento.fatiaNaAmostra(pcm.size - 1L, porFatia, l.fatias))
                bpm = Andamento.andar(bpm, 1).takeIf { it > bpm } ?: (Andamento.MAX + 1)
            }
        }
    }

    @Test fun ouvidoEJogoEmTodosOsInstrumentosEAfinacoes() {
        val rnd = Random(3)
        INSTRUMENTOS.forEachIndexed { i, inst ->
            inst.afinacoes.forEachIndexed { a, af ->
                val notas = af.cordas.map { it.midi }
                val lista = Quiz.acordes(i, a).filter { Quiz.desenho(it, i, notas) != null }
                assertTrue("${inst.id} ${af.nome}: acordes para conhecer", lista.size >= 3)
                repeat(30) {
                    val p = Quiz.sortear(lista, null, rnd) { Quiz.desenho(it, i, notas) }!!
                    assertTrue(p.opcoes.size >= 2 && p.certa in p.opcoes.indices)
                }
                val grave = notas.min()
                repeat(30) {
                    val (x, y) = Quiz.sortearSubida(grave, notas.max() + 5, rnd)
                    assertTrue(abs(x - y) in 2..7)
                    assertTrue(Som.duasNotas(x, y).isNotEmpty())
                }
                repeat(30) { assertTrue(Quiz.sortearCorda(af.cordas.size, 0, rnd) in 1 until af.cordas.size) }
            }
        }
    }
}
