package com.jonasisaias.racha.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jonasisaias.racha.AppVM
import com.jonasisaias.racha.ServicoJogo
import com.jonasisaias.racha.dados.Config
import com.jonasisaias.racha.dados.Dados
import com.jonasisaias.racha.dados.FimDeJogo
import com.jonasisaias.racha.dados.Gol
import com.jonasisaias.racha.dados.Jogo
import com.jonasisaias.racha.dados.Lado
import com.jonasisaias.racha.dados.Racha
import com.jonasisaias.racha.dados.RegraEmpate
import com.jonasisaias.racha.dados.Regras
import com.jonasisaias.racha.dados.Textos
import com.jonasisaias.racha.dados.Time
import kotlinx.coroutines.delay

@Composable
fun TelaJogo(vm: AppVM, irPara: (Aba) -> Unit) {
    val r = vm.dados.atual
    val jogo = r?.jogo
    val ctx = LocalContext.current
    val pedirAviso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { deixou ->
        if (deixou) ServicoJogo.sincronizar(ctx)
    }
    when {
        r == null || (r.times.isEmpty() && r.partidas.isEmpty()) ->
            Vazio("Bora pro racha?", "Marque quem veio hoje e sorteie os times.", "Escolher jogadores") {
                irPara(Aba.JOGADORES)
            }
        jogo != null -> EmAndamento(vm, r, jogo)
        else -> ProximaPartida(vm, r, irPara, pedirAviso)
    }
}

private fun outro(l: Lado) = if (l == Lado.A) Lado.B else Lado.A

private fun regrasEmTexto(c: Config): String {
    val limites = listOfNotNull(
        if (c.fimPorTempo) "${c.duracaoMin} min" else null,
        if (c.fimPorGols) "${c.limiteGols} ${if (c.limiteGols == 1) "gol" else "gols"}" else null,
    )
    val fim = if (limites.isEmpty()) "Sem limite" else limites.joinToString(" ou ")
    return "$fim · Empate: ${c.regraEmpate.titulo.lowercase()}"
}

// ---------- Antes da partida ----------

