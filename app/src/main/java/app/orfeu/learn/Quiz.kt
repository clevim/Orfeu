package app.orfeu.learn

import app.orfeu.music.Acordes
import app.orfeu.music.Forma
import app.orfeu.music.Formas
import app.orfeu.tuner.Corda
import app.orfeu.tuner.INSTRUMENTOS
import kotlin.random.Random

/** Uma pergunta de múltipla escolha: [opcoes] (embaralhadas) e o índice da [certa] nelas. */
data class Pergunta<T>(val opcoes: List<T>, val certa: Int) {
    val resposta: T get() = opcoes[certa]
}

object Quiz {
    /** Acordes para conhecer, do mais usado para o menos, em cada instrumento. */
    fun acordes(instrumento: Int, afinacao: Int): List<String> = when (INSTRUMENTOS.getOrNull(instrumento)?.id) {
        "viola" -> {
            val t = Trocas.tomViola(afinacao)
            fun g(s: Int, tipo: String) = Acordes.NOTAS[(Acordes.indice(t) + s) % 12] + tipo
            listOf(t, g(5, ""), g(7, ""), g(7, "7"), g(9, "m"), g(2, "m"), g(0, "7"), g(4, "m"))
        }
        "cavaco" -> listOf("D", "G", "C", "A", "E", "Am", "Em", "Dm", "D7", "G7", "A7", "E7")
        // ukulele: os tons fáceis são Dó, Sol, Fá e Lá menor
        "ukulele" -> listOf("C", "Am", "F", "G", "G7", "C7", "A7", "Em", "Dm", "A", "D", "E7", "D7", "Bb")
        else -> listOf("C", "D", "E", "G", "A", "Am", "Em", "Dm", "D7", "G7", "A7", "E7", "B7", "F")
    }

    /** Casa mais alta que um desenho pode pedir para entrar na lista de quem começa (pestana lá no meio do braço fica de fora). */
    const val CASA_MAX_INICIANTE = 5

    /**
     * Os acordes para conhecer, já do mais fácil para o mais difícil (menos dedos primeiro, pestana por último),
     * só os que têm desenho perto da cabeça do braço. Empate: fica a ordem de [acordes] (o mais usado antes).
     */
    fun paraConhecer(instrumento: Int, afinacao: Int, notas: List<Int>): List<String> =
        acordes(instrumento, afinacao).mapNotNull { a -> desenho(a, instrumento, notas)?.let { a to it } }
            .filter { (_, f) -> (f.casas.maxOrNull() ?: 0) <= CASA_MAX_INICIANTE }
            .withIndex().sortedWith(compareBy<IndexedValue<Pair<String, Forma>>> { dificuldade(it.value.second).pontos }.thenBy { it.index })
            .map { it.value.first }

    /** O acorde que soa nas batidas: o tom mais comum de cada instrumento (Sol no violão, o das cordas soltas na viola, Ré no cavaco, Dó no ukulele). */
    fun tonica(instrumento: Int, afinacao: Int): String = when (INSTRUMENTOS.getOrNull(instrumento)?.id) {
        "viola" -> Trocas.tomViola(afinacao)
        "cavaco" -> "D"
        "ukulele" -> "C"
        else -> "G"
    }

    /**
     * Quão difícil é o desenho para quem começa: quantos dedos, se precisa de pestana (um dedo deitado em várias
     * cordas) e a casa mais alta. Pestana só quando não dá para fazer com um dedo por corda (mais de quatro cordas
     * presas) ou quando todas as cordas presas estão na mesma casa (o Lá do cavaquinho, o Fá da viola).
     */
    data class Dificuldade(val dedos: Int, val pestana: Boolean, val casaMax: Int) {
        val pontos: Int get() = dedos * 2 + (if (pestana) 5 else 0) + (if (casaMax >= 4) 1 else 0)
        val nivel: Int get() = when {
            pestana || dedos >= 4 -> 3
            dedos == 3 -> 2
            else -> 1
        }
        /** "Fácil · 2 dedos", "Médio · 3 dedos", "Difícil · com pestana", "Fácil · cordas soltas". */
        val texto: String get() = Levadas.nomeNivel(nivel) + " · " + when {
            pestana -> "com pestana"
            dedos == 0 -> "cordas soltas"
            dedos == 1 -> "1 dedo"
            else -> "$dedos dedos"
        }
    }

    fun dificuldade(forma: Forma): Dificuldade {
        val presas = forma.casas.filter { it > 0 }
        val casaMax = presas.maxOrNull() ?: 0
        if (presas.isEmpty()) return Dificuldade(0, false, 0)
        val mesmaCasa = presas.size >= 3 && presas.toSet().size == 1
        val (comPestana, pode) = app.orfeu.music.Formas.dedos(forma.casas)
        val pestana = mesmaCasa || (presas.size > 4 && pode)
        val dedos = when {
            mesmaCasa -> 1
            pestana -> comPestana
            else -> presas.size
        }
        return Dificuldade(dedos, pestana, casaMax)
    }

