package app.orfeu.music

/**
 * O acorde em palavras ("G7" vira "Sol com sétima") e as notas que ele tem ("Sol, Si, Ré, Fá"), para o balão
 * que abre ao tocar num acorde da cifra. Sem expressão regular: lê o nome letra por letra.
 */
object Extenso {
    private val LETRAS = "CDEFGAB"
    private val NATURAL = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    private val NOMES = listOf("Dó", "Ré", "Mi", "Fá", "Sol", "Lá", "Si")

    /** "C" = Dó, "F#" = Fá sustenido, "Bb" = Si bemol (por extenso, para ler). */
    fun nomeNota(nota: String): String {
        val i = LETRAS.indexOf(nota.firstOrNull() ?: return nota)
        if (i < 0) return nota
        return NOMES[i] + when (nota.getOrNull(1)) {
            '#' -> " sustenido"
            'b' -> " bemol"
            else -> ""
        }
    }

    /** "C" = Dó, "F#" = Fá#, "Bb" = Sib (curto, para a lista de notas). */
    fun notaCurta(nota: String): String {
        val i = LETRAS.indexOf(nota.firstOrNull() ?: return nota)
        if (i < 0) return nota
        return NOMES[i] + when (nota.getOrNull(1)) {
            '#' -> "#"
            'b' -> "b"
            else -> ""
        }
    }

    /** Raiz escrita no acorde ("C#", "Bb", "G") ou "" se não começa por nota. */
    private fun raizEscrita(acorde: String): String {
        val t = Acordes.limparToken(acorde)
        val l = t.firstOrNull() ?: return ""
        if (LETRAS.indexOf(l) < 0) return ""
        val a = t.getOrNull(1)
        return if (a == '#' || a == 'b') "$l$a" else "$l"
    }

    /** Sufixo bruto do acorde (o que vem depois da raiz e antes do baixo): "7(9)" em "G7(9)/B". */
    private fun sufixoBruto(acorde: String): String {
        val t = Acordes.limparToken(acorde)
        val r = raizEscrita(t)
        var s = t.drop(r.length)
        // baixo: a última "/" seguida de nota (D/F#); "/9" é do tipo, não baixo
        val barra = s.lastIndexOf('/')
        if (barra >= 0 && s.getOrNull(barra + 1)?.let { LETRAS.indexOf(it) >= 0 } == true) s = s.substring(0, barra)
        return s
    }

    /** Baixo escrito ("F#" em "D/F#") ou null. */
    private fun baixoEscrito(acorde: String): String? {
        val t = Acordes.limparToken(acorde)
        val barra = t.lastIndexOf('/')
        if (barra < 0) return null
        val l = t.getOrNull(barra + 1) ?: return null
        if (LETRAS.indexOf(l) < 0) return null
        val a = t.getOrNull(barra + 2)
        return if (a == '#' || a == 'b') "$l$a" else "$l"
    }

    /**
     * Extensões escritas no sufixo (9, 11, 13, com "b" ou "#" na frente), com o intervalo de cada uma em
     * meios-tons; fora a nona que já vem no sus2/sus9.
     */
    private fun extensoes(suf: String, tipo: String): List<Pair<String, Int>> {
        val achadas = HashMap<Int, Char?>()
        var i = 0
        while (i < suf.length) {
            if (suf[i].isDigit()) {
                var j = i
                while (j < suf.length && suf[j].isDigit()) j++
                val n = suf.substring(i, j).toIntOrNull() ?: 0
                val antes = suf.getOrNull(i - 1)?.takeIf { it == 'b' || it == '#' }
                if (n == 9 || n == 11 || n == 13) achadas[n] = antes
                i = j
            } else i++
        }
        val out = mutableListOf<Pair<String, Int>>()
        if (9 in achadas && !tipo.contains("sus2")) out += when (achadas[9]) {
            'b' -> "nona menor" to 13
            '#' -> "nona aumentada" to 15
            else -> "nona" to 14
        }
        if (11 in achadas) out += if (achadas[11] == '#') "décima primeira aumentada" to 18 else "décima primeira" to 17
        if (13 in achadas) out += if (achadas[13] == 'b') "décima terceira menor" to 20 else "décima terceira" to 21
        return out
    }

