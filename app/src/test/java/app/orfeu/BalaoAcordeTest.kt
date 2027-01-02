package app.orfeu

import app.orfeu.music.Cifra
import app.orfeu.music.Extenso
import app.orfeu.music.Formas
import app.orfeu.music.TipoLinha
import app.orfeu.ui.components.FaixaAcorde
import app.orfeu.ui.components.LinhaToque
import app.orfeu.ui.components.acharAcordeNoToque
import app.orfeu.ui.components.acordesDaLinha
import app.orfeu.ui.components.cabeDoLado
import app.orfeu.ui.components.falaDoAcorde
import app.orfeu.ui.components.infoDoBalao
import app.orfeu.ui.components.posicionarBalao
import app.orfeu.ui.screens.montarPecas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Balão do acorde na cifra: achar o acorde no toque, o nome por extenso, a transposição e onde o balão fica. */
class BalaoAcordeTest {

    // ---- acordes da linha (colunas)

    @Test fun acordesDaLinhaNasColunas() {
        val l = "G        D/F#   Em7  C"
        assertEquals(
            listOf(FaixaAcorde(0, 1, "G"), FaixaAcorde(9, 13, "D/F#"), FaixaAcorde(16, 19, "Em7"), FaixaAcorde(21, 22, "C")),
            acordesDaLinha(l),
        )
    }

    @Test fun acordeEntreColchetesERotulo() {
        // "[C]" vale pelo C (coluna do C, sem o colchete); "Intro:", "|" e "(2x)" não são acordes
        val f = acordesDaLinha("Intro:  [C]  | G7(9) |  (2x)")
        assertEquals(listOf("C", "G7(9)"), f.map { it.nome })
        assertEquals(9, f[0].inicio)
        assertEquals(10, f[0].fim)
        assertTrue(acordesDaLinha("Intro:").isEmpty())
        assertTrue(acordesDaLinha("").isEmpty())
    }

    // ---- toque

    private val w = 12f // largura de uma letra (px)
    private fun linha(chave: String, topo: Float, texto: String, altura: Float = 30f) = LinhaToque(chave, 16f, topo, altura, texto, w)

    @Test fun achaOAcordeTocado() {
        val ls = listOf(linha("a", 100f, "G        D/F#   Em"))
        // em cima do D/F# (colunas 9..13: x de 16+108 a 16+156)
        val t = acharAcordeNoToque(ls, 16f + 10 * w, 115f, 52f, 6f)
        assertNotNull(t)
        assertEquals("D/F#", t!!.nome)
        assertEquals(9, t.inicio)
        assertEquals(16f + 9 * w, t.esquerda, 0.01f)
        assertEquals(16f + 13 * w, t.direita, 0.01f)
        assertEquals(100f, t.topo, 0.01f)
        assertEquals(130f, t.base, 0.01f)
    }

    @Test fun alvoGenerosoNaAlturaENaLargura() {
        val ls = listOf(linha("a", 100f, "G        C"))
        // linha de 30 px com alvo de 52: vale 11 px acima e abaixo
        assertEquals("G", acharAcordeNoToque(ls, 22f, 90f, 52f, 6f)?.nome)
        assertEquals("G", acharAcordeNoToque(ls, 22f, 140f, 52f, 6f)?.nome)
        assertNull(acharAcordeNoToque(ls, 22f, 85f, 52f, 6f))
        assertNull(acharAcordeNoToque(ls, 22f, 146f, 52f, 6f))
        // "G" tem 12 px: o alvo vai a 52 (20 px para cada lado)
        assertEquals("G", acharAcordeNoToque(ls, 16f + 12f + 19f, 115f, 52f, 6f)?.nome)
        // no meio do espaço entre G e C, longe dos dois: toque comum
        assertNull(acharAcordeNoToque(ls, 16f + 5 * w, 115f, 52f, 6f))
    }

    @Test fun ganhaOMaisPerto() {
        // acordes colados: cada um fica com o seu lado
        val ls = listOf(linha("a", 100f, "G D"))
        assertEquals("G", acharAcordeNoToque(ls, 16f + 1.2f * w, 115f, 52f, 6f)?.nome)
        assertEquals("D", acharAcordeNoToque(ls, 16f + 1.8f * w, 115f, 52f, 6f)?.nome)
        // duas linhas de acordes com a letra no meio: vale a linha mais perto na vertical
        val duas = listOf(linha("a", 100f, "G"), linha("b", 160f, "C"))
        assertEquals("G", acharAcordeNoToque(duas, 20f, 136f, 52f, 6f)?.nome)
        assertEquals("C", acharAcordeNoToque(duas, 20f, 156f, 52f, 6f)?.nome)
    }

