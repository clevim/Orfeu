package app.orfeu

import app.orfeu.learn.Acelerar
import app.orfeu.learn.Agenda
import app.orfeu.learn.Andamento
import app.orfeu.learn.GuardadoMemoria
import app.orfeu.learn.Levadas
import app.orfeu.learn.Licoes
import app.orfeu.learn.Progresso
import app.orfeu.learn.Quiz
import app.orfeu.learn.Recordes
import app.orfeu.learn.Sequencias
import app.orfeu.learn.Som
import app.orfeu.learn.Sugestao
import app.orfeu.learn.Trocas
import app.orfeu.tuner.INSTRUMENTOS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/** Revisão do Aprender como professor: ordem do fácil ao difícil, sequências, progresso, lição do dia, laço do som. */
class AprenderR3Test {

    private fun todasAfinacoes(f: (inst: Int, af: Int, notas: List<Int>) -> Unit) {
        INSTRUMENTOS.forEachIndexed { i, inst -> inst.afinacoes.forEachIndexed { a, af -> f(i, a, af.cordas.map { it.midi }) } }
    }

    // ---------------- Levadas ----------------

    @Test fun levadasDoFacilParaODificil() {
        val niveis = Levadas.TODAS.map { it.nivel }
        assertEquals("a lista vai do fácil para o difícil", niveis.sorted(), niveis)
        assertEquals("a primeira é a marcha (pum-chá)", "marcha", Levadas.TODAS.first().id)
        for (l in Levadas.TODAS) {
            assertTrue(l.id, l.nivel in 1..3)
            assertTrue("${l.id}: o que treina", l.treino.length in 10..90)
            assertTrue("${l.id}: ${l.nomeNivel}", l.nomeNivel in listOf("Fácil", "Médio", "Difícil"))
        }
    }

    @Test fun contagemComoOProfessorFala() {
        val pop = Levadas.porId("pop")!!
        assertEquals(listOf("1", "e", "2", "e", "3", "e", "4", "e"), (0 until pop.fatias).map { pop.contagem(it) })
        val valsa = Levadas.porId("valsa")!!
        assertEquals(listOf("1", "2", "3"), (0 until valsa.fatias).map { valsa.contagem(it) })
        val baiao = Levadas.porId("baiao")!!
        assertEquals(listOf("1", "", "e", "", "2", "", "e", ""), (0 until baiao.fatias).map { baiao.contagem(it) })
        val guarania = Levadas.porId("guarania")!!
        assertEquals("3", guarania.contagem(4))
    }

    @Test fun acelerarAosPoucosSobeEPara() {
        assertEquals(70, Acelerar.bpm(70, 0))
        assertEquals(70, Acelerar.bpm(70, Acelerar.CADA - 1))
        assertEquals(75, Acelerar.bpm(70, Acelerar.CADA))
        assertEquals(80, Acelerar.bpm(70, Acelerar.CADA * 2))
        assertEquals(Acelerar.meta(70), Acelerar.bpm(70, 1000))
        assertEquals(90, Acelerar.meta(70))
        // nunca passa do máximo do metrônomo, nem desce
        assertEquals(Andamento.MAX, Acelerar.bpm(Andamento.MAX - 5, 1000))
        assertEquals(60, Acelerar.bpm(60, -1))
        var antes = 0
        for (k in 0..200) { val b = Acelerar.bpm(55, k); assertTrue(b >= antes); antes = b }
    }

    // ---------------- Laço do som ----------------

    @Test fun agendaAchaOCompassoQueSoa() {
        val ag = Agenda()
        assertNull(ag.onde(0))
        ag.anotar(0, 0, 1000, 60)
        ag.anotar(1, 1000, 800, 75)
        ag.anotar(2, 1800, 800, 75)
        assertEquals(0, ag.onde(0)!!.compasso)
        assertEquals(999, ag.onde(999)!!.amostra)
        val p = ag.onde(1000)!!
        assertEquals(1, p.compasso)
        assertEquals(0, p.amostra)
        assertEquals(75, p.bpm)
        assertEquals(2, ag.onde(2599)!!.compasso)
        assertNull("depois do último anotado", ag.onde(2600))
        // guarda só os mais novos, sem errar os de agora
        var ini = 2600L
        for (k in 3..100) { ag.anotar(k, ini, 500, 80); ini += 500 }
        assertEquals(100, ag.onde(ini - 1)!!.compasso)
        assertNull("os muito antigos saíram", ag.onde(10))
    }

    // ---------------- Sequências ----------------

