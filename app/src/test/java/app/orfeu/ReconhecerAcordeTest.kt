package app.orfeu

import app.orfeu.learn.Escutado
import app.orfeu.learn.FrasesDoAcorde
import app.orfeu.learn.OuvidoDeAcorde
import app.orfeu.learn.Quiz
import app.orfeu.learn.Reconhecer
import app.orfeu.learn.Resultado
import app.orfeu.music.Forma
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.INSTRUMENTOS_VISIVEIS
import app.orfeu.tuner.frequencia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * "Toque o acorde que eu pedir": o reconhecedor com acordes sintetizados como no celular. Cada corda do desenho é
 * uma corda pinçada (Karplus-Strong com atraso fracionário, para a afinação não depender do arredondamento),
 * rasqueada da grave para a aguda com 8–30 ms entre as cordas, cada corda desafinada até ±10 cents, força
 * diferente em cada corda; na viola, as duas cordas de cada par. Depois: ronco de 50/60 Hz com harmônicos, chiado,
 * corte de grave de microfone de celular (passa-alta de 2ª ordem entre 120 e 250 Hz) e nível de -40 a -10 dBFS.
 * Os números vão para build/reconhecer-relatorio.txt (e para a saída do teste).
 */
class ReconhecerAcordeTest {

    // ---------------- Síntese ----------------

    /**
     * Corda pinçada (Karplus-Strong estendido, Jaffe e Smith): ruído filtrado como excitação, filtro de "ponto do
     * toque" (o pente que tira os harmônicos múltiplos de 1/β), e no laço a média de duas amostras mais um
     * passa-baixa de um polo ([abafar]) que apaga os harmônicos altos antes dos graves, como numa corda de verdade.
     * O atraso do laço desconta o atraso dos dois filtros na frequência da nota e o resto vai num passa-tudo
     * fracionário: a nota sai afinada.
     */
    private fun cordaKs(freq: Double, segundos: Double, taxa: Int, rnd: Random, forca: Double, brilho: Double, abafar: Double = 0.3): FloatArray {
        val n = (taxa * segundos).toInt()
        val w = 2 * PI * freq / taxa
        // atraso de fase do passa-baixa de um polo em w: -arg((1-ρ)/(1-ρe^{-jw}))/w
        val atrasoPb = kotlin.math.atan2(abafar * sin(w), 1 - abafar * cos(w)) / w
        val p = taxa / freq - 0.5 - atrasoPb
        var l = floor(p).toInt()
        var d = p - l
        if (d < 0.1) { l -= 1; d += 1.0 }
        val cAp = (1 - d) / (1 + d)
        // sustentação: cordas graves ~4 s, agudas ~1,5 s (queda de 60 dB), descontando a perda do passa-baixa
        val t60 = (4.5 - (freq - 80) / 250).coerceIn(1.3, 4.5)
        val perdaPb = (1 - abafar) / sqrt((1 - abafar * cos(w)).pow(2) + (abafar * sin(w)).pow(2)) * cos(w / 2)
        val g = (10.0.pow(-3.0 / (t60 * freq)) / perdaPb).coerceAtMost(0.9999)
        val y = DoubleArray(n)
        // excitação: ruído com passa-baixa e o pente do ponto do toque (entre 1/8 e 1/4 da corda)
        val exc = DoubleArray(l + 1)
        var ant = 0.0
        for (k in 0..l) {
            val r = (rnd.nextDouble() * 2 - 1) * forca
            ant = ant * (1 - brilho) + r * brilho
            exc[k] = ant
        }
        val beta = rnd.nextDouble(0.12, 0.25)
        val desl = (beta * l).toInt().coerceAtLeast(1)
        for (k in 0..minOf(l, n - 1)) y[k] = exc[k] - (if (k >= desl) exc[k - desl] else 0.0)
        var uAnt = 0.0
        var vAnt = 0.0
        var pb = 0.0
        for (k in l + 1 until n) {
            val u0 = g * 0.5 * (y[k - l] + y[k - l - 1])
            pb = (1 - abafar) * u0 + abafar * pb
            val v = cAp * pb + uAnt - cAp * vAnt
            uAnt = pb; vAnt = v
            y[k] = v
        }
        return FloatArray(n) { y[it].toFloat() }
    }

