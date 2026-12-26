package com.jonasisaias.racha

import android.app.Application
import android.net.Uri
import android.util.AtomicFile
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.jonasisaias.racha.dados.Dados
import com.jonasisaias.racha.dados.Jogador
import com.jonasisaias.racha.dados.Jogo
import com.jonasisaias.racha.dados.Json
import com.jonasisaias.racha.dados.Racha
import com.jonasisaias.racha.dados.Regras
import com.jonasisaias.racha.dados.novoId
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors

/** Guarda tudo no aparelho e salva a cada mudança. Não usa internet. */
class AppVM(app: Application) : AndroidViewModel(app) {
    private val arquivo = File(app.filesDir, "racha.json")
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
        val novo = f(dados)
        dados = novo
        gravador.execute { gravar(novo) }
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
        Regras.aplicarSorteio(r, Regras.sortear(presentes, dados.config.jogadoresLinha))
    }

    fun encerrar(mvp: String?, bagre: String?) = mudar { d ->
        val r = d.atual ?: return@mudar d
        if (r.partidas.isEmpty()) d.copy(atual = null)
        else d.copy(atual = null, historico = d.historico + r.copy(jogo = null, mvp = mvp, bagre = bagre))
    }

    fun exportar(uri: Uri) {
        val conteudo = Json.escrever(dados)
        aviso = try {
            val saida = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                ?: throw IOException("Arquivo indisponível")
            saida.use { it.write(conteudo.toByteArray(Charsets.UTF_8)) }
            "Backup salvo"
        } catch (e: Exception) {
            Log.e("Racha", "Falha no backup", e)
            "Não consegui salvar o backup"
        }
    }

    /** Lê o backup sem aplicar, para a tela pedir confirmação antes. */
    fun lerBackup(uri: Uri): Dados? = try {
        val entrada = getApplication<Application>().contentResolver.openInputStream(uri)
            ?: throw IOException("Arquivo indisponível")
        entrada.use { Json.ler(it.readBytes().toString(Charsets.UTF_8)) }
    } catch (e: Exception) {
        Log.e("Racha", "Backup inválido", e)
        aviso = "Este arquivo não é um backup válido do racha"
        null
    }

    override fun onCleared() {
        gravador.shutdown()
    }
}
