package app.orfeu.music

import org.json.JSONObject

/**
 * Desenhos de acordes de violão (afinação padrão) vindos de um banco pronto, revisados pelo próprio app.
 *
 * Desenhos de violão: chords-db (MIT) — https://github.com/tombatossals/chords-db (Copyright (c) 2016 David Rubert).
 * O arquivo app/src/main/assets/acordes_violao.json é uma versão reduzida do lib/guitar.json de lá: só os tipos que o
 * Orfeu sabe desenhar, casas absolutas (-1 = não tocar). Ao carregar, cada posição é conferida de novo contra a
 * análise do app ([Acordes.analisar]): notas que não são do acorde, falta de nota essencial ou baixo errado,
 * a posição é descartada. Se o arquivo faltar, tudo continua como antes (desenhos calculados).
 */
object DesenhosViolao {
    const val ARQUIVO = "acordes_violao.json"
    private val AFINACAO = listOf(40, 45, 50, 55, 59, 64)

    @Volatile private var tabela: Map<String, List<List<Int>>>? = null
    @Volatile private var tentou = false

    /** Quantos acordes estão carregados (0 se o arquivo ainda não foi lido ou faltou). */
    val tamanho: Int get() = tabela?.size ?: 0

    /** Chave do acorde: raiz em sustenido + tipo do app + baixo ("C#m7", "D/F#"). */
    fun chave(a: Acordes.Analise): String =
        Acordes.NOTAS[a.raiz] + a.tipo + (a.baixo?.takeIf { it != a.raiz }?.let { "/" + Acordes.NOTAS[it] } ?: "")

    /**
     * Lê o JSON ({"violao": {"C": [[-1,3,2,0,1,0], ...], ...}}), confere cada posição e guarda.
     * Devolve quantas posições foram descartadas por não baterem com o acorde.
     */
    fun carregar(json: String): Int {
        val raiz = JSONObject(json).optJSONObject("violao") ?: return 0
        val out = HashMap<String, MutableList<List<Int>>>()
        var fora = 0
        for (nome in raiz.keys()) {
            val an = Acordes.analisar(nome)
            val lista = raiz.optJSONArray(nome) ?: continue
            for (i in 0 until lista.length()) {
                val arr = lista.optJSONArray(i) ?: continue
                val casas = (0 until arr.length()).map { arr.optInt(it, -1) }
                if (an == null || !confere(casas, an)) { fora++; continue }
                val k = chave(an)
                val l = out.getOrPut(k) { mutableListOf() }
                if (casas !in l) l += casas
            }
        }
        tabela = out
        tentou = true
        Formas.esquecerCache()
        return fora
    }

    /**
     * A posição bate com o acorde? Toda nota soada é do acorde (ou o baixo pedido), nenhuma nota essencial falta
     * (a quinta justa pode faltar em acorde de 4 notas), o baixo pedido é a nota mais grave, cabe em 4 casas.
     */
    fun confere(casas: List<Int>, a: Acordes.Analise): Boolean {
        if (casas.size != AFINACAO.size || casas.any { it < -1 || it > 24 }) return false
        val tocadas = casas.withIndex().filter { it.value >= 0 }
        if (tocadas.size < (if (a.intervalos.size <= 2) 2 else 3)) return false
        val notas = a.intervalos.map { (a.raiz + it) % 12 }.toSet()
        val baixo = a.baixo?.takeIf { it != a.raiz }
        val permitidas = if (baixo != null) notas + baixo else notas
        val soadas = tocadas.map { (AFINACAO[it.index] + it.value) % 12 }.toSet()
        if (!permitidas.containsAll(soadas)) return false
        val quinta = (a.raiz + 7) % 12
        val precisa = if (notas.size >= 4 && quinta in notas) notas - quinta else notas
        if (!soadas.containsAll(precisa)) return false
        val grave = (AFINACAO[tocadas.first().index] + tocadas.first().value) % 12
        if (baixo != null && grave != baixo) return false
        val presas = tocadas.map { it.value }.filter { it > 0 }
        return presas.isEmpty() || presas.max() - presas.min() <= 3
    }

    /** Todas as posições do banco para o acorde, da mais fácil para a mais difícil (vazia se não tiver). */
    fun formas(acorde: String): List<Forma> {
        val an = Acordes.analisar(acorde) ?: return emptyList()
        garantir()
        val lista = tabela?.get(chave(an)) ?: return emptyList()
        return lista.filter { Formas.dedos(it).first <= 4 }
            .withIndex().sortedWith(compareBy<IndexedValue<List<Int>>> { pontos(it.value, an.raiz) }.thenBy { it.index })
            .map { forma(it.value) }
    }

    /** A posição mais fácil do banco, ou null. */
    fun melhor(acorde: String): Forma? = formas(acorde).firstOrNull()

    /**
     * Quanto mais pontos, mais difícil para quem está começando (mesma ideia do cálculo do app): mão aberta,
     * cordas abafadas (pior no meio), dedos, pestana, baixo que não é a tônica e casa alta.
     */
    fun pontos(casas: List<Int>, raiz: Int): Int {
        val tocadas = casas.withIndex().filter { it.value >= 0 }
        val presas = tocadas.map { it.value }.filter { it > 0 }
        val abertura = if (presas.isEmpty()) 0 else presas.max() - presas.min()
        val primeira = tocadas.firstOrNull()?.index ?: 0
        val ultima = tocadas.lastOrNull()?.index ?: 0
        val abafadas = casas.size - tocadas.size
        val noMeio = (primeira..ultima).count { casas[it] < 0 }
        val (qtDedos, pestana) = Formas.dedos(casas)
        val grave = tocadas.firstOrNull()?.let { (AFINACAO[it.index] + it.value) % 12 }
        val penalBaixo = if (grave != null && grave != raiz) 6 else 0
        return abertura * 2 + abafadas * 4 + noMeio * 6 + qtDedos + (if (pestana) 2 else 0) + penalBaixo + (presas.maxOrNull() ?: 0) * 2
    }

    private fun forma(casas: List<Int>): Forma {
        val presas = casas.filter { it > 0 }
        val maior = presas.maxOrNull() ?: 0
        return Forma(casas, if (maior <= 4) 1 else presas.min())
    }

    /** Lê o arquivo dos assets na primeira vez que precisa (o contexto vem do app, posto pela MainActivity). */
    private fun garantir() {
        if (tentou) return
        synchronized(this) {
            if (tentou) return
            val ctx = app.orfeu.data.Rede.contexto ?: return
            tentou = true
            try {
                ctx.assets.open(ARQUIVO).bufferedReader().use { carregar(it.readText()) }
            } catch (e: Exception) {
                // sem o arquivo: segue com os desenhos calculados
            }
        }
    }
}