    private class Cond(
        val taxa: Int = 48000,
        val centsMax: Double = 10.0,
        val ronco: Double = 0.03,
        val redeHz: Double = 60.0,
        val chiado: Double = 0.004,
        val corte: Double = 180.0,
        val picoDb: Double = -20.0,
        val antes: Double = 1.4,
        /** Quanto o laço da corda apaga os agudos (0,2 corda nova e brilhante; 0,45 corda velha, som abafado). */
        val abafar: Double = 0.3,
    )

    private fun condAleatoria(rnd: Random, taxa: Int = 48000) = Cond(
        taxa = taxa,
        ronco = 10.0.pow(rnd.nextDouble(-40.0, -15.0) / 20),
        redeHz = if (rnd.nextBoolean()) 60.0 else 50.0,
        chiado = 10.0.pow(rnd.nextDouble(-45.0, -30.0) / 20),
        corte = rnd.nextDouble(120.0, 250.0),
        picoDb = rnd.nextDouble(-40.0, -10.0),
        antes = if (rnd.nextInt(5) == 0) 0.3 else 1.4,
        abafar = rnd.nextDouble(0.2, 0.45),
    )

    /** O som do toque: [cordas] é a lista de notas de cada corda (cada uma com 1 ou 2 notas: o par da viola). */
    private fun tocar(cordas: List<List<Int>>, rnd: Random, c: Cond, depois: Double = 2.2): FloatArray {
        val taxa = c.taxa
        val total = ((c.antes + depois) * taxa).toInt()
        val som = DoubleArray(total)
        val passo = rnd.nextDouble(0.008, 0.03)
        cordas.forEachIndexed { i, notas ->
            val forca = rnd.nextDouble(0.6, 1.0)
            val brilho = rnd.nextDouble(0.35, 0.75)
            notas.forEachIndexed { k, m ->
                val cents = rnd.nextDouble(-c.centsMax, c.centsMax)
                val f = frequencia(m) * 2.0.pow(cents / 1200)
                val s = cordaKs(f, depois, taxa, rnd, forca * (if (k == 0) 1.0 else 0.8), brilho, c.abafar + rnd.nextDouble(-0.05, 0.05))
                val ini = ((c.antes + i * passo + k * 0.002) * taxa).toInt()
                for (j in s.indices) if (ini + j < total) som[ini + j] += s[j]
            }
        }
        var pico = 0.0
        for (v in som) pico = maxOf(pico, kotlin.math.abs(v))
        if (pico > 0) for (j in som.indices) som[j] /= pico
        val fase = rnd.nextDouble(0.0, 6.28)
        for (j in som.indices) {
            val t = j.toDouble() / taxa
            som[j] += c.ronco * (sin(2 * PI * c.redeHz * t + fase) + 0.5 * sin(4 * PI * c.redeHz * t + 1) + 0.3 * sin(6 * PI * c.redeHz * t + 2))
            som[j] += c.chiado * (rnd.nextDouble() * 2 - 1) * 1.7
        }
        passaAlta(som, c.corte, taxa)
        val ganho = 10.0.pow(c.picoDb / 20)
        return FloatArray(total) { (som[it] * ganho).toFloat() }
    }

    private fun passaAlta(x: DoubleArray, fc: Double, taxa: Int) {
        val w = 2 * PI * fc / taxa
        val al = sin(w) / (2 * 0.7071)
        val cw = cos(w)
        val a0 = 1 + al
        val b0 = (1 + cw) / 2 / a0; val b1 = -(1 + cw) / a0; val b2 = b0
        val a1 = -2 * cw / a0; val a2 = (1 - al) / a0
        var x1 = 0.0; var x2 = 0.0; var y1 = 0.0; var y2 = 0.0
        for (i in x.indices) {
            val v = b0 * x[i] + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x[i]; y2 = y1; y1 = v; x[i] = v
        }
    }

    /** Passa o som pelo [OuvidoDeAcorde] em blocos de 1024 (como o microfone) e devolve o primeiro toque. */
    private fun escutar(som: FloatArray, taxa: Int, surdo: (Int) -> Boolean = { false }): Escutado? {
        val o = OuvidoDeAcorde(taxa)
        val bloco = FloatArray(1024)
        var i = 0
        while (i + 1024 <= som.size) {
            System.arraycopy(som, i, bloco, 0, 1024)
            if (surdo(i)) o.esvaziar() else o.ouvir(bloco)?.let { return it }
            i += 1024
        }
        return null
    }

