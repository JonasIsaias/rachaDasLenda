package com.jonasisaias.racha.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jonasisaias.racha.AppVM
import com.jonasisaias.racha.dados.Carreira
import com.jonasisaias.racha.dados.Jogador
import com.jonasisaias.racha.dados.Regras
import kotlin.math.roundToInt

@Composable
fun TelaJogadores(vm: AppVM, irPara: (Aba) -> Unit, abrirPerfil: (String) -> Unit) {
    val d = vm.dados
    val niveis = remember(d) { Carreira.niveis(d) }
    val racha = d.atual
    val presentes = racha?.presentes.orEmpty()
    var novo by remember { mutableStateOf(false) }
    var editando by remember { mutableStateOf<Jogador?>(null) }
    var confirmarSorteio by remember { mutableStateOf(false) }

    fun sortear() {
        vm.sortear()
        irPara(Aba.TIMES)
    }

    if (d.ativos.isEmpty()) {
        Vazio(
            "Cadastre a galera",
            "Só quem joga na linha. O goleiro é fixo e não precisa de nome.",
            "Adicionar jogador",
        ) { novo = true }
    } else {
        Column(Modifier.fillMaxSize().padding(top = LocalMargens.current.calculateTopPadding())) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BotaoVidro(onClick = { novo = true }, modifier = Modifier.weight(1f)) { Text("Adicionar") }
                Button(
                    onClick = { if (racha?.times.isNullOrEmpty()) sortear() else confirmarSorteio = true },
                    enabled = presentes.size >= 2 && racha?.jogo == null,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text("Sortear times") }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${presentes.size} de ${d.ativos.size} presentes",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (presentes.size < d.ativos.size) {
                    TextButton(onClick = {
                        vm.mudarRacha { r -> d.ativos.fold(r) { x, j -> Regras.marcarPresenca(x, j.id, true) } }
                    }) { Text("Marcar todos") }
                }
            }
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, LocalMargens.current.calculateBottomPadding() + 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(d.ativos, key = { it.id }) { j ->
                    val aqui = j.id in presentes
                    val nivel = niveis[j.id] ?: 3.0
                    val estrelas = nivel.roundToInt()
                    val alternar = { vm.mudarRacha { Regras.marcarPresenca(it, j.id, !aqui) } }
                    Row(
                        Modifier.fillMaxWidth()
                            .vidro(LocalQuadra.current, 22.dp, if (aqui) Color(0x8C1F6B40) else TintaCartao)
                            .clickable { alternar() }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = aqui, onCheckedChange = { alternar() })
                        Box(
                            Modifier.clip(CircleShape)
                                .clickable(onClickLabel = "Ver perfil") { abrirPerfil(j.id) }
                                .semantics { contentDescription = "Perfil de ${j.nome}" }
                                .padding(4.dp),
                        ) { Avatar(j) }
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text(j.nome, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "★".repeat(estrelas) + "☆".repeat(5 - estrelas) + "  ${nivelEmTexto(nivel)}",
                                color = Ouro,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.semantics { contentDescription = "Nível ${nivelEmTexto(nivel)} de 5" },
                            )
                        }
                        IconButton(onClick = { editando = j }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Editar ${j.nome}")
                        }
                    }
                }
            }
        }
    }

    if (novo) DialogoJogador(vm, null) { novo = false }
    editando?.let { j -> DialogoJogador(vm, j) { editando = null } }
    if (confirmarSorteio) {
        Confirmar(
            "Sortear de novo?",
            "Os times atuais serão trocados e a classificação dos times recomeça. Os gols de hoje continuam valendo.",
            "Sortear",
            { confirmarSorteio = false },
        ) { sortear() }
    }
}

@Composable
private fun DialogoJogador(vm: AppVM, jogador: Jogador?, aoFechar: () -> Unit) {
    var nome by remember { mutableStateOf(jogador?.nome.orEmpty()) }
    var nivel by remember { mutableStateOf(jogador?.nivel ?: 3) }
    var erro by remember { mutableStateOf<String?>(null) }
    var removendo by remember { mutableStateOf(false) }

    if (removendo && jogador != null) {
        Confirmar(
            "Remover ${jogador.nome}?",
            "Ele sai da lista, mas os gols dele continuam no histórico.",
            "Remover",
            { removendo = false },
        ) {
            vm.removerJogador(jogador.id)
            aoFechar()
        }
        return
    }

    AlertDialog(
        onDismissRequest = aoFechar,
        title = { DesfocarAtras(); Text(if (jogador == null) "Novo jogador" else "Editar jogador") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it.take(30); erro = null },
                    label = { Text("Nome ou apelido") },
                    singleLine = true,
                    isError = erro != null,
                    supportingText = { Text(erro.orEmpty()) },
                )
                Text(
                    if (vm.dados.config.nivelAutomatico) "Nível de partida (opcional). Depois o app ajusta sozinho."
                    else "Nível, para equilibrar o sorteio",
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { n ->
                        FilterChip(selected = n == nivel, onClick = { nivel = n }, label = { Text("$n") })
                    }
                }
                if (jogador != null) {
                    TextButton(onClick = { removendo = true }) {
                        Text("Remover jogador", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Row {
                if (jogador == null) {
                    TextButton(onClick = {
                        erro = vm.salvarJogador(null, nome, nivel)
                        if (erro == null) {
                            nome = ""
                            nivel = 3
                        }
                    }) { Text("Salvar e novo") }
                }
                TextButton(onClick = {
                    erro = vm.salvarJogador(jogador?.id, nome, nivel)
                    if (erro == null) aoFechar()
                }) { Text("Salvar") }
            }
        },
        dismissButton = { TextButton(onClick = aoFechar) { Text("Fechar") } },
    )
}