    @Test fun semAcordeNaoAcha() {
        assertNull(acharAcordeNoToque(emptyList(), 10f, 10f, 52f, 6f))
        assertNull(acharAcordeNoToque(listOf(linha("a", 0f, "Intro:")), 30f, 10f, 52f, 6f))
    }

    // ---- nome por extenso

    @Test fun porExtenso() {
        assertEquals("Sol maior", Extenso.acorde("G"))
        assertEquals("Lá menor", Extenso.acorde("Am"))
        assertEquals("Sol com sétima", Extenso.acorde("G7"))
        assertEquals("Mi menor com sétima", Extenso.acorde("Em7"))
        assertEquals("Dó com sétima maior", Extenso.acorde("C7M"))
        assertEquals("Dó com sétima maior", Extenso.acorde("C7+"))
        assertEquals("Ré com sétima e nona", Extenso.acorde("D7(9)"))
        assertEquals("Ré com quarta", Extenso.acorde("Dsus4"))
        assertEquals("Ré com quarta", Extenso.acorde("D4"))
        assertEquals("Ré com baixo em Fá sustenido", Extenso.acorde("D/F#"))
        assertEquals("Si diminuto", Extenso.acorde("Bº"))
        assertEquals("Si meio diminuto", Extenso.acorde("Bm7(b5)"))
        assertEquals("Fá sustenido menor", Extenso.acorde("F#m"))
        assertEquals("Si bemol maior", Extenso.acorde("Bb"))
        assertEquals("Dó aumentado", Extenso.acorde("C+"))
        assertEquals("Dó com nona", Extenso.acorde("Cadd9"))
        assertEquals("Lá com sexta", Extenso.acorde("A6"))
        assertEquals("Mi com quinta", Extenso.acorde("E5"))
        assertEquals("Dó com sétima e nona menor", Extenso.acorde("C7(b9)"))
        assertEquals("Lá menor com sétima e décima primeira", Extenso.acorde("Am7(11)"))
        // nome que o app não entende volta como veio
        assertEquals("Xyz", Extenso.acorde("Xyz"))
    }

    @Test fun falaDoLeitorDeTela() {
        assertEquals("Acorde Sol com sétima, toque para ver o desenho", falaDoAcorde("G7"))
    }

    @Test fun notasEscritasComoNaPauta() {
        assertEquals(listOf("Sol", "Si", "Ré", "Fá"), Extenso.notas("G7"))
        assertEquals(listOf("Dó", "Mi", "Sol", "Sib"), Extenso.notas("C7"))
        assertEquals(listOf("Sib", "Ré", "Fá"), Extenso.notas("Bb"))
        assertEquals(listOf("Fá#", "Lá", "Dó#"), Extenso.notas("F#m"))
        assertEquals(listOf("Ré", "Fá#", "Lá", "Dó", "Mi"), Extenso.notas("D7(9)"))
        // o baixo vem primeiro
        assertEquals(listOf("Fá#", "Ré", "Lá"), Extenso.notas("D/F#"))
        assertEquals(listOf("Si", "Ré", "Fá", "Lá"), Extenso.notas("Bm7(b5)"))
        assertEquals(listOf("Dó", "Mi", "Sol", "Sib", "Réb"), Extenso.notas("C7(b9)"))
        assertEquals(listOf("Dó", "Mi", "Sol", "Sib", "Ré#"), Extenso.notas("C7(#9)"))
        assertTrue(Extenso.notas("Xyz").isEmpty())
    }

    // ---- transposição no balão

    @Test fun balaoMostraOAcordeJaTransposto() {
        // a cifra em G subida 2 meios-tons: a linha mostra A (e o toque acha o A, não o G)
        val texto = "G        D/F#\n  Mulher de quarenta anos"
        val pecas = montarPecas(texto, 2, false, 0)
        val acordes = pecas.flatMap { it.linhas }.first { it.tipo == TipoLinha.ACORDES }.texto
        val t = acharAcordeNoToque(listOf(LinhaToque("x", 0f, 0f, 30f, acordes, w)), 2f, 10f, 52f, 6f)
        assertEquals("A", t?.nome)
        val segundo = acordesDaLinha(acordes)[1]
        assertEquals("E/G#", segundo.nome)
        val info = infoDoBalao(segundo.nome, 0, false)
        assertEquals("E/G#", info.nome)
        assertEquals("Mi com baixo em Sol sustenido", info.extenso)
        assertNull(info.soaComo)
    }

    @Test fun capotrasteDizOQueSoa() {
        // cifra em A com capotraste na 2ª: a linha mostra G (forma) e o balão diz que soa A
        val montadas = Cifra.montar("A\nletra", 2 - 2, false, 0)
        assertEquals("A", montadas.first().texto)
        val forma = Cifra.montar("A\nletra", -2, false, 0).first().texto
        assertEquals("G", forma)
        val info = infoDoBalao(forma, 2, false)
        assertEquals("Sol maior", info.extenso)
        assertEquals("A", info.soaComo)
        // bemóis no som quando o tom pede
        assertEquals("Bb7", infoDoBalao("G#7", 2, true).soaComo)
    }

