package app.orfeu.data

import android.content.Context
import app.orfeu.tuner.Afinacao
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.Instrumento
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

data class Ajustes(
    /** tamanho da letra da cifra (índice em [Tamanhos.cifraSp]) */
    val fonte: Int = Tamanhos.FONTE_NORMAL,
    val claro: Boolean = false,
    val contraste: Boolean = false,
    val voz: Boolean = true,
    val la: Int = 440,
    val automatico: Boolean = true,
    val velocidade: Int = Tamanhos.VEL_PADRAO,
    /** tamanho das letras do app inteiro (índice em [Tamanhos.letraApp]) */
    val letra: Int = 0,
    /** mostrar os desenhos dos acordes na cifra */
    val verAcordes: Boolean = false,
    /** instrumento dos desenhos: 0 violão, 1 viola caipira, 2 cavaquinho (mesma ordem do afinador) */
    val instrumentoAcordes: Int = 0,
    /** afinação da viola nos desenhos (índice nas afinações da viola do afinador) */
    val afinacaoViola: Int = 0,
    /** a dica "Vire o celular de lado" já apareceu uma vez (não aparece mais) */
    val dicaVirarVista: Boolean = false,
)


private object K {
    /** índice antigo (18, 22, 26, 30); lido só para migrar */
    val fonte = intPreferencesKey("fonte")
    /** índice novo, com "Pequena" (16) na frente */
    val fonteV2 = intPreferencesKey("fonte2")
    val claro = booleanPreferencesKey("claro")
    val contraste = booleanPreferencesKey("contraste")
    val voz = booleanPreferencesKey("voz")
    val la = intPreferencesKey("la")
    val automatico = booleanPreferencesKey("automatico")
    val velocidade = intPreferencesKey("velocidade")
    val letra = intPreferencesKey("letra")
    val verAcordes = booleanPreferencesKey("verAcordes")
    val instrumentoAcordes = intPreferencesKey("instrumentoAcordes")
    val afinacaoViola = intPreferencesKey("afinacaoViola")
    val dicaVirarVista = booleanPreferencesKey("dicaVirarVista")
}


/**
 * Valor inicial do instrumento e da afinação da viola dos desenhos: o que o afinador gravou
 * (prefs "afinador": instrumento e afinação, na mesma ordem). Sem nada gravado, violão.
 */
internal object DoAfinador {
    /** Quantos instrumentos e afinações de viola existem (iguais ao afinador: tuner/Instrumentos.kt). */
    const val N_INSTRUMENTOS = 3
    const val N_AFINACOES_VIOLA = 3

    fun inicial(instrumento: Int, afinacao: Int): Pair<Int, Int> {
        val i = instrumento.coerceIn(0, DoAfinador.N_INSTRUMENTOS - 1)
        val a = if (i == 1) afinacao.coerceIn(0, DoAfinador.N_AFINACOES_VIOLA - 1) else 0
        return i to a
    }
}

class AjustesRepo(private val ctx: Context) {
    private companion object {
        // dentro da classe: o resto deste arquivo (Ajustes, Tamanhos, leituras) não depende do DataStore
        val Context.dataStore by preferencesDataStore(name = "ajustes")
    }

    /** Instrumento e afinação da viola gravados pelo afinador (lidos na hora: a pessoa pode ter trocado lá). */
    private val doAfinador: Pair<Int, Int>
        get() {
            val p = ctx.getSharedPreferences("afinador", Context.MODE_PRIVATE)
            return DoAfinador.inicial(p.getInt("instrumento", 0), p.getInt("afinacao", 0))
        }

    val fluxo: Flow<Ajustes> = ctx.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { ler(it) }
        .distinctUntilChanged()

    suspend fun salvar(a: Ajustes) {
        ctx.dataStore.edit { p -> escrever(p, a) }
    }

    /** Muda a partir do valor gravado agora (dois toques rápidos não se perdem). */
    suspend fun mudar(f: (Ajustes) -> Ajustes) {
        ctx.dataStore.edit { p -> escrever(p, f(ler(p))) }
    }

    private fun ler(p: Preferences) = Ajustes(
        fonte = Tamanhos.fonteGravada(p[K.fonte], p[K.fonteV2]),
        claro = p[K.claro] ?: false,
        contraste = p[K.contraste] ?: false,
        voz = p[K.voz] ?: true,
        la = (p[K.la] ?: 440).coerceIn(Tamanhos.LA_MIN, Tamanhos.LA_MAX),
        automatico = p[K.automatico] ?: true,
        velocidade = (p[K.velocidade] ?: Tamanhos.VEL_PADRAO).coerceIn(Tamanhos.VEL_MIN, Tamanhos.VEL_MAX),
        letra = (p[K.letra] ?: 0).coerceIn(0, Tamanhos.letraApp.size - 1),
        verAcordes = p[K.verAcordes] ?: false,
        instrumentoAcordes = (p[K.instrumentoAcordes] ?: doAfinador.first).coerceIn(0, DoAfinador.N_INSTRUMENTOS - 1),
        afinacaoViola = (p[K.afinacaoViola] ?: doAfinador.second).coerceIn(0, DoAfinador.N_AFINACOES_VIOLA - 1),
        dicaVirarVista = p[K.dicaVirarVista] ?: false,
    )

