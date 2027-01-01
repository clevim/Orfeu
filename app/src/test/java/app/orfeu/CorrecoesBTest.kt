package app.orfeu

import app.orfeu.data.Achado
import app.orfeu.data.Ajustes
import app.orfeu.data.CifraBaixada
import app.orfeu.data.CifraClub
import app.orfeu.data.CopiasDeCifra
import app.orfeu.data.DoAfinador
import app.orfeu.data.Fontes
import app.orfeu.data.ParcialBusca
import app.orfeu.data.Texto
import app.orfeu.data.Versao
import app.orfeu.data.afinacaoDosAcordes
import app.orfeu.data.afinacaoIndiceDosAcordes
import app.orfeu.data.comAfinacao
import app.orfeu.data.indiceAfinacao
import app.orfeu.data.tituloDosAcordes
import app.orfeu.music.Formas
import app.orfeu.tuner.CAVACO_LIGADO
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.afinacaoDe
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.nio.file.Files

/** Correções do Agente B: texto parecido, busca (palpites, novas tentativas, aos poucos), versões, cópias, afinações e desenhos. */
class CorrecoesBTest {

    // ---------------------------------------------------------------- Texto

    @Test fun normalizaAcentoCaixaEPontuacao() {
        assertEquals("chao de giz", Texto.normalizar("Chão de Giz!"))
        assertEquals("joao e maria", Texto.normalizar("  JOÃO   e   Maria "))
        assertEquals("ai que saudade d oce", Texto.normalizar("Ai, que saudade d'ocê"))
    }

    @Test fun parecidoAceitaAcentoComecoOrdemEErros() {
        assertTrue(Texto.parecido("chao de giz", "Chão de Giz"))
        assertTrue(Texto.parecido("asa bra", "Asa Branca"))
        assertTrue(Texto.parecido("gonzaga asa", "Asa Branca Luiz Gonzaga"))
        // 1 erro em palavra de 4-6 letras, 2 em palavra de 7 ou mais
        assertTrue(Texto.parecido("asa brnca", "Asa Branca"))
        assertTrue(Texto.parecido("adoniram", "Adoniran Barbosa"))
        assertTrue(Texto.parecido("gonzagga", "Luiz Gonzaga"))
        assertTrue(Texto.parecido("travessai", "Travessia"))
        // "de/da" não contam; vazio combina com tudo
        assertTrue(Texto.parecido("trem da onze", "Trem das Onze"))
        assertTrue(Texto.parecido("", "Qualquer"))
        // palavras curtas não aceitam erro, palavras que não estão no alvo não passam
        assertFalse(Texto.parecido("sol", "Asa Branca"))
        assertFalse(Texto.parecido("asa preta", "Asa Branca"))
        assertFalse(Texto.parecido("onze adoniram", "Adoniran Barbosa"))
    }

    @Test fun distanciaContaTrocaDeVizinhas() {
        assertEquals(1, Texto.distancia("travessai", "travessia"))
        assertEquals(1, Texto.distancia("gonzaga", "gonzagga"))
        assertEquals(3, Texto.distancia("abc", "xyz"))
    }

    @Test fun consultaSemRuido() {
        assertEquals("trem das onze", Texto.limparConsulta("Cifra de Trem das Onze"))
        assertEquals("asa branca", Texto.limparConsulta("asa branca cifra"))
        assertEquals("asa branca luiz gonzaga", Texto.limparConsulta("Como tocar Asa Branca acordes Luiz Gonzaga"))
        assertEquals("evidencias", Texto.limparConsulta("letra da música Evidências"))
        // só ruído: fica a consulta normalizada inteira
        assertEquals("cifras", Texto.limparConsulta("Cifras"))
        assertEquals("Chão de Giz do Zé Ramalho", Texto.tirarRuido("cifra Chão de Giz do Zé Ramalho"))
    }

    @Test fun novasTentativasSemUltimaPalavraETrocaMN() {
        assertEquals(listOf("trem das onze adoniran", "trem das onze"), Texto.novasTentativas("trem das onze adoniram"))
        assertEquals(listOf("tocando em frente almim", "tocando em frente"), Texto.novasTentativas("tocando em frente almin"))
        assertEquals(emptyList<String>(), Texto.novasTentativas("asa"))
    }

