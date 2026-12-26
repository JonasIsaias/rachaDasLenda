package com.jonasisaias.racha.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Fundo do app: faixas de gramado do escudo, linhas de quadra e luzes de refletor. */
@Composable
fun FundoQuadra(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF17502F), Color(0xFF0E3320), Color(0xFF081A10))))
        val faixa = size.width / 7
        for (i in 0..6 step 2) {
            drawRect(Color(0x2E000000), Offset(i * faixa, 0f), Size(faixa, size.height))
        }
        drawCircle(
            Brush.radialGradient(listOf(Color(0x80E2BE72), Color.Transparent), Offset(size.width * 0.95f, size.height * 0.04f), size.width * 0.75f),
            size.width * 0.75f, Offset(size.width * 0.95f, size.height * 0.04f),
        )
        drawCircle(
            Brush.radialGradient(listOf(Color(0x7034C274), Color.Transparent), Offset(0f, size.height * 0.62f), size.width * 0.9f),
            size.width * 0.9f, Offset(0f, size.height * 0.62f),
        )
        val linha = Color(0x40FFFFFF)
        val traco = Stroke(2.dp.toPx())
        val meio = Offset(size.width / 2, size.height * 0.46f)
        drawLine(linha, Offset(0f, meio.y), Offset(size.width, meio.y), traco.width)
        drawCircle(linha, size.width * 0.3f, meio, style = traco)
        drawCircle(linha, 4.dp.toPx(), meio)
        drawCircle(linha, size.width * 0.36f, Offset(size.width / 2, 0f), style = traco)
        drawCircle(linha, size.width * 0.36f, Offset(size.width / 2, size.height), style = traco)
    }
}

@Composable
fun Camisa(cor: Color, modifier: Modifier = Modifier, tamanho: Dp = 24.dp) {
    Canvas(modifier.size(tamanho)) { camisa(cor) }
}

private fun DrawScope.camisa(cor: Color) {
    fun x(v: Float) = v * size.width / 24
    fun y(v: Float) = v * size.height / 24
    val corpo = Path().apply {
        moveTo(x(8.5f), y(2.5f))
        quadraticTo(x(12f), y(6.5f), x(15.5f), y(2.5f))
        lineTo(x(22.8f), y(6.8f))
        lineTo(x(20.4f), y(12f))
        lineTo(x(17.8f), y(10.8f))
        lineTo(x(17.8f), y(21.5f))
        lineTo(x(6.2f), y(21.5f))
        lineTo(x(6.2f), y(10.8f))
        lineTo(x(3.6f), y(12f))
        lineTo(x(1.2f), y(6.8f))
        close()
    }
    drawPath(corpo, cor)
    drawPath(corpo, Brush.verticalGradient(listOf(Color(0x40FFFFFF), Color(0x26000000))))
    drawPath(corpo, Color(0xB3FFFFFF), style = Stroke(size.width / 24, join = StrokeJoin.Round))
}

/** Linhas do fundo para o ataque, sem o goleiro. Com 4 fica o losango do futsal. */
private fun formacao(linha: List<String>): List<List<String>> {
    val desenho = when (linha.size) {
        0 -> emptyList()
        1 -> listOf(1)
        2 -> listOf(2)
        3 -> listOf(1, 2)
        4 -> listOf(1, 2, 1)
        5 -> listOf(2, 1, 2)
        else -> List(linha.size / 3) { 3 } + listOfNotNull((linha.size % 3).takeIf { it > 0 })
    }
    var i = 0
    return desenho.map { n -> linha.subList(i, i + n).also { i += n } }
}

/** Os dois times posicionados na quadra, com o goleiro fixo em cada gol. */
@Composable
fun Escalacao(nomesA: List<String>, corA: Color, nomesB: List<String>, corB: Color) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1F6B3C), Color(0xFF175230), Color(0xFF1F6B3C)))),
    ) {
        MeiaQuadra(nomesA, corA, emCima = true)
        MeiaQuadra(nomesB, corB, emCima = false)
    }
}

@Composable
private fun MeiaQuadra(nomes: List<String>, cor: Color, emCima: Boolean) {
    val linhas = listOf(listOf("Goleiro")) + formacao(nomes)
    Column(
        Modifier.fillMaxWidth().drawBehind {
            val linha = Color(0x59FFFFFF)
            val traco = Stroke(1.5.dp.toPx())
            val meioY = if (emCima) size.height else 0f
            val golY = if (emCima) 0f else size.height
            val x = size.width / 2
            drawLine(linha, Offset(0f, meioY), Offset(size.width, meioY), traco.width)
            val raio = 42.dp.toPx()
            drawArc(linha, if (emCima) 180f else 0f, 180f, false, Offset(x - raio, meioY - raio), Size(raio * 2, raio * 2), style = traco)
            val area = 78.dp.toPx()
            drawArc(linha, if (emCima) 0f else 180f, 180f, false, Offset(x - area, golY - area * 0.75f), Size(area * 2, area * 1.5f), style = traco)
        }.padding(vertical = 6.dp),
    ) {
        (if (emCima) linhas else linhas.reversed()).forEach { fileira ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                fileira.forEach { nome ->
                    Column(Modifier.weight(1f, fill = false).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Camisa(if (nome == "Goleiro") Color(0xFF2A2F2C) else cor, tamanho = 28.dp)
                        Text(
                            nome,
                            fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 16.sp,
                            color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

/** Posição no ranking; os três primeiros ganham medalha. */
@Composable
fun Posicao(numero: Int) {
    val medalha = when (numero) {
        1 -> Ouro
        2 -> Color(0xFFCBD3D6)
        3 -> Color(0xFFD08B5B)
        else -> Color(0x26FFFFFF)
    }
    Box(Modifier.size(32.dp).background(medalha, CircleShape), contentAlignment = Alignment.Center) {
        Text(
            "$numero",
            fontFamily = Barlow, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp,
            color = if (numero <= 3) Noite else Creme,
        )
    }
}
