package com.jonasisaias.racha

import com.jonasisaias.racha.dados.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class RegrasTest {
    private val cfg = Config()

    private fun racha(n: Int = 4): Racha {
        val times = (1..n).map { t -> Time("t$t", "Time $t", t - 1, (1..4).map { "j$t$it" }) }
        return Racha("r", 0, times.flatMap { it.jogadores }, times, times.map { it.id })
    }

    private fun Racha.jogar(a: Int, b: Int, c: Config = cfg, pen: Lado? = null): Racha {
        val r = Regras.iniciar(this, 0)
        val gols = List(a) { Gol(Lado.A, r.jogo!!.linhaA[0]) } + List(b) { Gol(Lado.B, r.jogo!!.linhaB[0]) }
        return Regras.finalizar(r.copy(jogo = r.jogo!!.copy(gols = gols)), c, 1000, pen)
    }

    @Test fun padraoDoRacha() {
        assertEquals(2, cfg.limiteGols)
        assertEquals(4, cfg.jogadoresLinha)
        assertEquals(RegraEmpate.SAEM_OS_DOIS, cfg.regraEmpate)
        assertEquals(0, cfg.limiteVitorias)
    }

    @Test fun vencedorFicaEPerdedorVaiProFim() {
        assertEquals(listOf("t1", "t3", "t4", "t2"), racha().jogar(2, 0).fila)
        assertEquals(listOf("t2", "t3", "t4", "t1"), racha().jogar(0, 2).fila)
    }

    @Test fun vencedorSemLimite() {
        var r = racha()
        repeat(10) { r = r.jogar(2, 1); assertEquals("t1", r.fila[0]) }
        assertEquals(10, Regras.vitoriasSeguidas(r, "t1"))
    }

    @Test fun limiteDeVitoriasTiraOVencedor() {
        val c = cfg.copy(limiteVitorias = 2)
        val r = racha().jogar(2, 0, c).jogar(2, 0, c)
        assertEquals(listOf("t4", "t2", "t3", "t1"), r.fila)
    }

    @Test fun regrasDeEmpate() {
        fun fila(e: RegraEmpate, pen: Lado? = null) = racha().jogar(1, 1, cfg.copy(regraEmpate = e), pen).fila
        assertEquals(listOf("t3", "t4", "t2", "t1"), fila(RegraEmpate.SAEM_OS_DOIS))
        assertEquals(listOf("t1", "t3", "t4", "t2"), fila(RegraEmpate.FICA_QUEM_ESTAVA))
        assertEquals(listOf("t2", "t3", "t4", "t1"), fila(RegraEmpate.FICA_DESAFIANTE))
        assertEquals(listOf("t1", "t2", "t3", "t4"), fila(RegraEmpate.JOGAM_DE_NOVO))
        assertEquals(listOf("t2", "t3", "t4", "t1"), fila(RegraEmpate.PENALTIS, Lado.B))
    }

    @Test fun empateComTresEDoisTimes() {
        assertEquals(listOf("t3", "t2", "t1"), racha(3).jogar(0, 0).fila)
        assertEquals(setOf("t1", "t2"), racha(2).jogar(0, 0).fila.toSet())
    }

    @Test fun acabaPorTempoOuGols() {
        val j = Regras.iniciar(racha(), 0).jogo!!
        assertNull(Regras.acabou(cfg, j, 599_999))
        assertEquals(FimDeJogo.TEMPO, Regras.acabou(cfg, j, 600_000))
        assertNull(Regras.acabou(cfg, j.copy(gols = listOf(Gol(Lado.A, "x"), Gol(Lado.B, "y"))), 1))
        assertEquals(FimDeJogo.GOLS, Regras.acabou(cfg, j.copy(gols = List(2) { Gol(Lado.B, "x") }), 1))
        assertNull(Regras.acabou(cfg.copy(fimPorTempo = false), j, 9_999_999))
    }

    @Test fun cronometroPausaERetoma() {
        var j = Regras.iniciar(racha(), 1000).jogo!!
        j = Regras.alternarCronometro(j, 6000)
        assertEquals(5000, j.decorridoMs(50_000))
        j = Regras.alternarCronometro(j, 60_000)
        assertEquals(7000, j.decorridoMs(62_000))
    }

    @Test fun sorteioCompletoEEquilibrado() {
        val js = (1..18).map { Jogador("p$it", "P$it", 1 + it % 5) }
        val ts = Regras.sortear(js, 4, Random(1))
        assertEquals(listOf(4, 4, 4, 4, 2), ts.map { it.jogadores.size })
        assertEquals(18, ts.flatMap { it.jogadores }.toSet().size)
        val fortes = (1..8).map { Jogador("p$it", "P$it", if (it <= 4) 5 else 1) }
        Regras.sortear(fortes, 4, Random(2)).forEach { t ->
            assertEquals(2, t.jogadores.count { it.removePrefix("p").toInt() <= 4 })
        }
    }

    @Test fun desfazerPartidaDevolveFilaEPlacar() {
        val antes = racha()
        val r = Regras.desfazerPartida(antes.jogar(2, 1))
        assertEquals(antes.fila, r.fila)
        assertEquals(0, r.partidas.size)
        assertEquals(2, r.jogo!!.placar(Lado.A))
    }

    @Test fun classificacaoEEstatisticas() {
        val js = racha().presentes.map { Jogador(it, it.uppercase()) }
        var r = Regras.iniciar(racha(), 0)
        r = r.copy(jogo = r.jogo!!.copy(gols = listOf(
            Gol(Lado.A, "j11", "j12"), Gol(Lado.A, "j21", contra = true), Gol(Lado.B, null))))
        r = Regras.finalizar(r, cfg, 1)
        val d = Dados(jogadores = js, atual = r)
        val e = Regras.estatisticas(d, listOf(r)).associateBy { it.jogador.id }
        assertEquals(1, e["j11"]!!.gols); assertEquals(1, e["j12"]!!.assistencias)
        assertEquals(1, e["j21"]!!.golsContra); assertEquals(0, e["j21"]!!.gols)
        assertEquals(8, e.size)
        assertEquals("t1" to 3, Regras.classificacao(r).first().let { it.time.id to it.pontos })
        assertEquals("j11" to "j21", Regras.destaques(d, r))
        val texto = Textos.resumo(d, r.copy(mvp = "j11", bagre = "j21"))
        assertTrue(texto.contains("Time 1 2 x 1 Time 2")); assertTrue(texto.contains("MVP: *J11*"))
    }

    @Test fun jsonIdaEVolta() {
        val r = racha().jogar(2, 1).jogar(1, 1, pen = Lado.B)
        val aberto = Regras.iniciar(r, 77).let {
            it.copy(jogo = it.jogo!!.copy(gols = listOf(Gol(Lado.A, "j31", "j32", false, 5), Gol(Lado.B, null))))
        }
        val d = Dados(cfg.copy(duracaoMin = 7, regraEmpate = RegraEmpate.PENALTIS),
            listOf(Jogador("j11", "João \"Zé\"\nçã", 5, false)), aberto, listOf(r.copy(mvp = "j11")))
        assertEquals(d, Json.ler(Json.escrever(d)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun jsonDeOutroAppERecusado() { Json.ler("{\"x\":1}") }

    @Test fun saidaDoJogadorTiraDoTime() {
        val r = Regras.marcarPresenca(racha(), "j11", false)
        assertFalse("j11" in r.presentes); assertFalse("j11" in r.time("t1")!!.jogadores)
    }

    @Test fun reforcoValeSoNaPartida() {
        val r = Regras.iniciar(racha(), 0)
        val j = Regras.entrarNaPartida(r.jogo!!, Lado.A, "j31")
        assertTrue("j31" in j.linhaA)
        assertEquals(j, Regras.entrarNaPartida(j, Lado.B, "j31"))
        assertFalse("j31" in r.time("t1")!!.jogadores)
    }
}
