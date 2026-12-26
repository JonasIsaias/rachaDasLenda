package com.jonasisaias.racha.dados

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

enum class FimDeJogo { TEMPO, GOLS }

data class LinhaTabela(
    val time: Time,
    val pontos: Int,
    val v: Int,
    val e: Int,
    val d: Int,
    val saldo: Int,
    val golsPro: Int,
)

data class Estatistica(
    val jogador: Jogador,
    val jogos: Int = 0,
    val vitorias: Int = 0,
    val empates: Int = 0,
    /** Vitórias seguidas até a última partida. */
    val sequencia: Int = 0,
    val melhorSequencia: Int = 0,
    val gols: Int = 0,
    val assistencias: Int = 0,
    val golsContra: Int = 0,
    val mvps: Int = 0,
    val bagres: Int = 0,
) {
    val derrotas get() = jogos - vitorias - empates
    val pontos get() = vitorias * 3 + empates
    /** Pontos ganhos sobre os disputados, em %. */
    val aproveitamento get() = if (jogos == 0) 0 else (pontos * 100f / (jogos * 3)).roundToInt()

    /** Nota usada só para sugerir MVP e bagre. */
    val nota get() = gols * 3 + assistencias * 2 + vitorias - golsContra * 2
}

/** Regras do racha, sem nada de Android, para poderem ser testadas. */
object Regras {

    const val TOTAL_CORES = 8

    // ---------- Times ----------

    /**
     * Sorteia times completos com [porTime] jogadores; se sobrar gente, o último time fica
     * incompleto. Entre vários sorteios, escolhe o de níveis mais parecidos, segundo [nivel].
     */
    fun sortear(
        presentes: List<Jogador>,
        porTime: Int,
        rnd: Random = Random.Default,
        nivel: (Jogador) -> Double = { it.nivel.toDouble() },
    ): List<Time> {
        if (presentes.isEmpty() || porTime < 1) return emptyList()
        var melhor: List<List<Jogador>> = emptyList()
        var menor = Double.MAX_VALUE
        repeat(400) {
            val grupos = presentes.shuffled(rnd).chunked(porTime)
            val medias = grupos.map { g -> g.sumOf(nivel) / g.size }
            val media = medias.average()
            val desvio = medias.sumOf { abs(it - media) }
            if (desvio < menor - 1e-9) {
                menor = desvio
                melhor = grupos
            }
        }
        return melhor.mapIndexed { i, g ->
            Time(novoId(), "Time ${i + 1}", i % TOTAL_CORES, g.map { it.id })
        }
    }

    fun aplicarSorteio(r: Racha, times: List<Time>) =
        r.copy(times = times, fila = times.map { it.id }, jogo = null)

    fun adicionarTime(r: Racha): Racha {
        val numero = generateSequence(1) { it + 1 }.first { n -> r.times.none { it.nome == "Time $n" } }
        val cor = (0 until TOTAL_CORES).firstOrNull { c -> r.times.none { it.cor == c } }
            ?: (r.times.size % TOTAL_CORES)
        val t = Time(novoId(), "Time $numero", cor)
        return r.copy(times = r.times + t, fila = r.fila + t.id)
    }

    fun removerTime(r: Racha, id: String): Racha {
        if (r.jogo != null && (r.jogo.timeA == id || r.jogo.timeB == id)) return r
        return r.copy(times = r.times.filter { it.id != id }, fila = r.fila - id)
    }

    /** Move o jogador para [destino]; nulo deixa o jogador sem time. */
    fun moverJogador(r: Racha, jogador: String, destino: String?) = r.copy(
        times = r.times.map { t ->
            val sem = t.jogadores - jogador
            t.copy(jogadores = if (t.id == destino) sem + jogador else sem)
        },
    )

    fun marcarPresenca(r: Racha, jogador: String, presente: Boolean): Racha =
        if (presente) r.copy(presentes = (r.presentes + jogador).distinct())
        else moverJogador(r, jogador, null).copy(presentes = r.presentes - jogador)

    /** Coloca [id] na posição [pos] da fila, trocando de lugar com quem estava nela. */
    fun trocarNaFila(r: Racha, pos: Int, id: String): Racha {
        val de = r.fila.indexOf(id)
        if (de < 0 || pos !in r.fila.indices || r.jogo != null) return r
        val f = r.fila.toMutableList()
        f[de] = f[pos]
        f[pos] = id
        return r.copy(fila = f)
    }

    // ---------- Partida ----------

