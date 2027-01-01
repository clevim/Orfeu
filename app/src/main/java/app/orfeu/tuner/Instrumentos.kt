package app.orfeu.tuner

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Uma corda (ou um par de cordas, na viola). [midi] é a nota de referência (a que o botão
 * "Ouvir a nota" toca); [outra] é a outra corda do par quando ela é oitavada.
 */
data class Corda(val numero: String, val nome: String, val letra: String, val midi: Int, val outra: Int? = null) {
    /** Notas que essa corda (ou par) pode soar. */
    val alvos: List<Int> get() = if (outra == null) listOf(midi) else listOf(midi, outra)
}
data class Afinacao(val nome: String, val cordas: List<Corda>)
data class Instrumento(val id: String, val nome: String, val descricao: String, val emPares: Boolean, val afinacoes: List<Afinacao>)

// ---------------------------------------------------------------------------------------------
// INTERRUPTOR DO CAVAQUINHO
//
// O cavaquinho está desligado por enquanto (pedido do dono): some do afinador, da cifra, do Aprender, dos
// Ajustes e das versões da busca. Nada do código dele foi apagado: trocar para true traz tudo de volta.
// Quem tinha o cavaquinho guardado cai no violão ([instrumentoValido]); a ordem de [INSTRUMENTOS] nunca muda
// (o índice 2 é sempre o cavaquinho e o 3 o ukulele), então o número guardado não aponta para outro instrumento.
const val CAVACO_LIGADO = false

/** O instrumento aparece na tela? Só o cavaquinho tem interruptor ([CAVACO_LIGADO]). */
val Instrumento.ligado: Boolean get() = id != "cavaco" || CAVACO_LIGADO

/** Índices (em [INSTRUMENTOS]) dos instrumentos que aparecem na tela, na ordem da lista. */
val INSTRUMENTOS_VISIVEIS: List<Int> get() = INSTRUMENTOS.indices.filter { INSTRUMENTOS[it].ligado }

/**
 * Índice guardado (afinador, Ajustes) para o índice que vale agora: fora da lista ou instrumento desligado
 * viram o violão (0). Use sempre que ler um instrumento gravado ou vindo da tela.
 */
fun instrumentoValido(i: Int): Int = if (i in INSTRUMENTOS.indices && INSTRUMENTOS[i].ligado) i else 0

/** "Violão, viola caipira ou ukulele": os instrumentos ligados, para textos da tela. */
fun nomesDosInstrumentos(): String {
    val nomes = INSTRUMENTOS_VISIVEIS.mapIndexed { k, i -> INSTRUMENTOS[i].nome.let { if (k == 0) it else it.lowercase() } }
    return if (nomes.size <= 1) nomes.joinToString("") else nomes.dropLast(1).joinToString(", ") + " ou " + nomes.last()
}

/** Afinação [indice] do instrumento [instrumento] (índices em [INSTRUMENTOS]), sempre dentro dos limites. */
fun afinacaoDe(instrumento: Int, indice: Int): Afinacao {
    val inst = INSTRUMENTOS[instrumento.coerceIn(0, INSTRUMENTOS.size - 1)]
    return inst.afinacoes[indice.coerceIn(0, inst.afinacoes.size - 1)]
}

private fun c(n: String, nome: String, l: String, midi: Int, outra: Int? = null) = Corda(n, nome, l, midi, outra)

/**
 * Cordas na ordem do braço, da esquerda (a mais grossa do violão) para a direita. No ukulele a 4ª corda (Sol) é
 * aguda ("reentrante"): a ordem continua a do braço, G-C-E-A, e não a das notas.
 * A ordem da lista não muda nunca: o afinador e os Ajustes guardam o índice. Instrumento novo entra no fim.
 */
