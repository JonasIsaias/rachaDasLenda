package com.jonasisaias.racha

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import com.jonasisaias.racha.dados.Dados
import com.jonasisaias.racha.dados.Jogo
import com.jonasisaias.racha.dados.Lado
import com.jonasisaias.racha.dados.Narracao
import com.jonasisaias.racha.dados.Racha
import com.jonasisaias.racha.dados.Regras
import com.jonasisaias.racha.dados.Textos
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Mantém a partida viva com a tela apagada: placar e tempo na notificação, aviso de um minuto
 * e alarme no fim. Os avisos usam o despertador do Android, que acorda o celular na hora.
 */
class ServicoJogo : Service() {
    private val escopo = MainScope()
    private var alarme: Job? = null
    /** Fim já avisado, para não tocar duas vezes. */
    private var avisado: Long? = null
    private var acordado: PowerManager.WakeLock? = null

    private val app get() = application as RachaApp
    private val avisos get() = getSystemService(NotificationManager::class.java)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ativo = true
        avisos.createNotificationChannel(
            NotificationChannel(CANAL_JOGO, "Partida em andamento", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        avisos.createNotificationChannel(
            NotificationChannel(CANAL_FIM, "Fim do tempo", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val banco = app.banco
        val r = banco.dados.atual
        val jogo = r?.jogo
        // O Android exige a notificação mesmo quando o serviço vai parar em seguida.
        mostrar(if (r != null && jogo != null) notificacao(banco.dados, r, jogo) else encerrada())
        if (r == null || jogo == null) {
            cancelarAlarmes(this)
            pararAlarme()
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ALTERNAR -> banco.mudar { d -> d.comJogo { Regras.alternarCronometro(it, System.currentTimeMillis()) } }
            MAIS_UM -> {
                pararAlarme()
                banco.mudar { d -> d.comJogo { Regras.maisUmMinuto(it, d.config, System.currentTimeMillis()) } }
            }
            PARAR -> pararAlarme()
            UM_MINUTO -> avisarUmMinuto(banco.dados)
            FIM -> {
                avisarFim(banco.dados)
                mostrar(notificacao(banco.dados, r, jogo))
            }
            else -> if (Regras.acabou(banco.dados.config, jogo, System.currentTimeMillis()) == null) pararAlarme()
        }
        banco.dados.atual?.jogo?.let { agendar(banco.dados, it) }
        return START_STICKY
    }

    private fun mostrar(n: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(ID_JOGO, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID_JOGO, n)
        }
    }

    private fun encerrada() = Notification.Builder(this, CANAL_JOGO)
        .setSmallIcon(R.drawable.ic_notificacao).setContentTitle("Partida encerrada").build()

    private fun placar(r: Racha, j: Jogo) =
        "${j.placar(Lado.A)} x ${j.placar(Lado.B)} · ${r.time(j.timeA)?.nome ?: "Time A"} e ${r.time(j.timeB)?.nome ?: "Time B"}"

    private fun notificacao(d: Dados, r: Racha, j: Jogo): Notification {
        val agora = System.currentTimeMillis()
        val rodando = j.ligadoEm != null
        val falta = Regras.duracaoMs(d.config, j) - j.decorridoMs(agora)
        val regressivo = d.config.fimPorTempo
        val texto = when {
            regressivo && falta <= 0 -> "Tempo esgotado"
            !rodando -> "Pausado em ${Textos.relogio(if (regressivo) falta + 999 else j.decorridoMs(agora))}"
            else -> "Bola rolando"
        }
        return Notification.Builder(this, CANAL_JOGO)
            .setSmallIcon(R.drawable.ic_notificacao)
            .setColor(getColor(R.color.fundo_icone))
            .setContentTitle(placar(r, j))
            .setContentText(texto)
            .setContentIntent(abrirApp())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_STOPWATCH)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .apply {
                if (rodando && (!regressivo || falta > 0)) {
                    setShowWhen(true)
                    setUsesChronometer(true)
                    setChronometerCountDown(regressivo)
                    setWhen(if (regressivo) agora + falta else agora - j.decorridoMs(agora))
                } else {
                    setShowWhen(false)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                }
            }
            .addAction(acao(if (rodando) "Pausar" else "Continuar", ALTERNAR))
            .build()
    }

    private fun acao(titulo: String, acao: String) =
        Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_notificacao), titulo, pendente(this, acao)).build()

    private fun abrirApp() = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    // ---------- Avisos ----------

    @SuppressLint("MissingPermission")
    private fun agendar(d: Dados, j: Jogo) {
        cancelarAlarmes(this)
        val agora = System.currentTimeMillis()
        val fim = Regras.fimPrevisto(d.config, j, agora) ?: return
        val despertador = getSystemService(AlarmManager::class.java)
        val exato = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || despertador.canScheduleExactAlarms()
        if (fim > agora) {
            if (exato) despertador.setAlarmClock(AlarmManager.AlarmClockInfo(fim, abrirApp()), pendente(this, FIM))
            else despertador.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fim, pendente(this, FIM))
        }
        if (fim - agora > 61_000) {
            val hora = fim - 60_000
            if (exato) despertador.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, hora, pendente(this, UM_MINUTO))
            else despertador.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, hora, pendente(this, UM_MINUTO))
        }
    }

    private fun avisarUmMinuto(d: Dados) {
        val falta = (Regras.fimPrevisto(d.config, d.atual?.jogo ?: return, System.currentTimeMillis()) ?: return) - System.currentTimeMillis()
        if (falta !in 30_000..75_000) return
        Log.i("Racha", "Aviso de um minuto")
        segurarAcordado(15_000)
        if (d.config.avisoSonoro) vibrar(longArrayOf(0, 250, 150, 250))
        if (d.config.narracao) app.narrador.falar(Narracao.UM_MINUTO)
    }

    private fun avisarFim(d: Dados) {
        val r = d.atual ?: return
        val j = r.jogo ?: return
        val agora = System.currentTimeMillis()
        val fim = Regras.fimPrevisto(d.config, j, agora) ?: return
        // O relógio fino pode disparar um instante antes.
        if (fim - agora > 1500) return
        val chave = (j.ligadoEm ?: 0) + Regras.duracaoMs(d.config, j)
        if (avisado == chave) return
        avisado = chave
        Log.i("Racha", "Alarme de fim do tempo")
        segurarAcordado(60_000)
        avisos.notify(
            ID_FIM,
            Notification.Builder(this, CANAL_FIM)
                .setSmallIcon(R.drawable.ic_notificacao)
                .setColor(getColor(R.color.fundo_icone))
                .setContentTitle("Acabou o tempo!")
                .setContentText(placar(r, j))
                .setContentIntent(abrirApp())
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(acao("Parar alarme", PARAR))
                .addAction(acao("Mais 1 minuto", MAIS_UM))
                .build(),
        )
        alarme?.cancel()
        alarme = escopo.launch {
            if (d.config.avisoSonoro) {
                vibrar(longArrayOf(0, 1200))
                tom(1200)
            }
            if (d.config.narracao) {
                app.narrador.falar(Narracao.fimDoTempo(r))
                delay(5000)
            }
            // Com o app aberto a tela já avisa; no bolso, insiste por uns 25 segundos.
            var vezes = 0
            while (d.config.avisoSonoro && !telaAberta && vezes++ < 14) {
                vibrar(longArrayOf(0, 700))
                tom(900)
                delay(900)
            }
            soltar()
        }
    }

    private suspend fun tom(ms: Int) {
        val gerador = runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 100) }.getOrNull()
        try {
            gerador?.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, ms)
            delay(ms.toLong())
        } finally {
            gerador?.release()
        }
    }

    private fun vibrar(padrao: LongArray) {
        runCatching { getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createWaveform(padrao, -1)) }
    }

    private fun pararAlarme() {
        alarme?.cancel()
        alarme = null
        avisos.cancel(ID_FIM)
        soltar()
    }

    private fun segurarAcordado(ms: Long) {
        soltar()
        acordado = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "racha:aviso").apply { acquire(ms) }
    }

    private fun soltar() {
        acordado?.let { if (it.isHeld) it.release() }
        acordado = null
    }

    override fun onDestroy() {
        ativo = false
        pararAlarme()
        escopo.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CANAL_JOGO = "partida"
        private const val CANAL_FIM = "fim"
        private const val ID_JOGO = 1
        private const val ID_FIM = 2
        private const val ATUALIZAR = "atualizar"
        private const val ALTERNAR = "alternar"
        private const val MAIS_UM = "mais_um"
        private const val PARAR = "parar"
        private const val UM_MINUTO = "um_minuto"
        private const val FIM = "fim"

        private var ativo = false

        /** A MainActivity informa quando está na frente. */
        var telaAberta = false

        private fun Dados.comJogo(f: (Jogo) -> Jogo) =
            copy(atual = atual?.let { r -> r.copy(jogo = r.jogo?.let(f)) })

        private fun pendente(ctx: Context, acao: String): PendingIntent = PendingIntent.getForegroundService(
            ctx, 0, Intent(ctx, ServicoJogo::class.java).setAction(acao),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun cancelarAlarmes(ctx: Context) {
            val despertador = ctx.getSystemService(AlarmManager::class.java)
            despertador.cancel(pendente(ctx, FIM))
            despertador.cancel(pendente(ctx, UM_MINUTO))
        }

        /** Deixa a notificação e os alarmes de acordo com a partida atual. */
        fun sincronizar(ctx: Context) {
            val emJogo = (ctx.applicationContext as RachaApp).banco.dados.atual?.jogo != null
            if (!emJogo && !ativo) return
            try {
                ctx.startForegroundService(Intent(ctx, ServicoJogo::class.java).setAction(ATUALIZAR))
            } catch (e: IllegalStateException) {
                Log.w("Racha", "O Android não deixou iniciar o cronômetro agora", e)
            }
        }

        fun silenciar(ctx: Context) {
            if (ativo) ctx.startService(Intent(ctx, ServicoJogo::class.java).setAction(PARAR))
        }
    }
}
