package app.orfeu

import app.orfeu.data.CifraClub
import app.orfeu.data.ErroCifra
import app.orfeu.data.ErroHttp
import app.orfeu.music.Acordes
import app.orfeu.music.Cifra
import app.orfeu.music.Formas
import app.orfeu.music.TipoLinha
import app.orfeu.tuner.Detector
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.desvio
import app.orfeu.tuner.frequencia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class LogicaTest {
    @Test fun transpoe() {
        assertEquals("A", Acordes.transpor("G", 2))
        assertEquals("C#m7/G#", Acordes.transpor("Bm7/F#", 2))
        assertEquals("A#", Acordes.transpor("Bb", 0).let { Acordes.transpor("A", 1) })
        assertEquals("F#  E7", Acordes.transporLinha("E  D7", 2))
    }

    @Test fun reconheceLinhas() {
        assertTrue(Acordes.linhaDeAcordes("G        D7    Em"))
        assertTrue(Acordes.linhaDeAcordes("  C7(9)   F/A"))
        assertFalse(Acordes.linhaDeAcordes("Lá no alto da serra"))
        assertFalse(Acordes.linhaDeAcordes("A viola responde"))
    }

    @Test fun listaAcordes() {
        val t = "G         D7\nLá no alto\nC   G\n"
        assertEquals(listOf("A", "E7", "D"), Acordes.acordesDoTexto(t, 2))
    }

    @Test fun formasDeTodosInstrumentos() {
        for (inst in INSTRUMENTOS) {
            val af = inst.afinacoes[0].cordas.map { it.midi }
            for (a in listOf("C", "D", "E", "F", "G", "A", "B", "Am", "Em", "Dm", "D7", "G7", "A7", "F#m", "Bb", "C#m")) {
                val f = Formas.forma(a, inst.id, af)
                assertNotNull("${inst.id} $a", f)
                assertEquals(af.size, f!!.casas.size)
            }
        }
    }

    @Test fun formaCalculadaTemNotasCertas() {
        val af = INSTRUMENTOS.first { it.id == "cavaco" }.afinacoes[0].cordas.map { it.midi }
        val f = Formas.forma("C", "cavaco", af)!!
        val notas = f.casas.mapIndexed { i, c -> (af[i] + c) % 12 }.toSet()
        assertEquals(setOf(0, 4, 7), notas)
    }

    @Test fun detectorAchaNotas() {
        val d = Detector(44100)
        for (midi in listOf(40, 45, 50, 55, 59, 64, 62, 67, 71, 74)) {
            val f = frequencia(midi)
            val buf = FloatArray(4096) { i -> (0.5 * sin(2 * PI * f * i / 44100) + 0.25 * sin(4 * PI * f * i / 44100) + 0.1 * sin(6 * PI * f * i / 44100)).toFloat() }
            val achou = d.detectar(buf)
            assertTrue("midi $midi esperado $f achou $achou", abs(1200 * kotlin.math.ln(achou / f) / kotlin.math.ln(2.0)) < 5)
        }
    }

    @Test fun desvioViolaIgnoraOitava() {
        val corda = INSTRUMENTOS.first { it.id == "viola" }.afinacoes[0].cordas[0]
        val f = frequencia(corda.midi - 12) * 1.003
        assertTrue(abs(desvio(f, corda, 440, true) - 5.2) < 1)
    }

    // ---- Cifras: leitura das linhas, transposição e quebra ----

    @Test fun letraComPalavrasQueParecemAcorde() {
        assertFalse(Acordes.linhaDeAcordes("E o sol nasceu"))
        assertFalse(Acordes.linhaDeAcordes("Em cada canto"))
        assertFalse(Acordes.linhaDeAcordes("A lua e o mar"))
        assertFalse(Acordes.linhaDeAcordes("[Refrão]"))
    }

    @Test fun linhasDeAcordesComRotulosESeparadores() {
        assertTrue(Acordes.linhaDeAcordes("[Intro] G  D  Em  C"))
        assertTrue(Acordes.linhaDeAcordes("[Primeira Parte] G  D"))
        assertTrue(Acordes.linhaDeAcordes("Intro: G D Em C"))
        assertTrue(Acordes.linhaDeAcordes("| G  | D  | Em | C  | (2x)"))
        assertTrue(Acordes.linhaDeAcordes("G\u00A0\u00A0D7"))
        assertTrue(Acordes.linhaDeAcordes("C7/9  Bm7(5-)  E7(4)  A4  Bº"))
    }

    @Test fun limpaParentesesSemEstragarOAcorde() {
        assertEquals("C7(9)", Acordes.limparToken("C7(9)"))
        assertEquals("G", Acordes.limparToken("(G)"))
        assertEquals("C7(9)", Acordes.limparToken("(C7(9))"))
        assertEquals(listOf("C7(9)", "G"), Acordes.acordesDoTexto("C7(9)  (G)\nletra", 0))
    }

    @Test fun transposicaoAlinhadaMantemColunas() {
        val l = "G       D7      Em  C"
        val t = Acordes.transporLinhaAlinhada(l, 1, true)
        assertEquals("Ab      Eb7     Fm  Db", t)
        // acorde que cresce usa o espaço seguinte e as colunas seguintes não andam
        assertEquals("F# A", Acordes.transporLinhaAlinhada("E  G", 2))
        assertEquals("[Intro] B  F#", Acordes.transporLinhaAlinhada("[Intro] G  D", 4))
    }

    @Test fun bemoisConformeOTom() {
        assertTrue(Acordes.usaBemol("F"))
        assertTrue(Acordes.usaBemol("Dm"))
        assertFalse(Acordes.usaBemol("G"))
        assertFalse(Acordes.usaBemol("C#m"))
        assertTrue(Acordes.bemolPara("G", 3)) // Sol + 1 tom e meio = Sib
        assertFalse(Acordes.bemolPara("G", 2)) // Lá
        assertEquals("Bb", Acordes.transpor("G", 3, true))
        assertEquals("Ebm7/Bb", Acordes.transpor("Em7/B", -1, true))
    }

    @Test fun descreveTransposicao() {
        assertEquals("tom original", Acordes.descreverTransposicao(0))
        assertEquals("meio tom acima", Acordes.descreverTransposicao(1))
        assertEquals("1 tom acima", Acordes.descreverTransposicao(2))
        assertEquals("1 tom e meio abaixo", Acordes.descreverTransposicao(-3))
        assertEquals("tom original", Acordes.descreverTransposicao(12))
        assertEquals(1, Acordes.normalizarTransposicao(13))
    }

    @Test fun tiposDeAcordeBrasileiros() {
        assertEquals("sus4", Acordes.analisar("A4")!!.tipo)
        assertEquals("7sus4", Acordes.analisar("E7(4)")!!.tipo)
        assertEquals("7M", Acordes.analisar("C7+")!!.tipo)
        assertEquals("7M", Acordes.analisar("Cmaj7")!!.tipo)
        assertEquals("m7(b5)", Acordes.analisar("Bm7(5-)")!!.tipo)
        assertEquals("º", Acordes.analisar("Bº")!!.tipo)
        assertEquals("7", Acordes.analisar("C7(9)")!!.tipo)
        assertEquals("7", Acordes.analisar("C7/9")!!.tipo)
        assertEquals(6, Acordes.analisar("D/F#")!!.baixo)
    }

    @Test fun formasCertasNoViolao() {
        val af = Formas.VIOLAO_PADRAO
        assertEquals(listOf(-1, 1, 3, 3, 3, 1), Formas.forma("Bb", "violao", af)!!.casas)
        assertEquals(listOf(2, 0, 0, 2, 3, 2), Formas.forma("D/F#", "violao", af)!!.casas)
        assertEquals(listOf(-1, 3, 2, 3, 1, 0), Formas.forma("C7(9)", "violao", af)!!.casas)
        // toda forma desenhada só usa notas do acorde e cabe na mão (até 4 dedos)
        for (inst in INSTRUMENTOS) for (afin in inst.afinacoes) {
            val a = afin.cordas.map { it.midi }
            for (nome in listOf("C", "Eb", "F#m", "Bb7", "Am7", "G7M", "E7(4)", "Bm7(5-)", "C#º", "A4", "D6")) {
                val f = Formas.forma(nome, inst.id, a) ?: continue
                val an = Acordes.analisar(nome)!!
                val notas = an.intervalos.map { (an.raiz + it) % 12 }.toSet()
                f.casas.forEachIndexed { i, casa -> if (casa >= 0) assertTrue("${inst.id} $nome", (a[i] + casa) % 12 in notas) }
                assertTrue("${inst.id} $nome dedos", Formas.dedos(f.casas).first <= 4)
                val presas = f.casas.filter { it > 0 }
                if (presas.isNotEmpty()) assertTrue("${inst.id} $nome cabe no desenho", presas.max() - f.base + 1 <= 4)
            }
        }
    }

    @Test fun quebraLevaAcordeJuntoComALetra() {
        val texto = "G                D\n  Olha que coisa mais linda, mais cheia de graça"
        val l = Cifra.montar(texto, 0, false, 20)
        assertTrue(l.all { it.texto.length <= 20 })
        assertEquals(TipoLinha.ACORDES, l[0].tipo)
        // o recuo de 2 espaços da letra sai (Cifra.tirarRecuo) e os acordes andam junto: G e D cabem na 1ª parte
        assertEquals("G              D", l[0].texto)
        // o D continua em cima de "mais" (coluna 17 da linha original)
        val iD = l.indexOfFirst { it.tipo == TipoLinha.ACORDES && it.texto.contains("D") }
        val letra = l[iD + 1].texto
        assertTrue(letra, letra.substring(l[iD].texto.indexOf('D')).startsWith("mais"))
    }

    @Test fun partesSemColcheteELetraSemRecuo() {
        val l = Cifra.montar("[Primeira Parte]\n[Intro] G  C\n\n  G      C\n    Asa branca", 0, false, 40)
        assertEquals("Primeira Parte", l[0].texto)
        assertEquals("Intro:  G  C", l[1].texto)
        // o G estava dentro do recuo: encosta na margem; o C continua em cima do "r" de "branca"
        assertEquals("G    C", l[3].texto)
        assertEquals("Asa branca", l[4].texto)
        assertEquals(l[4].texto.indexOf("branca") + 1, l[3].texto.indexOf('C'))
    }

    @Test fun tablaturaESecaoNaoSaoMexidas() {
        val texto = "[Refrão]\nE|-----0-----3---|\nB|---1---1-------|\n\n\n\nC  G"
        val l = Cifra.montar(texto, 2, false, 10)
        assertEquals(TipoLinha.SECAO, l[0].tipo)
        assertEquals("E|-----0-----3---|", l[1].texto)
        assertEquals(TipoLinha.TAB, l[2].tipo)
        assertEquals(TipoLinha.VAZIA, l[3].tipo)
        assertEquals("D  A", l[4].texto)
        assertEquals(2, Cifra.agrupar(l)[1].size)
    }

    // ---- Cifra Club ----

    @Test fun linksDoCifraClub() {
        assertEquals("https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/",
            CifraClub.normalizarLink("Olha essa: https://m.cifraclub.com.br/luiz-gonzaga/asa-branca/#tabs=false&instrument=cavaco"))
        assertEquals("https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/simplificada.html",
            CifraClub.normalizarLink("cifraclub.com.br/luiz-gonzaga/asa-branca/simplificada.html"))
        assertNull(CifraClub.normalizarLink("https://www.cifraclub.com.br/luiz-gonzaga/"))
        assertNull(CifraClub.normalizarLink("asa branca"))
    }

    @Test fun palpitesDeEndereco() {
        assertEquals("https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/", CifraClub.palpites("Asa Branca - Luiz Gonzaga")[0].url)
        assertEquals("https://www.cifraclub.com.br/ze-ramalho/chao-de-giz/", CifraClub.palpites("Chão de Giz do Zé Ramalho")[0].url)
        assertTrue(CifraClub.palpites("asa branca").isEmpty())
    }

    @Test fun lePaginaDoCifraClub() {
        val html = """
            <html><head><meta property="og:title" content="Asa Branca - Luiz Gonzaga - Cifra Club"></head><body>
            <h1 class="t1">Asa Branca</h1><h2 class="t3"><a href="/luiz-gonzaga/">Luiz Gonzaga</a></h2>
            <span id="cifra_tom">tom: <a href="#">G</a></span>
            <div class="cifra_cnt"><pre>
            [Intro] <b>G</b>  <b>D</b>

            <b>G</b>              <b>C</b>
            Quando olhei a terra ardendo
            <span class="tablatura"><span class="cnt">E|-----0---|</span></span>
            </pre></div></body></html>
        """.trimIndent()
        val c = CifraClub.lerPagina(html, "https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/")
        assertEquals("Asa Branca", c.titulo)
        assertEquals("Luiz Gonzaga", c.artista)
        assertEquals("G", c.tom)
        assertTrue(c.texto.startsWith("[Intro] G  D"))
        assertTrue(c.texto.contains("G              C\nQuando olhei"))
        assertTrue(c.texto.contains("E|-----0---|"))
    }

    @Test fun paginaSemCifraDaMensagemClara() {
        val e = runCatching { CifraClub.lerPagina("<html><h1>Luiz Gonzaga</h1></html>", "https://x") }.exceptionOrNull()
        assertTrue(e is ErroCifra)
        assertTrue(CifraClub.mensagemDeErro(ErroHttp(404)).startsWith("Não achei esta música"))
        assertTrue(CifraClub.mensagemDeErro(java.io.IOException()).contains("internet"))
    }
}