    // ---- sem desenho

    @Test fun acordeSemDesenhoMostraAsNotas() {
        // um acorde estranho no ukulele e um nome que não é acorde: sem desenho, o balão mostra as notas (ou nada)
        val uke = listOf(67, 60, 64, 69)
        val estranho = "C7(b9)"
        val f = Formas.forma(estranho, "ukulele", uke)
        val notas = Extenso.notas(estranho)
        assertTrue(f != null || notas.isNotEmpty())
        assertEquals(listOf("Dó", "Mi", "Sol", "Sib"), notas.take(4))
        assertNull(Formas.forma("Xyz", "violao", Formas.VIOLAO_PADRAO))
        assertTrue(Extenso.notas("Xyz").isEmpty())
    }

    // ---- posição do balão

    private fun pos(esq: Float, topo: Float, dir: Float, base: Float, larg: Float, alt: Float, tl: Float = 720f, ta: Float = 1000f, preferirAcima: Boolean = true, fixo: Boolean? = null) =
        posicionarBalao(esq, topo, dir, base, larg, alt, tl, ta, 16f, 22f, 22f, 20f, preferirAcima, fixo)

    @Test fun balaoEmCimaQuandoCabe() {
        val p = pos(300f, 600f, 340f, 640f, 400f, 300f)
        assertTrue(p.acima)
        assertTrue(p.cabe)
        assertEquals(600f - 22f - 300f, p.y, 0.01f)
        // centrado no acorde
        assertEquals(320f - 200f, p.x, 0.01f)
        assertEquals(200f, p.setaX, 0.01f)
    }

    @Test fun viraParaBaixoPertoDoTopo() {
        val p = pos(300f, 40f, 340f, 80f, 400f, 300f)
        assertFalse(p.acima)
        assertTrue(p.cabe)
        assertEquals(80f + 22f, p.y, 0.01f)
    }

    @Test fun rolandoPrefereEmbaixo() {
        val p = pos(300f, 600f, 340f, 640f, 400f, 300f, preferirAcima = false)
        assertFalse(p.acima)
        // perto do fundo não cabe embaixo: vai para cima
        val q = pos(300f, 900f, 340f, 940f, 400f, 300f, preferirAcima = false)
        assertTrue(q.acima)
    }

    @Test fun encostaNasBordasSemSairDaTela() {
        // acorde no canto esquerdo: o balão encosta na margem e a seta continua em cima do acorde
        val e = pos(0f, 600f, 24f, 640f, 400f, 300f)
        assertEquals(16f, e.x, 0.01f)
        assertEquals(42f, e.setaX, 0.01f) // não passa do canto (20) + meia seta (22)
        // canto direito
        val d = pos(690f, 600f, 714f, 640f, 400f, 300f)
        assertEquals(720f - 16f - 400f, d.x, 0.01f)
        assertTrue(d.x + d.setaX <= 714f + 0.01f)
        assertTrue(d.x + 400f <= 720f - 16f + 0.01f)
    }

    @Test fun naoCabeDeNenhumLadoFicaDentroDaTela() {
        // tela baixa (letra grande): o balão de 500 px na área de 560 px encosta em cima ou embaixo, sem sair
        val p = pos(300f, 260f, 340f, 300f, 400f, 500f, ta = 560f)
        assertFalse(p.cabe)
        assertTrue(p.y >= 16f - 0.01f)
        assertTrue(p.y + 500f <= 560f - 16f + 0.01f)
        // maior que a área: fica no alto, sem posição negativa
        val q = pos(300f, 260f, 340f, 300f, 400f, 700f, ta = 560f)
        assertTrue(q.y >= 0f)
    }

    @Test fun balaoMaisLargoQueATelaFicaCentrado() {
        val p = pos(100f, 600f, 140f, 640f, 700f, 300f, tl = 640f)
        assertEquals(0f, p.x, 0.01f)
    }

    @Test fun ladoFixoNaoPulaAoRolar() {
        // abriu embaixo; a cifra rolou e agora caberia em cima: continua embaixo
        val p = pos(300f, 600f, 340f, 640f, 400f, 300f, fixo = false)
        assertFalse(p.acima)
        // e a regra de "ainda cabe" do lado em que abriu
        assertTrue(cabeDoLado(false, 600f, 640f, 300f, 1000f, 16f, 22f))
        assertFalse(cabeDoLado(false, 700f, 740f, 300f, 1000f, 16f, 22f))
        assertTrue(cabeDoLado(true, 400f, 440f, 300f, 1000f, 16f, 22f))
        assertFalse(cabeDoLado(true, 300f, 340f, 300f, 1000f, 16f, 22f))
    }
}
