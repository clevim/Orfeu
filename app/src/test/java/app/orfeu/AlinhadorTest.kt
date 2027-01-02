package app.orfeu

import app.orfeu.data.Lrc
import app.orfeu.music.Alinhador
import app.orfeu.music.Alinhamento
import app.orfeu.music.Cifra
import app.orfeu.music.Impressao
import app.orfeu.music.TempoDeLinha
import app.orfeu.music.TipoLinha
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Letras e nomes inventados (o repositório é público). */
class AlinhadorTest {

    private val estrofe1 = listOf("Abre a porteira, compadre", "que o gado quer passar", "a lua vem subindo a serra", "e o sino vai tocar")
    private val refrao = listOf("Ô porteira velha,", "range devagar,", "quem passa não volta", "pro mesmo lugar")
    private val estrofe2 = listOf("Cedo o galo canta no terreiro", "o café já vai coar", "a estrada de terra me chama", "eu não sei se vou voltar")
    private val acordes = listOf("G              C", "D7              G", "G            C", "D7           G")

    private fun bloco(titulo: String?, linhas: List<String>): String = buildString {
        if (titulo != null) append("[$titulo]\n")
        linhas.forEachIndexed { i, l -> append(acordes[i % acordes.size]).append('\n').append(l).append('\n') }
        append('\n')
    }

    private fun cifra(vararg partes: String): String = "Capotraste na 2ª casa\n\n[Intro] G  C  D7\n\n" + partes.joinToString("") + "[Solo] G  C  D7  G\n"

    /** LRC a partir de (segundos, texto), passando pela leitura de verdade. */
    private fun lrc(vararg l: Pair<Double, String>): List<TempoDeLinha> {
        val txt = l.joinToString("\n") { (s, t) ->
            val ms = (s * 1000).toLong()
            "[%02d:%02d.%02d]%s".format(ms / 60000, (ms / 1000) % 60, (ms % 1000) / 10, t)
        }
        return Lrc.paraTempos(Lrc.ler(txt))
    }

    /** Linhas cantadas em sequência a partir de [ini] segundos, uma a cada [passo]. */
    private fun cantar(ini: Double, passo: Double, linhas: List<String>): List<Pair<Double, String>> =
        linhas.mapIndexed { i, t -> (ini + i * passo) to t }

    private fun linhaDe(a: Alinhamento, texto: String, vez: Int = 0): Int =
        a.linhas.indices.filter { a.linhas[it].tipo == TipoLinha.LETRA && a.linhas[it].texto == texto }[vez]

    /** Parte das linhas esperadas cujo primeiro tempo ficou a até [folgaMs] do certo. */
    private fun acerto(a: Alinhamento, esperado: Map<Int, Long>, folgaMs: Long = 300): Float =
        esperado.count { (r, t) -> a.tempos[r] >= 0 && abs(a.tempos[r] - t) <= folgaMs }.toFloat() / esperado.size

    private fun relatar(nome: String, a: Alinhamento, ac: Float) =
        println("ALINHAMENTO $nome: taxa=${"%.2f".format(a.taxa)} acerto=${if (ac < 0) "-" else "%.2f".format(ac)} casadas=${a.casadas}/${a.cantadas} lrc=${a.casadasLrc}/${a.cantadasLrc}")

