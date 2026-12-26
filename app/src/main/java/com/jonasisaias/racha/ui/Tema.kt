package com.jonasisaias.racha.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

private val Claro = lightColorScheme(
    primary = Color(0xFF0B5D3B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBD9),
    onPrimaryContainer = Color(0xFF00210F),
    secondary = Color(0xFF8A5200),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDDB0),
    onSecondaryContainer = Color(0xFF2B1700),
    background = Color(0xFFF5F7F4),
    onBackground = Color(0xFF161D19),
    surface = Color(0xFFF5F7F4),
    onSurface = Color(0xFF161D19),
)

private val Escuro = darkColorScheme(
    primary = Color(0xFF7FD8A8),
    onPrimary = Color(0xFF00391F),
    primaryContainer = Color(0xFF0B5D3B),
    onPrimaryContainer = Color(0xFFCDEBD9),
    secondary = Color(0xFFFFB95C),
    onSecondary = Color(0xFF482900),
    secondaryContainer = Color(0xFF673D00),
    onSecondaryContainer = Color(0xFFFFDDB0),
    background = Color(0xFF0E1512),
    onBackground = Color(0xFFDEE4DF),
    surface = Color(0xFF0E1512),
    onSurface = Color(0xFFDEE4DF),
)

/** Cores de colete. */
private val Coletes = listOf(
    Color(0xFF1558C0), Color(0xFFC62828), Color(0xFFFFC928), Color(0xFF2E7D32),
    Color(0xFFEF6C00), Color(0xFF6A1B9A), Color(0xFF37474F), Color(0xFF00838F),
)

fun corDoTime(indice: Int): Color = Coletes[Math.floorMod(indice, Coletes.size)]

fun textoSobre(fundo: Color): Color = if (fundo.luminance() > 0.35f) Color(0xFF161D19) else Color.White

@Composable
fun TemaRacha(conteudo: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Escuro else Claro, content = conteudo)
}