    /**
     * O acorde por extenso, como se fala no Brasil: "G" = "Sol maior", "Am" = "Lá menor", "G7" = "Sol com sétima",
     * "C7M" = "Dó com sétima maior", "D7(9)" = "Ré com sétima e nona", "D/F#" = "Ré maior com baixo em Fá sustenido",
     * "Bº" = "Si diminuto", "Bm7(b5)" = "Si meio diminuto". Um nome que o app não entende volta como veio.
     */
    fun acorde(acorde: String): String {
        val a = Acordes.analisar(acorde) ?: return acorde.trim()
        val r = raizEscrita(acorde)
        if (r.isEmpty()) return acorde.trim()
        val raiz = nomeNota(r)
        val tipo = a.tipo
        val suf = sufixoBruto(acorde)
        val partes = mutableListOf<String>()
        val base = when {
            tipo == "5" -> "$raiz com quinta"
            tipo == "º" -> "$raiz diminuto"
            tipo == "m7(b5)" -> "$raiz meio diminuto"
            else -> {
                val menor = tipo.startsWith("m")
                val aum = tipo.contains("+")
                when {
                    tipo.contains("7M") -> partes += "sétima maior"
                    tipo.contains("7") -> partes += "sétima"
                    tipo.contains("6") -> partes += "sexta"
                }
                if (tipo.contains("sus4")) partes += "quarta"
                if (tipo.contains("sus2")) partes += "segunda"
                if (tipo.contains("(b5)")) partes += "quinta diminuta"
                when {
                    aum -> "$raiz aumentado"
                    menor -> "$raiz menor"
                    partes.isEmpty() && extensoes(suf, tipo).isEmpty() -> "$raiz maior"
                    else -> raiz
                }
            }
        }
        if (tipo != "º" && tipo != "m7(b5)" && tipo != "5") partes += extensoes(suf, tipo).map { it.first }
        val com = when (partes.size) {
            0 -> ""
            1 -> " com ${partes[0]}"
            else -> " com " + partes.dropLast(1).joinToString(", ") + " e " + partes.last()
        }
        val semBaixo = base + com
        val baixo = baixoEscrito(acorde)?.takeIf { Acordes.indice(it) != a.raiz }
        return if (baixo != null) {
            // "Ré com baixo em Fá sustenido" (sem o "maior" no meio, que fica comprido)
            semBaixo.removeSuffix(" maior") + " com baixo em " + nomeNota(baixo)
        } else semBaixo
    }

    /**
     * As notas do acorde, escritas como na pauta (a terça de Sol é Si, a sétima de Dó é Sib): "Sol, Si, Ré, Fá".
     * O baixo, se houver, vem primeiro. Nome que o app não entende: lista vazia.
     */
    fun notas(acorde: String): List<String> {
        val a = Acordes.analisar(acorde) ?: return emptyList()
        val r = raizEscrita(acorde)
        if (r.isEmpty()) return emptyList()
        val suf = sufixoBruto(acorde)
        val ivs = a.intervalos.toMutableList()
        extensoes(suf, a.tipo).forEach { ivs += it.second }
        val letraRaiz = LETRAS.indexOf(r[0])
        val out = mutableListOf<String>()
        baixoEscrito(acorde)?.takeIf { Acordes.indice(it) != a.raiz }?.let { out += notaCurta(it) }
        for (iv in ivs) {
            val grau = grauDe(iv, a.tipo)
            val letra = (letraRaiz + grau) % 7
            val alvo = (a.raiz + iv) % 12
            var dif = ((alvo - NATURAL[letra]) % 12 + 12) % 12
            if (dif > 6) dif -= 12
            val escrita = when (dif) {
                0 -> "${LETRAS[letra]}"
                1 -> "${LETRAS[letra]}#"
                -1 -> "${LETRAS[letra]}b"
                // sustenido ou bemol duplo: escreve pela tabela (Fá no lugar de Mi#)
                else -> Acordes.NOTAS[alvo]
            }
            val curta = notaCurta(escrita)
            if (curta !in out) out += curta
        }
        return out
    }

    /** Em que grau (contado de 0 a partir da raiz) cai cada intervalo do acorde. */
    private fun grauDe(iv: Int, tipo: String): Int = if (iv >= 12) when (iv) {
        in 12..16 -> 1
        in 17..19 -> 3
        else -> 5
    } else when (iv) {
        0 -> 0
        1, 2 -> 1
        3, 4 -> 2
        5 -> 3
        6 -> if (tipo == "º" || tipo.contains("b5")) 4 else 3
        7 -> 4
        8 -> if (tipo.contains("+")) 4 else 5
        9 -> 5
        10, 11 -> 6
        else -> 0
    }
}
