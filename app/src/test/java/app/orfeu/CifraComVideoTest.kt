package app.orfeu

import app.orfeu.data.Lrc
import app.orfeu.data.Lrclib
import app.orfeu.music.Alinhador
import app.orfeu.music.Cifra
import app.orfeu.music.Marca
import app.orfeu.music.MarcaNoTempo
import app.orfeu.music.NoTempoDaGravacao
import app.orfeu.music.Posicao
import app.orfeu.music.RelogioDoVideo
import app.orfeu.music.TempoDeLinha
import app.orfeu.music.TipoLinha
import app.orfeu.music.alturaDaLetra
import app.orfeu.music.rolagemParaLeitura
import app.orfeu.ui.screens.montarPecas
import app.orfeu.ui.screens.pecaDeCadaLinha
import app.orfeu.ui.screens.tempoDaPecaPerto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Etapas 3, 4 e 5: a cifra com o vídeo (uma tela só), a cifra no tempo da gravação (plano B, "Acertar") e a
 * letra com tempo (linha acesa, rolagem suave). Letras e nomes inventados (o repositório é público).
 */
class CifraComVideoTest {

    private val estrofe = listOf("Abre a porteira, compadre", "que o gado quer passar", "a lua vem subindo a serra", "e o sino vai tocar")
    private val refrao = listOf("Ô porteira velha,", "range devagar,", "quem passa não volta", "pro mesmo lugar")
    private val acordes = listOf("G              C", "D7              G", "G            C", "D7           G")

    private fun bloco(titulo: String, linhas: List<String>): String = buildString {
        append("[$titulo]\n")
        linhas.forEachIndexed { i, l -> append(acordes[i % acordes.size]).append('\n').append(l).append('\n') }
        append('\n')
    }

    private val texto = "[Intro] G  C  D7\n\n" + bloco("Primeira Parte", estrofe) + bloco("Refrão", refrao) + "[Solo] G  C  D7  G\n"

    private fun lrc(vararg l: Pair<Double, String>): List<TempoDeLinha> {
        val txt = l.joinToString("\n") { (s, t) ->
            val ms = (s * 1000).toLong()
            "[%02d:%02d.%02d]%s".format(ms / 60000, (ms / 1000) % 60, (ms % 1000) / 10, t)
        }
        return Lrc.paraTempos(Lrc.ler(txt))
    }

    // ---------------------------------------------------------------- relógio do vídeo

    @Test
    fun relogioAndaEntreAsChegadasSemPassarDaFolga() {
        val r = RelogioDoVideo()
        assertEquals(-1L, r.tempoMs(0L))
        r.chegou(72.0f, 1_000_000_000L)
        // parado: o tempo não anda
        assertEquals(72_000L, r.tempoMs(1_300_000_000L))
        r.andando = true
        assertEquals(72_150L, r.tempoMs(1_150_000_000L))
        // o player engasgou: a cifra espera no máximo a folga
        assertEquals(72_000L + RelogioDoVideo.FOLGA_MS, r.tempoMs(3_000_000_000L))
        // chegada nova zera a conta
        r.chegou(72.1f, 3_000_000_000L)
        assertEquals(72_100L, r.tempoMs(3_000_000_000L))
    }

    // ---------------------------------------------------------------- linha de leitura

    @Test
    fun rolagemParaLeituraDesfazALinhaDeLeitura() {
        val janela = 1000f
        for (y in listOf(0f, 50f, 300f, 599f, 600f, 601f, 2000f, 12345f)) {
            val v = rolagemParaLeitura(y, janela)
            // a cifra acende a linha em rolagem + min(rolagem, 30% da tela)
            val leitura = v + minOf(v, janela * 0.3f)
            assertEquals("y=$y", y, leitura, 0.01f)
            assertTrue(v >= 0f)
        }
    }

