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
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jonasisaias.racha.AppVM
import com.jonasisaias.racha.dados.Racha
import com.jonasisaias.racha.dados.Textos

@Composable
fun TelaHistorico(vm: AppVM) {
    val d = vm.dados
    val ctx = LocalContext.current
    var aberto by remember { mutableStateOf<String?>(null) }
    var excluindo by remember { mutableStateOf<Racha?>(null) }

    if (d.historico.isEmpty()) {
        Vazio("Sem histórico", "Os rachas aparecem aqui depois de encerrados.")
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(d.historico.asReversed(), key = { it.id }) { r ->
            Card(Modifier.fillMaxWidth().clickable { aberto = if (aberto == r.id) null else r.id }) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(Textos.data(r.data), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${r.partidas.size} ${if (r.partidas.size == 1) "partida" else "partidas"}")
                    if (r.mvp != null) Text("🏆 MVP: ${d.nome(r.mvp)}")
                    if (r.bagre != null) Text("🐟 Bagre: ${d.nome(r.bagre)}")
                    if (aberto == r.id) {
                        r.partidas.forEach { p ->
                            Text(
                                "${Textos.hora(p.data)}  ${Textos.placar(p)}",
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                            p.gols.forEach { g -> Text("⚽ ${Textos.gol(d, g)}") }
                        }
                        Row {
                            TextButton(onClick = { compartilhar(ctx, Textos.resumo(d, r)) }) { Text("Compartilhar") }
                            TextButton(onClick = { excluindo = r }) {
                                Text("Excluir", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
    excluindo?.let { r ->
        Confirmar(
            "Excluir racha de ${Textos.data(r.data)}?",
            "Os gols e vitórias desse dia saem do ranking. Não dá para desfazer.",
            "Excluir",
            { excluindo = null },
        ) { vm.mudar { x -> x.copy(historico = x.historico.filter { it.id != r.id }) } }
    }
}
