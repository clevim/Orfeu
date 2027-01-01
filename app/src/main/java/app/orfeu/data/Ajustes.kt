package app.orfeu.data

import android.content.Context
import app.orfeu.tuner.Afinacao
import app.orfeu.tuner.INSTRUMENTOS
import app.orfeu.tuner.Instrumento
import app.orfeu.tuner.afinacaoDe
import app.orfeu.tuner.instrumentoValido
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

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
    /**
     * instrumento dos desenhos: 0 violão, 1 viola caipira, 2 cavaquinho, 3 ukulele (índice em INSTRUMENTOS, a mesma
     * ordem do afinador). Instrumento desligado (o cavaquinho, por enquanto) é lido como violão.
     */
    val instrumentoAcordes: Int = 0,
    /** afinação da viola nos desenhos (índice nas afinações da viola do afinador) */
    val afinacaoViola: Int = 0,
    /** afinação do cavaquinho nos desenhos: 0 Padrão (Ré-Sol-Si-Ré), 1 Natural (Ré-Sol-Si-Mi) */
    val afinacaoCavaco: Int = 0,
    /** afinação do ukulele nos desenhos: 0 Padrão (Sol agudo), 1 Sol grave (Low G); os desenhos são os mesmos */
    val afinacaoUkulele: Int = 0,
    /** a dica "Vire o celular de lado" já apareceu uma vez (não aparece mais) */
    val dicaVirarVista: Boolean = false,
    /**
     * a pessoa já escolheu o tema nos Ajustes ("Modo claro"); enquanto for false, o app segue o tema
     * do Android (claro/escuro do sistema)
     */
    val temaEscolhido: Boolean = false,
    /** procurar versão nova sozinho (uma vez por dia) e, no Wi-Fi, já baixar; instalar sempre pede confirmação */
    val atualizarSozinho: Boolean = true,
    /** quando procurou versão nova pela última vez (ms desde 1970); 0 = nunca */
    val ultimaChecagem: Long = 0L,
    /** versão em que a pessoa tocou "Depois" no aviso do Início (Lancamento.chave) e quando */
    val adiadaChave: String = "",
    val adiadaEm: Long = 0L,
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
    val velocidadeV2 = intPreferencesKey("velocidadeV2")
    val letra = intPreferencesKey("letra")
    val verAcordes = booleanPreferencesKey("verAcordes")
    val instrumentoAcordes = intPreferencesKey("instrumentoAcordes")
    val afinacaoViola = intPreferencesKey("afinacaoViola")
    val afinacaoCavaco = intPreferencesKey("afinacaoCavaco")
    val afinacaoUkulele = intPreferencesKey("afinacaoUkulele")
    val dicaVirarVista = booleanPreferencesKey("dicaVirarVista")
    val temaEscolhido = booleanPreferencesKey("temaEscolhido")
    val atualizarSozinho = booleanPreferencesKey("atualizarSozinho")
    val ultimaChecagem = longPreferencesKey("ultimaChecagem")
    val adiadaChave = stringPreferencesKey("adiadaChave")
    val adiadaEm = longPreferencesKey("adiadaEm")
}


/**
 * Valor inicial do instrumento e da afinação da viola dos desenhos: o que o afinador gravou
 * (prefs "afinador": instrumento e afinação, na mesma ordem). Sem nada gravado, violão.
 */
internal object DoAfinador {
    /** Quantos instrumentos e afinações existem (iguais ao afinador: tuner/Instrumentos.kt). */
    val N_INSTRUMENTOS: Int get() = INSTRUMENTOS.size
    const val N_AFINACOES_VIOLA = 3
    const val N_AFINACOES_CAVACO = 2
    const val N_AFINACOES_UKULELE = 2
    /** Índices em INSTRUMENTOS (a ordem nunca muda). */
    const val VIOLA = 1
    const val CAVACO = 2
    const val UKULELE = 3

