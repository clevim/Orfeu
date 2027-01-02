package app.orfeu.tuner

/**
 * Quando a voz do afinador fala. Puro (o tempo vem de fora): os testes andam leitura a leitura, igual ao app.
 *
 * - Nunca fala enquanto a corda soa (a pessoa está tocando e o ponteiro se mexe): guarda o recado e fala só depois
 *   que o som parou por [SILENCIO_MS]. Antes falava no meio do toque, e o microfone ficava surdo a frase inteira.
 * - Uma vez por mudança: o mesmo recado ([Recado.chave]: o que dizer, de qual corda, quanto falta) não se repete
 *   seguido. "Aperte" de novo, do mesmo lado, só depois de [MESMO_LADO_MS], e só se o quanto falta mudou.
 * - O recado mais novo vale: se a pessoa tocou de novo e a corda mudou de lado, o de antes (que já não é verdade)
 *   é trocado; se chegou ao ponto sem afinar de vez ("quase"), o "aperte" guardado é esquecido.
 * - "Afinada" e "tudo afinado" são acontecimentos: ficam guardados até o silêncio (um "quase" depois não apaga).
 * - "Agora, a próxima corda" entra junto com o "afinada", numa frase só, se o "afinada" ainda não saiu.
 */
class Locutor {
    /** Um recado para a voz: [chave] diz se é o mesmo de antes; [acontecimento] não some com um "quase". */
    data class Recado(val chave: String, val frase: String, val acontecimento: Boolean = false, val lado: Int = 0)

    private var pendente: Recado? = null
    private var ultimo: Recado? = null
    private var falouEm = Long.MIN_VALUE / 2
    private var silencioDesde = -1L

    /** O recado guardado (para teste). */
    val guardado: Recado? get() = pendente

    /**
     * Uma leitura nova do afinador: se a corda está soando e, se houver, o recado que o estado de agora pede
     * (null: nada a dizer, como no "quase"; com [manter], o estado ainda é novo demais para valer e o guardado fica).
     * Devolve a frase a falar agora, ou null.
     */
    fun leitura(soando: Boolean, recado: Recado?, agora: Long, manter: Boolean = false): String? {
        if (soando) {
            silencioDesde = -1L
            if (recado != null) propor(recado)
            else if (!manter && pendente?.acontecimento == false) pendente = null
            return null
        }
        if (recado != null) propor(recado)
        if (silencioDesde < 0) silencioDesde = agora
        return falarSePuder(agora)
    }

    /**
     * Um acontecimento fora das leituras (o avanço para a próxima corda): junta ao "afinada", se ainda não saiu.
     * Devolve a frase se já dá para falar (silêncio, e [podeFalar]: a voz não está no meio de outra frase).
     */
    fun juntar(recado: Recado, agora: Long, podeFalar: Boolean = true): String? {
        val p = pendente
        pendente = if (p != null && p.acontecimento) Recado(p.chave + "+" + recado.chave, p.frase + " " + recado.frase, true) else recado
        return if (podeFalar && silencioDesde >= 0) falarSePuder(agora) else null
    }

    /** Troca de corda, de instrumento ou recomeço: nada do que estava guardado vale, e tudo pode ser dito de novo. */
    fun esquecer() {
        pendente = null
        ultimo = null
        silencioDesde = -1L
    }

    /** A voz foi desligada nos ajustes: nada fica guardado para depois. */
    fun calar() {
        pendente = null
    }

    private fun propor(r: Recado) {
        if (r.chave == ultimo?.chave && !r.acontecimento) {
            // o mesmo recado que já foi dito: não repete (e não deixa um de antes, velho, no lugar)
            if (pendente?.acontecimento == false) pendente = null
            return
        }
        pendente = r
    }

    private fun falarSePuder(agora: Long): String? {
        val p = pendente ?: return null
        if (agora - silencioDesde < SILENCIO_MS) return null
        val u = ultimo
        if (!p.acontecimento && u != null && !u.acontecimento && p.lado != 0 && p.lado == u.lado && agora - falouEm < MESMO_LADO_MS) {
            // do mesmo lado, pouco depois: a pessoa já sabe (a tela mostra quanto falta)
            pendente = null
            return null
        }
        pendente = null
        ultimo = p
        falouEm = agora
        return p.frase
    }

    companion object {
        /** Silêncio (sem nota) antes de falar: a pessoa parou de tocar. */
        const val SILENCIO_MS = 500L
        /** Um "aperte"/"solte" só vira recado depois de o ponteiro ficar deste lado por este tempo. */
        const val FIRME_PARA_FALAR_MS = 400L
        /** "Aperte" e "aperte de novo" do mesmo lado: no mínimo este tempo entre os dois. */
        const val MESMO_LADO_MS = 8000L
    }
}

/**
 * O recado que a leitura de agora pede à voz do afinador ([Locutor.Recado]), e se o guardado fica (o estado é novo
 * demais para valer, ou a corda está em silêncio). [estadoDesde]: desde quando o estado mostrado é o mesmo.
 * - Tudo afinado e corda afinada: acontecimentos (ficam até o silêncio).
 * - Grave ou agudo por pelo menos [Locutor.FIRME_PARA_FALAR_MS]: "aperte/solte" com quanto falta.
 * - Quase, afinado sem novidade: nada (e o "aperte" guardado some).
 */
fun recadoDoAfinador(
    antes: Leitura, depois: Leitura, agora: Long, estadoDesde: Long, cordas: List<Corda>, emPares: Boolean,
): Pair<Locutor.Recado?, Boolean> {
    if (!depois.soando) return null to true
    val ajuste = depois.estado == Estado.GRAVE || depois.estado == Estado.AGUDO
    // o mesmo lado por um tempo (um instante grave no caminho até o ponto não vira recado)
    if (ajuste && agora - estadoDesde < Locutor.FIRME_PARA_FALAR_MS) return null to true
    val lado = if (depois.estado == Estado.GRAVE) -1 else 1
    val faixa = faixaDoDesvio(depois.cents, -1)
    if (depois.livre) {
        if (depois.notaLivre < 0) return null to true
        val nome = nomeDaNota(depois.notaLivre)
        return when {
            depois.festa != antes.festa -> Locutor.Recado("afinada|$nome|${depois.festa}", Falas.afinadaLivre(nome), acontecimento = true)
            ajuste -> Locutor.Recado("ajuste|$nome|$lado|$faixa", Falas.ajustarLivre(lado < 0, nome, faixa), lado = lado)
            else -> null
        } to false
    }
    val cd = cordas.getOrNull(depois.corda) ?: return null to true
    return when {
        depois.estado == Estado.TUDO && antes.estado != Estado.TUDO -> Locutor.Recado("tudo|${depois.festa}", Falas.TUDO, acontecimento = true)
        depois.festa != antes.festa -> Locutor.Recado("afinada|${depois.corda}|${depois.festa}", Falas.afinada(cd, emPares), acontecimento = true)
        ajuste -> Locutor.Recado("ajuste|${depois.corda}|$lado|$faixa", Falas.ajustar(lado < 0, cd, emPares, faixa), lado = lado)
        else -> null
    } to false
}