    @Test fun sequenciasTemDesenhoFacilEmTodasAsAfinacoes() {
        todasAfinacoes { i, a, notas ->
            val seqs = Sequencias.de(i, a)
            assertTrue("${INSTRUMENTOS[i].id}/$a", seqs.size >= 3)
            assertEquals(seqs.size, seqs.map { it.id }.toSet().size)
            for (s in seqs) {
                assertTrue(s.id, s.acordes.size >= 2)
                assertNotNull("levada ${s.levada}", Levadas.porId(s.levada))
                assertTrue(s.dica.length in 10..70)
                for (ac in s.acordes) {
                    val f = Quiz.desenho(ac, i, notas)
                    assertNotNull("${INSTRUMENTOS[i].id}/$a ${s.id}: $ac", f)
                    assertTrue("${s.id}: $ac na casa ${f!!.casas.max()}", f.casas.max() <= Quiz.CASA_MAX_INICIANTE)
                }
                val l = s.levadaDela
                for (ac in s.acordes.distinct()) {
                    val pcm = Som.compasso(l, Sequencias.andamento(s), Quiz.notasDoDesenho(Quiz.desenho(ac, i, notas)!!, notas), true, true, l.tempos)
                    assertEquals(l.fatias * Andamento.amostrasPorFatia(Sequencias.andamento(s), l.subdiv, Som.TAXA), pcm.size)
                }
            }
        }
    }

    @Test fun contaDaSequencia() {
        val s = Sequencias.de(0, 0).first { it.id == "tres" }
        assertEquals(listOf("G", "C", "G", "D7"), s.acordes)
        assertEquals("Sol, Dó e Ré com sétima", s.nome)
        // dois compassos em cada acorde: G G C C G G D7 D7 G ...
        assertEquals(listOf(0, 0, 1, 1, 2, 2, 3, 3, 0), (0..8).map { Sequencias.acordeNoCompasso(s, it, 2) })
        assertEquals(listOf(2, 1, 2, 1), (0..3).map { Sequencias.compassosAteTrocar(it, 2) })
        assertEquals(listOf(1, 1, 1), (0..2).map { Sequencias.compassosAteTrocar(it, 1) })
        assertEquals(8, Sequencias.volta(s, 2))
        assertEquals(0, Sequencias.acordeNoCompasso(s, -1, 2))
        // começa um pouco mais devagar que a levada sozinha
        assertTrue(Sequencias.andamento(s) < s.levadaDela.andamento)
        assertEquals("Sol e Ré com sétima", Sequencias.de(0, 0).first { it.id == "cantiga" }.nome)
        assertEquals("Ré, Si com sétima, Mi menor e Lá com sétima", Sequencias.de(2, 0).first { it.id == "ciclo" }.nome)
    }

    // ---------------- Acordes do fácil ao difícil ----------------

    @Test fun acordesParaConhecerDoFacilAoDificil() {
        todasAfinacoes { i, a, notas ->
            val lista = Quiz.paraConhecer(i, a, notas)
            assertTrue("${INSTRUMENTOS[i].id}/$a", lista.size >= 6)
            val pontos = lista.map { Quiz.dificuldade(Quiz.desenho(it, i, notas)!!).pontos }
            assertEquals("${INSTRUMENTOS[i].id}/$a: $lista", pontos.sorted(), pontos)
            for (ac in lista) assertTrue(Quiz.desenho(ac, i, notas)!!.casas.max() <= Quiz.CASA_MAX_INICIANTE)
        }
        val violao = Quiz.paraConhecer(0, 0, INSTRUMENTOS[0].afinacoes[0].cordas.map { it.midi })
        assertEquals("o primeiro do violão é de 2 dedos", 1, Quiz.dificuldade(Quiz.desenho(violao.first(), 0, INSTRUMENTOS[0].afinacoes[0].cordas.map { it.midi })!!).nivel)
        assertEquals("o Fá (pestana) fica por último", "F", violao.last())
        assertTrue(violao.indexOf("Em") < violao.indexOf("G"))
        // Rio Abaixo: o Ré só sai com pestana na 7ª casa: fica fora da lista de quem começa
        val rio = INSTRUMENTOS[1].afinacoes[2].cordas.map { it.midi }
        assertFalse(Quiz.paraConhecer(1, 2, rio).contains("D"))
    }