    /**
     * Afinação guardada para cada instrumento: o afinador grava "afinacao_<id>" a cada troca; gravações
     * antigas só têm "afinacao" (do instrumento que estava aberto), que vale só para ele.
     * [guardada] é o valor de "afinacao_<id>" (null se não houver).
     */
    fun afinacaoDoInstrumento(alvo: Int, instrumentoAtual: Int, afinacaoAtual: Int, guardada: Int?): Int {
        val n = when (alvo) { VIOLA -> N_AFINACOES_VIOLA; CAVACO -> N_AFINACOES_CAVACO; UKULELE -> N_AFINACOES_UKULELE; else -> 1 }
        val v = guardada ?: if (alvo == instrumentoAtual) afinacaoAtual else 0
        return v.coerceIn(0, n - 1)
    }

    /** Instrumento guardado pelo afinador (desligado ou fora da lista vira o violão) e a afinação da viola. */
    fun inicial(instrumento: Int, afinacao: Int): Pair<Int, Int> {
        val i = instrumentoValido(instrumento)
        val a = if (i == VIOLA) afinacao.coerceIn(0, N_AFINACOES_VIOLA - 1) else 0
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
            val gravado = p.getInt("instrumento", 0)
            val i = instrumentoValido(gravado)
            val viola = DoAfinador.afinacaoDoInstrumento(DoAfinador.VIOLA, gravado, p.getInt("afinacao", 0), p.getInt("afinacao_viola", -1).takeIf { it >= 0 })
            return i to viola
        }

    /** Afinação do cavaquinho gravada pelo afinador. */
    private val cavacoDoAfinador: Int
        get() {
            val p = ctx.getSharedPreferences("afinador", Context.MODE_PRIVATE)
            return DoAfinador.afinacaoDoInstrumento(DoAfinador.CAVACO, p.getInt("instrumento", 0), p.getInt("afinacao", 0), p.getInt("afinacao_cavaco", -1).takeIf { it >= 0 })
        }

    /** Afinação do ukulele gravada pelo afinador. */
    private val ukuleleDoAfinador: Int
        get() {
            val p = ctx.getSharedPreferences("afinador", Context.MODE_PRIVATE)
            return DoAfinador.afinacaoDoInstrumento(DoAfinador.UKULELE, p.getInt("instrumento", 0), p.getInt("afinacao", 0), p.getInt("afinacao_ukulele", -1).takeIf { it >= 0 })
        }

    val fluxo: Flow<Ajustes> = ctx.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { ler(it) }
        .distinctUntilChanged()

    suspend fun salvar(a: Ajustes) {
        gravando { ctx.dataStore.edit { p -> escrever(p, a) } }
    }

    /** Muda a partir do valor gravado agora (dois toques rápidos não se perdem). */
    suspend fun mudar(f: (Ajustes) -> Ajustes) {
        gravando { ctx.dataStore.edit { p -> escrever(p, f(ler(p))) } }
    }

    /**
     * Celular sem espaço ou arquivo de ajustes estragado: o edit do DataStore lança IOException, e a tela chama
     * mudar() num launch sem tratamento (o app fechava ao tocar num ajuste). Fica o ajuste de antes.
     */
    private suspend fun gravando(bloco: suspend () -> Unit) {
        try {
            bloco()
        } catch (e: IOException) {
        }
    }