    // ---------------- Instrumentos e desenhos ----------------

    private class Caso(val inst: Int, val af: Int, val nome: String, val notas: List<Int>) {
        val rotulo: String get() = INSTRUMENTOS[inst].id + "/" + af
    }

    /** As cordas do desenho, cada uma com as notas dela (o par da viola soa as duas). */
    private fun cordasDoDesenho(inst: Int, af: Int, forma: Forma, mudar: Map<Int, Int> = emptyMap(), abafar: Int = -1): List<List<Int>> {
        val cordas = INSTRUMENTOS[inst].afinacoes[af].cordas
        return forma.casas.mapIndexedNotNull { i, casa ->
            if (casa < 0 || i == abafar) null else cordas[i].alvos.map { it + casa + (mudar[i] ?: 0) }
        }
    }

    /** Julga como a tela: com as notas do desenho do acorde pedido na afinação. */
    private fun julga(e: Escutado, inst: Int, af: Int, alvo: String) =
        Reconhecer.julgar(e, alvo, Quiz.desenho(alvo, inst, notasDe(inst, af))?.let { Reconhecer.notasDoDesenho(it, INSTRUMENTOS[inst].afinacoes[af].cordas) })

    private fun afinacoes(): List<Pair<Int, Int>> = INSTRUMENTOS_VISIVEIS.flatMap { i -> INSTRUMENTOS[i].afinacoes.indices.map { i to it } }

    private fun notasDe(inst: Int, af: Int) = INSTRUMENTOS[inst].afinacoes[af].cordas.map { it.midi }

    private val relatorio = StringBuilder()
    private fun anotar(s: String) { relatorio.appendLine(s); println(s) }

    private fun gravar() {
        try { File("build").mkdirs(); File("build/reconhecer-relatorio.txt").appendText(relatorio.toString() + "\n") } catch (_: Exception) { }
    }

    private fun pct(a: Int, b: Int) = if (b == 0) "—" else "%.1f%% (%d de %d)".format(100.0 * a / b, a, b)

    // ---------------- Testes ----------------

    /** Acorde certo aprovado; acorde errado (os outros da lista do exercício) não aprovado. Em todos os instrumentos. */
    @Test fun acertaOCertoERecusaOErrado() {
        val rnd = Random(2026)
        var certos = 0; var totalCertos = 0
        var falsos = 0; var totalFalsos = 0
        val porInst = LinkedHashMap<String, IntArray>() // [certos, total, falsos, totalFalsos]
        val exemplosFalsos = ArrayList<String>()
        val reps = 6
        for ((inst, af) in afinacoes()) {
            val notas = notasDe(inst, af)
            val lista = Quiz.paraConhecer(inst, af, notas)
            val escutados = ArrayList<Pair<String, Escutado?>>()
            for (rep in 0 until reps) for (a in lista) {
                val forma = Quiz.desenho(a, inst, notas) ?: continue
                val c = condAleatoria(rnd, if (rep % 2 == 0) 48000 else 44100)
                escutados += a to escutar(tocar(cordasDoDesenho(inst, af, forma), rnd, c), c.taxa)
            }
            val k = "${INSTRUMENTOS[inst].nome} · ${INSTRUMENTOS[inst].afinacoes[af].nome}"
            val cont = porInst.getOrPut(k) { IntArray(4) }
            for ((tocado, e) in escutados) {
                for (alvo in lista) {
                    val mesmo = Reconhecer.classes(alvo) == Reconhecer.classes(tocado)
                    val ok = e != null && julga(e, inst, af, alvo).resultado == Resultado.CERTO
                    if (mesmo) { totalCertos++; cont[1]++; if (ok) { certos++; cont[0]++ } } else {
                        totalFalsos++; cont[3]++
                        if (ok) { falsos++; cont[2]++; if (exemplosFalsos.size < 12) exemplosFalsos += "$k: tocou $tocado, aprovou $alvo" }
                    }
                }
            }
        }
        anotar("== Acorde certo e acordes errados (${reps} toques de cada acorde por afinação, condições sorteadas) ==")
        anotar("Certo aprovado: ${pct(certos, totalCertos)}")
        anotar("Errado aprovado: ${pct(falsos, totalFalsos)}")
        for ((k, v) in porInst) anotar("  $k: certo ${pct(v[0], v[1])} · errado ${pct(v[2], v[3])}")
        exemplosFalsos.forEach { anotar("  falso: $it") }
        gravar()
        assertTrue("certos aprovados ${pct(certos, totalCertos)}", certos >= totalCertos * 0.95)
        assertTrue("errados aprovados ${pct(falsos, totalFalsos)}", falsos <= totalFalsos * 0.03)
    }

