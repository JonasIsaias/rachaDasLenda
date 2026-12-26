package com.jonasisaias.racha.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jonasisaias.racha.AppVM
import com.jonasisaias.racha.dados.Carreira
import com.jonasisaias.racha.dados.Dados
import com.jonasisaias.racha.dados.Estatistica
import com.jonasisaias.racha.dados.Periodo
import com.jonasisaias.racha.dados.Racha
import com.jonasisaias.racha.dados.Regras

private enum class Criterio(val titulo: String, val valor: (Estatistica) -> Int) {
    PONTOS("Pontos", { it.pontos }),
    GOLS("Gols", { it.gols }),
    ASSISTENCIAS("Assistências", { it.assistencias }),
    VITORIAS("Vitórias", { it.vitorias }),
    JOGOS("Jogos", { it.jogos }),
    MVP("MVP", { it.mvps }),
    BAGRE("Bagre", { it.bagres }),
    CONTRA("Gols contra", { it.golsContra }),
}

private enum class Recorte(val titulo: String) { GERAL("Geral"), ANO("Ano"), MES("Mês"), HOJE("Hoje") }

private enum class Secao(val titulo: String) { JOGADORES("Jogadores"), DUPLAS("Duplas e rivais"), CAMPEOES("Campeões") }

@Composable
private fun <T> Fichas(opcoes: List<T>, atual: T, titulo: (T) -> String, aoEscolher: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        opcoes.forEach { o -> FilterChip(selected = o == atual, onClick = { aoEscolher(o) }, label = { Text(titulo(o)) }) }
    }
}