    private fun ler(p: Preferences) = Ajustes(
        fonte = Tamanhos.fonteGravada(p[K.fonte], p[K.fonteV2]),
        claro = p[K.claro] ?: false,
        contraste = p[K.contraste] ?: false,
        voz = p[K.voz] ?: true,
        la = (p[K.la] ?: 440).coerceIn(Tamanhos.LA_MIN, Tamanhos.LA_MAX),
        automatico = p[K.automatico] ?: true,
        velocidade = Tamanhos.velocidadeGravada(p[K.velocidade], p[K.velocidadeV2]),
        letra = (p[K.letra] ?: 0).coerceIn(0, Tamanhos.letraApp.size - 1),
        verAcordes = p[K.verAcordes] ?: false,
        // cavaquinho guardado com o interruptor desligado: lido como violão (o valor gravado não é apagado)
        instrumentoAcordes = instrumentoValido(p[K.instrumentoAcordes] ?: doAfinador.first),
        afinacaoViola = (p[K.afinacaoViola] ?: doAfinador.second).coerceIn(0, DoAfinador.N_AFINACOES_VIOLA - 1),
        afinacaoCavaco = (p[K.afinacaoCavaco] ?: cavacoDoAfinador).coerceIn(0, DoAfinador.N_AFINACOES_CAVACO - 1),
        afinacaoUkulele = (p[K.afinacaoUkulele] ?: ukuleleDoAfinador).coerceIn(0, DoAfinador.N_AFINACOES_UKULELE - 1),
        dicaVirarVista = p[K.dicaVirarVista] ?: false,
        // quem já tinha ligado o modo claro numa versão antiga conta como escolha feita
        temaEscolhido = p[K.temaEscolhido] ?: (p[K.claro] == true),
        atualizarSozinho = p[K.atualizarSozinho] ?: true,
        ultimaChecagem = (p[K.ultimaChecagem] ?: 0L).coerceAtLeast(0L),
        adiadaChave = p[K.adiadaChave] ?: "",
        adiadaEm = (p[K.adiadaEm] ?: 0L).coerceAtLeast(0L),
    )