@Composable
private fun ProximaPartida(vm: AppVM, r: Racha, irPara: (Aba) -> Unit, pedirAviso: ActivityResultLauncher<String>) {
    val d = vm.dados
    val ctx = LocalContext.current
    var trocando by remember { mutableStateOf<Int?>(null) }
    var encerrando by remember { mutableStateOf(false) }
    val fila = r.fila.mapNotNull { r.time(it) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(margensLista()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (fila.size < 2) {
            Text("São necessários pelo menos dois times.")
            Button(onClick = { irPara(Aba.TIMES) }, modifier = Modifier.fillMaxWidth()) { Text("Ver times") }
        } else {
            CartaoVidro(raio = 30.dp) {
                Text(
                    "PRÓXIMA PARTIDA",
                    style = MaterialTheme.typography.labelLarge, color = Ouro,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
                Row {
                    LadoDaPartida(d, r, fila[0], Modifier.weight(1f)) { trocando = 0 }
                    Text("X", fontFamily = Barlow, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, modifier = Modifier.padding(top = 22.dp))
                    LadoDaPartida(d, r, fila[1], Modifier.weight(1f)) { trocando = 1 }
                }
                Text(
                    regrasEmTexto(d.config),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                )
                Button(
                    onClick = {
                        vm.iniciarPartida()
                        // Só pergunta na primeira vez; sem a permissão, o alarme toca do mesmo jeito.
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            pedirAviso.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    enabled = Regras.podeIniciar(r),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                ) { Text("Começar partida", style = MaterialTheme.typography.headlineSmall) }
            }
            Titulo("Escalação")
            Escalacao(
                fila[0].jogadores.map { d.nome(it) }, corDoTime(fila[0].cor),
                fila[1].jogadores.map { d.nome(it) }, corDoTime(fila[1].cor),
            )

            if (fila.size > 2) {
                Titulo("Fila")
                CartaoVidro {
                    fila.drop(2).forEachIndexed { i, t ->
                        Row(
                            Modifier.padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("${i + 1}º", style = MaterialTheme.typography.titleMedium)
                            Camisa(corDoTime(t.cor))
                            Text(t.nome, style = MaterialTheme.typography.titleMedium)
                            Text(
                                t.jogadores.joinToString { d.nome(it) },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }

        if (r.partidas.isNotEmpty()) {
            Titulo("Última partida")
            Text(Textos.placar(r.partidas.last()))
            if (Regras.podeDesfazerPartida(r)) {
                BotaoVidro(onClick = { vm.mudarRacha(Regras::desfazerPartida) }) {
                    Text("Reabrir e corrigir")
                }
            }
            BotaoVidro(
                onClick = { compartilhar(ctx, Textos.resumo(d, r)) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Compartilhar resultados") }
        }
        TextButton(onClick = { encerrando = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Encerrar racha de hoje", color = MaterialTheme.colorScheme.error)
        }
    }

    trocando?.let { pos ->
        val outroNaQuadra = r.fila.getOrNull(1 - pos)
        Escolher(
            "Quem joga?",
            fila.filter { it.id != r.fila[pos] && it.id != outroNaQuadra }.map { t ->
                Opcao(t.nome) {
                    vm.mudarRacha { Regras.trocarNaFila(it, pos, t.id) }
                    trocando = null
                }
            },
            { trocando = null },
            "Não há outro time na fila",
        )
    }
    if (encerrando) Encerrar(vm, r) { encerrando = false }
}

@Composable
private fun LadoDaPartida(d: Dados, r: Racha, t: Time, modifier: Modifier, aoTrocar: () -> Unit) {
    val falta = d.config.jogadoresLinha - t.jogadores.size
    val seguidas = Regras.vitoriasSeguidas(r, t.id)
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick = aoTrocar).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Camisa(corDoTime(t.cor), tamanho = 68.dp)
        Text(t.nome, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (seguidas > 0) {
            Text("$seguidas ${if (seguidas == 1) "vitória" else "vitórias"} em sequência", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        }
        if (falta > 0) Text("Falta${if (falta > 1) "m" else ""} $falta", color = MaterialTheme.colorScheme.error)
        Text("Trocar", style = MaterialTheme.typography.labelLarge, color = Ouro)
    }
}

@Composable
private fun Encerrar(vm: AppVM, r: Racha, aoFechar: () -> Unit) {
    val d = vm.dados
    val ctx = LocalContext.current
    if (r.partidas.isEmpty()) {
        Confirmar(
            "Encerrar sem jogar?",
            "Nenhuma partida foi registrada. Os times e as presenças de hoje serão apagados.",
            "Encerrar",
            aoFechar,
        ) { vm.encerrar(null, null) }
        return
    }
    val sugestao = remember(r.id) { Regras.destaques(d, r) }
    var mvp by remember { mutableStateOf(sugestao.first) }
    var bagre by remember { mutableStateOf(sugestao.second) }
    var escolhendo by remember { mutableStateOf<String?>(null) }
    val jogaram = remember(r.id) { Regras.estatisticas(d, listOf(r)).map { it.jogador }.sortedBy { it.nome.lowercase() } }

    escolhendo?.let { qual ->
        val nenhum = Opcao("Ninguém") {
            if (qual == "mvp") mvp = null else bagre = null
            escolhendo = null
        }
        Escolher(
            if (qual == "mvp") "MVP do dia" else "Bagre de ouro",
            listOf(nenhum) + jogaram.map { j ->
                Opcao(j.nome) {
                    if (qual == "mvp") mvp = j.id else bagre = j.id
                    escolhendo = null
                }
            },
            { escolhendo = null },
        )
        return
    }
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { DesfocarAtras(); Text("Encerrar racha") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sugestão pelos números do dia. Toque para trocar.")
                BotaoVidro(onClick = { escolhendo = "mvp" }, modifier = Modifier.fillMaxWidth()) {
                    Text("🏆 MVP: ${mvp?.let { d.nome(it) } ?: "ninguém"}")
                }
                BotaoVidro(onClick = { escolhendo = "bagre" }, modifier = Modifier.fillMaxWidth()) {
                    Text("🐟 Bagre: ${bagre?.let { d.nome(it) } ?: "ninguém"}")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val texto = Textos.resumo(d, r.copy(mvp = mvp, bagre = bagre))
                aoFechar()
                vm.encerrar(mvp, bagre)
                compartilhar(ctx, texto)
            }) { Text("Encerrar e enviar") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = aoFechar) { Text("Cancelar") }
                TextButton(onClick = {
                    aoFechar()
                    vm.encerrar(mvp, bagre)
                }) { Text("Encerrar") }
            }
        },
    )
}

// ---------- Durante a partida ----------

/** Algarismos da mesma largura, para o relógio não tremer. */
private val Numeros = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum")

@Composable
private fun TimeNoPlacar(nome: String, cor: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Camisa(cor, tamanho = 46.dp)
        Text(nome, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EmAndamento(vm: AppVM, r: Racha, jogo: Jogo) {
    val d = vm.dados
    val c = d.config
    var agora by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(jogo.ligadoEm) {
        agora = System.currentTimeMillis()
        while (jogo.ligadoEm != null) {
            delay(250)
            agora = System.currentTimeMillis()
        }
    }
    var golDe by remember { mutableStateOf<Lado?>(null) }
    var reforco by remember { mutableStateOf<Lado?>(null) }
    var confirmando by remember { mutableStateOf(false) }
    var penaltis by remember { mutableStateOf(false) }

    val decorrido = jogo.decorridoMs(agora)
    val fim = Regras.acabou(c, jogo, agora)
    val empatado = jogo.placar(Lado.A) == jogo.placar(Lado.B)
    fun time(l: Lado): Time? = r.time(if (l == Lado.A) jogo.timeA else jogo.timeB)
    fun nome(l: Lado) = time(l)?.nome ?: "Time ${l.name}"

    fun finalizar(vencedorPenaltis: Lado? = null) {
        if (empatado && c.regraEmpate == RegraEmpate.PENALTIS && vencedorPenaltis == null) {
            penaltis = true
        } else {
            vm.finalizarPartida(vencedorPenaltis)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(margensLista()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CartaoVidro(raio = 30.dp) {
            Text(
                if (jogo.ligadoEm != null) "● BOLA ROLANDO" else "PAUSADO",
                style = MaterialTheme.typography.labelLarge, color = Ouro,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            Text(
                Textos.relogio(if (c.fimPorTempo) Regras.duracaoMs(c, jogo) - decorrido + 999 else decorrido),
                style = Numeros, fontSize = 60.sp,
                color = if (fim == FimDeJogo.TEMPO) MaterialTheme.colorScheme.error else Creme,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TimeNoPlacar(nome(Lado.A), corDoTime(time(Lado.A)?.cor ?: 0), Modifier.weight(1f))
                Text("${jogo.placar(Lado.A)}", style = Numeros, fontSize = 76.sp)
                Text("x", fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 28.sp, modifier = Modifier.padding(horizontal = 10.dp))
                Text("${jogo.placar(Lado.B)}", style = Numeros, fontSize = 76.sp)
                TimeNoPlacar(nome(Lado.B), corDoTime(time(Lado.B)?.cor ?: 1), Modifier.weight(1f))
            }
            BotaoVidro(
                onClick = { vm.mudarJogo { Regras.alternarCronometro(it, System.currentTimeMillis()) } },
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp),
            ) { Text(if (jogo.ligadoEm != null) "Pausar" else "Continuar") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Lado.entries.forEach { l ->
                val cor = corDoTime(time(l)?.cor ?: l.ordinal)
                Column(
                    Modifier.weight(1f)
                        .vidro(LocalQuadra.current, 26.dp, cor.copy(alpha = 0.86f))
                        .clickable { golDe = l }
                        .heightIn(min = 96.dp)
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("GOL", fontFamily = Barlow, fontWeight = FontWeight.ExtraBold, fontSize = 38.sp, lineHeight = 40.sp, color = textoSobre(cor))
                    Text(nome(l), style = MaterialTheme.typography.titleMedium, color = textoSobre(cor), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (jogo.gols.isNotEmpty()) {
            CartaoVidro {
                Text("Lances", style = MaterialTheme.typography.titleLarge, color = Ouro)
                jogo.gols.forEach { g ->
                    val doLadoB = g.lado == Lado.B
                    Text(
                        "⚽ ${g.momentoMs / 60_000 + 1}'  ${Textos.gol(d, g)}",
                        textAlign = if (doLadoB) TextAlign.End else TextAlign.Start,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            .padding(start = if (doLadoB) 48.dp else 0.dp, end = if (doLadoB) 0.dp else 48.dp)
                            .semantics { contentDescription = "Gol do ${nome(g.lado)}: ${Textos.gol(d, g)}" },
                    )
                }
                TextButton(onClick = { vm.mudarJogo { it.copy(gols = it.gols.dropLast(1)) } }) {
                    Text("Desfazer último gol")
                }
            }
        }
        Button(
            onClick = { confirmando = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) { Text("Finalizar partida", style = MaterialTheme.typography.titleLarge) }
        Escalacao(
            jogo.linhaA.map { d.nome(it) }, corDoTime(time(Lado.A)?.cor ?: 0),
            jogo.linhaB.map { d.nome(it) }, corDoTime(time(Lado.B)?.cor ?: 1),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Lado.entries.forEach { l ->
                BotaoVidro(onClick = { reforco = l }, modifier = Modifier.weight(1f)) {
                    Text("Completar ${nome(l)}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    val dialogoAberto = golDe != null || reforco != null || confirmando || penaltis
    if (fim != null && !jogo.ignorarLimites && !dialogoAberto) {
        AlertDialog(
            onDismissRequest = {},
            title = { DesfocarAtras(); Text(if (fim == FimDeJogo.TEMPO) "Acabou o tempo!" else "Limite de gols!") },
            text = {
                val a = jogo.placar(Lado.A)
                val b = jogo.placar(Lado.B)
                Text(
                    if (empatado) "Empate em $a x $b."
                    else "${nome(if (a > b) Lado.A else Lado.B)} na frente por ${maxOf(a, b)} x ${minOf(a, b)}.",
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            confirmButton = { Button(onClick = { finalizar() }) { Text("Finalizar") } },
            dismissButton = {
                Column {
                    if (fim == FimDeJogo.TEMPO) {
                        TextButton(onClick = {
                            vm.mudarJogo { Regras.maisUmMinuto(it, c, System.currentTimeMillis()) }
                        }) { Text("Mais 1 minuto") }
                    } else {
                        TextButton(onClick = { vm.mudarJogo { it.copy(gols = it.gols.dropLast(1)) } }) {
                            Text("Desfazer último gol")
                        }
                    }
                    TextButton(onClick = { vm.mudarJogo { it.copy(ignorarLimites = true) } }) {
                        Text("Continuar jogando")
                    }
                }
            },
        )
    }

    golDe?.let { lado ->
        NovoGol(
            d, jogo, lado, nome(lado), nome(outro(lado)),
            aoFechar = { golDe = null },
            aoMarcar = { gol ->
                vm.marcarGol(gol)
                golDe = null
            },
        )
    }
    reforco?.let { lado ->
        val livres = r.presentes.filter { it !in jogo.linhaA && it !in jogo.linhaB }
        Escolher(
            "Quem completa o ${nome(lado)}?",
            livres.map { id ->
                Opcao(d.nome(id)) {
                    vm.mudarJogo { Regras.entrarNaPartida(it, lado, id) }
                    reforco = null
                }
            },
            { reforco = null },
        )
    }
    if (confirmando) {
        val texto = when {
            !empatado -> "Vitória do ${nome(if (jogo.placar(Lado.A) > jogo.placar(Lado.B)) Lado.A else Lado.B)}."
            else -> "Empate. Regra: ${c.regraEmpate.titulo.lowercase()}."
        }
        Confirmar("Finalizar partida?", texto, "Finalizar", { confirmando = false }) { finalizar() }
    }
    if (penaltis) {
        Escolher(
            "Quem venceu nos pênaltis?",
            Lado.entries.map { l ->
                Opcao(nome(l)) {
                    penaltis = false
                    finalizar(l)
                }
            },
            { penaltis = false },
        )
    }
}

private enum class PassoGol { AUTOR, ASSISTENCIA, CONTRA }

@Composable
private fun NovoGol(
    d: Dados,
    jogo: Jogo,
    lado: Lado,
    nome: String,
    nomeAdversario: String,
    aoFechar: () -> Unit,
    aoMarcar: (Gol) -> Unit,
) {
    var passo by remember { mutableStateOf(PassoGol.AUTOR) }
    var autor by remember { mutableStateOf<String?>(null) }
    when (passo) {
        PassoGol.AUTOR -> Escolher(
            "Gol do $nome! Quem fez?",
            jogo.linha(lado).map { id ->
                Opcao(d.nome(id)) {
                    autor = id
                    passo = PassoGol.ASSISTENCIA
                }
            } + Opcao("Goleiro") { aoMarcar(Gol(lado, null)) } +
                Opcao("Gol contra") { passo = PassoGol.CONTRA },
            aoFechar,
        )
        PassoGol.ASSISTENCIA -> Escolher(
            "Quem deu o passe?",
            listOf(Opcao("Sem assistência") { aoMarcar(Gol(lado, autor)) }) +
                jogo.linha(lado).filter { it != autor }.map { id ->
                    Opcao(d.nome(id)) { aoMarcar(Gol(lado, autor, id)) }
                },
            aoFechar,
        )
        PassoGol.CONTRA -> Escolher(
            "Quem do $nomeAdversario fez contra?",
            jogo.linha(outro(lado)).map { id ->
                Opcao(d.nome(id)) { aoMarcar(Gol(lado, id, contra = true)) }
            } + Opcao("Goleiro") { aoMarcar(Gol(lado, null, contra = true)) },
            aoFechar,
        )
    }
}