    // ---------------------------------------------------------------- Palpites

    @Test fun separaDeSoQuandoSobraNomeDeCantor() {
        assertEquals("Chão de Giz" to "Zé Ramalho", CifraClub.separar("Chão de Giz do Zé Ramalho"))
        assertEquals("Asa Branca" to "Luiz Gonzaga", CifraClub.separar("Asa Branca - Luiz Gonzaga"))
        // "trem das onze adoniram" não vira a música "trem" do cantor "onze adoniram"
        assertNull(CifraClub.separar("trem das onze adoniram"))
        assertNull(CifraClub.separar("Trem das onze adoniram"))
        // minúsculas: só separa se bater com o cantor de um resultado real
        assertNull(CifraClub.separar("asa branca de luiz gonzaga"))
        assertEquals("asa branca" to "luiz gonzaga", CifraClub.separar("asa branca de luiz gonzaga", listOf("Luiz Gonzaga")))
        assertTrue(Fontes.palpites("trem das onze adoniram", emptyList()).isEmpty())
    }

    @Test fun palpiteMarcadoENaoContaComoSite() {
        val p = Fontes.palpites("Chão de Giz do Zé Ramalho", emptyList())
        assertEquals(1, p.size)
        assertTrue(p[0].soPalpite)
        assertEquals(listOf("cifraclub", "cifrascombr"), p[0].versoes.map { it.fonte })
        assertEquals(0, p[0].sitesReais.size)
        // música real achada em 1 site fica acima do palpite em "2 sites"
        val real = Achado("Chão de Giz", "Zé Ramalho", listOf(Versao("ultimate", "https://tabs.ultimate-guitar.com/tab/ze-ramalho/chao-de-giz-chords-1", "Versão 1")))
        val outro = Achado("Giz", "Legião Urbana", listOf(Versao("ultimate", "https://tabs.ultimate-guitar.com/tab/legiao/giz-chords-1", "Versão 1")))
        val palpiteSo = Achado("Giz do Zé", "Fulano Tal", listOf(Versao("cifraclub", "https://www.cifraclub.com.br/fulano-tal/giz-do-ze/", "Principal", palpite = true), Versao("cifrascombr", "https://www.cifras.com.br/cifra/fulano-tal/giz-do-ze", "Principal", palpite = true)))
        val j = Fontes.juntar(listOf(palpiteSo, outro))
        assertEquals("Giz", j[0].titulo)
        // palpite com título parecido com um real é descartado
        assertEquals(listOf("Chão de Giz"), Fontes.comPalpites(listOf(real), p).map { it.titulo })
        assertEquals(2, Fontes.comPalpites(listOf(outro), Fontes.palpites("Asa Branca - Luiz Gonzaga", emptyList())).size)
    }

    @Test fun palpiteQueNaoAbreSomeDaLista() {
        val p = Fontes.palpites("Asa Branca - Luiz Gonzaga", emptyList())
        val urls = p[0].versoes.map { it.url }
        val real = Achado("Xote", "Fulano", listOf(Versao("cifraclub", "https://www.cifraclub.com.br/fulano/xote/", "Principal")))
        val lista = p + real
        assertEquals(2, Fontes.semPalpitesFechados(lista, mapOf(urls[0] to false)).size)
        assertEquals(1, Fontes.semPalpitesFechados(lista, mapOf(urls[0] to false, urls[1] to false)).size)
        // versão real que não abre não some (só desce)
        assertEquals(2, Fontes.semPalpitesFechados(lista, mapOf("https://www.cifraclub.com.br/fulano/xote/" to false)).size)
    }

    // ---------------------------------------------------------------- Busca aos poucos

    private fun achado(t: String, a: String, fonte: String, url: String) = Achado(t, a, listOf(Versao(fonte, url, "Principal")))

    @Test fun buscaMostraOQueChegaPrimeiroSemEsperarOMaisLento() = runBlocking {
        val rapida: suspend (String) -> List<Achado> = { listOf(achado("Asa Branca", "Luiz Gonzaga", "cifraclub", "https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/")) }
        val lenta: suspend (String) -> List<Achado> = { delay(300); listOf(achado("Asa Branca", "Luiz Gonzaga", "ultimate", "https://tabs.ultimate-guitar.com/tab/x")) }
        val envios = Fontes.buscarAosPoucos("cifra asa branca", listOf(rapida, lenta)).toList()
        val primeiro = envios.first { it.achados.isNotEmpty() }
        assertEquals(1, primeiro.faltam)
        assertEquals(1, primeiro.achados[0].versoes.size)
        val ultimo = envios.last()
        assertTrue(ultimo.terminou)
        assertEquals(2, ultimo.achados[0].versoes.size)
    }