    @Test fun dificuldadeDosDesenhos() {
        val cordas = INSTRUMENTOS[0].afinacoes[0].cordas.map { it.midi }
        fun d(a: String) = Quiz.dificuldade(Quiz.desenho(a, 0, cordas)!!)
        assertEquals("Fácil · 2 dedos", d("Em").texto)
        // o Ré tem duas cordas na casa 2, mas é feito com três dedos (não é pestana)
        assertFalse(d("D").pestana)
        assertEquals(3, d("D").dedos)
        assertEquals("Médio · 3 dedos", d("C").texto)
        assertTrue(d("F").pestana)
        assertEquals("Difícil · com pestana", d("F").texto)
        assertEquals("Difícil · 4 dedos", d("B7").texto)
        val cav = INSTRUMENTOS[2].afinacoes[0].cordas.map { it.midi }
        assertEquals("Fácil · cordas soltas", Quiz.dificuldade(Quiz.desenho("G", 2, cav)!!).texto)
        assertTrue("Lá do cavaquinho: tudo na casa 2, um dedo deitado", Quiz.dificuldade(Quiz.desenho("A", 2, cav)!!).pestana)
    }

    @Test fun tonicaDasBatidasTemDesenho() {
        todasAfinacoes { i, a, notas -> assertNotNull(Quiz.desenho(Quiz.tonica(i, a), i, notas)) }
        assertEquals("G", Quiz.tonica(0, 0))
        assertEquals("E", Quiz.tonica(1, 0))
        assertEquals("D", Quiz.tonica(2, 1))
    }

    @Test fun subiuOuDesceuPorNivel() {
        val rnd = Random(11)
        for (nivel in 0 until Quiz.NIVEIS_OUVIDO) repeat(200) {
            val (a, b) = Quiz.sortearSubida(40, 69, rnd, nivel)
            assertTrue("nível $nivel: ${abs(a - b)}", abs(a - b) in Quiz.saltos(nivel))
            assertTrue(minOf(a, b) >= 40)
        }
        assertTrue("o primeiro nível é o mais longe", Quiz.saltos(0).first > Quiz.saltos(2).last)
        assertEquals(Quiz.saltos(1), 2..7)
    }

    // ---------------- Trocas ----------------

    @Test fun trocasComMetaEOrdemDoCavaquinho() {
        // cavaquinho: começa por Ré e Sol (o Sol é de cordas soltas); o Lá com sétima (pestana e mínimo na 5ª) vai para o fim
        assertEquals("D", Trocas.pares(2, 0).first().a)
        assertEquals("G", Trocas.pares(2, 0).first().b)
        assertTrue(Trocas.pares(2, 0).indexOfFirst { it.b == "A7" } >= 3)
        val pares = Trocas.pares(0, 0)
        assertEquals(0, Trocas.parParaTreinar(pares) { 0 })
        assertEquals(1, Trocas.parParaTreinar(pares) { if (it == pares[0]) Trocas.META else 5 })
        assertEquals(pares.lastIndex, Trocas.parParaTreinar(pares) { 99 })
        assertTrue(Trocas.frase(0).contains("${Trocas.META}"))
        assertTrue(Trocas.frase(20).contains("Faltam 10"))
        assertTrue(Trocas.frase(35).contains("próximo par"))
    }

    // ---------------- Progresso e lição do dia ----------------

    @Test fun progressoGuardaDiasEExercicios() {
        val p = Progresso(GuardadoMemoria())
        assertEquals(0, p.diasSeguidos(100))
        assertFalse(p.feitoHoje(Licoes.TROCAS, 100))
        p.marcar(Licoes.TROCAS, 98)
        p.marcar(Licoes.ACORDES, 99)
        p.marcar(Licoes.BATIDAS, 100)
        p.marcar(Licoes.BATIDAS, 100)
        assertEquals(listOf(98L, 99L, 100L), p.dias())
        assertEquals(3, p.diasSeguidos(100))
        assertEquals("hoje ainda não treinou: conta até ontem", 3, p.diasSeguidos(101))
        assertEquals("parou anteontem", 0, p.diasSeguidos(102))
        assertTrue(p.feitoHoje(Licoes.BATIDAS, 100))
        assertEquals(1, p.feitosHoje(100))
        // vistos só cresce; melhor andamento só sobe
        p.verAcorde("violao|0", 3)
        p.verAcorde("violao|0", 2)
        assertEquals(3, p.vistos("violao|0"))
        assertEquals(0, p.vistos("viola|0"))
        assertTrue(p.registrarAndamento("pop", 70))
        assertFalse(p.registrarAndamento("pop", 65))
        assertEquals(70, p.melhorAndamento("pop"))
    }

