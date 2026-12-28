package app.orfeu.music

/**
 * Capotraste sugerido: em que casa pôr o capotraste para a música ficar com menos acordes de pestana
 * no instrumento escolhido. Com o capotraste na casa k, cada acorde é tocado com o desenho do acorde
 * k meios-tons abaixo (o som continua no mesmo tom).
 */
object Capotraste {
    /** Casas que o app sugere (de 0, sem capotraste, até a 5ª). */
    const val MAX = 5

    /**
     * O desenho pede pestana de verdade? Um dedo deitado em várias cordas porque os outros dedos não dão
     * conta: mais de 4 cordas presas, ou todas as cordas presas com a casa mais baixa repetida.
     * (O Ré do violão, xx0232, não conta: dá para fazer com 3 dedos.)
     */
    fun pedePestana(casas: List<Int>): Boolean {
        val presas = casas.count { it > 0 }
        if (presas == 0) return false
        val (_, deitado) = Formas.dedos(casas)
        return presas > 4 || (deitado && presas == casas.size)
    }

    /** Quantos acordes da lista ficam com pestana (ou sem desenho) com o capotraste na [casa]. */
    fun pestanas(acordes: List<String>, casa: Int, instrumento: String, afinacao: List<Int>): Int =
        acordes.count { a ->
            val f = Formas.forma(Acordes.transpor(a, -casa), instrumento, afinacao)
            f == null || pedePestana(f.casas)
        }

    /**
     * Casa sugerida (1 a [MAX]) que deixa menos acordes com pestana; empate fica com a casa mais baixa.
     * 0 quando a música já não tem pestana ou quando nenhuma casa melhora.
     */
    fun sugerir(acordes: List<String>, instrumento: String, afinacao: List<Int>): Int {
        if (acordes.isEmpty()) return 0
        val sem = pestanas(acordes, 0, instrumento, afinacao)
        if (sem == 0) return 0
        val (casa, n) = (1..MAX).map { it to pestanas(acordes, it, instrumento, afinacao) }.minWith(compareBy({ it.second }, { it.first }))
        return if (n < sem) casa else 0
    }

    /** "capotraste na 2ª casa". */
    fun descrever(casa: Int): String = "capotraste na ${casa}ª casa"
}