    /** Os casos difíceis: maior × menor do mesmo nome, vizinhos que dividem duas notas, com sétima × sem. */
    @Test fun casosDificeis() {
        val rnd = Random(77)
        val pares = mapOf(
            0 to listOf("D" to "Dm", "E" to "Em", "A" to "Am", "C" to "Am", "G" to "Em", "F" to "Dm", "G" to "G7", "D" to "D7", "A" to "A7", "E" to "E7", "C" to "Em"),
            3 to listOf("C" to "Cm", "A" to "Am", "D" to "Dm", "C" to "Am", "G" to "Em", "F" to "Dm", "G" to "G7", "C" to "C7", "A" to "A7"),
            1 to listOf("E" to "Em", "A" to "Am", "B" to "B7", "E" to "C#m", "A" to "F#m"),
        )
        var falsos = 0; var total = 0; var certos = 0; var totalCertos = 0
        anotar("== Casos difíceis (tocou um, pediu o outro; 6 toques de cada lado) ==")
        for ((inst, lista) in pares) {
            val af = 0
            val notas = notasDe(inst, af)
            for ((a, b) in lista) {
                var f = 0; var n = 0; var ok = 0; var nOk = 0
                for ((tocado, pedido) in listOf(a to b, b to a)) {
                    val forma = Quiz.desenho(tocado, inst, notas) ?: continue
                    repeat(6) {
                        val c = condAleatoria(rnd)
                        val e = escutar(tocar(cordasDoDesenho(inst, af, forma), rnd, c), c.taxa)
                        n++
                        if (e != null && julga(e, inst, af, pedido).resultado == Resultado.CERTO) f++
                        nOk++
                        if (e != null && julga(e, inst, af, tocado).resultado == Resultado.CERTO) ok++
                    }
                }
                falsos += f; total += n; certos += ok; totalCertos += nOk
                anotar("  ${INSTRUMENTOS[inst].nome}: $a × $b → errado aprovado ${pct(f, n)}, certo aprovado ${pct(ok, nOk)}")
            }
        }
        anotar("Casos difíceis: errado aprovado ${pct(falsos, total)}, certo aprovado ${pct(certos, totalCertos)}")
        gravar()
        assertTrue("casos difíceis: errado aprovado ${pct(falsos, total)}", falsos <= total * 0.05)
    }

    /** Uma corda na casa errada (meio tom acima ou abaixo, virando nota fora do acorde) não aprova; a frase aponta a corda. */
    @Test fun cordaErradaNaoAprova() {
        val rnd = Random(31)
        var aprovados = 0; var total = 0; var apontou = 0; var comFrase = 0
        for ((inst, af) in afinacoes()) {
            val notas = notasDe(inst, af)
            val lista = Quiz.paraConhecer(inst, af, notas).take(8)
            for (a in lista) {
                val forma = Quiz.desenho(a, inst, notas) ?: continue
                val pcs = Reconhecer.classes(a)!!
                val tocadas = forma.casas.withIndex().filter { it.value >= 0 }.map { it.index }
                repeat(2) {
                    val i = tocadas[rnd.nextInt(tocadas.size)]
                    val d = if (forma.casas[i] == 0 || rnd.nextBoolean()) 1 else -1
                    val nova = Math.floorMod(notas[i] + forma.casas[i] + d, 12)
                    if (nova in pcs) return@repeat
                    val c = condAleatoria(rnd)
                    val e = escutar(tocar(cordasDoDesenho(inst, af, forma, mudar = mapOf(i to d)), rnd, c), c.taxa)
                    total++
                    val j = e?.let { julga(it, inst, af, a) }
                    if (j?.resultado == Resultado.CERTO) aprovados++
                    if (j?.resultado == Resultado.QUASE) {
                        comFrase++
                        val cd = j.faltam.firstOrNull()?.let { FrasesDoAcorde.cordaPara(it, forma, notas, false) }
                            ?: j.sobram.firstOrNull()?.let { FrasesDoAcorde.cordaPara(it, forma, notas, true) }
                        if (cd == i) apontou++
                    }
                }
            }
        }
        anotar("== Uma corda na casa errada ==")
        anotar("Aprovado (não devia): ${pct(aprovados, total)}; \"Quase\" com dica: ${pct(comFrase, total)}; a dica apontou a corda certa: ${pct(apontou, comFrase)}")
        gravar()
        // difícil (uma corda em seis): documentado no relatório; o teto pega uma piora grande
        assertTrue("corda errada aprovada ${pct(aprovados, total)}", aprovados <= total * 0.20)
    }