    fun podeIniciar(r: Racha): Boolean =
        r.jogo == null && r.fila.size >= 2 &&
            r.fila.take(2).all { id -> r.time(id)?.jogadores?.isNotEmpty() == true }

    fun iniciar(r: Racha, agora: Long): Racha {
        if (!podeIniciar(r)) return r
        val a = r.time(r.fila[0])!!
        val b = r.time(r.fila[1])!!
        return r.copy(jogo = Jogo(a.id, b.id, a.jogadores, b.jogadores, ligadoEm = agora))
    }

    fun alternarCronometro(j: Jogo, agora: Long) =
        if (j.ligadoEm != null) j.copy(ligadoEm = null, acumuladoMs = j.decorridoMs(agora))
        else j.copy(ligadoEm = agora)

    fun duracaoMs(c: Config, j: Jogo) = c.duracaoMin * 60_000L + j.prorrogacaoMs

    fun acabou(c: Config, j: Jogo, agora: Long): FimDeJogo? = when {
        c.fimPorGols && maxOf(j.placar(Lado.A), j.placar(Lado.B)) >= c.limiteGols -> FimDeJogo.GOLS
        c.fimPorTempo && j.decorridoMs(agora) >= duracaoMs(c, j) -> FimDeJogo.TEMPO
        else -> null
    }

    /** Dá mais um minuto a partir de [agora]. */
    fun maisUmMinuto(j: Jogo, c: Config, agora: Long) =
        j.copy(prorrogacaoMs = j.decorridoMs(agora) + 60_000 - c.duracaoMin * 60_000L)

    /** Instante em que o tempo acaba; nulo se o relógio está parado ou não há limite. */
    fun fimPrevisto(c: Config, j: Jogo, agora: Long): Long? =
        if (!c.fimPorTempo || j.ligadoEm == null || j.ignorarLimites) null
        else agora + duracaoMs(c, j) - j.decorridoMs(agora)

    /** Põe alguém de fora na partida atual, sem mudar o time de origem. */
    fun entrarNaPartida(j: Jogo, lado: Lado, jogador: String): Jogo {
        if (jogador in j.linhaA || jogador in j.linhaB) return j
        return if (lado == Lado.A) j.copy(linhaA = j.linhaA + jogador)
        else j.copy(linhaB = j.linhaB + jogador)
    }

    /** [penaltis]: quem venceu nos pênaltis; só vale em jogo empatado. */
    fun finalizar(r: Racha, c: Config, agora: Long, penaltis: Lado? = null): Racha {
        val j = r.jogo ?: return r
        val a = j.placar(Lado.A)
        val b = j.placar(Lado.B)
        val vencedor = when {
            a > b -> Lado.A
            b > a -> Lado.B
            else -> penaltis
        }
        val partida = Partida(
            id = novoId(),
            data = agora,
            timeA = j.timeA,
            timeB = j.timeB,
            nomeA = r.time(j.timeA)?.nome ?: "Time A",
            nomeB = r.time(j.timeB)?.nome ?: "Time B",
            linhaA = j.linhaA,
            linhaB = j.linhaB,
            gols = j.gols,
            duracaoMs = j.decorridoMs(agora),
            vencedor = vencedor,
            penaltis = a == b && penaltis != null,
            filaAntes = r.fila,
        )
        val comPartida = r.copy(partidas = r.partidas + partida, jogo = null)
        return comPartida.copy(fila = proximaFila(comPartida, c, partida))
    }

    private fun proximaFila(r: Racha, c: Config, p: Partida): List<String> {
        val resto = r.fila.filter { it != p.timeA && it != p.timeB }
        val venceu = p.idVencedor
        if (venceu != null) {
            val perdeu = if (venceu == p.timeA) p.timeB else p.timeA
            val atingiuLimite = c.limiteVitorias > 0 && vitoriasSeguidas(r, venceu) >= c.limiteVitorias
            return if (atingiuLimite) resto + perdeu + venceu else listOf(venceu) + resto + perdeu
        }
        // O time A é sempre o que já estava em quadra.
        return when (c.regraEmpate) {
            RegraEmpate.FICA_QUEM_ESTAVA -> listOf(p.timeA) + resto + p.timeB
            RegraEmpate.FICA_DESAFIANTE -> listOf(p.timeB) + resto + p.timeA
            RegraEmpate.JOGAM_DE_NOVO -> listOf(p.timeA, p.timeB) + resto
            // Quem entrou por último jogou menos, então volta antes na fila.
            RegraEmpate.SAEM_OS_DOIS, RegraEmpate.PENALTIS -> resto + p.timeB + p.timeA
        }
    }

