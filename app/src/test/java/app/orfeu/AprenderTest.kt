package app.orfeu

import app.orfeu.learn.Andamento
import app.orfeu.learn.Golpe
import app.orfeu.learn.GuardadoMemoria
import app.orfeu.learn.Levadas
import app.orfeu.learn.Quiz
import app.orfeu.learn.Recordes
import app.orfeu.learn.Som
import app.orfeu.learn.Trocas
import app.orfeu.tuner.INSTRUMENTOS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/** Aba Aprender: levadas, metrônomo, trocas, quiz e os sons feitos na hora. */
class AprenderTest {

    // ---------------- Levadas ----------------

    @Test
    fun levadasPedidasExistem() {
        val ids = Levadas.TODAS.map { it.id }
        for (id in listOf("baiao", "samba", "toada", "valsa", "guarania", "marcha", "bossa", "pop")) assertTrue("falta $id", id in ids)
        assertEquals("ids repetidos", ids.size, ids.toSet().size)
    }

    @Test
    fun levadasBemFormadas() {
        for (l in Levadas.TODAS) {
            assertTrue(l.id, l.tempos in 2..4)
            assertTrue(l.id, l.subdiv in listOf(1, 2, 4))
            assertEquals("${l.id}: um golpe por fatia", l.tempos * l.subdiv, l.golpes.size)
            assertTrue("${l.id}: começa tocando", l.golpes.first() != Golpe.PAUSA)
            assertTrue("${l.id}: andamento", l.andamento in Andamento.MIN..Andamento.MAX)
            assertTrue("${l.id}: dica curta", l.dica.length in 5..70)
            // a mão que balança: desce nas fatias pares, sobe nas ímpares
            if (l.subdiv >= 2) l.golpes.forEachIndexed { i, g ->
                if (g == Golpe.BAIXO || g == Golpe.ABAFA) assertTrue("${l.id}: ${g.simbolo} em fatia ímpar $i", i % 2 == 0)
                if (g == Golpe.CIMA) assertTrue("${l.id}: ↑ em fatia par $i", i % 2 == 1)
            }
        }
    }

    @Test
    fun valsaEGuaraniaTemTresTempos() {
        assertEquals(3, Levadas.porId("valsa")!!.tempos)
        assertEquals(3, Levadas.porId("guarania")!!.tempos)
        assertEquals(2, Levadas.porId("baiao")!!.tempos)
        assertEquals(4, Levadas.porId("pop")!!.tempos)
    }

    @Test
    fun levadaFaladaPorTempo() {
        val pop = Levadas.porId("pop")!!
        assertEquals("↓ · ↓ ↑ · ↑ ↓ ↑", pop.desenho)
        assertTrue(pop.falado, pop.falado.startsWith("Tempo 1: para baixo. Tempo 2: para baixo, para cima."))
        assertEquals(4, Regex("Tempo \\d").findAll(pop.falado).count())
    }

    // ---------------- Metrônomo ----------------

    @Test
    fun intervaloDoMetronomo() {
        assertEquals(1000.0, Andamento.intervaloMs(60), 1e-9)
        assertEquals(500.0, Andamento.intervaloMs(120), 1e-9)
        assertEquals(250.0, Andamento.fatiaMs(120, 2), 1e-9)
        // fora dos limites, fica no limite
        assertEquals(60_000.0 / 40, Andamento.intervaloMs(10), 1e-9)
        assertEquals(60_000.0 / 160, Andamento.intervaloMs(500), 1e-9)
        assertEquals(22050, Andamento.amostrasPorFatia(60, 1, 22050))
        assertEquals(5513, Andamento.amostrasPorFatia(60, 4, 22050))
    }

