package com.jonasisaias.racha.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jonasisaias.racha.AppVM
import com.jonasisaias.racha.dados.Regras
import com.jonasisaias.racha.dados.Textos
import com.jonasisaias.racha.dados.Time

@Composable
fun TelaTimes(vm: AppVM, irPara: (Aba) -> Unit) {
    val d = vm.dados
    val r = d.atual
    val ctx = LocalContext.current
    var movendo by remember { mutableStateOf<String?>(null) }
    var editando by remember { mutableStateOf<Time?>(null) }

    if (r == null || (r.times.isEmpty() && r.presentes.isEmpty())) {
        Vazio("Nenhum time ainda", "Marque quem veio hoje e sorteie os times.", "Ver jogadores") {
            irPara(Aba.JOGADORES)
        }
        return
    }
    val semTime = r.presentes.filter { id -> r.times.none { id in it.jogadores } }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Toque em um jogador para trocar de time.", style = MaterialTheme.typography.bodyMedium)
        }
        if (semTime.isNotEmpty()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Sem time", fontWeight = FontWeight.Bold)
                        semTime.forEach { id -> LinhaJogador(d.nome(id)) { movendo = id } }
                    }
                }
            }
        }
        items(r.times, key = { it.id }) { t ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Bolinha(t.cor)
                        Text(
                            t.nome,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Text("${t.jogadores.size}/${d.config.jogadoresLinha}")
                        IconButton(onClick = { editando = t }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Editar ${t.nome}")
                        }
                    }
                    t.jogadores.forEach { id -> LinhaJogador(d.nome(id)) { movendo = id } }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { vm.mudarRacha(Regras::adicionarTime) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Adicionar time") }
                if (r.times.isNotEmpty()) {
                    Button(
                        onClick = { compartilhar(ctx, Textos.times(d, r)) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Compartilhar times") }
                }
            }
        }
    }

    movendo?.let { id ->
        val origem = r.times.firstOrNull { id in it.jogadores }?.id
        val destinos = r.times.filter { it.id != origem }.map { t ->
            Opcao("${t.nome} (${t.jogadores.size}/${d.config.jogadoresLinha})") {
                vm.mudarRacha { Regras.moverJogador(it, id, t.id) }
                movendo = null
            }
        }
        val tirar = if (origem == null) emptyList() else listOf(
            Opcao("Deixar sem time") {
                vm.mudarRacha { Regras.moverJogador(it, id, null) }
                movendo = null
            },
        )
        Escolher("${d.nome(id)} vai para...", destinos + tirar, { movendo = null }, "Adicione um time primeiro")
    }

    editando?.let { t ->
        var nome by remember(t.id) { mutableStateOf(t.nome) }
        val jogando = r.jogo?.let { it.timeA == t.id || it.timeB == t.id } == true
        AlertDialog(
            onDismissRequest = { editando = null },
            title = { Text("Editar time") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nome,
                        onValueChange = { nome = it.take(20) },
                        label = { Text("Nome do time") },
                        singleLine = true,
                    )
                    OutlinedButton(onClick = {
                        val cor = ((r.time(t.id)?.cor ?: t.cor) + 1) % Regras.TOTAL_CORES
                        vm.mudarRacha { x ->
                            x.copy(times = x.times.map { if (it.id == t.id) it.copy(cor = cor) else it })
                        }
                    }) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Bolinha(r.time(t.id)?.cor ?: t.cor)
                            Text("Trocar cor")
                        }
                    }
                    if (!jogando) {
                        TextButton(onClick = {
                            vm.mudarRacha { Regras.removerTime(it, t.id) }
                            editando = null
                        }) { Text("Excluir time", color = MaterialTheme.colorScheme.error) }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = nome.isNotBlank(),
                    onClick = {
                        vm.mudarRacha { x ->
                            x.copy(times = x.times.map { if (it.id == t.id) it.copy(nome = nome.trim()) else it })
                        }
                        editando = null
                    },
                ) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { editando = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun LinhaJogador(nome: String, aoClicar: () -> Unit) {
    Text(
        nome,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.fillMaxWidth().clickable(onClick = aoClicar).padding(vertical = 12.dp),
    )
}
