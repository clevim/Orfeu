package app.orfeu

import app.orfeu.data.ColetorPdf
import app.orfeu.data.DocumentoPdf
import app.orfeu.data.LeituraPdf
import app.orfeu.data.PdfCifra
import app.orfeu.music.Cifra
import app.orfeu.music.TipoLinha
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingColor
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingColorN
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingColorSpace
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingDeviceCMYKColor
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingDeviceGrayColor
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingDeviceRGBColor
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.text.PDFTextStripper
import org.apache.pdfbox.text.TextPosition
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.Writer

/**
 * Conversor de PDF de cifras (modelo "100 cifras simplificadas"), de ponta a ponta na JVM: o PDF sintético de
 * src/test/resources/pdf (gerado por gerar_pdf_sintetico.py, com letras inventadas) é lido pela PDFBox normal,
 * do mesmo jeito que o app lê com a PdfBox-Android, e o resultado é comparado com o esperado.
 */
class PdfCifraTest {

    private fun recurso(nome: String): File {
        javaClass.getResource("/pdf/$nome")?.let { return File(it.toURI()) }
        val candidatos = listOf("src/test/resources/pdf", "app/src/test/resources/pdf", "tests/resources/pdf", "tests/res/pdf")
        return candidatos.map { File(it, nome) }.firstOrNull { it.exists() } ?: error("não achei $nome")
    }

    /** O mesmo extrator do app (LeitorCifrasPdf), com a PDFBox da JVM. */
    private class Extrator(private val coletor: ColetorPdf) : PDFTextStripper() {
        init {
            addOperator(SetNonStrokingColorSpace())
            addOperator(SetNonStrokingColor())
            addOperator(SetNonStrokingColorN())
            addOperator(SetNonStrokingDeviceRGBColor())
            addOperator(SetNonStrokingDeviceGrayColor())
            addOperator(SetNonStrokingDeviceCMYKColor())
        }

        override fun startPage(page: PDPage) {
            super.startPage(page)
            coletor.novaPagina(page.cropBox.height)
        }