val INSTRUMENTOS = listOf(
    Instrumento(
        "violao", "Violão", "6 cordas", false,
        listOf(
            Afinacao("Padrão", listOf(c("6ª", "Mi", "E", 40), c("5ª", "Lá", "A", 45), c("4ª", "Ré", "D", 50), c("3ª", "Sol", "G", 55), c("2ª", "Si", "B", 59), c("1ª", "Mi", "E", 64))),
        ),
    ),
    Instrumento(
        "viola", "Viola caipira", "10 cordas em 5 pares", true,
        listOf(
            // 5º, 4º e 3º pares são oitavados (a fina do 3º par é a nota mais aguda da viola)
            Afinacao("Cebolão em Mi", listOf(c("5ª", "Si", "B", 59, 47), c("4ª", "Mi", "E", 64, 52), c("3ª", "Sol#", "G#", 56, 68), c("2ª", "Si", "B", 59), c("1ª", "Mi", "E", 64))),
            Afinacao("Cebolão em Ré", listOf(c("5ª", "Lá", "A", 57, 45), c("4ª", "Ré", "D", 62, 50), c("3ª", "Fá#", "F#", 54, 66), c("2ª", "Lá", "A", 57), c("1ª", "Ré", "D", 62))),
            Afinacao("Rio Abaixo", listOf(c("5ª", "Sol", "G", 55, 43), c("4ª", "Ré", "D", 62, 50), c("3ª", "Sol", "G", 55, 67), c("2ª", "Si", "B", 59), c("1ª", "Ré", "D", 62))),
        ),
    ),
    Instrumento(
        "cavaco", "Cavaquinho", "4 cordas", false,
        listOf(
            Afinacao("Padrão", listOf(c("4ª", "Ré", "D", 62), c("3ª", "Sol", "G", 67), c("2ª", "Si", "B", 71), c("1ª", "Ré", "D", 74))),
            // "Natural": a 1ª corda em Mi, como as quatro cordas mais finas do violão (D-G-B-E)
            Afinacao("Natural (Ré-Sol-Si-Mi)", listOf(c("4ª", "Ré", "D", 62), c("3ª", "Sol", "G", 67), c("2ª", "Si", "B", 71), c("1ª", "Mi", "E", 76))),
        ),
    ),
    Instrumento(
        "ukulele", "Ukulele", "4 cordas", false,
        listOf(
            // Padrão (soprano, concerto e tenor): Sol-Dó-Mi-Lá com o Sol da 4ª corda agudo, acima do Dó (392 Hz)
            Afinacao("Padrão (Sol agudo)", listOf(c("4ª", "Sol", "G", 67), c("3ª", "Dó", "C", 60), c("2ª", "Mi", "E", 64), c("1ª", "Lá", "A", 69))),
            // "Low G": a 4ª corda uma oitava abaixo (196 Hz), mais grave que o Dó; os desenhos dos acordes são os mesmos
            Afinacao("Sol grave (Low G)", listOf(c("4ª", "Sol", "G", 55), c("3ª", "Dó", "C", 60), c("2ª", "Mi", "E", 64), c("1ª", "Lá", "A", 69))),
        ),
    ),
)

fun frequencia(midi: Int, la: Int = 440): Double = la * 2.0.pow((midi - 69) / 12.0)

private fun centsAte(freq: Double, midi: Int, la: Int) = 1200 * log2(freq / frequencia(midi, la))

/**
 * Desvio em cents da frequência para a corda. Com [soNome] compara só o nome da nota;
 * sem ele aceita uma oitava de erro. Para escolher a corda e medir o desvio, use [avaliar].
 */
fun desvio(freq: Double, corda: Corda, la: Int, soNome: Boolean): Double {
    var melhor = Double.MAX_VALUE
    for (m in corda.alvos) {
        var cents = centsAte(freq, m, la)
        if (soNome || abs(cents) > 700) {
            cents %= 1200.0
            if (cents > 600) cents -= 1200
            if (cents < -600) cents += 1200
        }
        if (abs(cents) < abs(melhor)) melhor = cents
    }
    return melhor
}

/** Resultado de [avaliar]: qual corda está soando e quantos cents ela está fora. */
data class Avaliacao(val corda: Int, val cents: Double)

/** Quanto custa (em cents) supor que o detector leu uma oitava acima (fundamental fraca). */
const val CUSTO_OITAVA = 100.0

/** Vantagem da corda que já está escolhida, para a escolha não ficar pulando. */
const val VANTAGEM_ATUAL = 60.0

/**
 * Mede a frequência contra uma corda: tenta cada nota do par e também a hipótese de o
 * detector ter lido uma oitava acima. Devolve (cents, custo); o custo serve para comparar cordas.
 */