    private fun escrever(p: MutablePreferences, a: Ajustes) {
        p[K.fonteV2] = a.fonte.coerceIn(0, Tamanhos.cifraSp.size - 1)
        p.remove(K.fonte)
        p[K.claro] = a.claro
        p[K.contraste] = a.contraste
        p[K.voz] = a.voz
        p[K.la] = a.la.coerceIn(Tamanhos.LA_MIN, Tamanhos.LA_MAX)
        p[K.automatico] = a.automatico
        p[K.velocidade] = a.velocidade.coerceIn(Tamanhos.VEL_MIN, Tamanhos.VEL_MAX)
        p[K.letra] = a.letra.coerceIn(0, Tamanhos.letraApp.size - 1)
        p[K.verAcordes] = a.verAcordes
        p[K.dicaVirarVista] = a.dicaVirarVista
        // Enquanto a pessoa não escolher, o instrumento dos desenhos segue o do afinador: só grava quando
        // já havia escolha ou quando é diferente do afinador (salvar outro ajuste não congela o instrumento).
        val (instAf, afinAf) = doAfinador
        val inst = a.instrumentoAcordes.coerceIn(0, DoAfinador.N_INSTRUMENTOS - 1)
        val afin = a.afinacaoViola.coerceIn(0, DoAfinador.N_AFINACOES_VIOLA - 1)
        if (K.instrumentoAcordes in p || inst != instAf) p[K.instrumentoAcordes] = inst
        if (K.afinacaoViola in p || afin != afinAf) p[K.afinacaoViola] = afin
    }
}

object Tamanhos {
    val cifraSp = listOf(16, 18, 22, 26, 30)
    val nomes = listOf("Pequena", "Normal", "Grande", "Muito grande", "Enorme")
    /** índice da "Normal" (18 sp), o padrão */
    const val FONTE_NORMAL = 1

    /**
     * Tamanho da cifra gravado. [novo] é o índice já com "Pequena"; [antigo] é o de antes (0 = Normal 18),
     * que anda uma casa para continuar no mesmo tamanho. Sem nada gravado, Normal.
     */
    fun fonteGravada(antigo: Int?, novo: Int?): Int = when {
        novo != null -> novo
        antigo != null -> antigo + 1
        else -> FONTE_NORMAL
    }.coerceIn(0, cifraSp.size - 1)

    /** Aumento das letras do app inteiro, por cima do tamanho escolhido no Android. */
    val letraApp = listOf(1f, 1.15f, 1.3f)
    val nomesLetraApp = listOf("Normal", "Grande", "Muito grande")

    const val LA_MIN = 430
    const val LA_MAX = 450
    const val VEL_MIN = 1
    const val VEL_MAX = 6
    const val VEL_PADRAO = 3
}

// ---------------------------------------------------------------------------------------------
// Leitura dos ajustes dos desenhos de acordes (cifra, página da música, vídeo com a cifra)

/** Instrumento dos desenhos dos acordes (o do afinador, enquanto a pessoa não escolher outro). */
val Ajustes.instrumentoDosAcordes: Instrumento
    get() = INSTRUMENTOS[instrumentoAcordes.coerceIn(0, INSTRUMENTOS.size - 1)]

/** Afinação dos desenhos: a escolhida para a viola; violão e cavaquinho têm uma só. */
val Ajustes.afinacaoDosAcordes: Afinacao
    get() {
        val inst = instrumentoDosAcordes
        return if (inst.emPares) inst.afinacoes[afinacaoViola.coerceIn(0, inst.afinacoes.size - 1)] else inst.afinacoes[0]
    }

/** Notas (MIDI) das cordas dos desenhos, da mais grave para a mais aguda: o que [app.orfeu.music.Formas.forma] pede. */
val Ajustes.notasDosAcordes: List<Int> get() = afinacaoDosAcordes.cordas.map { it.midi }

/** Título da faixa de desenhos: "Acordes para violão", "Acordes para viola caipira · Cebolão em Mi". */
fun tituloDosAcordes(inst: Instrumento, af: Afinacao): String =
    "Acordes para ${inst.nome.lowercase()}" + if (inst.afinacoes.size > 1) " · ${af.nome}" else ""

val Ajustes.tituloDosAcordes: String get() = tituloDosAcordes(instrumentoDosAcordes, afinacaoDosAcordes)