        override fun processTextPosition(t: TextPosition) {
            val cor = try { graphicsState.nonStrokingColor.toRGB() } catch (e: Exception) { -1 }
            coletor.letra(t.unicode.orEmpty(), t.xDirAdj, t.yDirAdj, t.widthDirAdj, t.fontSizeInPt, t.font?.name, cor)
        }

        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) = Unit
    }

    private fun documento(f: File): DocumentoPdf = PDDocument.load(f).use { d ->
        val coletor = ColetorPdf()
        val ex = Extrator(coletor)
        val nada = object : Writer() {
            override fun write(cbuf: CharArray, off: Int, len: Int) = Unit
            override fun flush() = Unit
            override fun close() = Unit
        }
        for (p in 1..d.numberOfPages) {
            ex.startPage = p
            ex.endPage = p
            ex.writeText(d, nada)
        }
        coletor.documento()
    }

    private val leitura: LeituraPdf by lazy { PdfCifra.ler(documento(recurso("cifras_sinteticas.pdf"))) }
    private val esperado by lazy { JSONObject(recurso("cifras_sinteticas_esperado.json").readText()) }

    @Test fun achaTodasAsMusicasComTituloArtistaETom() {
        val ms = esperado.getJSONArray("musicas")
        val nomes = leitura.musicas.map { it.titulo }
        assertEquals("músicas achadas: $nomes", ms.length(), leitura.musicas.size)
        for (i in 0 until ms.length()) {
            val e = ms.getJSONObject(i)
            val m = leitura.musicas[i]
            assertEquals(PdfCifra.nomeBonito(e.getString("titulo")), m.titulo)
            assertEquals(PdfCifra.nomeBonito(e.getString("artista")), m.artista)
            assertEquals(e.getString("tom"), m.tom)
            assertEquals(e.getInt("pagina"), m.pagina)
        }
    }

    @Test fun textoIgualAoEsperadoComAcordesNaColunaCerta() {
        val ms = esperado.getJSONArray("musicas")
        for (i in 0 until ms.length()) {
            val e = ms.getJSONObject(i)
            assertEquals("texto de ${e.getString("titulo")}", e.getString("texto"), leitura.musicas[i].texto)
        }
    }

    @Test fun nadaDeCabecalhoRodapeDesenhoOuIndiceNoTexto() {
        for (m in leitura.musicas) {
            val t = m.texto.lowercase()
            for (proibido in listOf("100 cifras", "simplificadas", "100cifrasdeexemplo", "exemplo.com", "compositor", "tom:", "índice")) {
                assertFalse("\"$proibido\" em ${m.titulo}", proibido in t)
            }
            // nenhuma linha só com o número da página
            assertFalse(m.texto.lines().any { it.trim().matches(Regex("\\d{1,3}")) })
            // desenhos: dedos (1 2 3) e x/o soltos não entram
            assertFalse(m.texto.lines().any { it.trim() == "x" || it.trim() == "o" || it.trim().matches(Regex("[123 ]+")) })
        }
    }

    @Test fun aCifraNativaReconheceAsLinhasDeAcordes() {
        for (m in leitura.musicas) {
            val ls = Cifra.montar(m.texto, 0, false, 0)
            val acordes = ls.count { it.tipo == TipoLinha.ACORDES }
            val letra = ls.count { it.tipo == TipoLinha.LETRA }
            assertTrue("${m.titulo}: $acordes linhas de acordes", acordes >= 4)
            assertTrue("${m.titulo}: $letra linhas de letra", letra >= 4)
            // cada linha de acordes do texto fica em cima de uma letra (Cifra.montar junta as duas numa peça)
            val pares = Cifra.limpar(m.texto).zipWithNext().count { (a, b) -> Cifra.tipo(a) == TipoLinha.ACORDES && Cifra.tipo(b) == TipoLinha.LETRA }
            assertTrue(pares >= acordes - 1)
        }
    }

    @Test fun indiceLidoConfereComAsMusicas() {
        val ms = esperado.getJSONArray("musicas")
        val idx = leitura.indice
        assertEquals(ms.length() + 2, idx.size)
        for (i in 0 until ms.length()) {
            val e = ms.getJSONObject(i)
            val entrada = idx.first { it.titulo == e.getString("titulo") }
            assertEquals(e.getString("artista"), entrada.artista)
            assertEquals(e.getInt("pagina"), entrada.pagina)
        }
    }

    @Test fun duasColunasNaOrdemEsquerdaDepoisDireita() {
        val m = leitura.musicas.first { it.titulo == "Estrada de Chão" }
        val ls = m.texto.lines()
        assertTrue(ls.indexOf("E a lua cheia vem me visitar") < ls.indexOf("Estrada de chão, me leva"))
        // a primeira linha da coluna da direita não ficou grudada na da esquerda
        assertTrue(ls.none { "estrada" in it.lowercase() && "cachorro" in it.lowercase() })
    }

    @Test fun musicaQuePassaDePaginaContinua() {
        val m = leitura.musicas.first { it.titulo == "Coração de Porteira" }
        assertTrue("Que a saudade sozinha já não abandona" in m.texto)
        assertTrue("Meu coração é porteira de fazenda" in m.texto)
    }

    @Test fun pdfSemTextoAvisaQueEhImagem() {
        val vazio = ColetorPdf().apply { novaPagina(842f) }.documento()
        val l = PdfCifra.ler(vazio)
        assertFalse(l.temTexto)
        assertTrue(l.musicas.isEmpty())
    }

    @Test fun pdfDeTextoSemCifraNaoViraMusica() {
        val c = ColetorPdf()
        c.novaPagina(842f)
        val frases = listOf("Relatorio de vendas do mes", "Clientes novos e antigos", "Total geral do periodo", "Observacoes finais")
        frases.forEachIndexed { i, f -> escrever(c, f, 50f, 100f + i * 12f, 10f, "Helvetica") }
        assertTrue(PdfCifra.ler(c.documento()).musicas.isEmpty())
    }

    @Test fun pdfQualquerComCifraViraUmaMusica() {
        val c = ColetorPdf()
        c.novaPagina(842f)
        escrever(c, "MINHA MODA INVENTADA", 50f, 60f, 20f, "Helvetica-Bold")
        val linhas = listOf(
            "G          D", "Caminho de terra batida", "C          G", "Poeira subindo no ar",
            "Em         D", "Saudade que nunca se acaba", "C        D   G", "Vontade de um dia voltar",
        )
        linhas.forEachIndexed { i, l -> escrever(c, l, 50f, 100f + i * 10f, 8f, "Courier") }
        val r = PdfCifra.ler(c.documento())
        assertEquals(1, r.musicas.size)
        assertEquals("Minha Moda Inventada", r.musicas[0].titulo)
        assertEquals(linhas.joinToString("\n"), r.musicas[0].texto)
    }

    @Test fun pdfDeCemPaginasNaoSeConfundeComCabecalhoERodape() {
        // O PDF sintético repetido 13 vezes (104 páginas, 78 músicas), como o PDF de mais de 100 páginas do modelo.
        val base = documento(recurso("cifras_sinteticas.pdf"))
        val c = ColetorPdf()
        val fontes = base.fontes
        repeat(13) { k ->
            for (p in 0 until base.paginas) {
                c.novaPagina(base.alturas[p])
                for (l in base.letras) if (l.pagina == p) c.letra(l.ch.toString(), l.x, l.y, l.largura, l.tam, fontes[l.fonte], l.cor)
            }
        }
        val inicio = System.nanoTime()
        val r = PdfCifra.ler(c.documento())
        val ms = (System.nanoTime() - inicio) / 1_000_000
        assertEquals(78, r.musicas.size)
        assertTrue("levou $ms ms", ms < 20_000)
        val esperados = esperado.getJSONArray("musicas")
        for ((i, m) in r.musicas.withIndex()) assertEquals(esperados.getJSONObject(i % 6).getString("texto"), m.texto)
    }

    @Test fun semTituloGrandeCadaTomComecaUmaMusica() {
        val c = ColetorPdf()
        for (k in 0 until 2) {
            c.novaPagina(842f)
            escrever(c, if (k == 0) "Moda do Riacho" else "Toada da Serra", 50f, 60f, 11f, "Helvetica-Bold")
            escrever(c, if (k == 0) "Dupla Inventada" else "Trio Exemplo", 50f, 74f, 9f, "Helvetica")
            escrever(c, "Tom: " + (if (k == 0) "G" else "D"), 50f, 92f, 8f, "Courier")
            val linhas = listOf("G          D", "Agua clara do riacho", "C          G", "Corre sem olhar pra tras", "Em   D", "La vem a boiada")
            linhas.forEachIndexed { i, l -> escrever(c, l, 50f, 110f + i * 10f, 8f, "Courier") }
        }
        val r = PdfCifra.ler(c.documento())
        assertEquals(listOf("Moda do Riacho", "Toada da Serra"), r.musicas.map { it.titulo })
        assertEquals(listOf("Dupla Inventada", "Trio Exemplo"), r.musicas.map { it.artista })
        assertEquals(listOf("G", "D"), r.musicas.map { it.tom })
        assertTrue(r.musicas.all { it.texto.startsWith("G          D\nAgua clara do riacho") })
    }

    @Test fun nomeBonitoSoQuandoTudoMaiusculo() {
        assertEquals("Boate de Papel", PdfCifra.nomeBonito("BOATE DE PAPEL"))
        assertEquals("Zé da Serra e Campeiro", PdfCifra.nomeBonito("ZÉ DA SERRA E CAMPEIRO"))
        assertEquals("João Pedra & Tião", PdfCifra.nomeBonito("JOÃO PEDRA & TIÃO"))
        assertEquals("Sou Seu Fã Nº 1", PdfCifra.nomeBonito("SOU SEU FÃ Nº 1"))
        assertEquals("Já vem assim", PdfCifra.nomeBonito("Já vem assim"))
    }

    /** Escreve [texto] letra por letra, como a PDFBox entrega. */
    private fun escrever(c: ColetorPdf, texto: String, x: Float, y: Float, tam: Float, fonte: String) {
        // Courier: 0,6 do tamanho para toda letra; as outras fontes têm letras de larguras diferentes.
        var xi = x
        for (ch in texto) {
            val w = if (fonte.startsWith("Courier")) tam * 0.6f else tam * (0.4f + (ch.code % 5) * 0.06f)
            if (ch != ' ') c.letra(ch.toString(), xi, y, w, tam, fonte, 0)
            xi += w
        }
    }
}
