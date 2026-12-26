package com.jonasisaias.racha.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jonasisaias.racha.RachaApp
import com.jonasisaias.racha.dados.Jogador
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val fotos = LruCache<String, ImageBitmap>(40)

/** Foto do jogador, ou nulo enquanto carrega e para quem não tem. */
@Composable
fun fotoDe(nome: String?, inteira: Boolean = false): ImageBitmap? {
    val banco = (LocalContext.current.applicationContext as RachaApp).banco
    val chave = "$nome|$inteira"
    val foto by produceState(fotos.get(chave), chave) {
        value = fotos.get(chave)
        if (value == null && nome != null) {
            value = withContext(Dispatchers.IO) {
                val opcoes = BitmapFactory.Options().apply { inSampleSize = if (inteira) 1 else 4 }
                BitmapFactory.decodeFile(banco.arquivoFoto(nome).path, opcoes)?.asImageBitmap()
            }?.also { fotos.put(chave, it) }
        }
    }
    return foto
}

@Composable
fun Avatar(j: Jogador, tamanho: Dp = 40.dp) {
    val foto = fotoDe(j.foto)
    Box(
        Modifier.size(tamanho).clip(CircleShape).background(Color(0xFF1D5A37)).border(1.5.dp, Ouro, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (foto != null) {
            Image(foto, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(tamanho))
        } else {
            Text(
                j.nome.take(1).uppercase(),
                fontFamily = Barlow, fontWeight = FontWeight.ExtraBold, fontSize = (tamanho.value * 0.5f).sp,
            )
        }
    }
}
