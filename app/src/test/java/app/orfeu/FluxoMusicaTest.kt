package app.orfeu

import app.orfeu.data.CifraBaixada
import app.orfeu.data.CopiasDeCifra
import app.orfeu.data.Fontes
import app.orfeu.data.Ritmo
import app.orfeu.data.RitmoCifraClub
import app.orfeu.data.Versao
import app.orfeu.data.Video
import app.orfeu.ui.screens.detalheDaVersao
import app.orfeu.ui.screens.listaDeGravacoes
import app.orfeu.ui.screens.rotuloPeloEndereco
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Etapas 1 e 2 do fluxo novo (do procurar ao tocar): página da música com "Para tocar", painel de versões agrupado,
 * Ouvir junto com a gravação que vai tocar na cifra, Ajustar na cifra e o ritmo do Cifra Club.
 */
class FluxoMusicaTest {
    private val base = "https://www.cifraclub.com.br/tiao/porteira-velha/"
    private val principal = Versao("cifraclub", base, "Principal", "Tom G")
    private val facil = Versao("cifraclub", base + "simplificada.html", "Simplificada")
    private val viola = Versao("cifraclub", base + "viola-caipira.html", "Viola caipira")
    private val outroSite = Versao("cifrascombr", "https://www.cifras.com.br/cifra/tiao/porteira-velha", "Principal")
    private val ug = Versao("ultimate", "https://tabs.ultimate-guitar.com/tab/tiao/porteira-chords-1", "Chords")

    /** juntarInfo deixa as partes curtas sem quebra (espaço duro): a comparação usa o espaço comum. */
    private fun n(s: String) = s.replace('\u00A0', ' ')

    @Test fun versoesAgrupadasPeloQueAPessoaProcura() {
        val todas = listOf(principal, facil, viola, outroSite, ug)
        val grupos = Fontes.agruparVersoes(todas, mapOf(ug.url to false))
        assertEquals(listOf("Para começar", "Completas", "Outros instrumentos", "Não abrem agora"), grupos.map { it.first })
        assertEquals(listOf(facil), grupos[0].second)
        assertEquals(listOf(principal, outroSite), grupos[1].second)
        assertEquals(listOf(viola), grupos[2].second)
        assertEquals(listOf(ug), grupos[3].second)
        // grupo vazio não entra; uma simplificada que não abre vai para o fim
        val g2 = Fontes.agruparVersoes(listOf(principal, facil), mapOf(facil.url to false))
        assertEquals(listOf("Completas", "Não abrem agora"), g2.map { it.first })
    }

    @Test fun violaoNaoEVersaoDeViola() {
        val doze = Versao("ultimate", "https://tabs.ultimate-guitar.com/tab/x/y-chords-2", "Versão 2 (violão de 12 cordas)")
        assertFalse(Fontes.versaoDoInstrumento(doze, "viola"))
        assertTrue(Fontes.versaoDoInstrumento(viola, "viola"))
        assertEquals(listOf("Completas"), Fontes.agruparVersoes(listOf(principal, doze), emptyMap()).map { it.first })
    }

    @Test fun detalheDaVersaoDizAcordesETom() {
        val b = CifraBaixada("Porteira", "Tião", "G", "G  C  D7\nAbre a porteira", base)
        assertEquals("3 acordes · Tom G", n(detalheDaVersao(principal, b)))
        assertEquals("Tom G", n(detalheDaVersao(principal, null)))
        assertEquals("", n(detalheDaVersao(facil, null)))
        assertEquals("3 acordes · Tom G · para iniciantes", n(detalheDaVersao(facil.copy(detalhe = "para iniciantes"), b)))
    }

    @Test fun aGravacaoIndicadaPelaCifraVemPrimeiro() {
        val achados = listOf(Video("aaaaaaaaaaa", "Clipe", "Canal"), Video("bbbbbbbbbbb", "Áudio oficial", "Tião", "3:12"))
        assertEquals(achados, listaDeGravacoes(achados, "", "Porteira"))
        assertEquals(listOf("bbbbbbbbbbb", "aaaaaaaaaaa"), listaDeGravacoes(achados, "bbbbbbbbbbb", "Porteira")!!.map { it.id })
        // a busca não trouxe a indicada: ela entra mesmo assim, na frente
        val l = listaDeGravacoes(achados, "ccccccccccc", "Porteira Velha Tião")!!
        assertEquals("ccccccccccc", l.first().id)
        assertEquals(3, l.size)
        // sem internet: só a indicada (ou nada, se a cifra não indicou)
        assertEquals(listOf("ccccccccccc"), listaDeGravacoes(null, "ccccccccccc", "x")!!.map { it.id })
        assertNull(listaDeGravacoes(null, "", "x"))
    }

    @Test fun nomeDaVersaoPeloEndereco() {
        assertEquals("Principal · Cifra Club", n(rotuloPeloEndereco(base)))
        assertEquals("Simplificada (fácil) · Cifra Club", n(rotuloPeloEndereco(base + "simplificada.html")))
        assertEquals("Viola caipira · Cifra Club", n(rotuloPeloEndereco(base + "viola-caipira.html")))
        assertEquals("Esta cifra", n(rotuloPeloEndereco(null)))
    }