    @Test fun sequenciaIgual() {
        val texto = cifra(bloco("Primeira Parte", estrofe1), bloco("Refrão", refrao), bloco("Segunda Parte", estrofe2), bloco("Refrão", refrao))
        val l = lrc(*(cantar(12.0, 4.0, estrofe1) + cantar(30.0, 3.5, refrao) + cantar(48.0, 4.0, estrofe2) + cantar(66.0, 3.5, refrao)).toTypedArray())
        val a = Alinhador.alinhar(texto, l, 90_000)
        val esperado = HashMap<Int, Long>()
        estrofe1.forEachIndexed { i, t -> esperado[linhaDe(a, t)] = 12_000L + i * 4000 }
        refrao.forEachIndexed { i, t -> esperado[linhaDe(a, t, 0)] = 30_000L + i * 3500; esperado[linhaDe(a, t, 1)] = 66_000L + i * 3500 }
        estrofe2.forEachIndexed { i, t -> esperado[linhaDe(a, t)] = 48_000L + i * 4000 }
        val ac = acerto(a, esperado)
        relatar("sequencia", a, ac)
        assertEquals(1f, a.taxa, 0.001f)
        assertEquals(1f, ac, 0.001f)
        assertTrue(a.usar)
        // "Capotraste na 2ª casa" é aviso, não letra cantada
        assertEquals(16, a.cantadas)
        // a linha de acordes em cima da letra tem o tempo da letra
        val r = linhaDe(a, estrofe1[1])
        assertEquals(TipoLinha.ACORDES, a.linhas[r - 1].tipo)
        assertEquals(a.tempos[r], a.tempos[r - 1])
        // introdução antes da primeira linha cantada, solo depois da última
        val intro = a.linhas.indexOfFirst { it.tipo == TipoLinha.ACORDES && it.texto.startsWith("Intro") }
        assertTrue(a.tempos[intro] in 0 until 12_000)
        val solo = a.linhas.indexOfLast { it.tipo == TipoLinha.ACORDES }
        assertTrue(a.tempos[solo] > 66_000L + 3 * 3500 && a.tempos[solo] <= 90_000)
        // tempos sempre crescentes na linha do tempo
        assertEquals(a.marcas.map { it.tempoMs }.sorted(), a.marcas.map { it.tempoMs })
    }

    @Test fun refraoEscritoUmaVezECantadoDuas() {
        val texto = cifra(bloco("Primeira Parte", estrofe1), bloco("Refrão", refrao), bloco("Segunda Parte", estrofe2))
        val l = lrc(*(cantar(12.0, 4.0, estrofe1) + cantar(30.0, 3.5, refrao) + cantar(48.0, 4.0, estrofe2) + cantar(66.0, 3.5, refrao)).toTypedArray())
        val a = Alinhador.alinhar(texto, l, 90_000)
        val esperado = HashMap<Int, Long>()
        estrofe1.forEachIndexed { i, t -> esperado[linhaDe(a, t)] = 12_000L + i * 4000 }
        refrao.forEachIndexed { i, t -> esperado[linhaDe(a, t)] = 30_000L + i * 3500 }
        estrofe2.forEachIndexed { i, t -> esperado[linhaDe(a, t)] = 48_000L + i * 4000 }
        val ac = acerto(a, esperado)
        relatar("refrao-de-novo", a, ac)
        assertEquals(1f, a.taxa, 0.001f)
        assertEquals(1f, ac, 0.001f)
        assertEquals(1f, a.taxaLrc, 0.001f)
        // no segundo refrão a música volta para as linhas do refrão (mais acima na cifra)
        val r0 = linhaDe(a, refrao[0])
        val p = a.posicao(67_000)
        assertEquals(r0, p.linha)
        val antes = a.posicao(65_900)
        assertEquals(linhaDe(a, estrofe2[3]), antes.linha)
        assertEquals(r0, antes.proxima)
        assertFalse("volta ao refrão: não rolar suave", antes.continua)
        assertEquals(linhaDe(a, refrao[3]), a.posicao(77_000).linha)
    }

    @Test fun quebrasDiferentes() {
        // cifra quebra uma frase em duas linhas; o LRC quebra outra em duas
        val c1 = listOf("Eu esperava você começar a", "falar", "e a noite inteira passou", "Cedo o galo canta no terreiro", "o café já vai coar")
        val texto = cifra(bloco("Primeira Parte", c1))
        val l = lrc(
            10.0 to "Eu esperava você começar a falar",
            15.0 to "e a noite inteira passou",
            20.0 to "Cedo o galo canta",
            22.0 to "no terreiro",
            25.0 to "o café já vai coar",
            29.0 to "",
        )
        val a = Alinhador.alinhar(texto, l)
        val r0 = linhaDe(a, c1[0])
        val r1 = linhaDe(a, c1[1])
        val esperado = mapOf(r0 to 10_000L, linhaDe(a, c1[2]) to 15_000L, linhaDe(a, c1[3]) to 20_000L, linhaDe(a, c1[4]) to 25_000L)
        val ac = acerto(a, esperado)
        relatar("quebras", a, ac)
        assertEquals(1f, a.taxa, 0.001f)
        assertEquals(1f, ac, 0.001f)
        // "falar" vem depois de "Eu esperava...", dentro do tempo da frase (pelo tamanho do texto)
        assertTrue(a.tempos[r1] in 13_000L..15_000L)
    }

