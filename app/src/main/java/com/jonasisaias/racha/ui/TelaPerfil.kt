package com.jonasisaias.racha.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jonasisaias.racha.AppVM
import com.jonasisaias.racha.R
import com.jonasisaias.racha.dados.Carreira
import com.jonasisaias.racha.dados.Conquista
import com.jonasisaias.racha.dados.Estatistica
import com.jonasisaias.racha.dados.Jogador
import com.jonasisaias.racha.dados.Regras
import java.util.Locale

fun nivelEmTexto(nivel: Double): String = String.format(Locale("pt", "BR"), "%.1f", nivel)

@Composable
fun TelaPerfil(vm: AppVM, id: String) {
    val d = vm.dados
    val j = d.jogadores.firstOrNull { it.id == id } ?: return
    val e = remember(d, id) { Regras.estatisticas(d, d.rachas).firstOrNull { it.jogador.id == id } ?: Estatistica(j) }
    val nivel = remember(d, id) { Carreira.niveis(d).getValue(id) }
    val conquistas = remember(d, id) { Carreira.conquistas(d, System.currentTimeMillis()).filter { it.jogador == id } }
    val dupla = remember(d, id) { Carreira.duplas(d).firstOrNull { (it.a == id || it.b == id) && it.vitorias > 0 } }
    val rivais = remember(d, id) { Carreira.rivalidades(d) }
    val carrasco = rivais.firstOrNull { it.perdedor == id }
    val fregues = rivais.firstOrNull { it.vencedor == id }
    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.trocarFoto(id, uri)
    }
    val abrirFotos = { escolher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(margensLista()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Figurinha(j, e, nivel, abrirFotos)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotaoVidro(onClick = abrirFotos) { Text(if (j.foto == null) "Escolher foto" else "Trocar foto") }
            if (j.foto != null) BotaoVidro(onClick = { vm.definirFoto(id, null) }) { Text("Remover foto") }
        }
        CartaoVidro {
            Text("Números", style = MaterialTheme.typography.titleLarge, color = Ouro)
            Dado("Vitórias, empates e derrotas", "${e.vitorias} · ${e.empates} · ${e.derrotas}")
            Dado("Melhor sequência de vitórias", "${e.melhorSequencia}")
            Dado("MVP do dia", "${e.mvps}")
            Dado("Bagre de ouro", "${e.bagres}")
            if (e.golsContra > 0) Dado("Gols contra", "${e.golsContra}")
            Dado(if (d.config.nivelAutomatico) "Nível automático" else "Nível", nivelEmTexto(nivel))
        }
        CartaoVidro {
            Text("Conquistas", style = MaterialTheme.typography.titleLarge, color = Ouro)
            if (conquistas.isEmpty()) Text("Nenhuma ainda.")
            conquistas.forEach { LinhaConquista(it) }
        }
        CartaoVidro {
            Text("Parceria e rivalidade", style = MaterialTheme.typography.titleLarge, color = Ouro)
            if (dupla == null && carrasco == null && fregues == null) Text("Aparece depois das primeiras partidas.")
            dupla?.let {
                Dado("Melhor parceiro: ${d.nome(if (it.a == id) it.b else it.a)}", "${it.vitorias} ${if (it.vitorias == 1) "vitória" else "vitórias"}")
            }
            carrasco?.let { Dado("Maior rival: ${d.nome(it.vencedor)}", "perdeu ${it.derrotas} de ${it.jogos}") }
            fregues?.let { Dado("Freguês: ${d.nome(it.perdedor)}", "ganhou ${it.derrotas} de ${it.jogos}") }
        }
    }
}

@Composable
fun LinhaConquista(c: Conquista, nome: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(c.emblema, fontSize = 26.sp)
        Column(Modifier.weight(1f)) {
            Text(if (nome == null) c.titulo else "$nome: ${c.titulo.lowercase()}", style = MaterialTheme.typography.titleMedium)
            Text(c.detalhe, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Dado(rotulo: String, valor: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(rotulo, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(valor, style = MaterialTheme.typography.titleMedium, color = Ouro)
    }
}

private val Tinta = Color(0xFF16110A)

/** Figurinha de álbum nas cores do escudo. O metal muda com a nota. */
@Composable
private fun Figurinha(j: Jogador, e: Estatistica, nivel: Double, aoTocarFoto: () -> Unit) {
    val geral = Carreira.geral(nivel)
    val (faixa, claro, escuro) = when {
        geral >= 86 -> Triple("LENDA", Color(0xFFFFE7A8), Color(0xFFB07F1E))
        geral >= 74 -> Triple("OURO", Color(0xFFF1D58F), Color(0xFFB98F45))
        geral >= 62 -> Triple("PRATA", Color(0xFFF0F4F5), Color(0xFF9AA6AB))
        else -> Triple("BRONZE", Color(0xFFEDBE98), Color(0xFFA8683C))
    }
    val metal = Brush.linearGradient(listOf(claro, escuro, claro, escuro))
    Column(
        Modifier.widthIn(max = 310.dp).fillMaxWidth()
            .clip(RoundedCornerShape(22.dp)).background(metal).padding(9.dp)
            .clip(RoundedCornerShape(15.dp)).background(Color(0xFF0F2A1A)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val foto = fotoDe(j.foto, inteira = true)
        Box(
            Modifier.fillMaxWidth().aspectRatio(1.08f)
                .background(Brush.verticalGradient(listOf(Color(0xFF2B7A48), Color(0xFF0F2A1A))))
                .drawBehind {
                    val l = size.width / 9
                    for (i in 0..8 step 2) drawRect(Color(0x26000000), Offset(i * l, 0f), Size(l, size.height))
                }
                .clickable(onClickLabel = "Escolher foto", onClick = aoTocarFoto),
        ) {
            if (foto != null) {
                Image(foto, contentDescription = "Foto de ${j.nome}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Camisa(Color(0xFF14402A), Modifier.align(Alignment.Center), tamanho = 190.dp)
                Text(
                    j.nome.take(1).uppercase(), Modifier.align(Alignment.Center),
                    fontFamily = Barlow, fontWeight = FontWeight.ExtraBold, fontSize = 84.sp, color = claro,
                )
            }
            Column(
                Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(12.dp))
                    .background(Color(0xB30A1810)).padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("$geral", fontFamily = Barlow, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp, lineHeight = 44.sp, color = claro)
                Text(faixa, fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 16.sp, color = claro)
            }
            Image(
                painterResource(R.drawable.escudo), contentDescription = null,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).height(60.dp),
            )
        }
        Text(
            j.nome.uppercase(),
            fontFamily = Barlow, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 36.sp,
            color = Tinta, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().background(metal).padding(horizontal = 10.dp, vertical = 5.dp),
        )
        Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            Atributo("${e.gols}", "Gols", claro, Modifier.weight(1f))
            Atributo("${e.assistencias}", "Assist.", claro, Modifier.weight(1f))
            Atributo("${e.jogos}", "Jogos", claro, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Atributo("${e.vitorias}", "Vitórias", claro, Modifier.weight(1f))
            Atributo("${e.aproveitamento}%", "Aproveit.", claro, Modifier.weight(1f))
            Atributo("${e.sequencia}", "Seguidas", claro, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Atributo(valor: String, rotulo: String, cor: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(valor, fontFamily = Barlow, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 30.sp, color = cor)
        Text(rotulo, fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 17.sp)
    }
}
