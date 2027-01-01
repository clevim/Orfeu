package app.orfeu.learn

import app.orfeu.tuner.ligado

/** Os exercícios da aba Aprender (o que vai na rota "exercicio?q=<id>"), na ordem do caminho para quem começa. */
object Licoes {
    const val ACORDES = "acordes"
    const val TOCAR = "tocar"
    const val TROCAS = "trocas"
    const val BATIDAS = "batidas"
    const val SEQUENCIA = "sequencia"
    const val OUVIDO = "ouvido"

    /**
     * O caminho: primeiro conhecer os acordes (a mão aprende o desenho), depois tocar o acorde que o Orfeu pede
     * (ele ouve e confere se soou certo), depois trocar entre dois (a troca é o que mais trava quem começa),
     * depois o ritmo, depois juntar tudo numa sequência. O ouvido entra de descanso.
     */
    val CAMINHO = listOf(ACORDES, TOCAR, TROCAS, BATIDAS, SEQUENCIA, OUVIDO)

    fun nome(id: String): String = when (id) {
        ACORDES -> "Conhecer acordes"
        TOCAR -> "Tocar o acorde pedido"
        TROCAS -> "Trocar acordes"
        BATIDAS -> "Batidas"
        SEQUENCIA -> "Tocar uma sequência"
        OUVIDO -> "Treinar o ouvido"
        else -> id
    }

    /** Rota com um detalhe: "batidas:marcha", "trocas:2". */
    fun rota(id: String, detalhe: String?): String = if (detalhe.isNullOrEmpty()) id else "$id:$detalhe"

    /** (exercício, detalhe) de uma rota "batidas:marcha"; sem detalhe, "". */
    fun ler(rota: String): Pair<String, String> = rota.substringBefore(':') to rota.substringAfter(':', "")
}

/** A sugestão do dia: qual exercício, com qual detalhe (levada, par, sequência) e por quê, numa frase. */
data class Licao(val exercicio: String, val detalhe: String?, val titulo: String, val texto: String)

/**
 * O progresso do Aprender, guardado no celular: em que dia cada exercício foi feito, os dias de treino
 * (para "dias seguidos"), quantos acordes já foram vistos e o melhor andamento de cada levada.
 * [dia] é o dia contado desde 1970 (LocalDate.toEpochDay), passado por quem chama (os testes escolhem o dia).
 */
class Progresso(private val g: Guardado) {
    private fun lerInt(k: String): Int? = g.ler(k)?.trim()?.toIntOrNull()
    private fun lerLong(k: String): Long? = g.ler(k)?.trim()?.toLongOrNull()

    fun ultimoDia(exercicio: String): Long? = lerLong("prog|$exercicio|dia")

    fun feitoHoje(exercicio: String, hoje: Long): Boolean = ultimoDia(exercicio) == hoje

    fun feitoAlgumaVez(exercicio: String): Boolean = ultimoDia(exercicio) != null

    /** Marca o exercício como feito hoje e conta o dia de treino. */
    fun marcar(exercicio: String, hoje: Long) {
        if (feitoHoje(exercicio, hoje)) return
        g.gravar("prog|$exercicio|dia", hoje.toString())
        val dias = dias()
        if (hoje !in dias) g.gravar("prog|dias", (dias + hoje).sorted().takeLast(DIAS_GUARDADOS).joinToString(","))
    }

    /** Os dias em que treinou (os mais recentes, em ordem). */
    fun dias(): List<Long> = g.ler("prog|dias").orEmpty().split(',').mapNotNull { it.trim().toLongOrNull() }.distinct().sorted()

    /** Dias seguidos de treino até hoje (ou até ontem, se hoje ainda não treinou). 0 se parou antes de ontem. */
    fun diasSeguidos(hoje: Long): Int {
        val d = dias().toSet()
        var dia = if (hoje in d) hoje else hoje - 1
        var n = 0
        while (dia in d) { n++; dia-- }
        return n
    }

    fun feitosHoje(hoje: Long): Int = Licoes.CAMINHO.count { feitoHoje(it, hoje) }

    /** Quantos acordes da lista "Conhecer acordes" a pessoa já viu (por instrumento e afinação). */
    fun vistos(chave: String): Int = lerInt("prog|vistos|$chave")?.coerceAtLeast(0) ?: 0

    fun verAcorde(chave: String, quantos: Int) {
        if (quantos > vistos(chave)) g.gravar("prog|vistos|$chave", quantos.toString())
    }

    /** Melhor andamento que a pessoa sustentou na levada (0 = ainda nenhum). */
    fun melhorAndamento(levada: String): Int = lerInt("prog|bpm|$levada")?.coerceAtLeast(0) ?: 0

    /** Guarda o andamento se for o melhor. Devolve true se é recorde novo. */
    fun registrarAndamento(levada: String, bpm: Int): Boolean {
        if (bpm <= melhorAndamento(levada)) return false
        g.gravar("prog|bpm|$levada", bpm.toString())
        return true
    }

    /** Marca genérica ("já tocou esta sequência"). */
    fun fez(chave: String): Boolean = g.ler("prog|fez|$chave") == "1"

    fun marcarFeito(chave: String) {
        if (!fez(chave)) g.gravar("prog|fez|$chave", "1")
    }

