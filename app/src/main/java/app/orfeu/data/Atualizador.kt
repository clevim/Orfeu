package app.orfeu.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import app.orfeu.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Em que pé está a atualização (a tela dos Ajustes e o aviso do Início mostram o mesmo estado). */
sealed interface EstadoAtualizacao {
    /** Versão de que o estado fala (null: nenhuma ainda). */
    val lancamento: Lancamento? get() = null

    data object Parado : EstadoAtualizacao
    data object Procurando : EstadoAtualizacao
    /** Já tem a última. [l] é a versão publicada (para "Ver novidades"); [aviso] explica um caso especial. */
    data class EmDia(val l: Lancamento?, val aviso: String = "") : EstadoAtualizacao { override val lancamento get() = l }
    data class Nova(val l: Lancamento) : EstadoAtualizacao { override val lancamento get() = l }
    data class Baixando(val l: Lancamento, val feito: Long, val total: Long) : EstadoAtualizacao {
        override val lancamento get() = l
        /** 0 a 100; -1 sem o tamanho */
        val porcento: Int get() = if (total > 0) ((feito * 100) / total).toInt().coerceIn(0, 100) else -1
    }
    /** Baixada e conferida, esperando a pessoa tocar em "Instalar". */
    data class Pronta(val l: Lancamento, val arquivo: File) : EstadoAtualizacao { override val lancamento get() = l }
    /** Falta a permissão "Instalar apps desconhecidos" para o Orfeu. */
    data class PedirPermissao(val l: Lancamento, val arquivo: File) : EstadoAtualizacao { override val lancamento get() = l }
    /** O Android está perguntando (ou vai perguntar) se pode instalar. [pedido] reabre a pergunta. */
    data class Confirmar(val l: Lancamento, val arquivo: File, val pedido: Intent?) : EstadoAtualizacao { override val lancamento get() = l }
    /** Versão assinada com outra chave: só instala desinstalando antes. */
    data class OutraAssinatura(val l: Lancamento) : EstadoAtualizacao { override val lancamento get() = l }
    data class Erro(val motivo: String, val l: Lancamento? = null, val podeTentar: Boolean = true) : EstadoAtualizacao {
        override val lancamento get() = l
    }
}

/**
 * O atualizador do Orfeu: pergunta ao GitHub pela última versão, baixa o APK, confere (pacote, versão e a
 * mesma assinatura do app instalado) e entrega ao instalador do Android, que sempre pede a confirmação.
 * Nada aqui pode fechar o app: todo erro vira [EstadoAtualizacao.Erro].
 */
object Atualizador {
    private val _estado = MutableStateFlow<EstadoAtualizacao>(EstadoAtualizacao.Parado)
    val estado: StateFlow<EstadoAtualizacao> = _estado.asStateFlow()

    /** true: a versão nova foi achada pela procura automática (o Início mostra o aviso). */
    private val _doInicio = MutableStateFlow(false)
    /** O aviso do Início vale para este estado? (Só o que veio da procura automática ou de um "Atualizar" lá.) */
    val doInicio: StateFlow<Boolean> = _doInicio.asStateFlow()

    // Preguiçoso: só existe quando alguém pede para procurar (a tela pode ler o estado antes disso).
    private val escopo by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    private var trabalho: Job? = null
    private var iniciado = false

    val canal: Canal get() = Atualizacao.canal(BuildConfig.APPLICATION_ID)
    val versaoInstalada: String get() = BuildConfig.VERSION_NAME.substringBefore('-')
    val commitInstalado: String get() = BuildConfig.COMMIT

    private fun pasta(ctx: Context) = File(ctx.cacheDir, "atualizacao")

    private fun ocupado() = trabalho?.isActive == true

    /**
     * Roda [bloco] sem deixar nenhum erro fechar o app (só o cancelamento passa). [quieto]: o que a procura
     * automática faz sozinha; se der erro, volta para [quieto] sem mostrar nada.
     */
    private fun rodar(quieto: EstadoAtualizacao? = null, bloco: suspend () -> Unit) {
        if (ocupado()) return
        trabalho = escopo.launch {
            try {
                bloco()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _estado.value = quieto ?: EstadoAtualizacao.Erro(motivoDe(e), _estado.value.lancamento)
            }
        }
    }