    @Test
    fun maisEMenosAndamDeCinco() {
        assertEquals(75, Andamento.andar(70, 1))
        assertEquals(65, Andamento.andar(70, -1))
        assertEquals(75, Andamento.andar(72, 1))
        assertEquals(70, Andamento.andar(72, -1))
        assertEquals(Andamento.MAX, Andamento.andar(Andamento.MAX, 1))
        assertEquals(Andamento.MIN, Andamento.andar(Andamento.MIN, -1))
        // anda de MIN a MAX e volta sem pular nem parar no meio
        var b = Andamento.MIN
        var passos = 0
        while (b < Andamento.MAX) { b = Andamento.andar(b, 1); passos++ }
        assertEquals((Andamento.MAX - Andamento.MIN) / Andamento.PASSO, passos)
    }

    @Test
    fun fatiaNaAmostraDaVoltaNoLaco() {
        assertEquals(0, Andamento.fatiaNaAmostra(0, 100, 8))
        assertEquals(0, Andamento.fatiaNaAmostra(99, 100, 8))
        assertEquals(1, Andamento.fatiaNaAmostra(100, 100, 8))
        assertEquals(7, Andamento.fatiaNaAmostra(799, 100, 8))
        assertEquals(0, Andamento.fatiaNaAmostra(800, 100, 8))
        assertEquals(3, Andamento.fatiaNaAmostra(800L * 1000 + 350, 100, 8))
        assertEquals(0, Andamento.fatiaNaAmostra(5, 0, 8))
    }

    // ---------------- Sons ----------------

    private fun pico(s: ShortArray) = s.maxOf { abs(it.toInt()) }

    @Test
    fun compassoTemOTamanhoExatoDoLaco() {
        val notas = listOf(48, 52, 55, 60, 64)
        for (l in Levadas.TODAS) for (bpm in listOf(40, 97, 160)) {
            val pcm = Som.compasso(l, bpm, notas, comClique = true, comGolpes = true)
            assertEquals("${l.id} $bpm", l.fatias * Andamento.amostrasPorFatia(bpm, l.subdiv, Som.TAXA), pcm.size)
        }
        val so = Som.compasso(null, 60, notas, comClique = true, comGolpes = false, tempos = 3)
        assertEquals(3 * Som.TAXA, so.size)
    }

    @Test
    fun sonsNaoEstouram() {
        val teto = (Som.PICO * Short.MAX_VALUE).toInt() + 1
        val notas = listOf(40, 45, 50, 55, 59, 64)
        val todos = Levadas.TODAS.map { Som.compasso(it, 160, notas, true, true) } +
            listOf(Som.compasso(null, 40, notas, true, false), Som.acorde(notas), Som.notas(listOf(59, 47)), Som.duasNotas(40, 76), Som.nota(76))
        for (s in todos) {
            assertTrue("vazio", s.isNotEmpty())
            assertTrue("estourou: ${pico(s)}", pico(s) <= teto)
            assertTrue("mudo", pico(s) > 1000)
        }
        // misturar muito som junto abaixa tudo por igual (não corta a onda)
        val f = FloatArray(100) { if (it == 50) 9f else 0.5f }
        val p = Som.paraPcm(f)
        assertTrue(abs(p[50].toInt() - (Som.PICO * Short.MAX_VALUE).toInt()) <= 1)
        assertTrue(p[0] > 0 && p[0] < p[50])
    }

    /** Período (em amostras) pela autocorrelação, entre [de] e [ate]. */
    private fun periodo(f: FloatArray, de: Int, ate: Int): Int {
        val ini = Som.TAXA / 5
        val janela = Som.TAXA / 4
        return (de..ate).maxBy { lag -> (ini until ini + janela).sumOf { (f[it] * f[it + lag]).toDouble() } }
    }

    @Test
    fun cordaTemAAlturaCerta() {
        // Lá 440 (MIDI 69): período de ~50 amostras a 22050 por segundo; Mi grave (MIDI 40, 82,4 Hz): ~268
        val la = periodo(Som.corda(69, 1.0), 30, 80)
        assertTrue("Lá: $la", la in 49..52)
        val mi = periodo(Som.corda(40, 1.5), 200, 320)
        assertTrue("Mi grave: $mi", mi in 262..272)
    }

