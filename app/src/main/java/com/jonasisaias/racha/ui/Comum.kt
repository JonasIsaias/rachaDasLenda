package com.jonasisaias.racha.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.jonasisaias.racha.R

fun compartilhar(ctx: Context, texto: String) {
    val envio = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto)
    ctx.startActivity(Intent.createChooser(envio, "Compartilhar racha"))
}


/** Espaço ocupado pelas barras de vidro, por baixo das quais o conteúdo rola. */
val LocalMargens = compositionLocalOf { PaddingValues() }

@Composable
fun margensLista(): PaddingValues {
    val m = LocalMargens.current
    return PaddingValues(16.dp, m.calculateTopPadding() + 12.dp, 16.dp, m.calculateBottomPadding() + 16.dp)
}

@Composable
fun Titulo(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.titleLarge,
        color = Ouro,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
fun Vazio(titulo: String, texto: String, botao: String? = null, aoClicar: () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(R.drawable.escudo), contentDescription = null, modifier = Modifier.height(150.dp))
        Text(titulo, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(texto, textAlign = TextAlign.Center)
        if (botao != null) Button(onClick = aoClicar) { Text(botao) }
    }
}

@Composable
fun Confirmar(titulo: String, texto: String, acao: String, aoFechar: () -> Unit, aoConfirmar: () -> Unit) {
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { DesfocarAtras(); Text(titulo) },
        text = { Text(texto) },
        confirmButton = { TextButton(onClick = { aoFechar(); aoConfirmar() }) { Text(acao) } },
        dismissButton = { TextButton(onClick = aoFechar) { Text("Cancelar") } },
    )
}

/** Botão secundário, translúcido. */
@Composable
fun BotaoVidro(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val brilho = Brush.linearGradient(listOf(Color(0x80FFFFFF), Color(0x1AFFFFFF), Color(0x4DFFFFFF)))
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0x1FFFFFFF), contentColor = Creme),
        border = BorderStroke(1.dp, brilho),
        content = content,
    )
}

/** Desfoca a tela atrás do diálogo (Android 12+). Deve ficar dentro do diálogo. */
@Composable
fun DesfocarAtras() {
    val janela = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect {
        if (janela != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            janela.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            janela.attributes = janela.attributes.apply { blurBehindRadius = 40 }
        }
    }
}

class Opcao(val texto: String, val aoEscolher: () -> Unit)

/** Lista de botões grandes, com rolagem, para tocar com pressa na beira da quadra. */
@Composable
fun Escolher(titulo: String, opcoes: List<Opcao>, aoFechar: () -> Unit, vazio: String = "Ninguém disponível") {
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { DesfocarAtras(); Text(titulo) },
        text = {
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (opcoes.isEmpty()) Text(vazio)
                opcoes.forEach { o ->
                    BotaoVidro(
                        onClick = o.aoEscolher,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text(o.texto, style = MaterialTheme.typography.titleMedium) }
                }
            }
        },
        confirmButton = { TextButton(onClick = aoFechar) { Text("Cancelar") } },
    )
}