    @Test fun trechosAMaisEAMenos() {
        // A gravação canta "oh oh" e uma estrofe que a cifra não tem; a cifra tem uma estrofe que a gravação não canta.
        val soCifra = listOf("a chuva molha o telhado", "o rio enche devagar", "a vaca volta pro curral", "e a gente vai rezar")
        val soGravacao = listOf("Quem me dera um cavalo branco", "pra correr o sertão", "levar a moça da janela", "pro meio do salão")
        val texto = cifra(bloco("Primeira Parte", estrofe1), bloco("Segunda Parte", soCifra), bloco("Refrão", refrao), bloco("Terceira Parte", estrofe2))
        val l = lrc(
            *(
                listOf(8.0 to "(Oh, oh, oh)") + cantar(12.0, 4.0, estrofe1) + cantar(30.0, 4.0, soGravacao) +
                    cantar(48.0, 3.5, refrao) + listOf(62.0 to "Oh, oh") + cantar(66.0, 4.0, estrofe2)
                ).toTypedArray(),
        )
        val a = Alinhador.alinhar(texto, l)
        val esperado = HashMap<Int, Long>()
        estrofe1.forEachIndexed { i, t -> esperado[linhaDe(a, t)] = 12_000L + i * 4000 }
        refrao.forEachIndexed { i, t -> esperado[linhaDe(a, t)] = 48_000L + i * 3500 }
        estrofe2.forEachIndexed { i, t -> esperado[linhaDe(a, t)] = 66_000L + i * 4000 }
        val ac = acerto(a, esperado)
        relatar("a-mais-e-a-menos", a, ac)
        assertEquals(1f, ac, 0.001f)
        assertEquals(12f / 16f, a.taxa, 0.001f)
        assertTrue(a.usar)
        // a estrofe que só a cifra tem passa entre a primeira e o refrão, em ordem
        val ts = soCifra.map { a.tempos[linhaDe(a, it)] }
        assertEquals(ts.sorted(), ts)
        assertTrue(ts.first() > 12_000L + 3 * 4000 && ts.last() < 48_000)
    }

    @Test fun escritaDiferenteAindaCasa() {
        val texto = cifra(bloco("Primeira Parte", estrofe1), bloco("Refrão", refrao))
        val l = lrc(
            12.0 to "ABRE A PORTEIRA COMPADRE!",
            16.0 to "Que o gado quer passa",
            20.0 to "A lua vem subindo a serra...",
            24.0 to "E o sino vai tocá",
            30.0 to "O porteira velha",
            33.5 to "range devagar",
            37.0 to "quem passa nao volta",
            40.5 to "para o mesmo lugar",
        )
        val a = Alinhador.alinhar(texto, l)
        val esperado = HashMap<Int, Long>()
        estrofe1.forEachIndexed { i, t -> esperado[linhaDe(a, t)] = 12_000L + i * 4000 }
        refrao.forEachIndexed { i, t -> esperado[linhaDe(a, t)] = 30_000L + i * 3500 }
        val ac = acerto(a, esperado)
        relatar("escrita-diferente", a, ac)
        assertTrue("taxa ${a.taxa}", a.taxa >= 0.85f)
        assertTrue("acerto $ac", ac >= 0.85f)
    }

    @Test fun outraMusicaNaoUsa() {
        val texto = cifra(bloco("Primeira Parte", estrofe1), bloco("Refrão", refrao))
        val l = lrc(
            10.0 to "No alto do morro tem uma capela",
            14.0 to "onde a Maria acende a vela",
            18.0 to "o vento sopra forte lá fora",
            22.0 to "e ninguém sabe quando vai embora",
            26.0 to "Lá lá lá, menina bonita",
            30.0 to "dança comigo a noite infinita",
        )
        val a = Alinhador.alinhar(texto, l)
        relatar("outra-musica", a, -1f)
        assertTrue("taxa ${a.taxa}", a.taxa < Alinhador.MINIMO)
        assertFalse(a.usar)
    }