    /**
     * Sorteia "qual destes é o X?": [n] opções de [pool], com desenhos diferentes entre si (dois nomes com o mesmo
     * desenho confundiriam), e a resposta nunca igual à [anterior] (a mesma pergunta duas vezes seguidas cansa).
     * [desenho] devolve o desenho de um acorde (null = sem desenho: fica de fora).
     */
    fun sortear(pool: List<String>, anterior: String?, rnd: Random, n: Int = 3, desenho: (String) -> Forma?): Pergunta<String>? {
        val comDesenho = pool.distinct().filter { desenho(it) != null }
        if (comDesenho.size < 2) return null
        val candidatas = comDesenho.filter { it != anterior }.ifEmpty { comDesenho }
        val certo = candidatas[rnd.nextInt(candidatas.size)]
        val formaCerta = desenho(certo)?.casas
        val vistas = mutableSetOf(formaCerta)
        val outras = mutableListOf<String>()
        for (a in comDesenho.shuffled(rnd)) {
            if (outras.size >= n - 1) break
            if (a == certo) continue
            val casas = desenho(a)?.casas
            if (casas in vistas) continue
            vistas += casas
            outras += a
        }
        val opcoes = (outras + certo).shuffled(rnd)
        return Pergunta(opcoes, opcoes.indexOf(certo))
    }

    /** Desenho de [acorde] no instrumento [instrumento] com as cordas [notas] (o mesmo da cifra). */
    fun desenho(acorde: String, instrumento: Int, notas: List<Int>): Forma? =
        Formas.forma(acorde, INSTRUMENTOS.getOrNull(instrumento)?.id ?: "violao", notas)

    /** Notas (MIDI) que soam num desenho: cada corda tocada mais a casa; da mais grave para a mais aguda. */
    fun notasDoDesenho(forma: Forma, cordas: List<Int>): List<Int> =
        forma.casas.take(cordas.size).mapIndexedNotNull { i, casa -> if (casa < 0) null else cordas[i] + casa }

    /**
     * Nome falado do acorde: "Sol maior", "Mi menor", "Ré com sétima", "Dó sustenido menor", "Si bemol maior".
     * Sem nome conhecido, o próprio texto.
     */
    fun nomeFalado(acorde: String): String {
        val a = Acordes.analisar(acorde) ?: return acorde
        val m = Regex("^([A-G])([#b]?)").find(acorde.trim()) ?: return acorde
        val nomes = mapOf("C" to "Dó", "D" to "Ré", "E" to "Mi", "F" to "Fá", "G" to "Sol", "A" to "Lá", "B" to "Si")
        val acid = when (m.groupValues[2]) { "#" -> " sustenido"; "b" -> " bemol"; else -> "" }
        val raiz = (nomes[m.groupValues[1]] ?: return acorde) + acid
        val tipo = a.tipo
        return when {
            tipo == "" -> "$raiz maior"
            tipo == "m" -> "$raiz menor"
            tipo == "7" -> "$raiz com sétima"
            tipo == "m7" -> "$raiz menor com sétima"
            tipo == "7M" -> "$raiz com sétima maior"
            else -> "$raiz $tipo"
        }
    }

    /** Nome curto para listas: "Sol", "Mi menor", "Ré com sétima" (sem o "maior"). */
    fun nomeCurto(acorde: String): String = nomeFalado(acorde).removeSuffix(" maior")

    /** "Sol, Dó e Ré com sétima" (sem repetir). */
    fun listaFalada(acordes: List<String>): String {
        val n = acordes.distinct().map { nomeCurto(it) }
        return if (n.size <= 1) n.joinToString() else n.dropLast(1).joinToString(", ") + " e " + n.last()
    }

    /** "Qual corda?": sorteia uma corda (índice) diferente da [anterior]. */
    fun sortearCorda(n: Int, anterior: Int, rnd: Random): Int {
        if (n <= 1) return 0
        var i: Int
        do { i = rnd.nextInt(n) } while (i == anterior)
        return i
    }

    /** A pessoa acertou a corda? Cordas (ou pares) que soam igual contam como certas. */
    fun mesmaCorda(escolha: Int, certa: Int, cordas: List<Corda>): Boolean {
        val a = cordas.getOrNull(escolha) ?: return false
        val b = cordas.getOrNull(certa) ?: return false
        return escolha == certa || a.alvos.toSet() == b.alvos.toSet()
    }

    /** Distância (em semitons) das duas notas em cada nível do "subiu ou desceu": longe é fácil, perto é difícil. */
    fun saltos(nivel: Int): IntRange = when (nivel.coerceIn(0, NIVEIS_OUVIDO - 1)) {
        0 -> 5..9
        1 -> 2..7
        else -> 1..3
    }

    const val NIVEIS_OUVIDO = 3

    /** Acertos seguidos para passar ao nível seguinte do ouvido. */
    const val SEGUIDOS_PARA_SUBIR = 5

    /** "Notas longe", "Notas mais perto", "Notas bem perto". */
    fun nomeNivelOuvido(nivel: Int): String = when (nivel.coerceIn(0, NIVEIS_OUVIDO - 1)) {
        0 -> "notas longe uma da outra"
        1 -> "notas mais perto"
        else -> "notas bem perto"
    }

    /**
     * "Subiu ou desceu?": duas notas diferentes perto da faixa do instrumento ([grave]..[agudo] em MIDI),
     * à distância do [nivel] (no nível 1, de 2 a 7 semitons). Devolve (primeira, segunda).
     */
    fun sortearSubida(grave: Int, agudo: Int, rnd: Random, nivel: Int = 1): Pair<Int, Int> {
        val faixa = saltos(nivel)
        val lo = minOf(grave, agudo)
        val hi = maxOf(grave, agudo).coerceAtLeast(lo + faixa.last + 1)
        val salto = faixa.first + rnd.nextInt(faixa.last - faixa.first + 1)
        val sobe = rnd.nextBoolean()
        val primeira = lo + rnd.nextInt((hi - lo - salto).coerceAtLeast(1))
        val segunda = primeira + salto
        return if (sobe) primeira to segunda else segunda to primeira
    }
}
