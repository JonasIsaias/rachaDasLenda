package com.jonasisaias.racha.ui

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jonasisaias.racha.AppVM
import com.jonasisaias.racha.R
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

    val quadra = rememberGraphicsLayer()
    val tela = rememberGraphicsLayer()
    val topo = WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding() + 72.dp
    val base = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + if (configurando) 0.dp else 92.dp

    Box(Modifier.fillMaxSize()) {
        // Tudo que passa por baixo das barras é gravado, para o vidro delas refratar.
        Box(Modifier.fillMaxSize().gravarEm(tela)) {
            FundoQuadra(Modifier.gravarEm(quadra))
            CompositionLocalProvider(
                LocalQuadra provides quadra,
                LocalMargens provides PaddingValues(top = topo, bottom = base),
            ) {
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
            // Escurece as pontas para a hora e os botões do sistema continuarem legíveis.
            Box(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().height(topo)
                    .background(Brush.verticalGradient(listOf(Noite, Noite.copy(alpha = 0.7f), Color.Transparent))),
            )
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(maxOf(base, 48.dp))
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Noite.copy(alpha = 0.8f), Noite))),
            )
        }
        Row(
            Modifier.align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .fillMaxWidth()
                .height(60.dp)
                .vidro(tela, 30.dp, TintaBarra, desfoque = 11.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (configurando) {
                IconButton(onClick = { configurando = false }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                }
            } else {
                Image(
                    painterResource(R.drawable.escudo),
                    contentDescription = null,
                    modifier = Modifier.padding(start = 10.dp).height(48.dp),
                )
            }
            Text(
                if (configurando) "Configurações" else "Racha das Lendas",
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!configurando) {
                IconButton(onClick = { configurando = true }) {
                    Icon(Icons.Filled.Settings, contentDescription = "Configurações")
                }
            }
        }
        if (!configurando) {
            BarraAbas(
                aba,
                { aba = it },
                Modifier.align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .fillMaxWidth()
                    .height(70.dp)
                    .vidro(tela, 35.dp, TintaBarra, desfoque = 11.dp),
            )
        }
        SnackbarHost(mensagens, Modifier.align(Alignment.BottomCenter).padding(bottom = base))
    }
}

/** Abas com uma gota de vidro que desliza até a escolhida. */
@Composable
private fun BarraAbas(atual: Aba, aoEscolher: (Aba) -> Unit, modifier: Modifier) {
    val posicao by animateFloatAsState(
        atual.ordinal.toFloat(),
        spring(dampingRatio = 0.7f, stiffness = 380f),
        label = "aba",
    )
    Row(
        modifier.drawBehind {
            val largura = size.width / Aba.entries.size
            val folga = 5.dp.toPx()
            val canto = Offset(posicao * largura + folga, folga)
            val gota = Size(largura - folga * 2, size.height - folga * 2)
            val raio = CornerRadius(gota.height / 2)
            drawRoundRect(Color(0x33FFFFFF), canto, gota, raio)
            drawRoundRect(
                Brush.verticalGradient(listOf(Color(0x99FFFFFF), Color(0x1AFFFFFF))),
                canto, gota, raio, style = Stroke(1.dp.toPx()),
            )
        }.selectableGroup(),
    ) {
        Aba.entries.forEach { a ->
            val cor = if (a == atual) Ouro else Creme
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                    .selectable(a == atual, role = Role.Tab) { aoEscolher(a) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(a.icone, contentDescription = null, tint = cor)
                Text(
                    a.titulo,
                    color = cor, fontFamily = Barlow, fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp, lineHeight = 16.sp, maxLines = 1,
                )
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