@Composable
fun TelaRanking(vm: AppVM, abrirPerfil: (String) -> Unit) {
    val d = vm.dados
    var secao by rememberSaveable { mutableStateOf(Secao.JOGADORES) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(margensLista()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Fichas(Secao.entries, secao, { it.titulo }) { secao = it }
        when (secao) {
            Secao.JOGADORES -> Jogadores(d, abrirPerfil)
            Secao.DUPLAS -> Duplas(d)
            Secao.CAMPEOES -> Campeoes(d, abrirPerfil)
        }
    }
}

@Composable
private fun Jogadores(d: Dados, abrirPerfil: (String) -> Unit) {
    var recorte by rememberSaveable { mutableStateOf(Recorte.GERAL) }
    var criterio by rememberSaveable { mutableStateOf(Criterio.GOLS) }
    // Quantos meses ou anos para trás.
    var volta by rememberSaveable { mutableStateOf(0) }
    val agora = remember { System.currentTimeMillis() }
    val temporada = when (recorte) {
        Recorte.ANO, Recorte.MES -> Periodo.de(agora, recorte == Recorte.MES).mover(-volta)
        else -> null
    }
    val rachas = when {
        recorte == Recorte.HOJE -> listOfNotNull(d.atual)
        temporada != null -> d.rachas.filter { temporada.contem(it) }
        else -> d.rachas
    }
    val lista = remember(d, recorte, volta, criterio) {
        val ordem = if (criterio == Criterio.PONTOS) Carreira.ordemCampeonato
        else compareByDescending<Estatistica> { criterio.valor(it) }.thenBy { it.jogos }
        Regras.estatisticas(d, rachas).filter { criterio.valor(it) > 0 }.sortedWith(ordem)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Fichas(Recorte.entries, recorte, { it.titulo }) {
            recorte = it
            volta = 0
        }
        if (temporada != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { volta++ }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Período anterior")
                }
                Text(
                    temporada.titulo.replaceFirstChar { it.uppercase() },
                    Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = Ouro, textAlign = TextAlign.Center,
                )
                IconButton(onClick = { volta-- }, enabled = volta > 0) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Próximo período")
                }
            }
        }
        if (recorte == Recorte.HOJE) d.atual?.let { Classificacao(it) }
        Fichas(Criterio.entries, criterio, { it.titulo }) { criterio = it }
        if (lista.isEmpty()) Text("Nada por aqui ainda.")
        val maior = lista.firstOrNull()?.let { criterio.valor(it) } ?: 1
        if (lista.isNotEmpty()) CartaoVidro {
            lista.forEachIndexed { i, e ->
                Row(
                    Modifier.fillMaxWidth().clickable(onClickLabel = "Ver perfil") { abrirPerfil(e.jogador.id) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Posicao(i + 1)
                    Avatar(e.jogador)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(e.jogador.nome, style = MaterialTheme.typography.titleMedium)
                        Box(Modifier.fillMaxWidth().height(5.dp).background(Color(0x26FFFFFF), CircleShape)) {
                            Box(
                                Modifier.fillMaxWidth(criterio.valor(e).toFloat() / maior).height(5.dp)
                                    .background(Ouro, CircleShape),
                            )
                        }
                        Text("${e.jogos} ${if (e.jogos == 1) "jogo" else "jogos"}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("${criterio.valor(e)}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun Duplas(d: Dados) {
    val duplas = remember(d) { Carreira.duplas(d).filter { it.vitorias > 0 }.take(5) }
    val rivais = remember(d) { Carreira.rivalidades(d).take(5) }
    if (duplas.isEmpty()) {
        Text("Aparece depois das primeiras vitórias.")
        return
    }
    Titulo("Melhores duplas")
    CartaoVidro {
        duplas.forEachIndexed { i, x ->
            LinhaPar(i, "${d.nome(x.a)} e ${d.nome(x.b)}", "${plural(x.vitorias, "vitória")} em ${plural(x.jogos, "jogo")} na mesma equipe", "${x.vitorias}")
        }
    }
    Titulo("Maiores rivais")
    CartaoVidro {
        rivais.forEachIndexed { i, x ->
            LinhaPar(i, "${d.nome(x.perdedor)} perde para ${d.nome(x.vencedor)}", "${plural(x.derrotas, "derrota")} em ${plural(x.jogos, "confronto")}", "${x.derrotas}")
        }
    }
}

private fun plural(n: Int, palavra: String) = "$n $palavra${if (n == 1) "" else "s"}"

@Composable
private fun LinhaPar(i: Int, titulo: String, detalhe: String, valor: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Posicao(i + 1)
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            Text(detalhe, style = MaterialTheme.typography.bodySmall)
        }
        Text(valor, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun Campeoes(d: Dados, abrirPerfil: (String) -> Unit) {
    var porMes by rememberSaveable { mutableStateOf(true) }
    val agora = remember { System.currentTimeMillis() }
    val temporadas = remember(d, porMes) { Carreira.temporadas(d, porMes, agora) }
    val conquistas = remember(d) { Carreira.conquistas(d, agora) }
    Fichas(listOf(true, false), porMes, { if (it) "Por mês" else "Por ano" }) { porMes = it }
    Text("Vitória vale 3 pontos e empate vale 1.", style = MaterialTheme.typography.bodySmall)
    if (temporadas.isEmpty()) Text("Nenhuma partida ainda.")
    temporadas.forEach { t ->
        val c = t.campeao ?: return@forEach
        CartaoVidro(Modifier.clickable(onClickLabel = "Ver perfil") { abrirPerfil(c.jogador.id) }) {
            Text(t.periodo.titulo.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium, color = Ouro)
            Row(
                Modifier.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Avatar(c.jogador, 56.dp)
                Column(Modifier.weight(1f)) {
                    Text(if (t.encerrada) "🏆 Campeão" else "Líder até agora", style = MaterialTheme.typography.bodySmall)
                    Text(c.jogador.nome, style = MaterialTheme.typography.headlineSmall)
                }
                Text("${c.pontos} pts", style = MaterialTheme.typography.titleLarge)
            }
            if (t.artilheiros.isNotEmpty()) {
                Text("⚽ Artilharia: ${t.artilheiros.joinToString { it.jogador.nome }} (${t.artilheiros.first().gols})")
            }
            Text("${t.rachas} ${if (t.rachas == 1) "racha" else "rachas"}", style = MaterialTheme.typography.bodySmall)
        }
    }
    Titulo("Conquistas")
    CartaoVidro {
        if (conquistas.isEmpty()) {
            Text("O artilheiro do mês sai quando o mês termina. Bagre reincidente é quem leva o troféu 2 vezes no ano.")
        }
        conquistas.forEach { LinhaConquista(it, d.nome(it.jogador)) }
    }
}

@Composable
private fun Classificacao(r: Racha) {
    if (r.times.isEmpty()) return
    Titulo("Classificação dos times")
    CartaoVidro {
        Row(Modifier.fillMaxWidth()) {
            Text("Time", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            listOf("Pts", "V", "E", "D", "SG").forEach { Celula(it) }
        }
        Regras.classificacao(r).forEachIndexed { i, l ->
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("${i + 1}", style = MaterialTheme.typography.labelLarge)
                    Camisa(corDoTime(l.time.cor))
                    Text(l.time.nome, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Celula("${l.pontos}", Ouro)
                listOf(l.v, l.e, l.d, l.saldo).forEach { Celula("$it") }
            }
        }
    }
}

@Composable
private fun Celula(texto: String, cor: Color = Creme) {
    Text(texto, Modifier.width(32.dp), color = cor, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
}