    @Test
    fun alturaDaLetraDesceSuaveEPulaNaVoltaAoRefrao() {
        val peca = intArrayOf(0, 0, 1, 1, 2, 2)
        val topos = floatArrayOf(100f, 200f, 400f)
        val t: (Int) -> Float = { topos[it] }
        // entre a linha 0 (peça 0) e a 2 (peça 1), no meio do caminho
        assertEquals(150f, alturaDaLetra(Posicao(1, 2, 0.5f, 1000, true), peca, t), 0.01f)
        // volta ao refrão: fica na atual até a hora da próxima (sem rolar para trás devagar)
        assertEquals(400f, alturaDaLetra(Posicao(4, 0, 0.5f, 1000, false), peca, t), 0.01f)
        // antes da primeira linha: do topo da cifra até ela
        assertEquals(50f, alturaDaLetra(Posicao(-1, 0, 0.5f, 1000, true), peca, t), 0.01f)
        // no fim: fica na última
        assertEquals(400f, alturaDaLetra(Posicao(5, -1, 0f, -1, false), peca, t), 0.01f)
    }

    // ---------------------------------------------------------------- plano B

    private val px: (MarcaNoTempo) -> Float = { it.px }

    @Test
    fun semMarcaACifraDesceNoTempoDaGravacao() {
        val dur = 192_000L
        val fim = 3840f
        // 3:12 de música para 3840 px: 0,02 px por ms
        assertEquals(0.02f, NoTempoDaGravacao.inclinacao(emptyList(), px, dur, fim, 0f), 1e-6f)
        assertEquals(0f, NoTempoDaGravacao.posicao(0, emptyList(), px, dur, fim, 0f, 5000f), 0.01f)
        assertEquals(1920f, NoTempoDaGravacao.posicao(96_000, emptyList(), px, dur, fim, 0f, 5000f), 0.01f)
        // não passa do fim da rolagem nem do começo (voltar 10 s no começo)
        assertEquals(3000f, NoTempoDaGravacao.posicao(180_000, emptyList(), px, dur, fim, 0f, 3000f), 0.01f)
        assertEquals(0f, NoTempoDaGravacao.posicao(-5_000, emptyList(), px, dur, fim, 0f, 3000f), 0.01f)
    }

    @Test
    fun umaMarcaCorrigeOAtrasoDuasCorrigemAVelocidade() {
        val dur = 192_000L
        val fim = 3840f
        // aos 60 s a linha que toca está em 1500 px (a reta dizia 1200): dali para a frente, a partir dela
        val uma = listOf(MarcaNoTempo(60_000, 7, 1500f))
        assertEquals(1500f, NoTempoDaGravacao.posicao(60_000, uma, px, dur, fim, 0f, 5000f), 0.01f)
        assertEquals(1700f, NoTempoDaGravacao.posicao(70_000, uma, px, dur, fim, 0f, 5000f), 0.01f)
        // a segunda marca, 20 s depois, em 2300 px: 800 px em 20 s = 0,04 px/ms
        val duas = NoTempoDaGravacao.juntar(uma, MarcaNoTempo(80_000, 12, 2300f))
        assertEquals(0.04f, NoTempoDaGravacao.inclinacao(duas, px, dur, fim, 0f), 1e-6f)
        assertEquals(2700f, NoTempoDaGravacao.posicao(90_000, duas, px, dur, fim, 0f, 5000f), 0.01f)
        // duas marcas quase juntas (menos de 3 s) não mudam a velocidade
        val perto = NoTempoDaGravacao.juntar(uma, MarcaNoTempo(61_000, 8, 1700f))
        assertEquals(0.02f, NoTempoDaGravacao.inclinacao(perto, px, dur, fim, 0f), 1e-6f)
        // marca com a peça: a altura é medida de novo (a letra ficou maior, a peça desceu)
        val medida: (MarcaNoTempo) -> Float = { if (it.peca == 7) 1800f else it.px }
        assertEquals(1800f, NoTempoDaGravacao.posicao(60_000, uma, medida, dur, fim, 0f, 5000f), 0.01f)
    }