    @Test
    fun cliqueDoPrimeiroTempoEMaisForte() {
        val a = Som.clique(true).maxOf { abs(it) }
        val b = Som.clique(false).maxOf { abs(it) }
        assertTrue(a > b)
    }

    // ---------------- Trocas e recordes ----------------

    @Test
    fun paresTemDesenhoEmTodasAsAfinacoes() {
        INSTRUMENTOS.forEachIndexed { i, inst ->
            inst.afinacoes.forEachIndexed { a, af ->
                val notas = af.cordas.map { it.midi }
                val pares = Trocas.pares(i, a)
                assertTrue("${inst.id}/$a sem pares", pares.size >= 3)
                for (p in pares) {
                    assertNotEquals(p.a, p.b)
                    assertNotNull("${inst.id} ${af.nome}: ${p.a}", Quiz.desenho(p.a, i, notas))
                    assertNotNull("${inst.id} ${af.nome}: ${p.b}", Quiz.desenho(p.b, i, notas))
                }
            }
        }
        assertTrue(Trocas.pares(0, 0).any { it.a == "G" && it.b == "C" })
        assertEquals("E", Trocas.pares(1, 0).first().a)
        assertEquals("D", Trocas.pares(1, 1).first().a)
    }

    @Test
    fun recordeGuardadoEHistorico() {
        val r = Recordes(GuardadoMemoria())
        val k = Trocas.chave(0, 0, Trocas.pares(0, 0)[1])
        assertEquals(0, r.melhor(k))
        assertTrue(r.historico(k).isEmpty())
        assertTrue(r.registrar(k, 12))
        assertFalse(r.registrar(k, 10))
        assertTrue(r.registrar(k, 15))
        assertFalse("zero não conta", r.registrar(k, 0))
        assertEquals(15, r.melhor(k))
        assertEquals(listOf(12, 10, 15), r.historico(k))
        repeat(10) { r.registrar(k, it + 1) }
        assertEquals(Trocas.HISTORICO, r.historico(k).size)
        assertEquals(10, r.historico(k).last())
        assertEquals(15, r.melhor(k))
        // cada par, instrumento e afinação tem o seu recorde
        assertEquals(0, r.melhor(Trocas.chave(1, 0, Trocas.pares(0, 0)[1])))
        assertNotEquals(Trocas.chave(1, 0, Trocas.pares(1, 0)[0]), Trocas.chave(1, 1, Trocas.pares(1, 0)[0]))
    }

    @Test
    fun recordeLidoDeGuardadoEstragado() {
        val g = GuardadoMemoria()
        val r = Recordes(g)
        g.gravar("x|melhor", "abc")
        g.gravar("x|hist", "3,,-2,oi,5")
        assertEquals(0, r.melhor("x"))
        assertEquals(listOf(3, 5), r.historico("x"))
    }

    @Test
    fun cronometroDeUmMinuto() {
        assertEquals(60, Trocas.restante(1000, 1000))
        assertEquals(60, Trocas.restante(1000, 1999))
        assertEquals(59, Trocas.restante(1000, 2000))
        assertEquals(0, Trocas.restante(0, 61_000))
        assertEquals(60, Trocas.restante(5000, 1000))
        assertEquals("1:00", Trocas.relogio(60))
        assertEquals("0:05", Trocas.relogio(5))
        assertEquals("0:00", Trocas.relogio(-3))
    }

    // ---------------- Quiz ----------------

    @Test
    fun acordesParaConhecerTemDesenho() {
        INSTRUMENTOS.forEachIndexed { i, inst ->
            inst.afinacoes.forEachIndexed { a, af ->
                val notas = af.cordas.map { it.midi }
                val lista = Quiz.acordes(i, a)
                assertTrue(lista.size >= 6)
                assertEquals(lista.size, lista.toSet().size)
                for (c in lista) assertNotNull("${inst.id} ${af.nome}: $c", Quiz.desenho(c, i, notas))
            }
        }
    }