    private fun motivoDe(e: Throwable): String = when {
        e is ErroAtualizacao -> e.message.orEmpty()
        e is IOException && (e.message.orEmpty().contains("ENOSPC") || e.message.orEmpty().contains("No space", ignoreCase = true)) ->
            "Falta espaço no celular para baixar a versão nova. Libere um pouco de espaço e tente de novo."
        e is IOException -> "Sem internet ou a conexão caiu. Confira o Wi-Fi ou os dados móveis e tente de novo."
        else -> "Algo deu errado ao atualizar. Tente de novo mais tarde."
    }

    // ------------------------------------------------------------------ ao abrir o app

    /**
     * Chamado uma vez ao abrir o app: limpa downloads velhos e, se já passou o intervalo, procura em segundo
     * plano (sem segurar a abertura). Com "Atualizar sozinho" ligado e no Wi-Fi, já baixa a versão nova.
     */
    fun aoAbrir(ctx: Context, repo: AjustesRepo) {
        if (iniciado) return
        iniciado = true
        val app = ctx.applicationContext
        rodar(quieto = EstadoAtualizacao.Parado) {
                withContext(Dispatchers.IO) { limpar(app) }
                val a = repo.fluxo.first()
                val agora = System.currentTimeMillis()
                if (!Atualizacao.deveProcurar(a.ultimaChecagem, agora)) return@rodar
                val l = try {
                    Atualizacao.consultar(canal)
                } catch (e: ErroAtualizacao) {
                    // O GitHub respondeu (com erro): conta como procura feita, para não insistir.
                    repo.mudar { it.copy(ultimaChecagem = agora) }
                    return@rodar
                }
                repo.mudar { it.copy(ultimaChecagem = agora) }
                val d = Atualizacao.decidir(canal, versaoInstalada, commitInstalado, l)
                if (d !is Decisao.Oferecer || _estado.value !is EstadoAtualizacao.Parado) return@rodar
                _doInicio.value = true
                val nova = EstadoAtualizacao.Nova(d.l)
                _estado.value = nova
                val avisar = Atualizacao.deveAvisar(d.l.chave, a.adiadaChave, a.adiadaEm, agora)
                if (Atualizacao.baixarSozinho(canal, a.atualizarSozinho, wifi(app), avisar)) {
                    // Download sozinho: se falhar (Wi-Fi caiu), volta a oferecer sem mostrar erro.
                    try {
                        baixar(app, d.l, instalarNoFim = false)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        _estado.value = nova
                    }
                }
        }
    }

    /** Apaga pedaços e APKs que não servem mais (versão já instalada, teste, download parado no meio). */
    private fun limpar(ctx: Context) {
        val p = pasta(ctx)
        p.listFiles()?.forEach { f -> if (!Atualizacao.manterArquivo(f.name, versaoInstalada, canal)) f.delete() }
        // Sessões de instalação esquecidas (o Android cancelou ou a pessoa saiu no meio).
        runCatching {
            val pi = ctx.packageManager.packageInstaller
            for (s in pi.mySessions) runCatching { pi.abandonSession(s.sessionId) }
        }
    }

    /** Está no Wi-Fi (ou outra rede sem franquia)? */
    fun wifi(ctx: Context): Boolean = runCatching {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val cap = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }.getOrDefault(false)

    // ------------------------------------------------------------------ ações da tela

