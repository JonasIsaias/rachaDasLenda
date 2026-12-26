package com.jonasisaias.racha

import com.jonasisaias.racha.dados.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CarreiraTest {
    private fun dia(ano: Int, mes: Int, dia: Int) =
        LocalDate.of(ano, mes, dia).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private var n = 0
    private fun partida(a: String, b: String, v: Lado?, vararg gols: Gol) = Partida(
        "p${n++}", 0, "ta", "tb", "Time 1", "Time 2", a.map { "$it" }, b.map { "$it" }, gols.toList(), 0, v, false, emptyList(),
    )

    private fun dados(vararg rachas: Racha, config: Config = Config()) =
        Dados(config, "abcdefgh".map { Jogador("$it", "$it".uppercase()) }, null, rachas.toList())

    private val g = { quem: String -> Gol(Lado.A, quem) }
    private val agora = dia(2026, 12, 26)

    @Test fun temporadasPorMesEAno() {
        val d = dados(
            Racha("1", dia(2025, 12, 31), partidas = listOf(partida("ab", "cd", Lado.B))),
            Racha("2", dia(2026, 11, 1), partidas = listOf(partida("ab", "cd", Lado.A, g("b"), g("b")))),
            Racha("3", dia(2026, 11, 30), partidas = listOf(partida("ac", "bd", Lado.A, g("a"), g("a")))),
            Racha("4", dia(2026, 12, 5), partidas = listOf(partida("cd", "ab", Lado.A, g("d")))),
        )
        val meses = Carreira.temporadas(d, true, agora)
        assertEquals(listOf("dezembro de 2026", "novembro de 2026", "dezembro de 2025"), meses.map { it.periodo.titulo })
        assertEquals(listOf(false, true, true), meses.map { it.encerrada })
        assertEquals("a", meses[1].campeao!!.jogador.id)
        assertEquals(listOf("a", "b"), meses[1].artilheiros.map { it.jogador.id })
        assertTrue(meses[2].artilheiros.isEmpty())
        val anos = Carreira.temporadas(d, false, agora)
        assertEquals(listOf(2026 to 3, 2025 to 1), anos.map { it.periodo.ano to it.rachas })
        // Dezembro de 2026 ainda não acabou: ninguém ganha o prêmio dele.
        assertEquals(setOf("a", "b"), Carreira.conquistas(d, agora).map { it.jogador }.toSet())
        assertEquals(Periodo(2027, 1), Periodo(2026, 12).mover(1))
        assertEquals(Periodo(2025, 12), Periodo(2026, 1).mover(-1))
    }

    @Test fun bagreReincidenteNoMesmoAno() {
        val d = dados(
            Racha("1", dia(2025, 12, 1), bagre = "a"), Racha("2", dia(2026, 1, 1), bagre = "a"),
            Racha("3", dia(2026, 2, 1), bagre = "b"), Racha("4", dia(2026, 9, 1), bagre = "b"),
        )
        val c = Carreira.conquistas(d, agora).single()
        assertEquals("b", c.jogador); assertEquals("2 vezes em 2026", c.detalhe)
    }

    @Test fun duplasERivais() {
        val d = dados(Racha("1", agora, partidas = listOf(
            partida("ab", "cd", Lado.A), partida("cd", "ab", Lado.B), partida("ab", "cd", null), partida("ac", "bd", Lado.A))))
        assertEquals(Dupla("a", "b", 3, 2), Carreira.duplas(d).first())
        val r = Carreira.rivalidades(d)
        assertEquals(Rivalidade("d", "a", 3, 4), r.first())
        assertEquals(1, r.count { it.perdedor == "b" && it.vencedor == "a" })
    }

    @Test fun sequenciaEAproveitamento() {
        val d = dados(Racha("1", agora, partidas = listOf(
            partida("a", "b", Lado.A), partida("a", "b", Lado.A), partida("a", "b", null), partida("a", "b", Lado.A))))
        val a = Regras.estatisticas(d, d.rachas).first { it.jogador.id == "a" }
        assertEquals(1, a.sequencia); assertEquals(2, a.melhorSequencia)
        assertEquals(10, a.pontos); assertEquals(83, a.aproveitamento); assertEquals(0, a.derrotas)
    }

    @Test fun nivelAcompanhaODesempenho() {
        val ps = List(12) { partida("abcd", "efgh", Lado.A, g("a"), g("a")) }
        val auto = Carreira.niveis(dados(Racha("1", agora, partidas = ps)))
        assertTrue(auto.getValue("a") > auto.getValue("b"))
        assertTrue(auto.getValue("b") > 3.0 && auto.getValue("e") < 3.0)
        assertTrue(auto.values.all { it in 1.0..5.0 })
        val fixo = Carreira.niveis(dados(Racha("1", agora, partidas = ps), config = Config(nivelAutomatico = false)))
        assertTrue(fixo.values.all { it == 3.0 })
        assertEquals(73, Carreira.geral(3.0)); assertEquals(50, Carreira.geral(1.0)); assertEquals(95, Carreira.geral(5.0))
    }

    @Test fun narracao() {
        val times = listOf(Time("x", "Time 1", 0, listOf("a", "b")), Time("y", "Time 2", 1, listOf("c", "d")))
        var r = Regras.iniciar(Racha("r", 0, times = times, fila = listOf("x", "y")), 0)
        assertEquals("Bola rolando! Time 1 contra Time 2.", Narracao.inicio(r))
        r = r.copy(jogo = r.jogo!!.copy(gols = listOf(Gol(Lado.A, "a", "b"))))
        val d = dados()
        assertEquals("Gol do Time 1! A, com passe de B! Time 1, 1. Time 2, 0.", Narracao.gol(d, r))
        r = r.copy(jogo = r.jogo!!.copy(gols = listOf(Gol(Lado.A, "a"), Gol(Lado.A, "c", contra = true))))
        assertTrue(Narracao.gol(d, r).endsWith("Contra, de C. Time 1, 2. Time 2, 0. Limite de gols!"))
        assertEquals("Fim de jogo! Vitória do Time 1.", Narracao.resultado(Regras.finalizar(r, Config(), 1).partidas.last()))
    }

    @Test fun relogioDoAlarme() {
        val c = Config(duracaoMin = 2)
        val j = Jogo("x", "y", emptyList(), emptyList(), ligadoEm = 1000)
        assertEquals(121_000L, Regras.fimPrevisto(c, j, 50_000))
        assertNull(Regras.fimPrevisto(c, Regras.alternarCronometro(j, 5000), 6000))
        assertNull(Regras.fimPrevisto(c.copy(fimPorTempo = false), j, 6000))
        val mais = Regras.maisUmMinuto(j, c, 130_000)
        assertEquals(190_000L, Regras.fimPrevisto(c, mais, 130_000))
    }

    @Test fun jsonGuardaFotoENovasOpcoes() {
        val d = Dados(Config(narracao = false, nivelAutomatico = false), listOf(Jogador("a", "A", foto = "a-1.jpg"), Jogador("b", "B")))
        assertEquals(d, Json.ler(Json.escrever(d)))
    }
}