    @Test fun buscaVaiSemRuidoESemAcento() = runBlocking {
        val pedidas = mutableListOf<String>()
        val f: suspend (String) -> List<Achado> = { t -> pedidas += t; listOf(achado("Evidências", "Chitãozinho e Xororó", "cifraclub", "https://www.cifraclub.com.br/x/evidencias/")) }
        Fontes.buscarAosPoucos("Cifra de Evidências", listOf(f)).toList()
        assertEquals(listOf("evidencias"), pedidas)
    }

    @Test fun nadaAchadoTentaDeNovoComOutraGrafia() = runBlocking {
        val pedidas = mutableListOf<String>()
        val f: suspend (String) -> List<Achado> = { t ->
            synchronized(pedidas) { pedidas += t }
            if (t == "trem das onze adoniran") listOf(achado("Trem das Onze", "Adoniran Barbosa", "cifraclub", "https://www.cifraclub.com.br/adoniran-barbosa/trem-das-onze/")) else emptyList()
        }
        val envios = Fontes.buscarAosPoucos("trem das onze adoniram", listOf(f)).toList()
        assertEquals(listOf("trem das onze adoniram", "trem das onze adoniran"), pedidas)
        assertEquals("Trem das Onze", envios.last().achados.single().titulo)
        // no meio das tentativas a busca não diz que terminou
        assertTrue(envios.dropLast(1).none { it.terminou && it.achados.isEmpty() })
    }

    @Test fun semInternetAvisaMesmoComPalpite() = runBlocking {
        val sem: suspend (String) -> List<Achado> = { throw IOException("sem rede") }
        val envios = Fontes.buscarAosPoucos("Asa Branca - Luiz Gonzaga", listOf(sem, sem)).toList()
        // o palpite aparece logo, mas o fim é "sem internet" e lista vazia
        assertTrue(envios.first().achados.isNotEmpty())
        assertTrue(envios.last().semInternet)
        assertTrue(envios.last().achados.isEmpty())
    }

    @Test fun palpiteSomeQuandoChegaResultadoReal() = runBlocking {
        val f: suspend (String) -> List<Achado> = { delay(50); listOf(achado("Chão de Giz", "Zé Ramalho", "cifraclub", "https://www.cifraclub.com.br/ze-ramalho/chao-de-giz/")) }
        val envios = Fontes.buscarAosPoucos("Chão de Giz do Zé Ramalho", listOf(f)).toList()
        assertTrue(envios.first().achados.single().soPalpite)
        val fim = envios.last()
        assertEquals(1, fim.achados.size)
        assertFalse(fim.achados[0].versoes.any { it.palpite })
    }

    @Test fun ordemFixaNaoMexeEmQuemJaEstaNaTela() {
        val a = achado("A", "x", "cifraclub", "u1")
        val b = achado("B", "x", "cifraclub", "u2")
        val c = achado("C", "x", "cifraclub", "u3")
        // antes de fixar: a viva
        assertEquals(listOf("B", "A"), Fontes.ordemNaTela(listOf(b, a), null).map { it.titulo })
        // fixada em A, B: a viva mudou para B, C, A -> A e B ficam no lugar, C (chegou depois) vai para o fim
        val fixa = listOf(a.chave, b.chave)
        assertEquals(listOf("A", "B", "C"), Fontes.ordemNaTela(listOf(b, c, a), fixa).map { it.titulo })
        // uma que sumiu (palpite que não abre) sai sem bagunçar as outras
        assertEquals(listOf("B", "C"), Fontes.ordemNaTela(listOf(c, b), fixa).map { it.titulo })
    }

    // ---------------------------------------------------------------- Versões