    /** "Buscar atualização" dos Ajustes. */
    fun procurar(ctx: Context, mudar: (((Ajustes) -> Ajustes) -> Unit)? = null) {
        val app = ctx.applicationContext
        val antes = _estado.value
        // Já baixada ou esperando a pessoa: não joga fora o que já foi feito.
        if (antes is EstadoAtualizacao.Pronta || antes is EstadoAtualizacao.Confirmar || antes is EstadoAtualizacao.PedirPermissao) return
        // A procura automática ainda perguntando ao GitHub (sem nada na tela): dá lugar à da pessoa.
        if (ocupado() && antes is EstadoAtualizacao.Parado) trabalho?.cancel()
        rodar {
            _doInicio.value = false
            _estado.value = EstadoAtualizacao.Procurando
            val l = Atualizacao.consultar(canal)
            val agora = System.currentTimeMillis()
            runCatching { mudar?.invoke { it.copy(ultimaChecagem = agora) } }
            _estado.value = when (val d = Atualizacao.decidir(canal, versaoInstalada, commitInstalado, l)) {
                is Decisao.Oferecer -> {
                    val pronto = File(pasta(app), Atualizacao.nomeArquivo(d.l))
                    if (pronto.exists() && (d.l.apk?.tamanho ?: 0L).let { it <= 0 || it == pronto.length() }) EstadoAtualizacao.Pronta(d.l, pronto)
                    else EstadoAtualizacao.Nova(d.l)
                }
                is Decisao.EmDia -> EstadoAtualizacao.EmDia(d.l)
                is Decisao.SemApk -> EstadoAtualizacao.EmDia(d.l, "A versão ${d.l.nomeCurto} acabou de sair e ainda está sendo preparada. Tente de novo daqui a alguns minutos.")
                is Decisao.NaoSei -> EstadoAtualizacao.EmDia(null, d.motivo)
            }
        }
    }

    /** "Baixar e instalar" / "Atualizar": baixa (se preciso), confere e chama o instalador. */
    fun atualizar(ctx: Context, doInicio: Boolean = false) {
        val app = ctx.applicationContext
        if (doInicio) _doInicio.value = true
        when (val e = _estado.value) {
            is EstadoAtualizacao.Nova -> rodar { baixar(app, e.l, instalarNoFim = true) }
            is EstadoAtualizacao.Erro -> if (e.l != null) rodar { baixar(app, e.l, instalarNoFim = true) } else procurar(app)
            is EstadoAtualizacao.Pronta -> rodar { instalar(app, e.l, e.arquivo) }
            is EstadoAtualizacao.PedirPermissao -> rodar { instalar(app, e.l, e.arquivo) }
            is EstadoAtualizacao.Confirmar -> {
                val p = e.pedido
                if (p == null || !abrirConfirmacao(app, p)) rodar { instalar(app, e.l, e.arquivo) }
            }
            else -> procurar(app)
        }
    }

    /** "Parar" o download. */
    fun parar() {
        val l = (_estado.value as? EstadoAtualizacao.Baixando)?.l ?: return
        trabalho?.cancel()
        _estado.value = EstadoAtualizacao.Nova(l)
    }

    /** "Depois" no Início: some até a próxima versão ou 3 dias (o download já feito fica guardado). */
    fun adiar(mudar: ((Ajustes) -> Ajustes) -> Unit, l: Lancamento) {
        val agora = System.currentTimeMillis()
        runCatching { mudar { it.copy(adiadaChave = l.chave, adiadaEm = agora) } }
    }

    /** Volta para a tela do app (depois da tela de permissão ou da pergunta do Android). */
    fun aoVoltar(ctx: Context) {
        val e = _estado.value
        if (e is EstadoAtualizacao.PedirPermissao && podeInstalar(ctx)) rodar { instalar(ctx.applicationContext, e.l, e.arquivo) }
    }

    /** Abre a tela do Android "Instalar apps desconhecidos" já no Orfeu. */
    fun abrirPermissao(ctx: Context): Boolean = runCatching {
        val i = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        true
    }.getOrDefault(false)

    fun podeInstalar(ctx: Context): Boolean = runCatching { ctx.packageManager.canRequestPackageInstalls() }.getOrDefault(false)

    // ------------------------------------------------------------------ baixar e conferir

    private suspend fun baixar(ctx: Context, l: Lancamento, instalarNoFim: Boolean) {
        val apk = l.apk ?: throw ErroAtualizacao("A versão ${l.nomeCurto} ainda não tem o arquivo para baixar. Tente mais tarde.")
        val destino = File(pasta(ctx), Atualizacao.nomeArquivo(l))
        val jaTem = destino.exists() && (apk.tamanho <= 0 || destino.length() == apk.tamanho)
        if (!jaTem) {
            _estado.value = EstadoAtualizacao.Baixando(l, 0, apk.tamanho)
            try {
                Atualizacao.baixar(apk.url, destino, apk.tamanho, { feito, total ->
                    _estado.value = EstadoAtualizacao.Baixando(l, feito, total)
                })
            } catch (e: Throwable) {
                destino.delete()
                throw e
            }
        }
        when (val v = withContext(Dispatchers.IO) { conferir(ctx, destino) }) {
            is Conferencia.Ok -> {
                _estado.value = EstadoAtualizacao.Pronta(l, destino)
                if (instalarNoFim) instalar(ctx, l, destino)
            }
            is Conferencia.OutraChave -> {
                destino.delete()
                _estado.value = EstadoAtualizacao.OutraAssinatura(l)
            }
            is Conferencia.Ruim -> {
                destino.delete()
                _estado.value = EstadoAtualizacao.Erro(v.motivo, l, podeTentar = v.podeTentar)
            }
        }
    }

