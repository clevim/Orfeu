package app.orfeu

import app.orfeu.data.CifraClub
import app.orfeu.data.ErroCifra
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Leitura do Cifra Club nos dois layouts e pela API do app. A rede daqui não chega aos sites de cifra,
 * então os exemplos são montados com a mesma estrutura das páginas reais (letras inventadas).
 */
class CifraClubTest {
    private val url = "https://www.cifraclub.com.br/fulano/cancao-de-teste/"

    private fun b(acorde: String, i: Int) =
        """<b data-chord-name="$acorde" data-chord-index="$i" data-chord-scope-id="inline-chord-$i" data-chord-original-text="$acorde">$acorde</b>"""

    /** Página no layout novo (Next.js): JSON-LD, songData no fluxo do Next, tom no botão, pre com data-chord-content. */
    private val paginaNova = """
        <!DOCTYPE html><html><head>
        <meta property="og:title" content="Canção de Teste - Fulano - Cifra Club">
        <script type="application/ld+json">{"@context":"https://schema.org","@type":["MusicRecording","Article"],"name":"Fulano - Canção de Teste (cifra)","byArtist":{"@type":"MusicGroup","name":"Fulano"}}</script>
        <script type="application/ld+json">{"@context":"https://schema.org","@type":"MusicComposition","name":"Canção de Teste","composer":[{"@type":"Person","name":"Beltrano"}]}</script>
        <script>self.__next_f.push([1,"4:[\"${'$'}\",\"${'$'}L\",null,{\"songData\":{\"id\":7,\"config\":{\"capo\":2,\"keyShape\":\"Em\",\"tuning\":\"E A D G B E\"},\"metadata\":{\"youtubeID\":\"abcDEF12_-3\"},\"videoLesson\":{\"youtubeID\":\"ZZZZZZZZZZZ\"},\"strummings\":[{\"pattern\":[7,23],\"bpm\":90}]}}]"])</script>
        </head><body>
        <h2 id="header-title">Menu principal</h2>
        <h1 class="_5QAC">Canção de Teste</h1>
        <a href="/fulano/"><h2>Fulano</h2></a>
        <button type="button" data-anchor="--chord-tone">Em</button>
        <pre class="_crVx" data-chord-content="true" data-chord-select="true"><div class="kvMV">[Intro] ${b("Em", 0)}  ${b("G", 1)}  ${b("D/F#", 2)}

        </div><div class="kvMV"><div class="tabs"><span class="tab">[Tab - Intro]

           ${b("Em", 3)}   ${b("G", 4)}
        E|-------0--0------|
        B|-3--3---------3--|
        </span></div>
        [Primeira Parte]

        </div><div class="kvMV">${b("Em", 5)}                    ${b("G", 6)}
        U.ma janela aberta no s.ol da manhã
        </div><div class="kvMV">${b("C9", 7)}                  ${b("D", 8)}
        .O café na mesa e o d.ia
        </div><div class="kvMV">        ${b("Am7", 9)}
        Fim de frase. E reticências...
        </div></pre>
        <a href="/fulano/cancao-de-teste/simplificada.html">Simplificada</a>
        </body></html>
    """.trimIndent()

    @Test fun layoutNovoTituloArtistaTomCapoEVideo() {
        val c = CifraClub.lerPagina(paginaNova, url)
        assertEquals("Canção de Teste", c.titulo)
        assertEquals("Fulano", c.artista)
        assertEquals("Em", c.tom)
        // vídeo do clipe, não o da videoaula
        assertEquals("abcDEF12_-3", c.youtubeId)
        assertTrue(c.texto, c.texto.startsWith("Capotraste na 2ª casa\n\n[Intro] Em  G  D/F#"))
        assertTrue(c.versoes.any { it.rotulo == "Simplificada" })
    }

    @Test fun layoutNovoTiraATablaturaEOsPontosMantendoOAlinhamento() {
        val t = CifraClub.lerPagina(paginaNova, url).texto
        assertFalse("a tablatura (div.tabs) sai", t.contains("E|-"))
        assertFalse(t.contains("[Tab"))
        val linhas = t.lines()
        val i = linhas.indexOfFirst { it.startsWith("Uma janela") }
        assertTrue(t, i > 0)
        assertEquals("Uma janela aberta no sol da manhã", linhas[i])
        // o G estava em cima do "s" de "s.ol" (coluna 22 com o ponto do "U.ma" antes): agora na coluna 21
        val acordes = linhas[i - 1]
        assertEquals("Em", acordes.substring(0, 2))
        assertEquals(linhas[i].indexOf("sol"), acordes.indexOf("G"))
        val j = linhas.indexOfFirst { it.startsWith("O café") }
        assertEquals("O café na mesa e o dia", linhas[j])
        assertEquals(linhas[j].indexOf("dia"), linhas[j - 1].indexOf("D"))
        // ponto final e reticências de verdade ficam
        assertTrue(t.contains("Fim de frase. E reticências..."))
    }

    @Test fun pontosSoSaemDebaixoDeAcordes() {
        val texto = "G          D\nU.ma tarde n.o quintal\nUma frase.Sem acorde em cima"
        val r = CifraClub.tirarPontos(texto).lines()
        assertEquals("Uma tarde no quintal", r[1])
        assertEquals(r[1].indexOf("no"), r[0].indexOf("D"))
        assertEquals("Uma frase.Sem acorde em cima", r[2])
        // acordes não grudam quando dois pontos puxam o mesmo trecho
        val apertado = CifraClub.tirarPontos("A B\n.a.b").lines()
        assertEquals("A B", apertado[0])
    }

