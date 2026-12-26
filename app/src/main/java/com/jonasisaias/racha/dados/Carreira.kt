package com.jonasisaias.racha.dados

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.pow
import kotlin.math.roundToInt

private val MESES = listOf(
    "janeiro", "fevereiro", "março", "abril", "maio", "junho",
    "julho", "agosto", "setembro", "outubro", "novembro", "dezembro",
)

/** Um mês ou, com [mes] nulo, um ano inteiro. */
data class Periodo(val ano: Int, val mes: Int? = null) : Comparable<Periodo> {
    val titulo get() = if (mes == null) "$ano" else "${MESES[mes - 1]} de $ano"

    fun contem(r: Racha): Boolean {
        val m = mesDe(r.data)
        return m.year == ano && (mes == null || m.monthValue == mes)
    }

    fun mover(n: Int): Periodo =
        if (mes == null) Periodo(ano + n) else YearMonth.of(ano, mes).plusMonths(n.toLong()).let { Periodo(it.year, it.monthValue) }

    override fun compareTo(other: Periodo) = compareValuesBy(this, other, { it.ano }, { it.mes ?: 0 })

    companion object {
        private fun mesDe(ms: Long) = YearMonth.from(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))
        fun de(ms: Long, porMes: Boolean) = mesDe(ms).let { Periodo(it.year, if (porMes) it.monthValue else null) }
    }
}

data class Temporada(
    val periodo: Periodo,
    val rachas: Int,
    /** Só vira campeão depois que o período termina; até lá é o líder. */
    val encerrada: Boolean,
    val campeao: Estatistica?,
    /** Mais de um quando empatam em gols. */
    val artilheiros: List<Estatistica>,
)

data class Dupla(val a: String, val b: String, val jogos: Int, val vitorias: Int)

data class Rivalidade(val perdedor: String, val vencedor: String, val derrotas: Int, val jogos: Int)

data class Conquista(val jogador: String, val emblema: String, val titulo: String, val detalhe: String)

/** Números que atravessam vários rachas: temporadas, conquistas, duplas, rivais e nível. */
object Carreira {

    /** Campeonato: pontos, depois vitórias, gols e assistências. */
    val ordemCampeonato: Comparator<Estatistica> =
        compareByDescending<Estatistica> { it.pontos }.thenByDescending { it.vitorias }
            .thenByDescending { it.gols }.thenByDescending { it.assistencias }

    /** Da mais recente para a mais antiga. */
    fun temporadas(d: Dados, porMes: Boolean, agora: Long): List<Temporada> {
        val corrente = Periodo.de(agora, porMes)
        return d.rachas.filter { it.partidas.isNotEmpty() }
            .groupBy { Periodo.de(it.data, porMes) }
            .toSortedMap(reverseOrder())
            .map { (p, rachas) ->
                val e = Regras.estatisticas(d, rachas).filter { it.jogos > 0 }
                val maisGols = e.maxOfOrNull { it.gols } ?: 0
                Temporada(
                    periodo = p,
                    rachas = rachas.size,
                    encerrada = p < corrente,
                    campeao = e.sortedWith(ordemCampeonato).firstOrNull(),
                    artilheiros = if (maisGols == 0) emptyList() else e.filter { it.gols == maisGols },
                )
            }
    }

    /** Artilheiro de cada mês encerrado e quem foi bagre duas vezes ou mais no mesmo ano. */
    fun conquistas(d: Dados, agora: Long): List<Conquista> {
        val artilheiros = temporadas(d, porMes = true, agora).filter { it.encerrada }.flatMap { t ->
            t.artilheiros.map {
                Conquista(it.jogador.id, "⚽", "Artilheiro do mês", "${t.periodo.titulo}: ${it.gols} ${if (it.gols == 1) "gol" else "gols"}")
            }
        }
        val bagres = d.rachas.mapNotNull { r -> r.bagre?.let { it to Periodo.de(r.data, porMes = false) } }
            .groupingBy { it }.eachCount().filter { it.value >= 2 }.entries
            .sortedWith(compareByDescending<Map.Entry<Pair<String, Periodo>, Int>> { it.key.second }.thenByDescending { it.value })
            .map { (k, vezes) -> Conquista(k.first, "🐟", "Bagre reincidente", "$vezes vezes em ${k.second.titulo}") }
        return artilheiros + bagres
    }