    private sealed interface Conferencia {
        data object Ok : Conferencia
        data object OutraChave : Conferencia
        data class Ruim(val motivo: String, val podeTentar: Boolean = true) : Conferencia
    }

    @Suppress("DEPRECATION")
    private fun infoArquivo(pm: PackageManager, caminho: String, flags: Int): PackageInfo? =
        if (Build.VERSION.SDK_INT >= 33) pm.getPackageArchiveInfo(caminho, PackageManager.PackageInfoFlags.of(flags.toLong()))
        else pm.getPackageArchiveInfo(caminho, flags)

    @Suppress("DEPRECATION")
    private fun infoInstalado(pm: PackageManager, pacote: String, flags: Int): PackageInfo =
        if (Build.VERSION.SDK_INT >= 33) pm.getPackageInfo(pacote, PackageManager.PackageInfoFlags.of(flags.toLong()))
        else pm.getPackageInfo(pacote, flags)

    @Suppress("DEPRECATION")
    private fun codigo(p: PackageInfo): Long = if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode.toLong()

    /** Certificados atuais e histórico (rotação de chave) de um pacote. */
    @Suppress("DEPRECATION")
    private fun certificados(p: PackageInfo?): Pair<Set<String>, Set<String>> {
        if (p == null) return emptySet<String>() to emptySet()
        if (Build.VERSION.SDK_INT >= 28) {
            val s = p.signingInfo
            if (s != null) {
                val atuais = (s.apkContentsSigners ?: emptyArray()).map { Atualizacao.impressao(it.toByteArray()) }.toSet()
                val historico = if (s.hasMultipleSigners()) emptySet()
                else (s.signingCertificateHistory ?: emptyArray()).map { Atualizacao.impressao(it.toByteArray()) }.toSet()
                if (atuais.isNotEmpty()) return atuais to historico
            }
        }
        return (p.signatures ?: emptyArray()).map { Atualizacao.impressao(it.toByteArray()) }.toSet() to emptySet()
    }

    @Suppress("DEPRECATION")
    private val FLAGS_ASSINATURA: Int get() = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

    /** Impressão digital do certificado do app instalado (para os Ajustes mostrarem). Vazio se não der. */
    fun impressaoInstalada(ctx: Context): String = runCatching {
        certificados(infoInstalado(ctx.packageManager, ctx.packageName, FLAGS_ASSINATURA)).first.sorted().firstOrNull().orEmpty()
    }.getOrDefault("")

    /** Confere o APK baixado: é o Orfeu, é mais novo e tem a mesma assinatura do instalado. */
    private fun conferir(ctx: Context, arquivo: File): Conferencia {
        val pm = ctx.packageManager
        val novo = runCatching { infoArquivo(pm, arquivo.absolutePath, FLAGS_ASSINATURA) }.getOrNull()
            ?: runCatching { infoArquivo(pm, arquivo.absolutePath, 0) }.getOrNull()
            ?: return Conferencia.Ruim("O arquivo baixado veio estragado. Tente de novo.")
        if (novo.packageName != ctx.packageName) return Conferencia.Ruim("O arquivo baixado não é este Orfeu. Avise quem cuida do app.", podeTentar = false)
        val instalado = infoInstalado(pm, ctx.packageName, FLAGS_ASSINATURA)
        if (codigo(novo) <= codigo(instalado)) return Conferencia.Ruim("Esta versão não é mais nova que a que está no celular.", podeTentar = false)
        val (meus, _) = certificados(instalado)
        val (dele, historico) = certificados(novo)
        // Sem conseguir ler (alguns Android antigos não leem do arquivo), o próprio instalador confere.
        return if (Atualizacao.mesmaAssinatura(meus, dele, historico) == false) Conferencia.OutraChave else Conferencia.Ok
    }

