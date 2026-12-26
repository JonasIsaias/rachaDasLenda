package com.jonasisaias.racha.ui

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.min

/** O desenho da quadra, que os cartões de vidro distorcem. */
val LocalQuadra = compositionLocalOf<GraphicsLayer?> { null }

val TintaCartao = Color(0x52102A1B)
val TintaBarra = Color(0x6B10261A)

/**
 * Entorta a imagem perto da borda, como a quina de uma peça de vidro grossa, e separa um
 * pouco as cores. Só existe no Android 13+; no 12 fica o desfoque e, antes disso, a cor.
 */
private const val LENTE = """
uniform shader conteudo;
uniform float2 tamanho;
uniform float raio;
uniform float borda;
uniform float forca;

float distancia(float2 p) {
    float2 q = abs(p) - tamanho * 0.5 + raio;
    return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - raio;
}

half4 main(float2 c) {
    float2 p = c - tamanho * 0.5;
    float t = clamp(1.0 + distancia(p) / borda, 0.0, 1.0);
    if (t <= 0.0) return conteudo.eval(c);
    float2 n = float2(
        distancia(p + float2(1.0, 0.0)) - distancia(p - float2(1.0, 0.0)),
        distancia(p + float2(0.0, 1.0)) - distancia(p - float2(0.0, 1.0))
    );
    n = n / max(length(n), 0.001);
    float2 desvio = -n * (1.0 - sqrt(1.0 - t * t)) * forca;
    half4 meio = conteudo.eval(c + desvio);
    half r = conteudo.eval(c + desvio * 1.12).r;
    half b = conteudo.eval(c + desvio * 0.88).b;
    return half4(r, meio.g, b, meio.a);
}
"""

@RequiresApi(Build.VERSION_CODES.S)
private fun efeito(tamanho: Size, raio: Float, borda: Float, desfoque: Float): RenderEffect {
    val blur = RenderEffect.createBlurEffect(desfoque, desfoque, Shader.TileMode.CLAMP)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return blur
    val lente = RuntimeShader(LENTE).apply {
        setFloatUniform("tamanho", tamanho.width, tamanho.height)
        setFloatUniform("raio", raio)
        setFloatUniform("borda", min(borda, tamanho.minDimension / 2))
        setFloatUniform("forca", borda * 2.4f)
    }
    return RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(lente, "conteudo"), blur)
}

/** Grava o que está dentro em [camada], para um vidro por cima poder mostrar. */
fun Modifier.gravarEm(camada: GraphicsLayer) = drawWithContent {
    camada.record { this@drawWithContent.drawContent() }
    drawLayer(camada)
}

/**
 * Vidro líquido: mostra [atras] desfocado e refratado, com cor e brilho na borda.
 * [atras] precisa começar no canto da tela e não pode conter este elemento.
 */
@Composable
fun Modifier.vidro(
    atras: GraphicsLayer?,
    raio: Dp,
    tinta: Color,
    desfoque: Dp = 5.dp,
    borda: Dp = 24.dp,
): Modifier {
    val propria = rememberGraphicsLayer()
    var posicao by remember { mutableStateOf(Offset.Zero) }
    val real = atras != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    return this
        .onGloballyPositioned { posicao = it.positionInRoot() }
        .clip(RoundedCornerShape(raio))
        .drawWithCache {
            val r = min(raio.toPx(), size.minDimension / 2)
            val traco = 1.2.dp.toPx()
            if (real && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && size.minDimension > 0f) {
                propria.renderEffect = efeito(size, r, borda.toPx(), desfoque.toPx()).asComposeRenderEffect()
            }
            val luz = Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.80f),
                0.35f to Color.White.copy(alpha = 0.10f),
                0.65f to Color.White.copy(alpha = 0.06f),
                1f to Color.White.copy(alpha = 0.55f),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            val brilho = Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.18f),
                1f to Color.Transparent,
                endY = min(size.height, 72.dp.toPx()),
            )
            onDrawBehind {
                if (real) {
                    val p = posicao
                    propria.record { translate(-p.x, -p.y) { drawLayer(atras!!) } }
                    drawLayer(propria)
                    drawRect(tinta)
                } else {
                    drawRect(tinta.copy(alpha = (tinta.alpha + 0.5f).coerceAtMost(0.94f)))
                }
                drawRect(brilho)
                drawRoundRect(
                    luz,
                    topLeft = Offset(traco / 2, traco / 2),
                    size = Size(size.width - traco, size.height - traco),
                    cornerRadius = CornerRadius(r - traco / 2),
                    style = Stroke(traco),
                )
            }
        }
}

@Composable
fun CartaoVidro(
    modifier: Modifier = Modifier,
    raio: Dp = 26.dp,
    tinta: Color = TintaCartao,
    margem: Dp = 16.dp,
    conteudo: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().vidro(LocalQuadra.current, raio, tinta).padding(margem),
        content = conteudo,
    )
}