    @Test
    fun velocidadeEscolhidaValeDaliParaAFrente() {
        val dur = 192_000L
        val fim = 3840f
        // aos 30 s a pessoa aperta "+": marca de velocidade onde a cifra está (600 px) e 0,05 px/ms
        val m = NoTempoDaGravacao.juntar(emptyList(), MarcaNoTempo(30_000, -1, 600f))
        assertEquals(600f, NoTempoDaGravacao.posicao(30_000, m, px, dur, fim, 0.05f, 9000f), 0.01f)
        assertEquals(1100f, NoTempoDaGravacao.posicao(40_000, m, px, dur, fim, 0.05f, 9000f), 0.01f)
        // juntar: ficam as duas últimas de linha e a de velocidade que veio depois delas
        var l = emptyList<MarcaNoTempo>()
        l = NoTempoDaGravacao.juntar(l, MarcaNoTempo(10_000, 1, 100f))
        l = NoTempoDaGravacao.juntar(l, MarcaNoTempo(20_000, -1, 300f))
        l = NoTempoDaGravacao.juntar(l, MarcaNoTempo(30_000, 3, 500f))
        l = NoTempoDaGravacao.juntar(l, MarcaNoTempo(40_000, 5, 700f))
        assertEquals(listOf(3, 5), l.map { it.peca })
        l = NoTempoDaGravacao.juntar(l, MarcaNoTempo(45_000, -1, 800f))
        assertEquals(listOf(3, 5, -1), l.map { it.peca })
        // a base é a última marca posta
        assertEquals(800f, NoTempoDaGravacao.posicao(45_000, l, px, dur, fim, 0f, 9000f), 0.01f)
    }

    @Test
    fun maisPertoAchaAVelocidadeParecida() {
        val f: (Int) -> Float = { it * 10f }
        assertEquals(4, NoTempoDaGravacao.maisPerto(41f, 1..16) { f(it) })
        assertEquals(1, NoTempoDaGravacao.maisPerto(-3f, 1..16) { f(it) })
        assertEquals(16, NoTempoDaGravacao.maisPerto(900f, 1..16) { f(it) })
    }

    // ---------------------------------------------------------------- peças da tela e linhas da letra

    @Test
    fun cadaLinhaDaLetraCaiNaPecaCertaEmQualquerTomELargura() {
        val linhas = Alinhador.linhasDaCifra(texto)
        for (tom in listOf(0, 2, -3, 5)) for (col in listOf(0, 40, 24, 14)) {
            assertEquals("tom $tom", linhas.size, Cifra.montar(texto, tom, false, 0).size)
            val itens = montarPecas(texto, tom, false, col)
            val mapa = pecaDeCadaLinha(itens, linhas.size)
            linhas.forEachIndexed { r, l ->
                val p = mapa[r]
                assertTrue("tom $tom col $col linha $r sem peça", p >= 0)
                if (l.tipo == TipoLinha.LETRA) {
                    // a peça tem as palavras da linha (quebradas pela largura da tela, mas todas lá)
                    val junto = itens[p].linhas.filter { it.tipo == TipoLinha.LETRA }.joinToString(" ") { it.texto.trim() }.replace(Regex("\\s+"), " ").trim()
                    assertEquals("tom $tom col $col: ${l.texto}", l.texto.trim().replace(Regex("\\s+"), " "), junto)
                    assertTrue(itens[p].marcavel)
                }
            }
            // as peças aparecem em ordem (a letra com tempo desce pela tela)
            assertEquals(mapa.filter { it >= 0 }.sorted(), mapa.filter { it >= 0 })
        }
    }

    @Test
    fun aLetraComTempoAcendeAPecaQueEstaTocando() {
        val cantar = estrofe.mapIndexed { i, t -> (12.0 + i * 4) to t } + refrao.mapIndexed { i, t -> (30.0 + i * 3.5) to t } +
            refrao.mapIndexed { i, t -> (50.0 + i * 3.5) to t }
        val al = Alinhador.alinhar(texto, lrc(*cantar.toTypedArray()), 80_000)
        assertTrue(al.usar)
        val itens = montarPecas(texto, 2, false, 24)
        val mapa = pecaDeCadaLinha(itens, al.linhas.size)
        fun letraDa(p: Int) = itens[p].linhas.filter { it.tipo == TipoLinha.LETRA }.joinToString(" ") { it.texto.trim() }
        // aos 20,6 s (com 0,5 s de folga) toca "a lua vem subindo a serra" (20 s)
        val pos = al.posicao(20_100, 500)
        assertEquals(estrofe[2], letraDa(mapa[pos.linha]))
        // o refrão cantado de novo (50 s) acende o mesmo refrão da cifra
        val pos2 = al.posicao(50_000, 500)
        assertEquals(refrao[0], letraDa(mapa[pos2.linha]))
        // tocar na peça do refrão aos 52 s acha a segunda vez (50 s), não a primeira (30 s)
        val pecaRefrao = mapa[pos2.linha]
        val linhasDaPeca = itens[pecaRefrao].let { it.origem until it.origem + it.nOrigem }
        assertEquals(50_000L, tempoDaPecaPerto(al.marcas, linhasDaPeca, 52_000))
        assertEquals(30_000L, tempoDaPecaPerto(al.marcas, linhasDaPeca, 31_000))
        assertEquals(-1L, tempoDaPecaPerto(listOf(Marca(1000, 99)), linhasDaPeca, 31_000))
    }