    // ------------------------------------------------------------------ instalar

    private suspend fun instalar(ctx: Context, l: Lancamento, arquivo: File) {
        if (!arquivo.exists()) {
            _estado.value = EstadoAtualizacao.Nova(l)
            baixar(ctx, l, instalarNoFim = true)
            return
        }
        if (!podeInstalar(ctx)) {
            _estado.value = EstadoAtualizacao.PedirPermissao(l, arquivo)
            return
        }
        _estado.value = EstadoAtualizacao.Confirmar(l, arquivo, null)
        withContext(Dispatchers.IO) {
            val pi = ctx.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(ctx.packageName)
                setSize(arquivo.length())
            }
            val id = pi.createSession(params)
            try {
                pi.openSession(id).use { s ->
                    s.openWrite("orfeu.apk", 0, arquivo.length()).use { sai ->
                        arquivo.inputStream().use { it.copyTo(sai, 64 * 1024) }
                        s.fsync(sai)
                    }
                    val volta = Intent(ctx, ReceptorInstalacao::class.java).setPackage(ctx.packageName)
                    val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                    val pend = PendingIntent.getBroadcast(ctx, id, volta, flags)
                    s.commit(pend.intentSender)
                }
            } catch (e: Throwable) {
                runCatching { pi.abandonSession(id) }
                throw e
            }
        }
    }

    private fun abrirConfirmacao(ctx: Context, pedido: Intent): Boolean = runCatching {
        ctx.startActivity(Intent(pedido).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    /** Resposta do instalador do Android (chamada pelo [ReceptorInstalacao]). */
    internal fun resultado(ctx: Context, status: Int, pedido: Intent?, mensagem: String?) {
        val e = _estado.value
        val l = e.lancamento ?: return
        val arquivo = (e as? EstadoAtualizacao.Confirmar)?.arquivo ?: File(pasta(ctx), Atualizacao.nomeArquivo(l))
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                _estado.value = EstadoAtualizacao.Confirmar(l, arquivo, pedido)
                if (pedido != null) abrirConfirmacao(ctx, pedido)
            }
            PackageInstaller.STATUS_SUCCESS -> {
                // Normalmente o app já foi trocado e nem chega aqui; se chegar, limpa.
                arquivo.delete()
                _estado.value = EstadoAtualizacao.EmDia(l)
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                // A pessoa tocou em "Cancelar": o arquivo fica para tentar de novo sem baixar.
                _estado.value = if (arquivo.exists()) EstadoAtualizacao.Pronta(l, arquivo) else EstadoAtualizacao.Nova(l)
            }
            PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> {
                arquivo.delete()
                _estado.value = if (status == PackageInstaller.STATUS_FAILURE_CONFLICT) EstadoAtualizacao.OutraAssinatura(l)
                else EstadoAtualizacao.Erro("Esta versão não funciona neste celular (Android antigo demais).", l, podeTentar = false)
            }
            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                arquivo.delete()
                _estado.value = EstadoAtualizacao.Erro("Falta espaço no celular para instalar. Libere um pouco de espaço e tente de novo.", l)
            }
            PackageInstaller.STATUS_FAILURE_BLOCKED -> {
                _estado.value = EstadoAtualizacao.Erro("O celular bloqueou a instalação (pode ser o Play Protect ou o controle dos pais).", l)
            }
            else -> {
                arquivo.delete()
                val extra = mensagem?.takeIf { it.isNotBlank() }?.let { " (Android: ${it.take(80)})" }.orEmpty()
                _estado.value = EstadoAtualizacao.Erro("A instalação não deu certo$extra. Tente de novo.", l)
            }
        }
    }
}

/** Recebe a resposta do instalador do Android para a sessão aberta pelo [Atualizador]. */
class ReceptorInstalacao : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        try {
            val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
            val pedido: Intent? = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_INTENT)
            }
            Atualizador.resultado(context.applicationContext, status, pedido, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
        } catch (e: Throwable) {
            // Nunca fecha o app por causa da resposta do instalador.
        }
    }
}
