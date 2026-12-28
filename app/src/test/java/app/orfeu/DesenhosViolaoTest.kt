package app.orfeu

import app.orfeu.music.Acordes
import app.orfeu.music.DesenhosViolao
import app.orfeu.music.Formas
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/** Banco de desenhos de violão (chords-db, MIT) conferido contra a análise do próprio app. */
class DesenhosViolaoTest {
    companion object {
        private val AFINACAO = Formas.VIOLAO_PADRAO

        /** O asset, procurado a partir de onde o Gradle roda o teste (módulo app/, raiz do projeto ou o build daqui). */
        fun arquivo(): File = listOf(
            "src/main/assets/${DesenhosViolao.ARQUIVO}",
            "app/src/main/assets/${DesenhosViolao.ARQUIVO}",
            "tests/res/assets/${DesenhosViolao.ARQUIVO}",
        ).map { File(it) }.firstOrNull { it.isFile } ?: error("não achei ${DesenhosViolao.ARQUIVO}")

        private var descartadas = -1

        @BeforeClass @JvmStatic fun carregar() {
            descartadas = DesenhosViolao.carregar(arquivo().readText())
        }
    }

    @Test fun arquivoPequenoEComMuitosAcordes() {
        assertTrue("arquivo grande demais", arquivo().length() < 150_000)
        assertTrue(DesenhosViolao.tamanho > 400)
    }

    @Test fun todaPosicaoDoArquivoBateComOAcorde() {
        // conferência independente: cada posição do arquivo, nota por nota, contra Acordes.analisar
        val violao = JSONObject(arquivo().readText()).getJSONObject("violao")
        var total = 0
        val ruins = mutableListOf<String>()
        for (nome in violao.keys()) {
            val an = Acordes.analisar(nome)
            if (an == null) { ruins += "$nome (o app não entende o nome)"; continue }
            val notas = an.intervalos.map { (an.raiz + it) % 12 }.toSet()
            val baixo = an.baixo?.takeIf { it != an.raiz }
            val lista = violao.getJSONArray(nome)
            for (i in 0 until lista.length()) {
                total++
                val arr = lista.getJSONArray(i)
                val casas = (0 until arr.length()).map { arr.getInt(it) }
                val soadas = casas.withIndex().filter { it.value >= 0 }
                val pcs = soadas.map { (AFINACAO[it.index] + it.value) % 12 }
                val grave = pcs.firstOrNull()
                val ok = casas.size == 6 && pcs.all { it in notas || it == baixo } && (baixo == null || grave == baixo) &&
                    (notas - (an.raiz + 7) % 12).all { it in pcs }
                if (!ok) ruins += "$nome $casas"
            }
        }
        assertTrue("posições que não batem: $ruins", ruins.isEmpty())
        assertEquals(0, descartadas)
        assertTrue(total > 1500)
    }

    @Test fun sufixosMapeadosParaAEscritaDoApp() {
        val nomes = listOf(
            "C", "Am", "G7", "Dm7", "F7M", "Bº", "Bm7(b5)", "F#m7(5-)", "E7(4)", "A4", "Asus2", "C+", "D6", "Em6",
            "G7M", "C#m7", "Ab", "Eb", "Bb7", "Db7M", "Gm7M", "E5", "A7(b5)", "C7(#5)", "Bbsus4", "G#º",
            "C/E", "G/B", "Am/C", "D/F#",
        )
        for (n in nomes) {
            val f = DesenhosViolao.melhor(n)
            assertNotNull("sem desenho para $n", f)
            val an = Acordes.analisar(n)!!
            assertTrue("$n ${f!!.casas}", DesenhosViolao.confere(f.casas, an))
            assertTrue("$n dedos", Formas.dedos(f.casas).first <= 4)
        }
    }

    @Test fun escolheODesenhoMaisFacil() {
        // nada de cordas do meio abafadas quando há opção sem elas
        val dm7 = DesenhosViolao.melhor("Dm7")!!.casas
        assertEquals(listOf(-1, -1, 0, 2, 1, 1), dm7)
        assertEquals(listOf(-1, 3, 2, 0, 1, 0), DesenhosViolao.melhor("C")!!.casas)
        // baixo na tônica quando dá
        val cm = DesenhosViolao.melhor("Cm")!!.casas
        assertEquals(0, (AFINACAO[cm.indexOfFirst { it >= 0 }] + cm.first { it >= 0 }) % 12)
    }

    @Test fun formasDoAppUsamOBancoSemPerderOsDesenhosDeSempre() {
        // os desenhos escolhidos à mão e os já testados continuam
        assertEquals(listOf(-1, 1, 3, 3, 3, 1), Formas.forma("Bb", "violao", AFINACAO)!!.casas)
        assertEquals(listOf(2, 0, 0, 2, 3, 2), Formas.forma("D/F#", "violao", AFINACAO)!!.casas)
        assertEquals(listOf(-1, 3, 2, 3, 1, 0), Formas.forma("C7(9)", "violao", AFINACAO)!!.casas)
        assertEquals(listOf(3, 2, 0, 0, 0, 2), Formas.forma("G7M", "violao", AFINACAO)!!.casas)
        // um acorde fora da tabela à mão vem do banco
        val dim = Formas.forma("C#º", "violao", AFINACAO)!!
        assertEquals(DesenhosViolao.melhor("C#º")!!.casas, dim.casas)
        // outros instrumentos não mudam
        val cav = Formas.forma("C", "cavaco", listOf(62, 67, 71, 74))!!
        assertEquals(4, cav.casas.size)
        // desenho cabe no diagrama (4 casas a partir da base)
        for (n in listOf("Ab7M", "F#m7(b5)", "Ebº", "B7(#5)", "Gsus2")) {
            val f = Formas.forma(n, "violao", AFINACAO) ?: continue
            val presas = f.casas.filter { it > 0 }
            if (presas.isNotEmpty()) assertTrue("$n ${f.casas} base ${f.base}", presas.max() - f.base + 1 <= 4)
        }
    }
}