    @Test fun versoesPorInstrumentoDaApi() {
        val v = CifraClub.versoesConhecidas("https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/")
        assertEquals(
            listOf(
                "https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/simplificada.html",
                "https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/cavaquinho.html",
                "https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/viola-caipira.html",
            ),
            v.map { it.url },
        )
        assertEquals("Simplificada (fácil)", Fontes.rotuloVisivel(v[0]))
        assertEquals("Cavaquinho", Fontes.rotuloVisivel(v[1]))
        // cavaquinho desligado pelo interruptor: nada de aviso nem de versão para ele
        assertEquals(if (CAVACO_LIGADO) "Tem versão para cavaquinho" else null, Fontes.avisoVersaoInstrumento(v, 2, emptyMap()))
        assertEquals("Tem versão para viola caipira", Fontes.avisoVersaoInstrumento(v, 1, emptyMap()))
        assertNull(Fontes.avisoVersaoInstrumento(v, 0, emptyMap()))
        // a que o teste disse que não abre não conta
        assertNull(Fontes.avisoVersaoInstrumento(v, 2, mapOf(v[1].url to false)))
        // Cifras.com.br: "cifra-cavaco"
        val cifrasCavaco = Fontes.versaoParaInstrumento(listOf(Versao("cifrascombr", "https://www.cifras.com.br/cifra-cavaco/a/m", "Cavaquinho")), 2, emptyMap())
        if (CAVACO_LIGADO) assertNotNull(cifrasCavaco) else assertNull(cifrasCavaco)
    }

    // ---------------------------------------------------------------- Cópias

    @Test fun copiaGuardadaIdaEVolta() {
        val dir = Files.createTempDirectory("cifras").toFile()
        CopiasDeCifra.pastaDeTeste = dir
        try {
            val b = CifraBaixada("Asa Branca", "Luiz Gonzaga", "G", "G\nQuando olhei", "https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/",
                versoes = listOf(Versao("cifraclub", "https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/simplificada.html", "Simplificada")), youtubeId = "abcdefghijk")
            CopiasDeCifra.gravar(b.url, b)
            val lida = CopiasDeCifra.ler(b.url)!!
            assertEquals(b, lida)
            assertFalse(lida.copiaGuardada)
            assertNull(CopiasDeCifra.ler("https://outra"))
            // ficam só as últimas 40
            for (i in 0 until 45) {
                CopiasDeCifra.gravar("u$i", b.copy(url = "u$i"))
                java.io.File(dir, CopiasDeCifra.nomeDoArquivo("u$i")).setLastModified(1_000_000L + i * 1000L)
            }
            CopiasDeCifra.gravar("u45", b.copy(url = "u45"))
            assertEquals(40, dir.listFiles { f -> f.name.endsWith(".json") }!!.size)
            assertNotNull(CopiasDeCifra.ler("u45"))
            assertNull(CopiasDeCifra.ler("u0"))
            assertEquals(40 + ".json".length, CopiasDeCifra.nomeDoArquivo("x").length)
        } finally {
            CopiasDeCifra.pastaDeTeste = null
            dir.deleteRecursively()
        }
    }

    // ---------------------------------------------------------------- Afinações e desenhos

    @Test fun cavaquinhoTemNaturalEAfinacaoPorInstrumento() {
        val cav = INSTRUMENTOS[2]
        assertEquals("Cavaquinho", cav.nome)
        assertEquals(listOf(62, 67, 71, 76), cav.afinacoes.first { it.nome.startsWith("Natural") }.cordas.map { it.midi })
        assertEquals("Natural (Ré-Sol-Si-Mi)", afinacaoDe(2, 1).nome)
        assertEquals("Natural (Ré-Sol-Si-Mi)", afinacaoDe(2, 9).nome)
        assertEquals("Padrão", afinacaoDe(2, 0).nome)
        val a = Ajustes(instrumentoAcordes = 2, afinacaoViola = 2, afinacaoCavaco = 1)
        assertEquals(1, a.afinacaoIndiceDosAcordes)
        assertEquals("Natural (Ré-Sol-Si-Mi)", a.afinacaoDosAcordes.nome)
        // a da viola fica guardada ao lado
        assertEquals(2, a.indiceAfinacao(1))
        assertEquals("Cebolão em Ré", a.comAfinacao(1, 1).copy(instrumentoAcordes = 1).afinacaoDosAcordes.nome)
        assertEquals(1, a.comAfinacao(1, 1).afinacaoCavaco)
        assertEquals("Acordes para cavaquinho · Natural (Ré-Sol-Si-Mi)", a.tituloDosAcordes)
        assertEquals("Acordes para cavaquinho", Ajustes(instrumentoAcordes = 2).tituloDosAcordes)
        assertEquals("Acordes para viola caipira · Cebolão em Mi", tituloDosAcordes(1, 0))
        // gravação do afinador: cada instrumento com a sua; a antiga ("afinacao") vale só para o instrumento aberto
        assertEquals(1, DoAfinador.afinacaoDoInstrumento(2, 2, 1, null))
        assertEquals(0, DoAfinador.afinacaoDoInstrumento(2, 1, 2, null))
        assertEquals(2, DoAfinador.afinacaoDoInstrumento(1, 0, 0, 2))
        assertEquals(1, DoAfinador.afinacaoDoInstrumento(2, 0, 0, 7))
    }

