package app.orfeu

import app.orfeu.data.Achado
import app.orfeu.data.BuscaNaWeb
import app.orfeu.data.FonteUltimateGuitar
import app.orfeu.data.Fontes
import app.orfeu.data.Generica
import app.orfeu.data.Versao
import app.orfeu.music.Cifra
import app.orfeu.music.TipoLinha
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FontesTest {
    @Test
    fun separaTituloEArtista() {
        assertEquals("Asa Branca" to "Luiz Gonzaga", Fontes.tituloEArtista("Asa Branca - Luiz Gonzaga - Cifra Club"))
        assertEquals("Cacimba Nova" to "Luíz Gonzaga", Fontes.tituloEArtista("Cacimba Nova - Luíz Gonzaga | CIFRAS"))
    }

    @Test
    fun juntaAMesmaMusicaDeSitesDiferentes() {
        val a = Achado("Asa Branca", "Luiz Gonzaga", listOf(Versao("cifraclub", "https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/", "Principal")))
        val b = Achado("Asa Branca (ao vivo)", "Luíz Gonzaga", listOf(Versao("ultimate", "https://tabs.ultimate-guitar.com/tab/luiz-gonzaga/asa-branca-chords-1", "Versão 1")))
        val c = Achado("Asa Branca", "", listOf(Versao("web", "https://www.e-chords.com/chords/luiz-gonzaga/asa-branca", "e-chords.com")))
        val d = Achado("Asa Branca", "Luiz Gonzaga", listOf(Versao("cifraclub", "https://www.cifraclub.com.br/luiz-gonzaga/asa-branca", "Principal")))
        val j = Fontes.juntar(listOf(a, b, c, d))
        assertEquals(1, j.size)
        assertEquals(3, j[0].versoes.size)
        assertEquals("cifraclub", j[0].versoes[0].fonte)
    }

    @Test
    fun ultimateGuitarConverteMarcacao() {
        val t = FonteUltimateGuitar.converter("[Verse]\n[tab][ch]G[/ch]      [ch]D[/ch]\nToday is gonna be[/tab]")
        assertEquals("[Verse]\nG      D\nToday is gonna be", t)
    }

    @Test
    fun ultimateGuitarLeBusca() {
        val json = """{"store":{"page":{"data":{"results":[
            {"song_name":"Asa Branca","artist_name":"Luiz Gonzaga","type":"Chords","version":2,"rating":4.8,"votes":12,"tab_url":"https://tabs.ultimate-guitar.com/tab/x-2"},
            {"song_name":"Asa Branca","artist_name":"Luiz Gonzaga","type":"Tabs","tab_url":"https://tabs.ultimate-guitar.com/tab/x-t"}]}}}}"""
        val html = "<div class=\"js-store\" data-content=\"" + json.replace("\"", "&quot;") + "\"></div>"
        val r = FonteUltimateGuitar.lerBusca(html)
        assertEquals(1, r.size)
        assertEquals("Versão 2", r[0].versoes[0].rotulo)
        assertTrue(r[0].versoes[0].detalhe.startsWith("★ 4,8"))
    }

    @Test
    fun buscaNaWebLeDuckDuckGoESoFicaComSitesDeCifra() {
        val html = """<a class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fwww.cifraclub.com.br%2Fluiz-gonzaga%2Fasa-branca%2Fsimplificada.html&rut=x">Asa Branca - Luiz Gonzaga - Cifra Club</a>
            <a class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fpt.wikipedia.org%2Fwiki%2FAsa_Branca">Asa Branca – Wikipédia</a>"""
        val links = BuscaNaWeb.lerDuck(html)
        assertEquals(2, links.size)
        val achados = links.mapNotNull { (u, t) -> BuscaNaWeb.paraAchado(u, t) }
        assertEquals(1, achados.size)
        assertEquals("Simplificada", achados[0].versoes[0].rotulo)
        assertEquals("Luiz Gonzaga", achados[0].artista)
    }

    @Test
    fun leitorGenericoAchaACifraNaPagina() {
        val html = """<html><head><meta property="og:title" content="Asa Branca - Luiz Gonzaga"></head><body>
            <h1>Asa Branca</h1><div class="menu">Início Cifras Contato</div>
            <div class="cifra-texto">G<br>Quando olhei a terra ardendo<br>C        G<br>Qual fogueira de São João<br>D7        G<br>Eu perguntei a Deus do céu, ai</div></body></html>"""
        val b = Generica.lerPagina(html, "https://www.e-chords.com/x")
        assertEquals("Asa Branca", b.titulo)
        assertTrue(b.texto.contains("Qual fogueira"))
        assertTrue(b.texto.lines().first().trim() == "G")
    }

    @Test
    fun versoesDaPaginaDoCifraClub() {
        val html = """<a href="/luiz-gonzaga/asa-branca/simplificada.html">Simplificada</a>
            <a href="/luiz-gonzaga/asa-branca/imprimir.html">Imprimir</a><a href="/luiz-gonzaga/">Artista</a>"""
        val doc = Jsoup.parse(html, "https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/")
        val v = Fontes.versoesDaPagina(doc, "https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/", "cifraclub", "https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/")
        assertEquals(listOf("Simplificada"), v.map { it.rotulo })
    }

    @Test
    fun letraTiraAcordesETablatura() {
        val t = "[Intro] G D\n\nE|---3---|\nB|---0---|\n\n[Primeira Parte]\nG        C\nQuando olhei a terra ardendo\nD7\nQual fogueira"
        val l = Cifra.letra(t)
        assertEquals(listOf(TipoLinha.SECAO, TipoLinha.LETRA, TipoLinha.LETRA), l.map { it.tipo })
        assertEquals("Primeira Parte", l[0].texto)
    }

    @Test
    fun linkSemHttpsViraHttps() {
        // O Android recusa "http://": antes o erro aparecia como "sem internet".
        assertEquals("https://www.e-chords.com/chords/luiz-gonzaga/asa-branca", Fontes.enderecoParaBaixar("http://www.e-chords.com/chords/luiz-gonzaga/asa-branca"))
        assertEquals("https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/", Fontes.enderecoParaBaixar("http://m.cifraclub.com.br/luiz-gonzaga/asa-branca/?x=1"))
        assertEquals("https://www.cifras.com.br/cifra/a/b", Fontes.enderecoParaBaixar("https://www.cifras.com.br/cifra/a/b"))
    }

    @Test
    fun buscaGuardadaVoltaAoRetornarDaMusica() {
        val a = Achado("Asa Branca", "Luiz Gonzaga", listOf(Versao("cifraclub", "https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/", "Principal")))
        Fontes.guardarBusca(" asa branca ", listOf(a))
        assertEquals(listOf(a), Fontes.buscaGuardada("asa branca"))
        assertEquals(null, Fontes.buscaGuardada(""))
        // guarda só as últimas 6
        for (i in 1..7) Fontes.guardarBusca("busca $i", listOf(a))
        assertEquals(null, Fontes.buscaGuardada("asa branca"))
        assertEquals(listOf(a), Fontes.buscaGuardada("busca 7"))
    }

    @Test
    fun soOCifrasComBrNaoVaiAInternetNaBusca() {
        assertEquals(listOf("cifraclub", "ultimate"), Fontes.lista.filter { it.usaRede }.map { it.id })
    }

    @Test
    fun checagemAntiRoboEReconhecida() {
        assertTrue(app.orfeu.data.NavegadorOculto.ehChecagem("<html><title>Just a moment...</title><script src=/cdn-cgi/challenge-platform/x></script></html>"))
        assertEquals(false, app.orfeu.data.NavegadorOculto.ehChecagem("<html><title>Just a moment</title><pre>G D</pre></html>"))
    }
}
