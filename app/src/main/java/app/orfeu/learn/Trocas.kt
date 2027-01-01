package app.orfeu.learn

import app.orfeu.music.Acordes
import app.orfeu.tuner.INSTRUMENTOS

/** Dois acordes para treinar a troca ("Sol e Dó"). */
data class Par(val a: String, val b: String) {
    val nome: String get() = "$a e $b"
    val chave: String get() = "$a-$b"
}

/**
 * "Um minuto de trocas": a pessoa troca entre dois acordes o mais que puder em 60 segundos e conta cada troca.
 * Treino conhecido entre professores de violão; aqui só a ideia, com os pares de cada instrumento.
 */
object Trocas {
    const val DURACAO_S = 60
    /** Quantos resultados de cada par ficam guardados para mostrar o progresso. */
    const val HISTORICO = 7

    /**
     * Meta para passar ao próximo par: 30 trocas num minuto (uma a cada dois segundos). É a meta que os
     * professores costumam dar para quem começa; quem passa de 60 já troca no tempo de quase toda música.
     */
    const val META = 30
    const val META_BOA = 60

    /** Índice do primeiro par que ainda não chegou à [META] (todos chegaram: o último). */
    fun parParaTreinar(pares: List<Par>, melhor: (Par) -> Int): Int =
        pares.indexOfFirst { melhor(it) < META }.takeIf { it >= 0 } ?: (pares.size - 1).coerceAtLeast(0)

    /** A frase da meta embaixo do recorde. */
    fun frase(melhor: Int): String = when {
        melhor <= 0 -> "Meta: $META trocas em um minuto (uma a cada dois segundos)."
        melhor < META -> "Faltam ${META - melhor} para a meta de $META. Tente passar do seu melhor."
        melhor < META_BOA -> "Meta de $META alcançada! Já pode treinar o próximo par."
        else -> "Mais de $META_BOA: troca no tempo de quase toda música."
    }

    /** Tom de cada afinação da viola: o acorde que as cordas soltas já fazem (Cebolão em Mi, em Ré, Rio Abaixo). */
    private val TOM_VIOLA = listOf("E", "D", "G")

    /** Graus do tom, em semitons acima da tônica, e o tipo do acorde: I, IV, V7, vi, ii. */
    private fun grau(tom: String, semitons: Int, tipo: String): String =
        Acordes.NOTAS[(Acordes.indice(tom) + semitons) % 12] + tipo

    /** Tom das cordas soltas da viola na afinação [afinacao]. */
    fun tomViola(afinacao: Int): String = TOM_VIOLA[afinacao.coerceIn(0, TOM_VIOLA.size - 1)]

    /** Pares para treinar, do mais fácil para o mais difícil. */
    fun pares(instrumento: Int, afinacao: Int): List<Par> = when (INSTRUMENTOS.getOrNull(instrumento)?.id) {
        "viola" -> {
            val t = tomViola(afinacao)
            listOf(
                Par(t, grau(t, 7, "7")), Par(t, grau(t, 5, "")), Par(grau(t, 5, ""), grau(t, 7, "7")),
                Par(t, grau(t, 9, "m")), Par(grau(t, 2, "m"), grau(t, 7, "7")),
            )
        }
        // do mais fácil para o mais difícil: o Sol do cavaquinho é de cordas soltas; o Lá com sétima (Ré-Sol-Si-Ré) pede
        // pestana e o dedo mínimo na 5ª casa, por isso vai para o fim
        "cavaco" -> listOf(Par("D", "G"), Par("C", "G7"), Par("G", "D7"), Par("Em", "Am"), Par("D", "A7"), Par("A", "E7"))
        // ukulele: primeiro os de um dedo (Dó e Lá menor), depois o Fá e o tom de Sol; o Si bemol (pestana) no fim
        "ukulele" -> listOf(
            Par("C", "Am"), Par("Am", "F"), Par("C", "F"), Par("C", "G7"), Par("F", "G"),
            Par("G", "Em"), Par("Am", "Dm"), Par("G", "D7"), Par("F", "Bb"),
        )
        else -> listOf(
            Par("Em", "Am"), Par("G", "C"), Par("D", "A7"), Par("A", "E"), Par("G", "D"),
            Par("Em", "C"), Par("Am", "E"), Par("C", "D7"), Par("C", "G7"),
        )
    }

    /** Chave do recorde: instrumento, afinação e par (o mesmo par na viola em Ré e em Mi são treinos diferentes). */
    fun chave(instrumento: Int, afinacao: Int, par: Par): String =
        "troca|${INSTRUMENTOS.getOrNull(instrumento)?.id ?: "violao"}|$afinacao|${par.chave}"

    /** Segundos que faltam, de [DURACAO_S] até 0, contando de [inicioMs] até [agoraMs]. */
    fun restante(inicioMs: Long, agoraMs: Long): Int {
        val passou = ((agoraMs - inicioMs).coerceAtLeast(0) / 1000).toInt()
        return (DURACAO_S - passou).coerceAtLeast(0)
    }

    /** "1:00", "0:45", "0:05". */
    fun relogio(segundos: Int): String {
        val s = segundos.coerceAtLeast(0)
        return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
    }
}

/** Onde os recordes ficam guardados (no celular: SharedPreferences; nos testes e no simulador: memória). */
interface Guardado {
    fun ler(chave: String): String?
    fun gravar(chave: String, valor: String)
}

class GuardadoMemoria : Guardado {
    private val m = HashMap<String, String>()
    override fun ler(chave: String): String? = m[chave]
    override fun gravar(chave: String, valor: String) { m[chave] = valor }
}

/** Melhor resultado e os últimos resultados de cada treino. */
class Recordes(private val g: Guardado) {
    fun melhor(chave: String): Int = g.ler("$chave|melhor")?.toIntOrNull()?.coerceAtLeast(0) ?: 0

    /** Os últimos resultados, do mais antigo para o mais novo (no máximo [Trocas.HISTORICO]). */
    fun historico(chave: String): List<Int> =
        g.ler("$chave|hist").orEmpty().split(',').mapNotNull { it.trim().toIntOrNull()?.takeIf { n -> n >= 0 } }.takeLast(Trocas.HISTORICO)

    /**
     * Guarda um resultado. Devolve true se for recorde novo (maior que o melhor de antes).
     * Zero trocas (a pessoa parou sem contar) não entra.
     */
    fun registrar(chave: String, trocas: Int): Boolean {
        if (trocas <= 0) return false
        val antes = melhor(chave)
        g.gravar("$chave|hist", (historico(chave) + trocas).takeLast(Trocas.HISTORICO).joinToString(","))
        if (trocas > antes) {
            g.gravar("$chave|melhor", trocas.toString())
            return true
        }
        return false
    }
}
