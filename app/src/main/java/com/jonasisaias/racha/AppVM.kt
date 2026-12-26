package com.jonasisaias.racha

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jonasisaias.racha.dados.Carreira
import com.jonasisaias.racha.dados.Dados
import com.jonasisaias.racha.dados.Gol
import com.jonasisaias.racha.dados.Jogador
import com.jonasisaias.racha.dados.Jogo
import com.jonasisaias.racha.dados.Json
import com.jonasisaias.racha.dados.Lado
import com.jonasisaias.racha.dados.Narracao
import com.jonasisaias.racha.dados.Racha
import com.jonasisaias.racha.dados.Regras
import com.jonasisaias.racha.dados.novoId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class AppVM(app: Application) : AndroidViewModel(app) {
    private val racha = app as RachaApp
    private val banco get() = racha.banco
    private val narrador get() = racha.narrador

    val dados: Dados get() = banco.dados
    var aviso: String?
        get() = banco.aviso
        set(v) { banco.aviso = v }

    fun mudar(f: (Dados) -> Dados) = banco.mudar(f)

    fun mudarRacha(f: (Racha) -> Racha) = mudar { d ->
        d.copy(atual = f(d.atual ?: Racha(novoId(), System.currentTimeMillis())))
    }

    fun mudarJogo(f: (Jogo) -> Jogo) = mudarRacha { r -> r.copy(jogo = r.jogo?.let(f)) }

    /** Devolve uma mensagem de erro, ou nulo se deu certo. */
    fun salvarJogador(id: String?, nomeDigitado: String, nivel: Int): String? {
        val nome = nomeDigitado.trim().replace(Regex("\\s+"), " ")
        if (nome.isEmpty()) return "Digite o nome"
        val igual = dados.jogadores.firstOrNull { it.nome.equals(nome, ignoreCase = true) && it.id != id }
        if (igual != null && (igual.ativo || id != null)) return "Já existe \"$nome\". Use um apelido."
        when {
            id != null -> mudar { d ->
                d.copy(jogadores = d.jogadores.map { if (it.id == id) it.copy(nome = nome, nivel = nivel) else it })
            }
            else -> {
                // Quem foi removido e voltou recupera as estatísticas.
                val jogador = igual?.copy(nome = nome, nivel = nivel, ativo = true) ?: Jogador(novoId(), nome, nivel)
                mudar { d -> d.copy(jogadores = d.jogadores.filter { it.id != jogador.id } + jogador) }
                mudarRacha { Regras.marcarPresenca(it, jogador.id, true) }
            }
        }
        return null
    }

    fun removerJogador(id: String) = mudar { d ->
        d.copy(
            jogadores = d.jogadores.map { if (it.id == id) it.copy(ativo = false) else it },
            atual = d.atual?.let { Regras.marcarPresenca(it, id, false) },
        )
    }

    fun sortear() = mudarRacha { r ->
        val presentes = dados.jogadores.filter { it.id in r.presentes }
        val niveis = Carreira.niveis(dados)
        Regras.aplicarSorteio(
            r,
            Regras.sortear(presentes, dados.config.jogadoresLinha) { niveis[it.id] ?: it.nivel.toDouble() },
        )
    }

    // ---------- Partida, com narração ----------

    private fun narrar(texto: String) {
        if (dados.config.narracao) narrador.falar(texto)
    }

    fun iniciarPartida() {
        mudarRacha { Regras.iniciar(it, System.currentTimeMillis()) }
        dados.atual?.let { narrar(Narracao.inicio(it)) }
    }

    fun marcarGol(gol: Gol) {
        mudarJogo { it.copy(gols = it.gols + gol.copy(momentoMs = it.decorridoMs(System.currentTimeMillis()))) }
        dados.atual?.let { narrar(Narracao.gol(dados, it)) }
    }

    fun finalizarPartida(penaltis: Lado?) {
        mudarRacha { Regras.finalizar(it, dados.config, System.currentTimeMillis(), penaltis) }
        dados.atual?.partidas?.lastOrNull()?.let { narrar(Narracao.resultado(it)) }
    }

    fun testarVoz() {
        if (narrador.estado == Narrador.Estado.SEM_VOZ) {
            aviso = "Este celular não tem voz em português. Instale em Configurações do Android > Texto para fala."
        } else {
            narrador.falar("Gol do Time 1! Bola rolando no Racha das Lendas.")
        }
    }

    // ---------- Fotos ----------

    fun trocarFoto(jogador: String, uri: Uri) {
        viewModelScope.launch {
            try {
                val nome = withContext(Dispatchers.IO) { banco.importarFoto(jogador, uri) }
                definirFoto(jogador, nome)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("Racha", "Falha na foto", e)
                aviso = "Não consegui usar essa foto"
            }
        }
    }

    fun definirFoto(jogador: String, nome: String?) {
        val antiga = dados.jogadores.firstOrNull { it.id == jogador }?.foto
        mudar { d -> d.copy(jogadores = d.jogadores.map { if (it.id == jogador) it.copy(foto = nome) else it }) }
        banco.apagarFoto(antiga)
    }

    fun encerrar(mvp: String?, bagre: String?) = mudar { d ->
        val r = d.atual ?: return@mudar d
        if (r.partidas.isEmpty()) d.copy(atual = null)
        else d.copy(atual = null, historico = d.historico + r.copy(jogo = null, mvp = mvp, bagre = bagre))
    }

    fun exportar(uri: Uri) {
        aviso = try {
            val conteudo = banco.textoDoBackup()
            val saida = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                ?: throw IOException("Arquivo indisponível")
            saida.use { it.write(conteudo.toByteArray(Charsets.UTF_8)) }
            "Backup salvo"
        } catch (e: Exception) {
            Log.e("Racha", "Falha no backup", e)
            "Não consegui salvar o backup"
        }
    }

    /** Lê e valida o backup sem aplicar, para a tela pedir confirmação antes. */
    fun lerBackup(uri: Uri): Pair<Dados, String>? = try {
        val entrada = getApplication<Application>().contentResolver.openInputStream(uri)
            ?: throw IOException("Arquivo indisponível")
        val texto = entrada.use { it.readBytes().toString(Charsets.UTF_8) }
        Json.ler(texto) to texto
    } catch (e: Exception) {
        Log.e("Racha", "Backup inválido", e)
        aviso = "Este arquivo não é um backup válido do racha"
        null
    }

    fun restaurar(texto: String) {
        aviso = try {
            banco.restaurar(texto)
            "Backup restaurado"
        } catch (e: Exception) {
            Log.e("Racha", "Falha ao restaurar", e)
            "Não consegui restaurar o backup"
        }
    }
}