    /**
     * Qual exercício fazer agora: o primeiro do caminho que nunca foi feito; depois, o que está há mais tempo sem
     * treinar (empate: a ordem do caminho). Tudo feito hoje: null (a tela dá os parabéns).
     */
    fun proximo(hoje: Long): String? {
        Licoes.CAMINHO.firstOrNull { !feitoAlgumaVez(it) }?.let { return it }
        return Licoes.CAMINHO.filter { !feitoHoje(it, hoje) }.minByOrNull { ultimoDia(it) ?: Long.MIN_VALUE }
    }

    companion object {
        const val DIAS_GUARDADOS = 60
        /** Compassos tocados para a levada contar como treinada (e o andamento valer como melhor). */
        const val COMPASSOS_PARA_VALER = 8
        /** Respostas no ouvido para contar como treinado hoje. */
        const val RESPOSTAS_PARA_VALER = 3
        /** Acordes tocados certo no "Tocar o acorde pedido" para contar como treinado hoje. */
        const val ACORDES_CERTOS_PARA_VALER = 3
    }
}

/** Monta a lição do dia com o instrumento da pessoa: qual acorde ver, qual par trocar, qual levada, qual sequência. */
object Sugestao {
    /** Chave dos acordes vistos e das sequências: instrumento e afinação. */
    fun chave(instrumento: Int, afinacao: Int): String =
        "${app.orfeu.tuner.INSTRUMENTOS.getOrNull(instrumento)?.id ?: "violao"}|$afinacao"

    /** As levadas que servem no instrumento (a bossa é de violão, o samba de cavaquinho), da mais fácil para a mais difícil. */
    fun levadas(instrumento: Int): List<Levada> {
        val id = app.orfeu.tuner.INSTRUMENTOS.getOrNull(instrumento)?.id ?: "violao"
        return Levadas.TODAS.filter { it.instrumento == null || it.instrumento == id }
    }

    /**
     * As levadas da lista das Batidas: todas, menos as feitas para um instrumento desligado (o "Samba
     * (cavaquinho)" enquanto o cavaquinho está desligado, [app.orfeu.tuner.CAVACO_LIGADO]).
     */
    fun levadasLigadas(): List<Levada> = Levadas.TODAS.filter { l ->
        l.instrumento == null || app.orfeu.tuner.INSTRUMENTOS.firstOrNull { it.id == l.instrumento }?.ligado != false
    }

    fun licao(prog: Progresso, recordes: Recordes, hoje: Long, instrumento: Int, afinacao: Int, notas: List<Int>): Licao? {
        val ex = prog.proximo(hoje) ?: return null
        val nome = Licoes.nome(ex)
        return when (ex) {
            Licoes.ACORDES -> {
                val lista = Quiz.paraConhecer(instrumento, afinacao, notas)
                val vistos = prog.vistos(chave(instrumento, afinacao))
                val texto = when {
                    lista.isEmpty() -> "Veja e ouça os acordes do seu instrumento."
                    vistos == 0 -> "Comece pelo ${Quiz.nomeFalado(lista.first())}: é o mais fácil."
                    vistos < lista.size -> "Veja o próximo acorde: ${Quiz.nomeFalado(lista[vistos])}."
                    else -> "Você já viu todos. Jogue o \"Qual é?\" para não esquecer."
                }
                Licao(ex, null, nome, texto)
            }
            Licoes.TOCAR -> {
                val lista = Quiz.paraConhecer(instrumento, afinacao, notas)
                val primeiro = lista.firstOrNull()?.let { Quiz.nomeFalado(it) }
                Licao(ex, null, nome, if (primeiro == null) "O Orfeu pede um acorde, você toca e ele ouve se soou certo." else "O Orfeu pede um acorde, como o $primeiro. Você toca e ele ouve se soou certo.")
            }
            Licoes.TROCAS -> {
                val pares = Trocas.pares(instrumento, afinacao)
                val i = Trocas.parParaTreinar(pares) { recordes.melhor(Trocas.chave(instrumento, afinacao, it)) }
                val p = pares[i]
                Licao(ex, "$i", nome, "Um minuto trocando ${Quiz.listaFalada(listOf(p.a, p.b))}. Meta: ${Trocas.META} trocas.")
            }
            Licoes.BATIDAS -> {
                val ls = levadas(instrumento)
                val nova = ls.firstOrNull { prog.melhorAndamento(it.id) == 0 }
                if (nova != null) Licao(ex, nova.id, nome, "Toque a levada ${nova.nome} junto com o clique, devagar.")
                else {
                    val l = ls.minByOrNull { prog.melhorAndamento(it.id) - it.andamento } ?: ls.first()
                    Licao(ex, l.id, nome, "Volte à ${l.nome} e tente um pouco mais rápido que ${prog.melhorAndamento(l.id)}.")
                }
            }
            Licoes.SEQUENCIA -> {
                val seqs = Sequencias.de(instrumento, afinacao)
                val k = chave(instrumento, afinacao)
                val s = seqs.firstOrNull { !prog.fez("seq|$k|${it.id}") } ?: seqs.first()
                Licao(ex, s.id, nome, "Toque ${s.nome}, trocando no tempo, como numa música.")
            }
            else -> Licao(ex, null, nome, "Descanse os dedos: ouça uma corda e diga qual é.")
        }
    }
}