    private fun escrever(p: MutablePreferences, a: Ajustes) {
        p[K.fonteV2] = a.fonte.coerceIn(0, Tamanhos.cifraSp.size - 1)
        p.remove(K.fonte)
        p[K.claro] = a.claro
        p[K.contraste] = a.contraste
        p[K.voz] = a.voz
        p[K.la] = a.la.coerceIn(Tamanhos.LA_MIN, Tamanhos.LA_MAX)
        p[K.automatico] = a.automatico
        p[K.velocidadeV2] = a.velocidade.coerceIn(Tamanhos.VEL_MIN, Tamanhos.VEL_MAX)
        p.remove(K.velocidade)
        p[K.letra] = a.letra.coerceIn(0, Tamanhos.letraApp.size - 1)
        p[K.verAcordes] = a.verAcordes
        p[K.dicaVirarVista] = a.dicaVirarVista
        p[K.temaEscolhido] = a.temaEscolhido
        p[K.atualizarSozinho] = a.atualizarSozinho
        p[K.ultimaChecagem] = a.ultimaChecagem.coerceAtLeast(0L)
        p[K.adiadaChave] = a.adiadaChave.take(80)
        p[K.adiadaEm] = a.adiadaEm.coerceAtLeast(0L)
        // Enquanto a pessoa não escolher, o instrumento dos desenhos segue o do afinador: só grava quando
        // já havia escolha ou quando é diferente do afinador (salvar outro ajuste não congela o instrumento).
        val (instAf, afinAf) = doAfinador
        val inst = instrumentoValido(a.instrumentoAcordes)
        val afin = a.afinacaoViola.coerceIn(0, DoAfinador.N_AFINACOES_VIOLA - 1)
        if (K.instrumentoAcordes in p || inst != instAf) p[K.instrumentoAcordes] = inst
        if (K.afinacaoViola in p || afin != afinAf) p[K.afinacaoViola] = afin
        val cav = a.afinacaoCavaco.coerceIn(0, DoAfinador.N_AFINACOES_CAVACO - 1)
        if (K.afinacaoCavaco in p || cav != cavacoDoAfinador) p[K.afinacaoCavaco] = cav
        val uke = a.afinacaoUkulele.coerceIn(0, DoAfinador.N_AFINACOES_UKULELE - 1)
        if (K.afinacaoUkulele in p || uke != ukuleleDoAfinador) p[K.afinacaoUkulele] = uke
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
    const val VEL_MAX = 16
    const val VEL_PADRAO = 5
    /** Na escala nova entraram 2 velocidades mais devagar no começo: o número antigo anda 2 casas. */
    const val VEL_DESLOCA_V2 = 2

    /**
     * Velocidade gravada. [nova] é o número já na escala de 16; [antiga] é o de antes (1 a 10), que anda
     * [VEL_DESLOCA_V2] casas para continuar rolando igual. Sem nada gravado, a padrão.
     */
    fun velocidadeGravada(antiga: Int?, nova: Int?): Int = when {
        nova != null -> nova
        antiga != null -> antiga + VEL_DESLOCA_V2
        else -> VEL_PADRAO
    }.coerceIn(VEL_MIN, VEL_MAX)
}

// ---------------------------------------------------------------------------------------------
// Leitura dos ajustes dos desenhos de acordes (cifra, página da música, vídeo com a cifra)

/** Instrumento dos desenhos dos acordes (o do afinador, enquanto a pessoa não escolher outro). */
val Ajustes.instrumentoDosAcordes: Instrumento
    get() = INSTRUMENTOS[instrumentoAcordes.coerceIn(0, INSTRUMENTOS.size - 1)]

/** Índice da afinação guardada para o instrumento [instrumento] (viola, cavaquinho e ukulele têm mais de uma; violão, uma só). */
fun Ajustes.indiceAfinacao(instrumento: Int): Int = when (INSTRUMENTOS.getOrNull(instrumento)?.id) {
    "viola" -> afinacaoViola
    "cavaco" -> afinacaoCavaco
    "ukulele" -> afinacaoUkulele
    else -> 0
}

/** O mesmo ajuste com a afinação [indice] guardada para o instrumento [instrumento]. */
fun Ajustes.comAfinacao(instrumento: Int, indice: Int): Ajustes = when (INSTRUMENTOS.getOrNull(instrumento)?.id) {
    "viola" -> copy(afinacaoViola = indice)
    "cavaco" -> copy(afinacaoCavaco = indice)
    "ukulele" -> copy(afinacaoUkulele = indice)
    else -> this
}

/** Índice da afinação do instrumento dos desenhos (o que [afinacaoDe] e a faixa de desenhos pedem). */
val Ajustes.afinacaoIndiceDosAcordes: Int get() = indiceAfinacao(instrumentoAcordes)

/** Afinação dos desenhos: a escolhida para o instrumento (viola: Cebolão etc.; cavaquinho: Padrão ou Natural). */
val Ajustes.afinacaoDosAcordes: Afinacao
    get() = afinacaoDe(instrumentoAcordes, afinacaoIndiceDosAcordes)

/** Notas (MIDI) das cordas dos desenhos, da mais grave para a mais aguda: o que [app.orfeu.music.Formas.forma] pede. */
val Ajustes.notasDosAcordes: List<Int> get() = afinacaoDosAcordes.cordas.map { it.midi }

/**
 * Título da faixa de desenhos: "Acordes para violão", "Acordes para viola caipira · Cebolão em Mi",
 * "Acordes para cavaquinho · Natural (Ré-Sol-Si-Mi)". A afinação "Padrão" do cavaquinho não aparece.
 */
fun tituloDosAcordes(inst: Instrumento, af: Afinacao): String =
    "Acordes para ${inst.nome.lowercase()}" + if (inst.afinacoes.size > 1 && (inst.emPares || af != inst.afinacoes[0])) " · ${af.nome}" else ""

/** O mesmo título, pelos índices (instrumento em [INSTRUMENTOS] e afinação dele). */
fun tituloDosAcordes(instrumento: Int, afinacao: Int): String =
    tituloDosAcordes(INSTRUMENTOS[instrumento.coerceIn(0, INSTRUMENTOS.size - 1)], afinacaoDe(instrumento, afinacao))

val Ajustes.tituloDosAcordes: String get() = tituloDosAcordes(instrumentoDosAcordes, afinacaoDosAcordes)
