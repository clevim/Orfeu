package app.orfeu.data

import java.text.Normalizer

/**
 * Comparação de texto tolerante, para buscas feitas por quem digita devagar ou com erro:
 * sem acento, sem maiúscula, palavra por palavra e aceitando 1 ou 2 letras trocadas.
 */
object Texto {
    private val RE_MARCAS = Regex("\\p{Mn}+")
    private val RE_SEPARA = Regex("[^a-z0-9]+")

    /** "Chão de Giz!" vira "chao de giz": minúsculas, sem acento, só letras e números separados por um espaço. */
    fun normalizar(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(RE_MARCAS, "")
            .replace(RE_SEPARA, " ")
            .trim()

    /** Palavras do texto já normalizado. */
    fun palavras(s: String): List<String> = normalizar(s).split(' ').filter { it.isNotEmpty() }

    /** Palavras pequenas que não ajudam a achar a música ("de", "a", "o"...). */
    private val VAZIAS = setOf("a", "o", "e", "as", "os", "de", "do", "da", "dos", "das", "um", "uma", "no", "na", "em")

    /**
     * A busca [q] combina com [alvo]? Cada palavra da busca precisa aparecer no alvo: igual, como começo
     * de uma palavra ("asa bra" acha "Asa Branca") ou com até 1 erro (palavras de 4 a 6 letras) ou 2 erros
     * (7 letras ou mais). Palavras pequenas como "de" e "da" não contam. Busca vazia combina com tudo.
     */
    fun parecido(q: String, alvo: String): Boolean {
        val pq = palavras(q)
        if (pq.isEmpty()) return true
        val pa = palavras(alvo)
        if (pa.isEmpty()) return false
        // Tudo junto (ex.: "asabranca" ou "chao de giz" dentro do alvo) também vale.
        val juntoQ = pq.joinToString("")
        val juntoA = pa.joinToString("")
        if (juntoQ.length >= 3 && juntoA.contains(juntoQ)) return true
        val uteis = pq.filter { it !in VAZIAS }.ifEmpty { pq }
        return uteis.all { p -> pa.any { a -> palavraParecida(p, a) } }
    }

    /** Uma palavra da busca combina com uma palavra do alvo (igual, começo dela, ou com poucos erros). */
    fun palavraParecida(p: String, a: String): Boolean {
        if (p == a) return true
        if (p.length >= 2 && a.startsWith(p)) return true
        val tolera = toleranca(p)
        if (tolera == 0) return false
        if (kotlin.math.abs(p.length - a.length) <= tolera && distancia(p, a, tolera) <= tolera) return true
        // Começo da palavra digitado com erro ("branc" por "branca" com uma letra errada).
        if (a.length > p.length) {
            val inicio = a.substring(0, p.length)
            if (distancia(p, inicio, tolera) <= tolera) return true
        }
        return false
    }

    /** Quantos erros aceitar para uma palavra deste tamanho. */
    fun toleranca(p: String): Int = when {
        p.length >= 7 -> 2
        p.length >= 4 -> 1
        else -> 0
    }

    /**
     * Distância de edição (inserir, tirar, trocar e inverter duas letras vizinhas custam 1).
     * Para de contar ao passar de [teto] (devolve teto + 1), para ser rápida em listas longas.
     */
    fun distancia(a: String, b: String, teto: Int = Int.MAX_VALUE / 2): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        if (kotlin.math.abs(a.length - b.length) > teto) return teto + 1
        var antes2 = IntArray(b.length + 1)
        var antes = IntArray(b.length + 1) { it }
        var atual = IntArray(b.length + 1)
        for (i in 1..a.length) {
            atual[0] = i
            var menor = atual[0]
            for (j in 1..b.length) {
                val custo = if (a[i - 1] == b[j - 1]) 0 else 1
                var v = minOf(antes[j] + 1, atual[j - 1] + 1, antes[j - 1] + custo)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) v = minOf(v, antes2[j - 2] + 1)
                atual[j] = v
                if (v < menor) menor = v
            }
            if (menor > teto) return teto + 1
            val t = antes2; antes2 = antes; antes = atual; atual = t
        }
        return antes[b.length]
    }

    /** Palavras que as pessoas põem na busca mas não fazem parte do nome da música. */
    private val RE_RUIDO = Regex(
        "\\b(?:como tocar|de cifras?|cifras?|cifrada|letras?|acordes?|musicas?|tablaturas?|tabs?|no violao|para violao|pra violao)\\b",
    )

    /** O mesmo ruído, no texto como a pessoa escreveu (com acento e maiúsculas). */
    private val RE_RUIDO_CRU = Regex(
        // Sem a flag U (UNICODE_CHARACTER_CLASS): o Android não aceita e a regex quebrava ao carregar o objeto,
        // fechando o app em toda busca. As bordas de palavra são feitas à mão, valendo para letras acentuadas.
        "(?i)(?<![\\p{L}\\p{N}])(?:como tocar|de cifras?|cifras?|cifrada|letras?|acordes?|m[uú]sicas?|tablaturas?|tabs?|(?:no|para|pra) viol[aã]o)(?![\\p{L}\\p{N}])",
    )

    /**
     * Tira o ruído ("cifra de", "letra", "acordes"...) mantendo acentos e maiúsculas, para montar
     * o endereço adivinhado com o nome do jeito que a pessoa escreveu.
     */
    fun tirarRuido(q: String): String {
        val sem = q.replace(RE_RUIDO_CRU, " ").replace(Regex("\\s+"), " ").trim()
            .replace(Regex("(?i)^(?:de|da|do)\\s+|\\s+(?:de|da|do)$"), "").trim()
        return sem.ifEmpty { q.trim() }
    }

    /**
     * Prepara a consulta para os sites: normaliza e tira "cifra(s)", "de cifra", "letra", "acordes",
     * "como tocar", "música". Se só sobrar ruído, devolve a consulta normalizada inteira.
     */
    fun limparConsulta(q: String): String {
        val n = normalizar(q)
        val sem = n.replace(RE_RUIDO, " ").replace(Regex("\\s+"), " ").trim()
            // "de" solto que sobrou no começo ou no fim ("de cifra trem das onze" -> "trem das onze")
            .replace(Regex("^(?:de|da|do)\\s+|\\s+(?:de|da|do)$"), "").trim()
        return sem.ifEmpty { n }
    }

    /**
     * Outras formas de buscar quando a primeira não achou nada (erro de digitação no fim):
     * sem a última palavra, e com a troca m/n no fim da última palavra ("adoniram" -> "adoniran").
     */
    fun novasTentativas(q: String): List<String> {
        val p = palavras(q)
        if (p.isEmpty()) return emptyList()
        val out = mutableListOf<String>()
        val ultima = p.last()
        val troca = when {
            ultima.length >= 3 && ultima.endsWith("m") -> ultima.dropLast(1) + "n"
            ultima.length >= 3 && ultima.endsWith("n") -> ultima.dropLast(1) + "m"
            else -> null
        }
        if (troca != null) out += (p.dropLast(1) + troca).joinToString(" ")
        if (p.size >= 2) out += p.dropLast(1).joinToString(" ")
        return out.distinct().filter { it.isNotBlank() && it != p.joinToString(" ") }
    }
}