    @Test fun layoutAntigoContinuaFuncionando() {
        val html = """
            <html><head><meta property="og:title" content="Asa Branca - Luiz Gonzaga - Cifra Club"></head><body>
            <h1 class="t1">Asa Branca</h1><h2 class="t3"><a href="/luiz-gonzaga/">Luiz Gonzaga</a></h2>
            <span id="cifra_tom">tom: <a>G</a></span>
            <div class="cifra_cnt"><pre>
            <b>G</b>              <b>C</b>
            Quando olhei a terra ardendo
            </pre></div></body></html>
        """.trimIndent()
        val c = CifraClub.lerPagina(html, "https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/")
        assertEquals("Asa Branca", c.titulo)
        assertEquals("Luiz Gonzaga", c.artista)
        assertEquals("G", c.tom)
        assertEquals("", c.youtubeId)
        assertTrue(c.texto.contains("G              C\nQuando olhei"))
    }

    @Test fun layoutNovoSemCifraDaErroClaro() {
        val e = runCatching { CifraClub.lerPagina("""<html><body><pre data-chord-content="true"><div class="kvMV"></div></pre></body></html>""", url) }.exceptionOrNull()
        assertTrue(e is ErroCifra)
    }

    /** Formato da resposta de GET https://api.cifraclub.com.br/v3/version/{artista}/{musica}. */
    private val respostaApi = """
        {"id":123,"key":"F#m","shapeKey":"E","stdKey":"F#m","stdShapeKey":"Em","capo":2,"youtubeId":"6hzrDeceEKc",
         "music":{"name":"Canção de Teste"},"artist":{"name":"Fulano","slug":"fulano"},
         "strumming":[{"pattern":[7,23],"bpm":87,"time_signature":["1","x"],"section":"Ritmo Padrão"}],
         "content":"[Intro] <b>Em7</b>  <b>G</b>\n\n#t1#[Tab - Intro]\n   <b>Em7</b>\n#t2#E|-------0--|\nB|-3--3-----|#/t2##/t1#\n\n[Primeira Parte]\n<b>Em7</b>          <b>G</b>\nU.ma letra qualq.uer\n"}
    """.trimIndent()

    @Test fun apiDoAppLeTudo() {
        val c = CifraClub.lerApi(respostaApi, url)!!
        assertEquals("Canção de Teste", c.titulo)
        assertEquals("Fulano", c.artista)
        // stdShapeKey é o tom que a página mostra; "key" muda com o capotraste
        assertEquals("Em", c.tom)
        assertEquals("6hzrDeceEKc", c.youtubeId)
        assertEquals("cifraclub", c.fonte)
        assertTrue(c.texto, c.texto.startsWith("Capotraste na 2ª casa\n\n[Intro] Em7  G"))
        assertFalse("tablatura #t1# sai", c.texto.contains("E|") || c.texto.contains("#t"))
        val l = c.texto.lines()
        val i = l.indexOf("Uma letra qualquer")
        assertTrue(c.texto, i > 0)
        assertEquals(l[i].indexOf("qualquer") + 2, l[i - 1].indexOf("G"))
    }

    @Test fun apiEPaginaTrazemORitmo() {
        // API: bpm 87 e compasso ["1","x"] (não é compasso): só o andamento
        val api = CifraClub.lerApi(respostaApi, url)!!
        assertEquals(1, api.ritmos.size)
        assertEquals(87, api.ritmos[0].bpm)
        assertNull(api.ritmos[0].tempos)
        assertEquals("87 bpm", app.orfeu.data.RitmoCifraClub.resumo(app.orfeu.data.RitmoCifraClub.principal(api.ritmos)))
        // página nova: "strummings" dentro do songData
        val pag = CifraClub.lerPagina(paginaNova, url)
        assertEquals(90, pag.ritmos.single().bpm)
        assertEquals(listOf(7, 23), pag.ritmos.single().padrao)
    }

    @Test fun apiInvalidaOuSemCifraDevolveNull() {
        assertNull(CifraClub.lerApi("<html>Access Denied</html>", url))
        assertNull(CifraClub.lerApi("""{"music":{"name":"X"},"content":""}""", url))
        assertNull(CifraClub.lerApi("", url))
        // tom e vídeo fora do formato não entram
        val c = CifraClub.lerApi("""{"stdShapeKey":"H#","youtubeId":"curto","content":"<b>C</b>\nlá"}""", url)!!
        assertEquals("", c.tom)
        assertEquals("", c.youtubeId)
        assertEquals("Cifra", c.titulo)
    }

    @Test fun enderecoDaApi() {
        assertEquals("https://api.cifraclub.com.br/v3/version/oasis/wonderwall", CifraClub.enderecoApi("https://www.cifraclub.com.br/oasis/wonderwall/"))
        assertEquals("https://api.cifraclub.com.br/v3/version/oasis/wonderwall", CifraClub.enderecoApi("https://cifraclub.com.br/Oasis/Wonderwall"))
        assertEquals("oasis" to "wonderwall", CifraClub.slugs("https://m.cifraclub.com.br/oasis/wonderwall/simplificada.html#x"))
        assertNull(CifraClub.enderecoApi("https://www.cifraclub.com.br/oa_sis/wonderwall/"))
        assertNull(CifraClub.enderecoApi("https://www.cifraclub.com.br/oasis/"))
        assertNull(CifraClub.enderecoApi("https://example.com/oasis/wonderwall"))
    }

    @Test fun videoDoYoutubeDaPagina() {
        assertEquals("abcDEF12_-3", CifraClub.youtubeDaPagina(paginaNova))
        assertEquals("", CifraClub.youtubeDaPagina("<html>sem video</html>"))
        // só a videoaula: não serve (é a aula, não a música)
        assertEquals("", CifraClub.youtubeDaPagina("""{"videoLesson":{"youtubeID":"ZZZZZZZZZZZ"}}"""))
    }
}
