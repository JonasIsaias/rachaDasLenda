package com.jonasisaias.racha.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jonasisaias.racha.AppVM
import com.jonasisaias.racha.dados.Config
import com.jonasisaias.racha.dados.Dados
import com.jonasisaias.racha.dados.RegraEmpate

@Composable
fun TelaConfig(vm: AppVM) {
    val c = vm.dados.config
    var restaurar by remember { mutableStateOf<Pair<Dados, String>?>(null) }
    fun mudar(f: (Config) -> Config) = vm.mudar { it.copy(config = f(it.config)) }

    val salvarBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) vm.exportar(uri) }
    val abrirBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) restaurar = vm.lerBackup(uri) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(margensLista()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CartaoVidro {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Titulo("Fim da partida")
                Chave("Acabar por tempo", c.fimPorTempo) { v -> mudar { it.copy(fimPorTempo = v) } }
                if (c.fimPorTempo) {
                    Numero("Duração", "${c.duracaoMin} min", c.duracaoMin, 1..90) { v -> mudar { it.copy(duracaoMin = v) } }
                }
                Chave("Acabar por gols", c.fimPorGols) { v -> mudar { it.copy(fimPorGols = v) } }
                if (c.fimPorGols) {
                    Numero("Gols para vencer", "${c.limiteGols}", c.limiteGols, 1..20) { v -> mudar { it.copy(limiteGols = v) } }
                }
                if (c.fimPorTempo && c.fimPorGols) Text("Vale o que acontecer primeiro.", style = MaterialTheme.typography.bodySmall)
                Text("O tempo e o placar ficam na notificação, mesmo com a tela bloqueada.", style = MaterialTheme.typography.bodySmall)
                Chave("Som e vibração no fim do tempo", c.avisoSonoro) { v -> mudar { it.copy(avisoSonoro = v) } }
            }
        }
        CartaoVidro {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Titulo("Narração")
                Chave("Falar gols, placar e falta 1 minuto", c.narracao) { v -> mudar { it.copy(narracao = v) } }
                Text("Usa o volume de mídia. Dá para ligar numa caixa de som.", style = MaterialTheme.typography.bodySmall)
                if (c.narracao) BotaoVidro(onClick = vm::testarVoz, modifier = Modifier.fillMaxWidth()) { Text("Testar voz") }
            }
        }
        CartaoVidro {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Titulo("Quando empatar")
                RegraEmpate.entries.forEach { regra ->
                    Row(
                        Modifier.fillMaxWidth().clickable { mudar { it.copy(regraEmpate = regra) } },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = regra == c.regraEmpate,
                            onClick = { mudar { it.copy(regraEmpate = regra) } },
                        )
                        Column {
                            Text(regra.titulo, style = MaterialTheme.typography.bodyLarge)
                            Text(regra.descricao, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        CartaoVidro {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Titulo("Quem vence")
                Numero(
                    "Limite de vitórias seguidas",
                    if (c.limiteVitorias == 0) "Sem limite" else "${c.limiteVitorias}",
                    c.limiteVitorias,
                    0..20,
                ) { v -> mudar { it.copy(limiteVitorias = v) } }
            }
        }
        CartaoVidro {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Titulo("Times")
                Numero("Jogadores na linha", "${c.jogadoresLinha}", c.jogadoresLinha, 1..10) { v ->
                    mudar { it.copy(jogadoresLinha = v) }
                }
                Text("O goleiro é fixo e não entra na conta.", style = MaterialTheme.typography.bodySmall)
                Chave("Nível automático no sorteio", c.nivelAutomatico) { v -> mudar { it.copy(nivelAutomatico = v) } }
                Text(
                    if (c.nivelAutomatico) "O nível muda sozinho com vitórias, gols e assistências."
                    else "O sorteio usa o nível que você deu a cada jogador.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        CartaoVidro {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Titulo("Backup")
                BotaoVidro(
                    onClick = { salvarBackup.launch("racha-das-lendas.json") },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Salvar backup") }
                BotaoVidro(
                    onClick = { abrirBackup.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Restaurar backup") }
            }
        }
    }

    restaurar?.let { (novo, texto) ->
        Confirmar(
            "Restaurar backup?",
            "Tudo que está no app será trocado pelo backup: ${novo.jogadores.size} jogadores e ${novo.historico.size} rachas.",
            "Restaurar",
            { restaurar = null },
        ) { vm.restaurar(texto) }
    }
}

@Composable
private fun Chave(texto: String, ligado: Boolean, aoMudar: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { aoMudar(!ligado) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = ligado, onCheckedChange = aoMudar)
    }
}

@Composable
private fun Numero(texto: String, exibido: String, valor: Int, faixa: IntRange, aoMudar: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(texto, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        BotaoVidro(onClick = { aoMudar(valor - 1) }, enabled = valor > faixa.first) { Text("−", style = MaterialTheme.typography.titleLarge) }
        Text(
            exibido,
            Modifier.widthIn(min = 56.dp),
            color = Ouro,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        BotaoVidro(onClick = { aoMudar(valor + 1) }, enabled = valor < faixa.last) { Text("+", style = MaterialTheme.typography.titleLarge) }
    }
}
