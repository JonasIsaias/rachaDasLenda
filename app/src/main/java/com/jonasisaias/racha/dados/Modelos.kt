package com.jonasisaias.racha.dados

import java.util.UUID

fun novoId(): String = UUID.randomUUID().toString()

enum class RegraEmpate(val titulo: String, val descricao: String) {
    SAEM_OS_DOIS("Saem os dois", "Entram os dois próximos da fila"),
    FICA_QUEM_ESTAVA("Fica quem estava", "O time que já estava em quadra continua"),
    FICA_DESAFIANTE("Fica quem entrou", "O time que acabou de entrar continua"),
    PENALTIS("Pênaltis", "Você informa quem venceu nos pênaltis"),
    JOGAM_DE_NOVO("Jogam de novo", "Os mesmos dois times fazem outra partida"),
}

data class Config(
    val fimPorTempo: Boolean = true,
    val duracaoMin: Int = 10,
    val fimPorGols: Boolean = true,
    val limiteGols: Int = 2,
    val regraEmpate: RegraEmpate = RegraEmpate.SAEM_OS_DOIS,
    /** 0 = sem limite: o vencedor só sai quando perde (ou empata, conforme a regra). */
    val limiteVitorias: Int = 0,
    val jogadoresLinha: Int = 4,
    val avisoSonoro: Boolean = true,
    val narracao: Boolean = true,
    val nivelAutomatico: Boolean = true,
)

data class Jogador(
    val id: String,
    val nome: String,
    val nivel: Int = 3,
    val ativo: Boolean = true,
    /** Nome do arquivo na pasta de fotos do app. */
    val foto: String? = null,
)

data class Time(
    val id: String,
    val nome: String,
    val cor: Int,
    val jogadores: List<String> = emptyList(),
)

enum class Lado { A, B }

/** [autor] nulo = gol do goleiro. Em gol contra, [autor] é de quem defendia o outro lado. */
data class Gol(
    val lado: Lado,
    val autor: String?,
    val assistencia: String? = null,
    val contra: Boolean = false,
    val momentoMs: Long = 0,
)

data class Jogo(
    val timeA: String,
    val timeB: String,
    val linhaA: List<String>,
    val linhaB: List<String>,
    val gols: List<Gol> = emptyList(),
    /** Instante em que o cronômetro foi ligado; nulo quando pausado. */
    val ligadoEm: Long? = null,
    val acumuladoMs: Long = 0,
    val prorrogacaoMs: Long = 0,
    val ignorarLimites: Boolean = false,
) {
    fun placar(lado: Lado) = gols.count { it.lado == lado }
    fun linha(lado: Lado) = if (lado == Lado.A) linhaA else linhaB
    fun decorridoMs(agora: Long) =
        acumuladoMs + (ligadoEm?.let { (agora - it).coerceAtLeast(0) } ?: 0)
}

data class Partida(
    val id: String,
    val data: Long,
    val timeA: String,
    val timeB: String,
    val nomeA: String,
    val nomeB: String,
    val linhaA: List<String>,
    val linhaB: List<String>,
    val gols: List<Gol>,
    val duracaoMs: Long,
    val vencedor: Lado?,
    val penaltis: Boolean,
    /** Fila antes da partida, para poder desfazer. */
    val filaAntes: List<String>,
) {
    fun placar(lado: Lado) = gols.count { it.lado == lado }
    val idVencedor: String?
        get() = when (vencedor) {
            Lado.A -> timeA
            Lado.B -> timeB
            null -> null
        }
}

data class Racha(
    val id: String,
    val data: Long,
    val presentes: List<String> = emptyList(),
    val times: List<Time> = emptyList(),
    /** Ordem de entrada: os dois primeiros são os que jogam. */
    val fila: List<String> = emptyList(),
    val partidas: List<Partida> = emptyList(),
    val jogo: Jogo? = null,
    val mvp: String? = null,
    val bagre: String? = null,
) {
    fun time(id: String) = times.firstOrNull { it.id == id }
}

data class Dados(
    val config: Config = Config(),
    val jogadores: List<Jogador> = emptyList(),
    val atual: Racha? = null,
    val historico: List<Racha> = emptyList(),
) {
    fun nome(id: String?) = jogadores.firstOrNull { it.id == id }?.nome ?: "Goleiro"
    /** Todos os rachas, do mais antigo ao de hoje. */
    val rachas get() = historico + listOfNotNull(atual)
    val ativos get() = jogadores.filter { it.ativo }.sortedBy { it.nome.lowercase() }
}
