package com.jonasisaias.racha.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jonasisaias.racha.AppVM
import com.jonasisaias.racha.dados.Estatistica
import com.jonasisaias.racha.dados.Racha
import com.jonasisaias.racha.dados.Regras

private enum class Criterio(val titulo: String, val valor: (Estatistica) -> Int) {
    GOLS("Gols", { it.gols }),
    ASSISTENCIAS("Assistências", { it.assistencias }),
    VITORIAS("Vitórias", { it.vitorias }),
    JOGOS("Jogos", { it.jogos }),
    MVP("MVP", { it.mvps }),
    BAGRE("Bagre", { it.bagres }),
    CONTRA("Gols contra", { it.golsContra }),
}

@Composable
fun TelaRanking(vm: AppVM) {
    val d = vm.dados
    var soHoje by rememberSaveable { mutableStateOf(false) }
    var criterio by rememberSaveable { mutableStateOf(Criterio.GOLS) }
    val rachas = if (soHoje) listOfNotNull(d.atual) else d.historico + listOfNotNull(d.atual)
    val lista = remember(d, soHoje, criterio) {
        Regras.estatisticas(d, rachas)
            .filter { criterio.valor(it) > 0 }
            .sortedWith(compareByDescending<Estatistica> { criterio.valor(it) }.thenBy { it.jogos })
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !soHoje, onClick = { soHoje = false }, label = { Text("Geral") })
            FilterChip(selected = soHoje, onClick = { soHoje = true }, label = { Text("Hoje") })
        }
        if (soHoje) d.atual?.let { Classificacao(it) }
        Titulo("Jogadores")
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Criterio.entries.forEach { c ->
                FilterChip(selected = c == criterio, onClick = { criterio = c }, label = { Text(c.titulo) })
            }
        }
        if (lista.isEmpty()) Text("Nada por aqui ainda.")
        lista.forEachIndexed { i, e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}º", modifier = Modifier.width(44.dp), fontWeight = FontWeight.Bold)
                Column(Modifier.weight(1f)) {
                    Text(e.jogador.nome, style = MaterialTheme.typography.bodyLarge)
                    Text("${e.jogos} ${if (e.jogos == 1) "jogo" else "jogos"}", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "${criterio.valor(e)}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun Classificacao(r: Racha) {
    if (r.times.isEmpty()) return
    Titulo("Classificação dos times")
    Row(Modifier.fillMaxWidth()) {
        Text("Time", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        listOf("Pts", "V", "E", "D", "SG").forEach {
            Text(it, Modifier.width(38.dp), style = MaterialTheme.typography.labelLarge)
        }
    }
    Regras.classificacao(r).forEach { l ->
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Bolinha(l.time.cor)
                Text(l.time.nome, maxLines = 1)
            }
            Text("${l.pontos}", Modifier.width(38.dp), fontWeight = FontWeight.Bold)
            listOf(l.v, l.e, l.d, l.saldo).forEach { Text("$it", Modifier.width(38.dp)) }
        }
    }
}
