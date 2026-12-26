package com.jonasisaias.racha

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale

/** Fala em português com a voz do próprio celular, baixando a música enquanto fala. */
class Narrador(private val ctx: Context) {
    enum class Estado { CARREGANDO, PRONTO, SEM_VOZ }

    var estado = Estado.CARREGANDO
        private set

    private val principal = Handler(Looper.getMainLooper())
    private val atributos = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val som = ctx.getSystemService(AudioManager::class.java)
    private val foco = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(atributos)
        .build()
    private var espera: String? = null
    private var numero = 0
    private val voz: TextToSpeech = TextToSpeech(ctx) { r -> principal.post { iniciou(r) } }

    private fun iniciou(resultado: Int) {
        val ok = resultado == TextToSpeech.SUCCESS &&
            voz.setLanguage(Locale("pt", "BR")) >= TextToSpeech.LANG_AVAILABLE
        estado = if (ok) Estado.PRONTO else Estado.SEM_VOZ
        if (!ok) Log.w("Narrador", "Sem voz em português")
        voz.setAudioAttributes(atributos)
        voz.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) = terminou(id)
            @Deprecated("Exigido pela classe")
            override fun onError(id: String?) = terminou(id)
        })
        espera?.let { falar(it) }
        espera = null
    }

    private fun terminou(id: String?) {
        principal.post { if (id == "$numero") som.abandonAudioFocusRequest(foco) }
    }

    /** Uma frase nova corta a anterior: o placar mais recente é o que vale. */
    fun falar(texto: String) {
        if (texto.isBlank()) return
        when (estado) {
            Estado.CARREGANDO -> espera = texto
            Estado.SEM_VOZ -> Log.i("Narrador", "(sem voz) $texto")
            Estado.PRONTO -> {
                Log.i("Narrador", texto)
                som.requestAudioFocus(foco)
                numero++
                voz.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "$numero")
            }
        }
    }
}