    @Test
    fun sorteioNaoRepeteARespostaCerta() {
        for (inst in INSTRUMENTOS.indices) {
            val notas = INSTRUMENTOS[inst].afinacoes[0].cordas.map { it.midi }
            val lista = Quiz.acordes(inst, 0)
            val rnd = Random(42 + inst)
            var anterior: String? = null
            repeat(300) {
                val p = Quiz.sortear(lista, anterior, rnd) { Quiz.desenho(it, inst, notas) }!!
                assertEquals(3, p.opcoes.size)
                assertEquals(3, p.opcoes.toSet().size)
                assertTrue(p.certa in 0..2)
                assertNotEquals("repetiu a resposta", anterior, p.resposta)
                // três desenhos diferentes (dois nomes com o mesmo desenho confundem)
                assertEquals(3, p.opcoes.map { Quiz.desenho(it, inst, notas)!!.casas }.toSet().size)
                anterior = p.resposta
            }
        }
    }

    @Test
    fun sorteioUsaTodasAsPosicoes() {
        val notas = INSTRUMENTOS[0].afinacoes[0].cordas.map { it.midi }
        val rnd = Random(1)
        val posicoes = (1..200).map { Quiz.sortear(Quiz.acordes(0, 0), null, rnd) { a -> Quiz.desenho(a, 0, notas) }!!.certa }.toSet()
        assertEquals(setOf(0, 1, 2), posicoes)
    }

    @Test
    fun sorteioSemDesenhosSuficientes() {
        assertEquals(null, Quiz.sortear(listOf("C"), null, Random(1)) { null })
    }

    @Test
    fun nomesFalados() {
        assertEquals("Sol maior", Quiz.nomeFalado("G"))
        assertEquals("Mi menor", Quiz.nomeFalado("Em"))
        assertEquals("Ré com sétima", Quiz.nomeFalado("D7"))
        assertEquals("Dó sustenido menor", Quiz.nomeFalado("C#m"))
        assertEquals("Si bemol maior", Quiz.nomeFalado("Bb"))
        assertEquals("Lá menor com sétima", Quiz.nomeFalado("Am7"))
    }

    @Test
    fun notasDoDesenhoDoSolNoViolao() {
        val cordas = INSTRUMENTOS[0].afinacoes[0].cordas.map { it.midi }
        val g = Quiz.desenho("G", 0, cordas)!!
        assertEquals(listOf(43, 47, 50, 55, 59, 67), Quiz.notasDoDesenho(g, cordas))
        val c = Quiz.desenho("C", 0, cordas)!!
        assertEquals(5, Quiz.notasDoDesenho(c, cordas).size)
    }

    @Test
    fun ouvidoQualCorda() {
        val rnd = Random(3)
        var antes = -1
        repeat(200) {
            val i = Quiz.sortearCorda(6, antes, rnd)
            assertTrue(i in 0..5)
            assertNotEquals(antes, i)
            antes = i
        }
        assertEquals(0, Quiz.sortearCorda(1, 0, rnd))
        // viola Cebolão em Mi: 2ª corda (Si) e 5º par (Si oitavado) soam diferente; violão: Mi grave e agudo também
        val viola = INSTRUMENTOS[1].afinacoes[0].cordas
        assertFalse(Quiz.mesmaCorda(0, 3, viola))
        assertTrue(Quiz.mesmaCorda(2, 2, viola))
        val violao = INSTRUMENTOS[0].afinacoes[0].cordas
        assertFalse(Quiz.mesmaCorda(0, 5, violao))
    }

    @Test
    fun ouvidoSubiuOuDesceu() {
        val rnd = Random(9)
        var subiu = 0
        repeat(400) {
            val (a, b) = Quiz.sortearSubida(40, 69, rnd)
            assertNotEquals(a, b)
            assertTrue(abs(a - b) in 2..7)
            assertTrue(minOf(a, b) >= 40)
            if (b > a) subiu++
        }
        assertTrue("só sobe ou só desce: $subiu", subiu in 120..280)
    }
}