    @Test fun linhasQuebradasPelaTela() {
        // a tela estreita quebra as linhas; o alinhamento também funciona com as linhas quebradas
        val texto = cifra(bloco("Primeira Parte", estrofe2), bloco("Refrão", refrao))
        val l = lrc(*(cantar(10.0, 4.0, estrofe2) + cantar(28.0, 3.5, refrao)).toTypedArray())
        val quebradas = Cifra.montar(texto, 0, false, 16)
        val a = Alinhador.alinhar(quebradas, l)
        relatar("quebradas-16-colunas", a, -1f)
        assertTrue("taxa ${a.taxa}", a.taxa >= 0.9f)
        val t = a.marcas.map { it.tempoMs }
        assertEquals(t.sorted(), t)
        // a primeira metade de "Cedo o galo canta no terreiro" começa em 10 s
        val r = a.linhas.indexOfFirst { it.tipo == TipoLinha.LETRA && it.texto.startsWith("Cedo") }
        assertEquals(10_000L, a.tempos[r])
    }

    @Test fun cifraLongaERapida() {
        // 120 linhas cantadas inventadas (palavras diferentes em cada uma), 2 refrões a mais no LRC
        val palavras = listOf("sol", "rio", "mar", "flor", "luz", "pao", "cafe", "vento", "serra", "trem", "casa", "rede")
        val linhas = (0 until 120).map { k -> "linha ${palavras[k % 12]} ${palavras[(k / 12) % 12]} numero $k" }
        val texto = cifra(bloco("Primeira Parte", linhas))
        val cantadas = cantar(5.0, 2.5, linhas) + cantar(310.0, 2.5, linhas.take(8)) + cantar(335.0, 2.5, linhas.take(8))
        val l = lrc(*cantadas.toTypedArray())
        val ini = System.nanoTime()
        val a = Alinhador.alinhar(texto, l)
        val ms = (System.nanoTime() - ini) / 1_000_000
        val esperado = linhas.mapIndexed { i, t -> linhaDe(a, t) to 5_000L + i * 2500 }.toMap()
        val ac = acerto(a, esperado)
        relatar("longa-120-linhas ($ms ms)", a, ac)
        assertEquals(1f, a.taxa, 0.001f)
        assertEquals(1f, ac, 0.001f)
        assertTrue("demorou $ms ms", ms < 5_000)
    }

    @Test fun posicaoNoTempo() {
        val texto = cifra(bloco("Primeira Parte", estrofe1))
        val l = lrc(*cantar(12.0, 4.0, estrofe1).toTypedArray())
        val a = Alinhador.alinhar(texto, l)
        val r0 = linhaDe(a, estrofe1[0])
        val r1 = linhaDe(a, estrofe1[1])
        // antes de tudo: a introdução
        val p0 = a.posicao(0)
        assertTrue(p0.linha >= 0 && a.linhas[p0.linha].texto.startsWith("Intro"))
        // no meio da primeira linha
        val p = a.posicao(14_000)
        assertEquals(r0, p.linha)
        assertEquals(r1, p.proxima)
        assertEquals(0.5f, p.fracao, 0.01f)
        assertEquals(2_000L, p.faltaMs)
        assertTrue(p.continua)
        // com 0,5 s de folga a linha acende antes
        assertEquals(r1, a.posicao(15_600, adiantarMs = 500).linha)
        // depois do fim
        val fim = a.posicao(10_000_000)
        assertEquals(-1, fim.proxima)
        assertEquals(-1L, fim.faltaMs)
    }

    @Test fun semLetraComTempo() {
        val a = Alinhador.alinhar(cifra(bloco(null, estrofe1)), emptyList())
        assertFalse(a.usar)
        assertEquals(0f, a.taxa, 0f)
        assertEquals(-1, a.posicao(5000).linha)
        assertTrue(a.marcas.isEmpty())
        val b = Alinhador.alinhar("G  C  D\n\n[Solo] G C", lrc(1.0 to "uma linha qualquer"))
        assertFalse(b.usar)
    }

    @Test fun impressaoIgnoraMarcasEPontuacao() {
        assertEquals(listOf("o", "porteira", "velha"), Impressao.palavrasDe("Ô porteira velha! (2x)"))
        assertEquals(listOf("pra", "ce", "ta"), Impressao.palavrasDe("Para você está (bis)"))
        assertEquals(1f, Impressao.semelhanca(Impressao.de("Range devagar, (x2)"), Impressao.de("range  devagar")), 0.001f)
        assertTrue(Impressao.de("...").vazia)
        assertTrue(Alinhador.ehAviso("Capotraste na 2ª casa"))
        assertTrue(Alinhador.ehAviso("Intro: G C D"))
        assertFalse(Alinhador.ehAviso("Solo de mim mesmo eu sou"))
    }
}