fun medir(freq: Double, corda: Corda, la: Int): Pair<Double, Double> {
    val m = medirAlvo(freq, corda, la)
    return m.cents to m.custo
}

/** O mesmo que [medir], dizendo também qual nota do par ([midi]) ganhou: é a frequência "alvo" que a tela mostra. */
data class Medida(val cents: Double, val custo: Double, val midi: Int)

fun medirAlvo(freq: Double, corda: Corda, la: Int): Medida {
    var cents = 0.0
    var custo = Double.MAX_VALUE
    var midi = corda.midi
    for (m in corda.alvos) {
        val direto = centsAte(freq, m, la)
        if (abs(direto) < custo) { custo = abs(direto); cents = direto; midi = m }
        val meio = centsAte(freq / 2, m, la)
        if (abs(meio) + CUSTO_OITAVA < custo) { custo = abs(meio) + CUSTO_OITAVA; cents = meio; midi = m }
    }
    return Medida(cents, custo, midi)
}

// ---------------------------------------------------------------------------------------------
// Modo livre (qualquer nota): a nota mais perto na escala de 12 notas iguais, a partir do Lá de referência

/** Nomes das 12 notas, de Dó a Si, como no resto do app ("Sol#" vira "Sol♯" na tela e "Sol sustenido" na voz). */
val NOTAS = listOf("Dó", "Dó#", "Ré", "Ré#", "Mi", "Fá", "Fá#", "Sol", "Sol#", "Lá", "Lá#", "Si")

/** As mesmas notas em cifra (C, C#, D...), como aparecem nas músicas. */
val LETRAS = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

fun nomeDaNota(midi: Int): String = NOTAS[Math.floorMod(midi, 12)]
fun letraDaNota(midi: Int): String = LETRAS[Math.floorMod(midi, 12)]

/** Oitava como nas cifras e afinadores: Lá 440 Hz é A4, a 6ª corda do violão (Mi 82 Hz) é E2. */
fun oitavaDe(midi: Int): Int = Math.floorDiv(midi, 12) - 1

/** Nota mais perto (MIDI) da frequência e quantos cents ela está fora (de −50 a +50). */
fun notaMaisPerto(freq: Double, la: Int = 440): Pair<Int, Double> {
    val exato = 69 + 12 * log2(freq / la)
    val midi = exato.roundToInt()
    return midi to (exato - midi) * 100
}

/**
 * Faixa do modo livre: de Ré♯1 (39 Hz, abaixo do Mi do baixo) a Dó6 (1047 Hz, onde o filtro de chiado do
 * microfone começa a cortar). Passa-alta a 32 Hz, só para tirar o ronco.
 */
fun faixaLivre(la: Int = 440): Faixa = Faixa(frequencia(27, la), frequencia(84, la) * 1.03, 32.0)

/** "110,2 Hz": uma casa depois da vírgula, como se escreve no Brasil. */
fun hzTexto(f: Double): String {
    if (f.isNaN() || f <= 0) return "— Hz"
    val d = (f * 10).roundToInt()
    return "${d / 10},${d % 10} Hz"
}

/** Para o leitor de tela: "110 vírgula 2 hertz". */
fun hzFalado(f: Double): String {
    if (f.isNaN() || f <= 0) return "sem frequência"
    val d = (f * 10).roundToInt()
    return if (d % 10 == 0) "${d / 10} hertz" else "${d / 10} vírgula ${d % 10} hertz"
}

/** Nível do som (RMS de 0 a 1 depois do filtro) na escala da tela: −60 dB não mexe a corda, −20 dB mexe tudo. */
fun nivelNaTela(rms: Float): Float {
    if (rms <= 0f) return 0f
    val db = 20 * kotlin.math.log10(rms.toDouble())
    return ((db + 60) / 40).toFloat().coerceIn(0f, 1f)
}

/**
 * Diz qual corda está soando e o desvio dela.
 * - No modo manual, mede só a corda [atual].
 * - No automático, escolhe a corda mais perto, com vantagem para a [atual] (não pula à toa)
 *   e, em empate (cordas de mesma nota, comum na viola), prefere uma ainda não [afinadas].
 * Compara frequências de verdade, não só o nome: o Mi grave e o Mi agudo do violão são cordas diferentes.
 */