    /** Uma corda abafada: se ela era a única com uma nota do acorde, não aprova; se a nota continua em outra corda, pode aprovar. */
    @Test fun cordaAbafada() {
        val rnd = Random(55)
        var sumiuAprovado = 0; var sumiu = 0; var ficouAprovado = 0; var ficou = 0
        for ((inst, af) in afinacoes()) {
            val notas = notasDe(inst, af)
            for (a in Quiz.paraConhecer(inst, af, notas).take(8)) {
                val forma = Quiz.desenho(a, inst, notas) ?: continue
                val pcs = Reconhecer.classes(a)!!
                val tocadas = forma.casas.withIndex().filter { it.value >= 0 }.map { it.index }
                for (i in tocadas) {
                    val resto = tocadas.filter { it != i }.map { Math.floorMod(notas[it] + forma.casas[it], 12) }.toSet()
                    val c = condAleatoria(rnd)
                    val e = escutar(tocar(cordasDoDesenho(inst, af, forma, abafar = i), rnd, c), c.taxa)
                    val ok = e != null && julga(e, inst, af, a).resultado == Resultado.CERTO
                    if (resto.containsAll(pcs)) { ficou++; if (ok) ficouAprovado++ } else { sumiu++; if (ok) sumiuAprovado++ }
                }
            }
        }
        anotar("== Uma corda abafada ==")
        anotar("Faltou uma nota do acorde, aprovado (não devia): ${pct(sumiuAprovado, sumiu)}")
        anotar("A nota continuou em outra corda, aprovado: ${pct(ficouAprovado, ficou)}")
        gravar()
        assertTrue("nota faltando aprovada ${pct(sumiuAprovado, sumiu)}", sumiuAprovado <= sumiu * 0.25)
    }

    /** Silêncio, chiado, ronco, batida na mesa e palmas não aprovam nada. */
    @Test fun semAcordeNaoAprova() {
        val rnd = Random(9)
        val taxa = 48000
        var aprovados = 0; var julgados = 0; var total = 0
        val alvos = listOf("C", "G", "D", "Am", "Em", "E", "A", "F")
        repeat(40) { k ->
            val n = taxa * 4
            val som = FloatArray(n)
            val chiado = 10.0.pow(rnd.nextDouble(-60.0, -25.0) / 20)
            for (i in 0 until n) {
                val t = i.toDouble() / taxa
                som[i] = (chiado * (rnd.nextDouble() * 2 - 1) + 0.01 * sin(2 * PI * 60 * t) + 0.004 * sin(2 * PI * 120 * t)).toFloat()
            }
            // batidas: ruído curto e forte (mesa, palma, porta) em 1,5 s e 2,8 s
            if (k % 2 == 1) for (ini in listOf(taxa * 3 / 2, taxa * 14 / 5)) {
                var ant = 0.0
                for (i in 0 until taxa / 12) {
                    ant = ant * 0.6 + (rnd.nextDouble() * 2 - 1) * 0.4
                    som[ini + i] += (ant * 0.3 * kotlin.math.exp(-i / (taxa * 0.015))).toFloat()
                }
            }
            val e = escutar(som, taxa)
            for (a in alvos) {
                total++
                if (e != null) {
                    val j = julga(e, 0, 0, a)
                    if (j.resultado != Resultado.NAO_OUVI) julgados++
                    if (j.resultado == Resultado.CERTO) aprovados++
                }
            }
        }
        anotar("== Sem acorde (silêncio, chiado, ronco, batidas) ==")
        anotar("Aprovado: ${pct(aprovados, total)}; julgado (em vez de \"não ouvi\"): ${pct(julgados, total)}")
        gravar()
        assertEquals(0, aprovados)
    }