    private fun partidas(d: Dados) = d.rachas.flatMap { it.partidas }

    /** Quem mais vence junto primeiro. */
    fun duplas(d: Dados): List<Dupla> {
        val soma = LinkedHashMap<Pair<String, String>, IntArray>()
        partidas(d).forEach { p ->
            listOf(Lado.A to p.linhaA, Lado.B to p.linhaB).forEach { (lado, linha) ->
                val l = linha.distinct().sorted()
                for (i in l.indices) for (k in i + 1 until l.size) {
                    val s = soma.getOrPut(l[i] to l[k]) { IntArray(2) }
                    s[0]++
                    if (p.vencedor == lado) s[1]++
                }
            }
        }
        return soma.map { (par, s) -> Dupla(par.first, par.second, s[0], s[1]) }
            .sortedWith(compareByDescending<Dupla> { it.vitorias }.thenBy { it.jogos })
    }

    /** Quem mais perde para quem primeiro. */
    fun rivalidades(d: Dados): List<Rivalidade> {
        val jogos = HashMap<Pair<String, String>, Int>()
        val derrotas = LinkedHashMap<Pair<String, String>, Int>()
        partidas(d).forEach { p ->
            for (a in p.linhaA.distinct()) for (b in p.linhaB.distinct()) {
                jogos.merge(a to b, 1, Int::plus)
                jogos.merge(b to a, 1, Int::plus)
                when (p.vencedor) {
                    Lado.A -> derrotas.merge(b to a, 1, Int::plus)
                    Lado.B -> derrotas.merge(a to b, 1, Int::plus)
                    null -> Unit
                }
            }
        }
        return derrotas.map { (par, n) -> Rivalidade(par.first, par.second, n, jogos.getValue(par)) }
            .sortedWith(compareByDescending<Rivalidade> { it.derrotas }.thenBy { it.jogos })
    }

    /**
     * Nível de 1 a 5 pelo desempenho, no estilo Elo: ganhar de time mais forte vale mais.
     * Gol e assistência dão um ajuste pequeno, comparado com a média de quem jogou.
     * Parte do nível do cadastro, que é 3 para quem não teve nota.
     */
    fun niveis(d: Dados): Map<String, Double> {
        val pontos = HashMap<String, Double>()
        d.jogadores.forEach { pontos[it.id] = (it.nivel - 3) * 100.0 }
        if (d.config.nivelAutomatico) partidas(d).forEach { p ->
            val a = p.linhaA.filter { it in pontos }
            val b = p.linhaB.filter { it in pontos }
            if (a.isEmpty() || b.isEmpty()) return@forEach
            val diferenca = b.map { pontos.getValue(it) }.average() - a.map { pontos.getValue(it) }.average()
            val esperado = 1 / (1 + 10.0.pow(diferenca / 400))
            val resultado = when (p.vencedor) { Lado.A -> 1.0; Lado.B -> 0.0; null -> 0.5 }
            val time = 24 * (resultado - esperado)
            val individual = (a + b).associateWith { id ->
                p.gols.sumOf { g ->
                    (if (g.autor == id) (if (g.contra) -5.0 else 5.0) else 0.0) + (if (g.assistencia == id) 3.0 else 0.0)
                }
            }
            val media = individual.values.average()
            a.forEach { pontos[it] = pontos.getValue(it) + time + individual.getValue(it) - media }
            b.forEach { pontos[it] = pontos.getValue(it) - time + individual.getValue(it) - media }
        }
        return pontos.mapValues { (3 + it.value / 100).coerceIn(1.0, 5.0) }
    }

    /** Nota da figurinha, de 50 a 95. */
    fun geral(nivel: Double) = (50 + (nivel - 1) / 4 * 45).roundToInt()
}