fun avaliar(freq: Double, cordas: List<Corda>, la: Int, atual: Int, automatico: Boolean, afinadas: Set<Int> = emptySet()): Avaliacao {
    val a = atual.coerceIn(0, cordas.size - 1)
    if (!automatico) return Avaliacao(a, medir(freq, cordas[a], la).first)
    var melhor = a
    var menor = Double.MAX_VALUE
    var cents = 0.0
    cordas.forEachIndexed { i, cd ->
        val (ct, custo0) = medir(freq, cd, la)
        var custo = custo0
        if (i == a) custo -= VANTAGEM_ATUAL
        if (i in afinadas) custo += 5.0
        if (custo < menor) { menor = custo; melhor = i; cents = ct }
    }
    return Avaliacao(melhor, cents)
}

fun centsTexto(c: Double): String {
    val r = c.roundToInt()
    return if (r > 0) "+$r" else "$r"
}

private val ORDINAIS = listOf("primeira", "segunda", "terceira", "quarta", "quinta", "sexta")

/** "5ª" vira "quinta", para a voz ler direito. */
fun ordinal(numero: String): String {
    val n = numero.takeWhile { it.isDigit() }.toIntOrNull() ?: return numero
    return ORDINAIS.getOrNull(n - 1) ?: numero
}

private val ORDINAIS_M = listOf("primeiro", "segundo", "terceiro", "quarto", "quinto", "sexto")

/** "3ª" vira "terceiro" (os pares da viola: "o terceiro par"). */
fun ordinalMasculino(numero: String): String {
    val n = numero.takeWhile { it.isDigit() }.toIntOrNull() ?: return numero
    return ORDINAIS_M.getOrNull(n - 1) ?: numero
}

/** Nome da nota como se fala: "Sol#" vira "Sol sustenido", "Sib" vira "Si bemol" (a voz e o leitor de tela). */
fun notaFalada(nome: String): String = nome.replace("#", " sustenido").replace(Regex("(?<=[a-zà-ú])b$"), " bemol")

/** Nome da nota para ler na tela: "Sol#" vira "Sol♯" (o "#" parecia jogo da velha). */
fun notaVisivel(nome: String): String = nome.replace('#', '♯')

/** Como a voz chama a corda: "a corda Mi" ou, na viola, "o terceiro par, Sol sustenido". */
fun cordaFalada(cd: Corda, emPares: Boolean): String =
    if (emPares) "o ${ordinalMasculino(cd.numero)} par, ${notaFalada(cd.nome)}" else "a corda ${notaFalada(cd.nome)}"

/** Frases da voz do afinador (sem "#": o motor de voz lia "cerquilha"). */
object Falas {
    /** [faixa] é quanto falta ([faixaDoDesvio]): 0 só um pouquinho, 1 um pouco, 2 bastante. */
    fun ajustar(grave: Boolean, cd: Corda, emPares: Boolean, faixa: Int = 1): String {
        val quanto = when (faixa) {
            0 -> "só um pouquinho"
            2 -> "mais"
            else -> "um pouco"
        }
        return "${if (grave) "Aperte" else "Solte"} $quanto ${cordaFalada(cd, emPares)}."
    }

    fun afinada(cd: Corda, emPares: Boolean): String =
        if (emPares) "${cordaFalada(cd, true).replaceFirstChar { it.uppercase() }}, afinado." else "Corda ${notaFalada(cd.nome)} afinada."

    fun proxima(cd: Corda, emPares: Boolean): String =
        if (emPares) "Agora, ${cordaFalada(cd, true)}." else "Agora, a ${ordinal(cd.numero)} corda, ${notaFalada(cd.nome)}."

    const val TUDO = "Tudo afinado. Bom som!"

    /** Modo livre: sem nome de corda (pode ser qualquer instrumento). */
    fun ajustarLivre(grave: Boolean, nota: String, faixa: Int = 1): String {
        val quanto = when (faixa) {
            0 -> "só um pouquinho"
            2 -> "mais"
            else -> "um pouco"
        }
        return "${notaFalada(nota)}: ${if (grave) "aperte" else "solte"} $quanto."
    }

    fun afinadaLivre(nota: String): String = "${notaFalada(nota)} afinado."
}