    @Test fun desenhosFixosDoCavaquinhoPadrao() {
        val dgbd = INSTRUMENTOS[2].afinacoes[0].cordas.map { it.midi }
        val esperado = mapOf(
            "G" to "0000", "D" to "0234", "C" to "2012", "A" to "2222", "Em" to "2002", "Am" to "2212", "E" to "2102",
        )
        for ((a, d) in esperado) {
            assertEquals("cavaco $a", d, Formas.forma(a, "cavaco", dgbd)!!.casas.joinToString(""))
        }
    }

    @Test fun cavaquinhoNaturalTemDesenhoComNotasCertas() {
        val dgbe = INSTRUMENTOS[2].afinacoes[1].cordas.map { it.midi }
        for (a in listOf("C", "D", "E", "F", "G", "A", "B", "Am", "Em", "Dm", "D7", "G7", "A7", "F#m", "Bb", "C#m")) {
            val f = Formas.forma(a, "cavaco", dgbe)
            assertNotNull("natural $a", f)
            assertEquals(4, f!!.casas.size)
        }
        // G na Natural: o Mi solto da 1ª corda não é do acorde, ela precisa ser presa
        val g = Formas.forma("G", "cavaco", dgbe)!!
        val notas = g.casas.mapIndexed { i, c -> (dgbe[i] + c) % 12 }.toSet()
        assertEquals(setOf(7, 11, 2), notas)
    }

    @Test fun violaAbafaO5oParEmVezDePestanaNaDecima() {
        val viola = INSTRUMENTOS[1]
        val re = viola.afinacoes.first { it.nome == "Cebolão em Ré" }.cordas.map { it.midi }
        val mi = viola.afinacoes.first { it.nome == "Cebolão em Mi" }.cordas.map { it.midi }
        val c = Formas.forma("C", "viola", re)!!
        val d = Formas.forma("D", "viola", mi)!!
        for ((nome, f, af) in listOf(Triple("C/Ré", c, re), Triple("D/Mi", d, mi))) {
            assertTrue("$nome ${f.casas}", (f.casas.maxOrNull() ?: 0) <= 5)
            assertEquals("$nome só o 5º par abafado", -1, f.casas[0])
            assertTrue(f.casas.drop(1).all { it >= 0 })
            val notas = f.casas.mapIndexedNotNull { i, k -> if (k < 0) null else (af[i] + k) % 12 }.toSet()
            assertEquals(nome, if (nome.startsWith("C")) setOf(0, 4, 7) else setOf(2, 6, 9), notas)
        }
        // os desenhos conhecidos de antes não mudam
        assertEquals(listOf(0, 0, 0, 0, 0), Formas.forma("D", "viola", re)!!.casas)
        assertEquals(listOf(0, 0, 0, 0, 0), Formas.forma("E", "viola", mi)!!.casas)
        assertEquals(listOf(0, 3, 3, 3, 3), Formas.forma("G", "viola", mi)!!.casas)
        assertEquals(listOf(2, 0, 1, 2, 0), Formas.forma("A", "viola", mi)!!.casas)
        // no violão nada muda: o 5º par só se abafa na viola
        assertEquals(listOf(-1, 3, 2, 0, 1, 0), Formas.forma("C", "violao", Formas.VIOLAO_PADRAO)!!.casas)
    }
}