    @Test fun ritmoSoOQueOSiteDisseComClareza() {
        assertEquals("87 bpm · 3 tempos", RitmoCifraClub.resumo(Ritmo(87, 3, "3/4", "Ritmo Padrão", listOf(7, 23))))
        assertEquals("87 bpm", RitmoCifraClub.resumo(Ritmo(87, null, "", "", emptyList())))
        assertEquals("2 tempos", RitmoCifraClub.resumo(Ritmo(null, 2, "6/8", "", emptyList())))
        assertNull(RitmoCifraClub.resumo(Ritmo(null, null, "", "", listOf(7, 23))))
        assertNull(RitmoCifraClub.resumo(null))
        // a parte "Ritmo Padrão" vem antes das outras; sem andamento nem compasso não conta
        val rs = listOf(Ritmo(null, null, "", "Intro", listOf(1)), Ritmo(120, 4, "4/4", "Refrão", emptyList()), Ritmo(87, 3, "3/4", "Ritmo Padrão", emptyList()))
        assertEquals(87, RitmoCifraClub.principal(rs)?.bpm)
        assertEquals(120, RitmoCifraClub.principal(rs.take(2))?.bpm)
        assertNull(RitmoCifraClub.principal(rs.take(1)))
    }

    @Test fun copiaGuardadaLevaORitmo() {
        val b = CifraBaixada("Porteira", "Tião", "G", "G C\nletra", base, ritmos = listOf(Ritmo(87, 3, "3/4", "Ritmo Padrão", listOf(7, 23)), Ritmo(null, null, "", "B", emptyList())))
        val volta = CopiasDeCifra.deJson(CopiasDeCifra.paraJson(b))!!
        assertEquals(b.ritmos, volta.ritmos)
        // cópia antiga, sem "ritmos"
        val antiga = CopiasDeCifra.paraJson(b.copy(ritmos = emptyList())).apply { remove("ritmos") }
        assertTrue(CopiasDeCifra.deJson(antiga)!!.ritmos.isEmpty())
    }

    // ---- no código das telas (só roda onde o código-fonte está à mão)

    private fun fonte(rel: String): String? =
        listOf("src/main/java/app", "app/src/main/java/app", "app/app", "app")
            .map { File(it, rel) }.firstOrNull { it.isFile }?.readText()

    @Test fun paginaDaMusicaNoFluxoNovo() {
        val musica = fonte("orfeu/ui/screens/MusicaTela.kt")
        assumeTrue(musica != null)
        musica!!
        // três abas; o Ouvir virou a linha Ouvir junto
        assertTrue(musica.contains("private val ABAS_MUSICA = listOf(\"Acordes\", \"Letra\", \"Sobre\")"))
        // um painel de versões só (a ficha "VERSÃO 1/4" e a linha "Outras versões" saíram)
        assertFalse(musica.contains("Outras versões ("))
        assertFalse(musica.contains("FichaCompacta"))
        assertTrue(musica.contains("Fontes.agruparVersoes("))
        // o botão fixo diz o que vai acontecer
        assertTrue(musica.contains("\"Tocar com a música\"") && musica.contains("\"Tocar a cifra\""))
        // a gravação escolhida é a que toca com a cifra
        assertTrue(musica.contains("GravacaoEscolhida.guardar("))
    }

    @Test fun tocarJuntoTocaAGravacaoEscolhida() {
        val main = fonte("orfeu/MainActivity.kt")
        val midia = fonte("orfeu/ui/screens/Midia.kt")
        assumeTrue(main != null && midia != null)
        main!!; midia!!
        // "Tocar com a música" abre a própria cifra com o vídeo, a gravação escolhida (v) e o segundo em que parou (t)
        assertTrue(main.contains("\"cifra?url={url}&id={id}&m={m}&v={v}&t={t}\""))
        assertTrue(main.contains("GravacaoEscolhida.de("))
        // a tela do YouTube (só ouvir) continua aceitando uma gravação escolhida
        assertTrue(main.contains("\"youtube?q={q}&v={v}&t={t}\""))
        assertTrue(midia.contains("LaunchedEffect(consulta, videoId) { if (consulta.isNotBlank() || videoId.isNotBlank()) buscar(videoId) }"))
        // no vídeo da cifra, a escolhida (ou a indicada pela cifra) vem primeiro, antes da busca
        val video = fonte("orfeu/ui/components/VideoDaCifra.kt")
        assumeTrue(video != null)
        assertTrue(video!!.contains("val primeiro = escolhida.ifBlank { indicada }"))
    }

    @Test fun ajustarNaCifraTemTudoQueOOpcoesTinha() {
        val cifra = fonte("orfeu/ui/screens/CifraTela.kt")
        assumeTrue(cifra != null)
        cifra!!
        val painel = cifra.substringAfter("// Ajustar: sobe por baixo").substringBefore("if (confirmarTirar) {")
        for (parte in listOf(
            "\"Tom\"", "Voltar ao tom original", "\"Capotraste\"", "Tirar o capotraste", "Usar na \${s.sugerida}ª casa", "\"Letra\"", "\"Rolagem\"",
            "\"Desenhos dos acordes\"", "BotaoAfinacaoDesenhos(", "\"Tela\"", "\"Alto contraste\"", "\"Versão\"", "\"Ouvir junto\"", "\"Pronto\"",
        )) assertTrue("falta no Ajustar: $parte", painel.contains(parte))
        assertFalse(cifra.contains("Opções da cifra"))
        // Salvar foi para a barra de cima
        assertTrue(cifra.contains("aoSalvar = { salvarOuTirar() }"))
    }
}