    @Test fun progressoLidoDeGuardadoEstragado() {
        val g = GuardadoMemoria()
        g.gravar("prog|dias", "abc,5,,5,-")
        g.gravar("prog|bpm|pop", "oi")
        g.gravar("prog|trocas|dia", "x")
        val p = Progresso(g)
        assertEquals(listOf(5L), p.dias())
        assertEquals(0, p.melhorAndamento("pop"))
        assertFalse(p.feitoAlgumaVez(Licoes.TROCAS))
    }

    @Test fun proximoSegueOCaminhoEDepoisOMaisEsquecido() {
        val p = Progresso(GuardadoMemoria())
        assertEquals(Licoes.ACORDES, p.proximo(10))
        for ((n, ex) in Licoes.CAMINHO.withIndex()) {
            assertEquals(ex, p.proximo(10))
            p.marcar(ex, 10L + n)
        }
        // todos feitos uma vez (dias 10 a 15): no dia 15, o que está há mais tempo sem treinar
        assertEquals(Licoes.ACORDES, p.proximo(15))
        p.marcar(Licoes.ACORDES, 15)
        // o "Tocar o acorde pedido" vem logo depois de conhecer os acordes
        assertEquals(Licoes.TOCAR, p.proximo(15))
        p.marcar(Licoes.TOCAR, 15)
        assertEquals(Licoes.TROCAS, p.proximo(15))
        for (ex in Licoes.CAMINHO) p.marcar(ex, 15)
        assertNull("tudo feito hoje", p.proximo(15))
    }

    @Test fun licaoDoDiaEmTodosOsInstrumentos() {
        todasAfinacoes { i, a, notas ->
            val g = GuardadoMemoria()
            val p = Progresso(g)
            val r = Recordes(g)
            val l = Sugestao.licao(p, r, 50, i, a, notas)!!
            assertEquals(Licoes.ACORDES, l.exercicio)
            assertTrue(l.texto, l.texto.contains(Quiz.nomeFalado(Quiz.paraConhecer(i, a, notas).first())))
            p.marcar(Licoes.ACORDES, 50)
            val u = Sugestao.licao(p, r, 50, i, a, notas)!!
            assertEquals(Licoes.TOCAR, u.exercicio)
            assertTrue(u.texto, u.texto.contains(Quiz.nomeFalado(Quiz.paraConhecer(i, a, notas).first())))
            p.marcar(Licoes.TOCAR, 50)
            val t = Sugestao.licao(p, r, 50, i, a, notas)!!
            assertEquals(Licoes.TROCAS, t.exercicio)
            assertEquals("0", t.detalhe)
            // o primeiro par chegou à meta: a lição passa para o segundo
            r.registrar(Trocas.chave(i, a, Trocas.pares(i, a)[0]), Trocas.META)
            assertEquals("1", Sugestao.licao(p, r, 50, i, a, notas)!!.detalhe)
            p.marcar(Licoes.TROCAS, 50)
            val b = Sugestao.licao(p, r, 50, i, a, notas)!!
            assertEquals(Licoes.BATIDAS, b.exercicio)
            assertEquals("marcha", b.detalhe)
            p.marcar(Licoes.BATIDAS, 50)
            val s = Sugestao.licao(p, r, 50, i, a, notas)!!
            assertEquals(Licoes.SEQUENCIA, s.exercicio)
            assertNotNull(Sequencias.porId(i, a, s.detalhe))
            for (x in listOf(l, u, t, b, s)) {
                val (ex, det) = Licoes.ler(Licoes.rota(x.exercicio, x.detalhe))
                assertEquals(x.exercicio, ex)
                assertEquals(x.detalhe.orEmpty(), det)
                assertTrue(x.texto.length in 10..120)
            }
        }
    }

    @Test fun levadasDeCadaInstrumento() {
        assertFalse("samba é de cavaquinho", Sugestao.levadas(0).any { it.id == "samba" })
        assertTrue(Sugestao.levadas(0).any { it.id == "bossa" })
        assertFalse(Sugestao.levadas(1).any { it.id == "bossa" || it.id == "samba" })
        assertTrue(Sugestao.levadas(1).any { it.id == "toada" })
        assertTrue(Sugestao.levadas(2).any { it.id == "samba" })
    }

    @Test fun rotaSemDetalhe() {
        assertEquals("ouvido", Licoes.rota("ouvido", null))
        assertEquals("ouvido" to "", Licoes.ler("ouvido"))
        assertEquals("batidas" to "marcha", Licoes.ler("batidas:marcha"))
        assertEquals(Licoes.CAMINHO.size, Licoes.CAMINHO.toSet().size)
        for (ex in Licoes.CAMINHO) assertTrue(Licoes.nome(ex) != ex)
    }
}
