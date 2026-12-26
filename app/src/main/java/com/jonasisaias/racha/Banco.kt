package com.jonasisaias.racha

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.AtomicFile
import android.util.Base64
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jonasisaias.racha.dados.Dados
import com.jonasisaias.racha.dados.Json
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors
import kotlin.math.max

class RachaApp : Application() {
    val banco by lazy { Banco(this) }
    val narrador by lazy { Narrador(this) }
}

/**
 * Guarda tudo no aparelho e salva a cada mudança. Não usa internet.
 * É único no app: a tela e a notificação da partida mexem nos mesmos dados. Usar na thread principal.
 */
class Banco(private val app: Application) {
    private val arquivo = File(app.filesDir, "racha.json")
    private val pastaFotos = File(app.filesDir, "fotos")
    private val gravador = Executors.newSingleThreadExecutor()

    var aviso by mutableStateOf<String?>(null)
    var dados by mutableStateOf(carregar())
        private set

    private fun carregar(): Dados {
        if (!arquivo.exists()) return Dados()
        return try {
            Json.ler(AtomicFile(arquivo).readFully().toString(Charsets.UTF_8))
        } catch (e: Exception) {
            Log.e("Racha", "Falha ao ler os dados", e)
            runCatching { arquivo.copyTo(File(arquivo.parentFile, "racha-com-erro.json"), overwrite = true) }
            aviso = "Não consegui ler os dados salvos. Use Configurações > Restaurar backup."
            Dados()
        }
    }

    fun mudar(f: (Dados) -> Dados) {
        val antes = dados
        val novo = f(antes)
        dados = novo
        gravador.execute { gravar(novo) }
        if (antes.atual?.jogo != novo.atual?.jogo || antes.config != novo.config) ServicoJogo.sincronizar(app)
    }

    private fun gravar(d: Dados) {
        val destino = AtomicFile(arquivo)
        try {
            val saida = destino.startWrite()
            try {
                saida.write(Json.escrever(d).toByteArray(Charsets.UTF_8))
                destino.finishWrite(saida)
            } catch (e: IOException) {
                destino.failWrite(saida)
                throw e
            }
        } catch (e: IOException) {
            Log.e("Racha", "Falha ao salvar", e)
            aviso = "Não consegui salvar. Verifique o espaço livre do celular."
        }
    }

    // ---------- Fotos ----------

    fun arquivoFoto(nome: String) = File(pastaFotos, File(nome).name)

    /** Copia a imagem escolhida para o app, quadrada e pequena. Demora: chamar fora da thread principal. */
    fun importarFoto(jogador: String, uri: Uri): String {
        val original = abrir(uri)
        val lado = minOf(original.width, original.height)
        // Em foto em pé o rosto costuma estar na parte de cima.
        val y = ((original.height - lado) * 0.25f).toInt()
        val quadrada = Bitmap.createBitmap(original, (original.width - lado) / 2, y, lado, lado)
        val pequena = Bitmap.createScaledBitmap(quadrada, LADO_FOTO, LADO_FOTO, true)
        val bytes = ByteArrayOutputStream().also { pequena.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
        val nome = "$jogador-${System.currentTimeMillis()}.jpg"
        pastaFotos.mkdirs()
        arquivoFoto(nome).writeBytes(bytes)
        return nome
    }

    private fun abrir(uri: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(app.contentResolver, uri)) { d, info, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val reducao = max(1, minOf(info.size.width, info.size.height) / LADO_FOTO)
                d.setTargetSampleSize(reducao)
            }
        }
        fun <T> ler(f: (java.io.InputStream) -> T): T =
            (app.contentResolver.openInputStream(uri) ?: throw IOException("Imagem indisponível")).use(f)
        val medida = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ler { BitmapFactory.decodeStream(it, null, medida) }
        val opcoes = BitmapFactory.Options().apply {
            inSampleSize = max(1, minOf(medida.outWidth, medida.outHeight) / LADO_FOTO)
        }
        return ler { BitmapFactory.decodeStream(it, null, opcoes) } ?: throw IOException("Imagem inválida")
    }

    fun apagarFoto(nome: String?) {
        if (nome != null) gravador.execute { arquivoFoto(nome).delete() }
    }

    // ---------- Backup ----------

    /** Os dados e as fotos em um arquivo só. */
    fun textoDoBackup(): String {
        val fotos = JSONObject()
        dados.jogadores.mapNotNull { it.foto }.forEach { nome ->
            val f = arquivoFoto(nome)
            if (f.exists()) fotos.put(nome, Base64.encodeToString(f.readBytes(), Base64.NO_WRAP))
        }
        return JSONObject(Json.escrever(dados)).put("fotos", fotos).toString()
    }

    /** Troca tudo pelo backup, já validado por [Json.ler]. */
    fun restaurar(texto: String) {
        val novo = Json.ler(texto)
        val fotos = JSONObject(texto).optJSONObject("fotos")
        pastaFotos.mkdirs()
        fotos?.keys()?.forEach { nome ->
            arquivoFoto(nome).writeBytes(Base64.decode(fotos.getString(nome), Base64.NO_WRAP))
        }
        mudar { novo }
    }

    private companion object {
        const val LADO_FOTO = 600
    }
}