    // ---------------------------------------------------------------- duração da busca

    @Test
    fun duracaoDaBuscaEmSegundos() {
        assertEquals(192.0, Lrclib.segundosDe("3:12"), 0.0)
        assertEquals(3723.0, Lrclib.segundosDe("1:02:03"), 0.0)
        assertEquals(59.0, Lrclib.segundosDe("0:59"), 0.0)
        for (ruim in listOf("", "ao vivo", "3:2", "3:75", ":12", "3:12:", "abc", "3.12")) assertEquals(ruim, 0.0, Lrclib.segundosDe(ruim), 0.0)
        // a duração da busca já casa com a letra com tempo (o ✓ na lista de gravações antes de tocar)
        val reg = app.orfeu.data.RegistroLrclib(1, "Porteira Velha", "Tião Ribeiro", "", 192.4, false, lrc(1.0 to "a", 3.0 to "b"))
        assertEquals(app.orfeu.data.Casamento.ACOMPANHA, Lrclib.casamento(listOf(reg), Lrclib.segundosDe("3:12")))
        assertEquals(app.orfeu.data.Casamento.NAO, Lrclib.casamento(listOf(reg), Lrclib.segundosDe("4:40")))
    }

    // ---------------------------------------------------------------- no código das telas

    private fun fonte(rel: String): String? =
        listOf("src/main/java/app", "app/src/main/java/app", "app/app", "app")
            .map { File(it, rel) }.firstOrNull { it.isFile }?.readText()

    @Test
    fun umaCifraSoComOuSemVideo() {
        val cifra = fonte("orfeu/ui/screens/CifraTela.kt")
        val midia = fonte("orfeu/ui/screens/Midia.kt")
        val video = fonte("orfeu/ui/components/VideoDaCifra.kt")
        val main = fonte("orfeu/MainActivity.kt")
        assumeTrue(cifra != null && midia != null && video != null && main != null)
        cifra!!; midia!!; video!!; main!!
        // o vídeo fica dentro da própria cifra; a tela do YouTube é só para ouvir (sem cifra embaixo)
        assertTrue(cifra.contains("PlayerDaCifra(") && cifra.contains("BarrinhaDoVideo(") && cifra.contains("FaixaVideoEscondido("))
        assertFalse(midia.contains("CifraSemCaixa("))
        assertFalse(midia.substringAfter("fun YouTubeTela(").contains("musica: Musica?"))
        assertTrue(main.contains("\"cifra?url={url}&id={id}&m={m}&v={v}&t={t}\""))
        // o player muda de lugar ao virar o celular sem ser recriado
        assertTrue(cifra.contains("movableContentOf"))
        // esconder = pausar; a barrinha fica fora do player (embaixo dele); nada toca escondido
        assertTrue(Regex("""fun esconder\(\) \{\s+player\?\.pause\(\)""").containsMatchIn(video))
        assertTrue(video.contains("PlayerConstants.PlayerState.PLAYING -> if (v.escondido)"))
        assertTrue(video.contains("tamanhoDoPlayer(mostra)"))
        // nada toca antes do toque em Começar: o vídeo fica pronto com cueVideo
        assertTrue(video.contains("p.cueVideo(id, de)"))
        // o tempo da barrinha recompõe uma vez por segundo; a linha do andamento só se redesenha
        assertTrue(video.contains("derivedStateOf { v.segundo.floatValue.toInt() }"))
        // a cifra inteira não lê o segundo do vídeo ao compor (só o relógio, quadro a quadro)
        assertFalse(cifra.contains("segundo.floatValue }"))
        assertTrue(cifra.contains("vv.relogio.tempoMs(agoraN)"))
        // o texto do LRC nunca aparece: a letra na tela é a da cifra
        assertFalse(cifra.contains("LinhaLrc") || cifra.contains("syncedLyrics"))
    }
}
