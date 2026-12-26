package com.jonasisaias.racha.dados

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Mensagens prontas para o WhatsApp e formatações. */
object Textos {
    private val br = Locale("pt", "BR")

    fun data(ms: Long): String = SimpleDateFormat("dd/MM/yyyy", br).format(Date(ms))
    fun hora(ms: Long): String = SimpleDateFormat("HH:mm", br).format(Date(ms))

    fun relogio(ms: Long): String {
        val s = ms.coerceAtLeast(0) / 1000
        return "%02d:%02d".format(s / 60, s % 60)
    }

    fun gol(d: Dados, g: Gol): String {
        val autor = d.nome(g.autor)
        return when {
            g.contra -> "$autor (contra)"
            g.assistencia != null -> "$autor (assist. ${d.nome(g.assistencia)})"
            else -> autor
        }
    }

    fun placar(p: Partida): String {
        val pen = if (p.penaltis) " (pên. ${if (p.vencedor == Lado.A) p.nomeA else p.nomeB})" else ""
        return "${p.nomeA} ${p.placar(Lado.A)} x ${p.placar(Lado.B)} ${p.nomeB}$pen"
    }

    fun times(d: Dados, r: Racha): String = buildString {
        append("⚽ *Racha das Lendas* · ${data(r.data)}\n")
        r.fila.mapNotNull { r.time(it) }.forEach { t ->
            append("\n*${t.nome}*\n")
            t.jogadores.forEach { append("- ${d.nome(it)}\n") }
        }
    }.trim()

    fun resumo(d: Dados, r: Racha): String = buildString {
        append("⚽ *Racha das Lendas* · ${data(r.data)}\n")
        if (r.partidas.isNotEmpty()) {
            append("\n*Partidas*\n")
            r.partidas.forEach { p ->
                append("${placar(p)}\n")
                p.gols.forEach { append("   ⚽ ${gol(d, it)}\n") }
            }
            append("\n*Classificação*\n")
            Regras.classificacao(r).filter { it.v + it.e + it.d > 0 }.forEachIndexed { i, l ->
                append("${i + 1}. ${l.time.nome}: ${l.pontos} pts (${l.v}V ${l.e}E ${l.d}D)\n")
            }
        }
        val e = Regras.estatisticas(d, listOf(r))
        lista("Artilharia", e, this) { it.gols }
        lista("Assistências", e, this) { it.assistencias }
        if (r.mvp != null) append("\n🏆 MVP: *${d.nome(r.mvp)}*\n")
        if (r.bagre != null) append("${if (r.mvp == null) "\n" else ""}🐟 Bagre de ouro: *${d.nome(r.bagre)}*\n")
    }.trim()

    private fun lista(titulo: String, e: List<Estatistica>, sb: StringBuilder, valor: (Estatistica) -> Int) {
        val top = e.filter { valor(it) > 0 }.sortedByDescending(valor).take(5)
        if (top.isEmpty()) return
        sb.append("\n*$titulo*\n")
        top.forEach { sb.append("${it.jogador.nome}: ${valor(it)}\n") }
    }
}
