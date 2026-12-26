package com.jonasisaias.racha

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.jonasisaias.racha.ui.App
import com.jonasisaias.racha.ui.TemaRacha

class MainActivity : ComponentActivity() {
    private val vm: AppVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // O app é sempre escuro, então os ícones do sistema ficam sempre claros.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent { TemaRacha { App(vm) } }
    }

    override fun onStart() {
        super.onStart()
        ServicoJogo.telaAberta = true
        // Prepara a voz e, se o app foi fechado no meio do jogo, retoma o cronômetro.
        if (vm.dados.config.narracao) (application as RachaApp).narrador
        ServicoJogo.sincronizar(this)
        ServicoJogo.silenciar(this)
    }

    override fun onStop() {
        ServicoJogo.telaAberta = false
        super.onStop()
    }
}
