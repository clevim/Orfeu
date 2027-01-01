package app.orfeu.learn

import app.orfeu.music.Acordes
import app.orfeu.tuner.INSTRUMENTOS

/**
 * Uma sequência de acordes para tocar junto, como numa música: [acordes] em laço, cada um durando alguns compassos,
 * com a [levada] escolhida. São as progressões mais comuns (I–V, I–IV–V, I–vi–IV–V...), as mesmas das cantigas de
 * roda e das modas de domínio público; aqui só os acordes, sem letra nem melodia de ninguém.
 */
data class Sequencia(
    val id: String,
    /** Frase curta do que é (aparece embaixo do nome dos acordes). */
    val dica: String,
    val acordes: List<String>,
    val levada: String,
) {
    /** "Sol e Ré com sétima", "Ré, Si com sétima, Mi menor e Lá com sétima". */
    val nome: String get() = Quiz.listaFalada(acordes)

    val levadaDela: Levada get() = Levadas.porId(levada) ?: Levadas.TODAS.first()
}

object Sequencias {
    /** Quantos compassos cada acorde pode durar (o padrão é o do meio: 2). */
    val DURACOES = listOf(4, 2, 1)
    const val DURACAO_PADRAO = 2

    /** Graus do tom [tom] (semitons acima da tônica + tipo do acorde). */
    private fun g(tom: String, semitons: Int, tipo: String = ""): String =
        Acordes.NOTAS[(Acordes.indice(tom) + semitons) % 12] + tipo

    /** As sequências do instrumento, da mais fácil para a mais difícil. */
    fun de(instrumento: Int, afinacao: Int): List<Sequencia> = when (INSTRUMENTOS.getOrNull(instrumento)?.id) {
        "viola" -> {
            val t = Trocas.tomViola(afinacao)
            listOf(
                Sequencia("dois", "Dois acordes: o de muitas modas de viola.", listOf(t, g(t, 7, "7")), "toada"),
                Sequencia("tres", "Os três acordes do tom, um depois do outro.", listOf(t, g(t, 5), t, g(t, 7, "7")), "toada"),
                Sequencia("valsa", "Em três tempos, para valsas e rasqueados.", listOf(t, g(t, 5), g(t, 7, "7"), t), "valsa"),
                Sequencia("guarania", "Com o menor do tom: som de guarânia.", listOf(t, g(t, 9, "m"), g(t, 5), g(t, 7, "7")), "guarania"),
            )
        }
        "cavaco" -> listOf(
            Sequencia("dois", "Dois acordes para começar.", listOf("G", "D7"), "marcha"),
            Sequencia("tres", "Os três acordes do tom de Sol.", listOf("G", "C", "G", "D7"), "marcha"),
            Sequencia("re", "Os três acordes do tom de Ré, no samba.", listOf("D", "G", "D", "A7"), "samba"),
            Sequencia("ciclo", "O caminho mais tocado no samba e no choro.", listOf("D", "B7", "Em", "A7"), "samba"),
        )
        // ukulele: tons fáceis (Dó, Lá menor, Sol, Fá), do mais fácil para o mais difícil
        "ukulele" -> listOf(
            Sequencia("dois", "Dois acordes de um dedo só.", listOf("C", "Am"), "marcha"),
            Sequencia("tres", "Os três acordes do tom de Dó.", listOf("C", "F", "C", "G7"), "marcha"),
            Sequencia("pop", "A sequência de muitas músicas no ukulele.", listOf("C", "G", "Am", "F"), "pop"),
            Sequencia("valsa", "Para valsas e serestas, em três tempos.", listOf("C", "Am", "Dm", "G7"), "valsa"),
            Sequencia("menor", "Tom menor: Lá menor e Ré menor.", listOf("Am", "Dm", "Am", "E7"), "guarania"),
            Sequencia("fa", "O tom de Fá, com o Si bemol.", listOf("F", "Bb", "F", "C7"), "pop"),
        )
        else -> listOf(
            Sequencia("dois", "Os dois acordes mais fáceis do violão.", listOf("Em", "Am"), "marcha"),
            Sequencia("cantiga", "Dois acordes, como nas cantigas de roda.", listOf("G", "D7"), "marcha"),
            Sequencia("tres", "Os três acordes de muitas modas e marchas.", listOf("G", "C", "G", "D7"), "marcha"),
            Sequencia("pop", "A sequência de muitas baladas.", listOf("G", "Em", "C", "D"), "pop"),
            Sequencia("valsa", "Para valsas e serestas, em três tempos.", listOf("C", "Am", "Dm", "G7"), "valsa"),
            Sequencia("menor", "Tom menor: som de guarânia e bolero.", listOf("Am", "Dm", "Am", "E"), "guarania"),
        )
    }

    fun porId(instrumento: Int, afinacao: Int, id: String?): Sequencia? = de(instrumento, afinacao).firstOrNull { it.id == id }

    /**
     * Qual acorde soa no compasso [k] (0 = primeiro compasso tocado, depois da contagem), com [porAcorde]
     * compassos em cada acorde. A sequência volta ao começo no fim.
     */
    fun acordeNoCompasso(seq: Sequencia, k: Int, porAcorde: Int): Int {
        if (seq.acordes.isEmpty() || k < 0) return 0
        return (k / porAcorde.coerceAtLeast(1)) % seq.acordes.size
    }

    /** Quantos compassos faltam para trocar de acorde, contando o atual (1 = troca no próximo). */
    fun compassosAteTrocar(k: Int, porAcorde: Int): Int {
        val p = porAcorde.coerceAtLeast(1)
        return p - Math.floorMod(k, p)
    }

    /** O andamento para começar uma sequência: um pouco mais devagar que a levada sozinha (sobra tempo para trocar). */
    fun andamento(seq: Sequencia): Int = Andamento.limitar(seq.levadaDela.andamento - 10)

    /** Quantos compassos tem uma volta inteira da sequência. */
    fun volta(seq: Sequencia, porAcorde: Int): Int = seq.acordes.size * porAcorde.coerceAtLeast(1)
}
