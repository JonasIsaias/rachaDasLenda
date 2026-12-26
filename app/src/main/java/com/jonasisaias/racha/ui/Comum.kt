package com.jonasisaias.racha.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

fun compartilhar(ctx: Context, texto: String) {
    val envio = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto)
    ctx.startActivity(Intent.createChooser(envio, "Compartilhar racha"))
}

@Composable
fun Bolinha(cor: Int) {
    Box(Modifier.size(16.dp).background(corDoTime(cor), CircleShape))
}

@Composable
fun Titulo(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
fun Vazio(titulo: String, texto: String, botao: String? = null, aoClicar: () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(titulo, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(texto, textAlign = TextAlign.Center)
        if (botao != null) Button(onClick = aoClicar) { Text(botao) }
    }
}

@Composable
fun Confirmar(titulo: String, texto: String, acao: String, aoFechar: () -> Unit, aoConfirmar: () -> Unit) {
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = { TextButton(onClick = { aoFechar(); aoConfirmar() }) { Text(acao) } },
        dismissButton = { TextButton(onClick = aoFechar) { Text("Cancelar") } },
    )
}

class Opcao(val texto: String, val aoEscolher: () -> Unit)

/** Lista de botões grandes, com rolagem, para tocar com pressa na beira da quadra. */
@Composable
fun Escolher(titulo: String, opcoes: List<Opcao>, aoFechar: () -> Unit, vazio: String = "Ninguém disponível") {
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text(titulo) },
        text = {
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (opcoes.isEmpty()) Text(vazio)
                opcoes.forEach { o ->
                    FilledTonalButton(
                        onClick = o.aoEscolher,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text(o.texto, style = MaterialTheme.typography.titleMedium) }
                }
            }
        },
        confirmButton = { TextButton(onClick = aoFechar) { Text("Cancelar") } },
    )
}
