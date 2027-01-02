package app.orfeu

import app.orfeu.learn.Quiz
import app.orfeu.learn.Sequencias
import app.orfeu.learn.Trocas
import app.orfeu.tuner.afinacaoDe
import app.orfeu.ui.components.comZeros
import app.orfeu.ui.components.maiorReserva
import app.orfeu.ui.components.numerosFixos
import app.orfeu.ui.components.textoGuardar
import app.orfeu.ui.screens.avisoDaSequencia
import app.orfeu.ui.screens.avisosDaSequenciaPossiveis
import app.orfeu.ui.screens.recadosDaEscutaPossiveis
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * O texto que troca sem empurrar a tela: as listas de frases possíveis (a reserva de altura usa a maior) têm de
 * conter tudo o que a tela pode mostrar ali, e a conta da reserva pega a maior.
 */
class TextoEstavelTest {
    private val violao = afinacaoDe(0, 0)
    private val notas = violao.cordas.map { it.midi }

    @Test
    fun maiorReservaPegaAMaiorEZeroSemNada() {
        assertEquals(0, maiorReserva(emptyList<String>()) { it.length })
        assertEquals(5, maiorReserva(listOf("a", "abcde", "abc")) { it.length })
    }

    @Test
    fun comZerosAcrescentaAVersaoComZerosSoQuandoTemAlgarismo() {
        // o zero sai noutra fonte (zeroLimpo), um pouco mais alta: a reserva mede também com zeros
        assertEquals(listOf("página 12 de 105", "página 00 de 000"), comZeros(listOf("página 12 de 105")))
        assertEquals(listOf("Estou ouvindo"), comZeros(listOf("Estou ouvindo", "Estou ouvindo")))
        assertEquals(listOf("100%"), comZeros(listOf("100%", "000%")).take(1))
    }

    @Test
    fun numerosFixosLigaOsAlgarismosDeLarguraFixa() {
        val base = TextStyle(fontSize = 19.sp, lineHeight = 27.sp)
        assertEquals("tnum", base.numerosFixos().fontFeatureSettings)
        assertEquals(base.fontSize, base.numerosFixos().fontSize)
        assertEquals(base.lineHeight, base.numerosFixos().lineHeight)
    }

    @Test
    fun avisosDaSequenciaTemTudoQueOPainelMostra() {
        for (inst in listOf(0, 1, 3)) {
            for (seq in Sequencias.de(inst, 0)) {
                val possiveis = avisosDaSequenciaPossiveis(seq).toSet()
                for (tocando in listOf(false, true)) for (entrada in listOf(false, true)) for (f in 0..(Sequencias.DURACOES.max())) for (p in seq.acordes) {
                    val a = avisoDaSequencia(tocando, entrada, f, p)
                    assertTrue("falta \"$a\" na reserva de ${seq.id}", a in possiveis)
                }
                assertTrue(possiveis.any { it.startsWith("Prepare a troca") })
                assertTrue("Troca em ${Sequencias.DURACOES.max()} compassos" in possiveis)
            }
        }
    }

    @Test
    fun escutaReservaOsRecadosDoMicrofoneEOsDoJulgamento() {
        val pool = Quiz.paraConhecer(0, 0, notas).take(6)
        val alvo = pool.first()
        val forma = Quiz.desenho(alvo, 0, notas)
        val nomeCorda = { i: Int -> "${i + 1}ª corda" to "corda ${i + 1}" }
        val r = recadosDaEscutaPossiveis(alvo, forma, notas, pool, nomeCorda)
        // os que trocam a cada som (ouvindo ↔ ouvindo o acorde) e os do resultado
        assertTrue(("Estou ouvindo" to "Toque quando quiser.") in r)
        assertTrue(("Ouvindo o acorde…" to "Deixe as cordas soarem.") in r)
        assertTrue(("Ligando o microfone…" to "Toque quando quiser.") in r)
        assertTrue(r.any { it.first == "Certo!" })
        assertTrue(r.any { it.first == "Não ouvi direito" && it.second.isNotBlank() })
        assertTrue(r.any { it.first == "Quase" && it.second.endsWith("Toque de novo quando quiser.") })
        // só os dois nomes mais compridos entram como "parece ...": a maior frase de cada um sozinho nunca passa
        // da maior da lista toda (a reserva não fica curta)
        val maior = r.maxOf { it.second.length }
        for (x in pool) {
            val so = recadosDaEscutaPossiveis(alvo, forma, notas, listOf(x), nomeCorda)
            assertTrue("\"parece $x\" passou da reserva", so.maxOf { it.second.length } <= maior)
        }
    }

    @Test
    fun rotuloDeGuardarNuncaPassaDosReservados() {
        // o botão do diálogo do PDF reserva "Marque uma música", "Guardar 1 música" e o de todas marcadas
        for (novas in listOf(2, 9, 10, 100)) {
            val reservados = listOf(textoGuardar(0), textoGuardar(1), textoGuardar(novas))
            for (n in 0..novas) assertTrue(textoGuardar(n).length <= reservados.maxOf { it.length })
        }
    }

    @Test
    fun relogioDasTrocasTemSempreAMesmaLargura() {
        // mono: "1:00" e "0:59" ocupam o mesmo lugar (o TEMPO e o TROCAS não andam de lado)
        val larguras = (0..Trocas.DURACAO_S).map { Trocas.relogio(it).length }.toSet()
        assertEquals(1, larguras.size)
    }
}