    /** Um toque fraco demais (no fundo do ruído) vira "não ouvi direito", nunca "certo" nem "errado". */
    @Test fun somFracoPedeParaTocarDeNovo() {
        val rnd = Random(4)
        val forma = Quiz.desenho("C", 0, notasDe(0, 0))!!
        val c = Cond(picoDb = -58.0, chiado = 0.5, ronco = 0.2)
        val e = escutar(tocar(cordasDoDesenho(0, 0, forma), rnd, c), c.taxa)
        if (e != null) assertEquals(Resultado.NAO_OUVI, julga(e, 0, 0, "C").resultado)
    }

    /** O som do próprio app (o "Ouvir como soa" e a voz) não conta: com a escuta em pausa, nada é julgado. */
    @Test fun somDoAppNaoConta() {
        val rnd = Random(12)
        val forma = Quiz.desenho("G", 0, notasDe(0, 0))!!
        val c = Cond()
        val som = tocar(cordasDoDesenho(0, 0, forma), rnd, c)
        // em pausa do toque em diante (como quando o app toca): nada
        val ini = (c.antes * c.taxa).toInt() - 4096
        assertNull(escutar(som, c.taxa) { it >= ini })
        // e depois da pausa, o fim do som (caindo) também não vira toque
        val fim = ini + c.taxa
        val e = escutar(som, c.taxa) { it in ini until fim }
        assertNull("o resto do som do app virou toque", e)
        // sem pausa, o mesmo som é ouvido e aprovado
        val e2 = escutar(som, c.taxa)
        assertTrue(e2 != null && julga(e2, 0, 0, "G").resultado == Resultado.CERTO)
    }

    /** A dica nomeia a corda e a nota: pediu Ré e tocou Ré menor no violão, a 1ª corda (Fá♯). */
    @Test fun dicaDaCordaNoReMenor() {
        val notas = notasDe(0, 0)
        val dm = Quiz.desenho("Dm", 0, notas)!!
        val d = Quiz.desenho("D", 0, notas)!!
        var comDica = 0
        val rnd = Random(3)
        repeat(6) {
            val c = condAleatoria(rnd).let { Cond(picoDb = -20.0, corte = it.corte, ronco = it.ronco, chiado = it.chiado) }
            val e = escutar(tocar(cordasDoDesenho(0, 0, dm), rnd, c), c.taxa)!!
            val j = julga(e, 0, 0, "D")
            assertNotEquals(Resultado.CERTO, j.resultado)
            if (j.resultado == Resultado.QUASE) {
                val (tela, voz) = FrasesDoAcorde.frase(j, "D", d, notas) { i -> "${INSTRUMENTOS[0].afinacoes[0].cordas[i].numero} corda" to "corda" }
                if (tela.contains("1ª corda") && tela.contains("Fá♯")) comDica++
                assertTrue(tela, tela.startsWith("Quase: "))
                assertTrue(voz, voz.startsWith("Quase. "))
                if (j.parece != null) assertEquals("Dm", j.parece)
            }
        }
        anotar("== Dica: pediu Ré, tocou Ré menor ==")
        anotar("Dica com a 1ª corda e o Fá♯: $comDica de 6")
        gravar()
        assertTrue("dica da 1ª corda em $comDica de 6", comDica >= 4)
    }

    /** Frases: nada com "#" (a voz lê "cerquilha"), e o "certo" fala o nome do acorde. */
    @Test fun frases() {
        val notas = notasDe(0, 0)
        val d = Quiz.desenho("D", 0, notas)
        val j = app.orfeu.learn.Julgamento(Resultado.QUASE, parece = "Dm", faltam = listOf(6))
        val (t, v) = FrasesDoAcorde.frase(j, "D", d, notas) { "1ª corda" to "primeira corda" }
        assertEquals("Quase: parece Ré menor. Confira a 1ª corda (a nota Fá♯).", t)
        assertEquals("Quase. Parece Ré menor. Confira a primeira corda, a nota Fá sustenido.", v)
        assertTrue(!v.contains('#') && !v.contains('♯'))
        val (t2, _) = FrasesDoAcorde.frase(app.orfeu.learn.Julgamento(Resultado.CERTO), "G7", null, notas) { "" to "" }
        assertEquals("Certo! Isso é Sol com sétima.", t2)
    }
}