    fun vitoriasSeguidas(r: Racha, time: String): Int =
        r.partidas.asReversed()
            .filter { it.timeA == time || it.timeB == time }
            .takeWhile { it.idVencedor == time }
            .size

    fun podeDesfazerPartida(r: Racha): Boolean {
        val p = r.partidas.lastOrNull() ?: return false
        return r.jogo == null && r.time(p.timeA) != null && r.time(p.timeB) != null
    }

    /** Reabre a última partida, pausada, com o placar que tinha. */
    fun desfazerPartida(r: Racha): Racha {
        if (!podeDesfazerPartida(r)) return r
        val p = r.partidas.last()
        val existentes = r.times.map { it.id }
        val fila = (p.filaAntes.filter { it in existentes } + existentes).distinct()
        return r.copy(
            partidas = r.partidas.dropLast(1),
            fila = fila,
            jogo = Jogo(
                p.timeA, p.timeB, p.linhaA, p.linhaB, p.gols,
                ligadoEm = null, acumuladoMs = p.duracaoMs, ignorarLimites = true,
            ),
        )
    }

    // ---------- Números ----------

    fun classificacao(r: Racha): List<LinhaTabela> = r.times.map { t ->
        var v = 0; var e = 0; var d = 0; var pro = 0; var contra = 0
        r.partidas.forEach { p ->
            val lado = when (t.id) {
                p.timeA -> Lado.A
                p.timeB -> Lado.B
                else -> return@forEach
            }
            when (p.vencedor) {
                null -> e++
                lado -> v++
                else -> d++
            }
            pro += p.placar(lado)
            contra += p.placar(if (lado == Lado.A) Lado.B else Lado.A)
        }
        LinhaTabela(t, v * 3 + e, v, e, d, pro - contra, pro)
    }.sortedWith(
        compareByDescending<LinhaTabela> { it.pontos }.thenByDescending { it.v }
            .thenByDescending { it.saldo }.thenByDescending { it.golsPro },
    )

    fun estatisticas(d: Dados, rachas: List<Racha>): List<Estatistica> {
        val mapa = LinkedHashMap<String, Estatistica>()
        d.jogadores.forEach { mapa[it.id] = Estatistica(it) }
        fun mudar(id: String?, f: (Estatistica) -> Estatistica) {
            val atual = mapa[id ?: return] ?: return
            mapa[id] = f(atual)
        }
        rachas.forEach { r ->
            r.partidas.forEach { p ->
                Lado.entries.forEach { lado ->
                    val linha = if (lado == Lado.A) p.linhaA else p.linhaB
                    linha.forEach { id ->
                        mudar(id) {
                            val venceu = p.vencedor == lado
                            val seguidas = if (venceu) it.sequencia + 1 else 0
                            it.copy(
                                jogos = it.jogos + 1,
                                vitorias = it.vitorias + if (venceu) 1 else 0,
                                empates = it.empates + if (p.vencedor == null) 1 else 0,
                                sequencia = seguidas,
                                melhorSequencia = maxOf(it.melhorSequencia, seguidas),
                            )
                        }
                    }
                }
                p.gols.forEach { g ->
                    if (g.contra) mudar(g.autor) { it.copy(golsContra = it.golsContra + 1) }
                    else mudar(g.autor) { it.copy(gols = it.gols + 1) }
                    mudar(g.assistencia) { it.copy(assistencias = it.assistencias + 1) }
                }
            }
            mudar(r.mvp) { it.copy(mvps = it.mvps + 1) }
            mudar(r.bagre) { it.copy(bagres = it.bagres + 1) }
        }
        return mapa.values.filter { it.jogos > 0 || it.mvps > 0 || it.bagres > 0 }
    }

    /** Sugestão de (MVP, bagre) do dia. */
    fun destaques(d: Dados, r: Racha): Pair<String?, String?> {
        val e = estatisticas(d, listOf(r)).filter { it.jogos > 0 }
        val mvp = e.maxWithOrNull(compareBy<Estatistica> { it.nota }.thenBy { it.gols })?.jogador?.id
        val bagre = e.filter { it.jogador.id != mvp }
            .minWithOrNull(compareBy<Estatistica> { it.nota }.thenByDescending { it.jogos })?.jogador?.id
        return mvp to bagre
    }
}
