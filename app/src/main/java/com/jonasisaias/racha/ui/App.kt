package com.jonasisaias.racha.ui

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.jonasisaias.racha.AppVM
import com.jonasisaias.racha.dados.Regras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

enum class Aba(val titulo: String, val icone: ImageVector) {
    JOGO("Jogo", Icons.Filled.PlayArrow),
    TIMES("Times", Icons.AutoMirrored.Filled.List),
    JOGADORES("Jogadores", Icons.Filled.Person),
    RANKING("Ranking", Icons.Filled.Star),
    HISTORICO("Histórico", Icons.Filled.DateRange),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(vm: AppVM) {
    var aba by rememberSaveable { mutableStateOf(Aba.JOGO) }
    var configurando by rememberSaveable { mutableStateOf(false) }
    val mensagens = remember { SnackbarHostState() }
    val ctx = LocalContext.current
    val view = LocalView.current
    val jogo = vm.dados.atual?.jogo
    val config = vm.dados.config

    // Avisa uma vez quando o tempo acaba, em qualquer aba.
    LaunchedEffect(jogo?.ligadoEm, jogo?.acumuladoMs, jogo?.prorrogacaoMs, config) {
        if (jogo?.ligadoEm != null && config.fimPorTempo) {
            val falta = Regras.duracaoMs(config, jogo) - jogo.decorridoMs(System.currentTimeMillis())
            if (falta > 0) {
                delay(falta)
                if (config.avisoSonoro) apitar(ctx)
            }
        }
    }
    val emJogo = jogo != null
    DisposableEffect(emJogo) {
        view.keepScreenOn = emJogo
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(vm.aviso) {
        vm.aviso?.let {
            mensagens.showSnackbar(it)
            vm.aviso = null
        }
    }
    BackHandler(enabled = configurando || aba != Aba.JOGO) {
        if (configurando) configurando = false else aba = Aba.JOGO
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (configurando) "Configurações" else "Racha das Lendas") },
                navigationIcon = {
                    if (configurando) {
                        IconButton(onClick = { configurando = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                        }
                    }
                },
                actions = {
                    if (!configurando) {
                        IconButton(onClick = { configurando = true }) {
                            Icon(Icons.Filled.Settings, contentDescription = "Configurações")
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (!configurando) {
                NavigationBar {
                    Aba.entries.forEach { a ->
                        NavigationBarItem(
                            selected = a == aba,
                            onClick = { aba = a },
                            icon = { Icon(a.icone, contentDescription = null) },
                            label = { Text(a.titulo, maxLines = 1) },
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(mensagens) },
    ) { margem ->
        Box(Modifier.fillMaxSize().padding(margem)) {
            if (configurando) {
                TelaConfig(vm)
            } else {
                when (aba) {
                    Aba.JOGO -> TelaJogo(vm, irPara = { aba = it })
                    Aba.TIMES -> TelaTimes(vm, irPara = { aba = it })
                    Aba.JOGADORES -> TelaJogadores(vm, irPara = { aba = it })
                    Aba.RANKING -> TelaRanking(vm)
                    Aba.HISTORICO -> TelaHistorico(vm)
                }
            }
        }
    }
}

private suspend fun apitar(ctx: Context) = withContext(Dispatchers.Default) {
    runCatching {
        ctx.getSystemService(Vibrator::class.java)
            ?.vibrate(VibrationEffect.createOneShot(1200, VibrationEffect.DEFAULT_AMPLITUDE))
    }
    runCatching {
        val tom = ToneGenerator(AudioManager.STREAM_ALARM, 100)
        try {
            tom.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 1500)
            delay(1600)
        } finally {
            tom.release()
        }
    }
}
