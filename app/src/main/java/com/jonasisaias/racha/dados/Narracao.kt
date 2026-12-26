package com.jonasisaias.racha.dados

/** Frases que o celular fala. */
object Narracao {
    const val UM_MINUTO = "Falta um minuto!"

    fun inicio(r: Racha): String {
        val j = r.jogo ?: return ""
        return "Bola rolando! ${nome(r, j, Lado.A)} contra ${nome(r, j, Lado.B)}."
    }

    /** Fala o último gol e o placar. */
    fun gol(d: Dados, r: Racha): String {
        val j = r.jogo ?: return ""
        val g = j.gols.lastOrNull() ?: return ""
        val quem = when {
            g.contra && g.autor == null -> "Contra, do goleiro."
            g.contra -> "Contra, de ${d.nome(g.autor)}."
            g.autor == null -> "Do goleiro!"
            g.assistencia != null -> "${d.nome(g.autor)}, com passe de ${d.nome(g.assistencia)}!"
            else -> "${d.nome(g.autor)}!"
        }
        val limite = d.config.fimPorGols && !j.ignorarLimites && j.placar(g.lado) >= d.config.limiteGols
        return "Gol do ${nome(r, j, g.lado)}! $quem ${placar(r, j)}" + if (limite) " Limite de gols!" else ""
    }

    fun fimDoTempo(r: Racha): String = r.jogo?.let { "Acabou o tempo! ${placar(r, it)}" }.orEmpty()

    fun resultado(p: Partida): String {
        val vencedor = when (p.vencedor) {
            Lado.A -> p.nomeA
            Lado.B -> p.nomeB
            null -> return "Fim de jogo! Empate."
        }
        return "Fim de jogo! Vitória do $vencedor" + if (p.penaltis) ", nos pênaltis." else "."
    }

    private fun nome(r: Racha, j: Jogo, l: Lado) =
        r.time(if (l == Lado.A) j.timeA else j.timeB)?.nome ?: "Time ${l.name}"

    private fun placar(r: Racha, j: Jogo) =
        "${nome(r, j, Lado.A)}, ${j.placar(Lado.A)}. ${nome(r, j, Lado.B)}, ${j.placar(Lado.B)}."
}
