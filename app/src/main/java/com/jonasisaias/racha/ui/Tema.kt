package com.jonasisaias.racha.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.jonasisaias.racha.R

/** Cores tiradas do escudo. */
val Ouro = Color(0xFFE2BE72)
val Noite = Color(0xFF0A1810)
val Creme = Color(0xFFF3EEDF)

val Barlow = FontFamily(
    Font(R.font.barlow_semi, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold),
    Font(R.font.barlow_extra, FontWeight.ExtraBold),
)

private val Cores = darkColorScheme(
    primary = Ouro,
    onPrimary = Color(0xFF231A05),
    primaryContainer = Color(0xFF5A4519),
    onPrimaryContainer = Color(0xFFFFE9BC),
    secondary = Ouro,
    onSecondary = Color(0xFF231A05),
    secondaryContainer = Ouro,
    onSecondaryContainer = Color(0xFF231A05),
    background = Noite,
    onBackground = Creme,
    surface = Noite,
    onSurface = Creme,
    onSurfaceVariant = Color(0xFFC5CFC2),
    outline = Color(0xFF8D9C8E),
    outlineVariant = Color(0x33FFFFFF),
    surfaceContainerHigh = Color(0xEB14281C),
    surfaceContainerHighest = Color(0xFF274131),
    inverseSurface = Creme,
    inverseOnSurface = Noite,
    error = Color(0xFFFF9E92),
    onError = Color(0xFF4A0A04),
)

private fun titulo(tamanho: Int, peso: FontWeight) =
    TextStyle(fontFamily = Barlow, fontSize = tamanho.sp, lineHeight = (tamanho * 1.15f).sp, fontWeight = peso)

private val Letras = Typography().let {
    it.copy(
        headlineSmall = titulo(26, FontWeight.Bold),
        titleLarge = titulo(24, FontWeight.Bold),
        titleMedium = titulo(19, FontWeight.Bold),
        labelLarge = titulo(17, FontWeight.Bold),
    )
}

/** Cores de colete. */
private val Coletes = listOf(
    Color(0xFF2468DC), Color(0xFFD93636), Color(0xFFFFC928), Color(0xFF2FA24A),
    Color(0xFFF07A1A), Color(0xFF8A3FC4), Color(0xFFE9EEF0), Color(0xFF13A3B4),
)

fun corDoTime(indice: Int): Color = Coletes[Math.floorMod(indice, Coletes.size)]

fun textoSobre(fundo: Color): Color = if (fundo.luminance() > 0.2f) Noite else Color.White

@Composable
fun TemaRacha(conteudo: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Cores, typography = Letras) {
        CompositionLocalProvider(LocalContentColor provides Creme, content = conteudo)
    }
}
