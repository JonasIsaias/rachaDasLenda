package com.jonasisaias.racha.dados

import org.json.JSONArray
import org.json.JSONObject

/** Converte os dados de e para JSON. Campos ausentes recebem o valor padrão. */
object Json {
    private const val VERSAO = 1

    fun escrever(d: Dados): String = JSONObject().apply {
        put("app", "racha-das-lendas")
        put("versao", VERSAO)
        put("config", config(d.config))
        put("jogadores", lista(d.jogadores) {
            JSONObject().put("id", it.id).put("nome", it.nome).put("nivel", it.nivel).put("ativo", it.ativo)
                .apply { it.foto?.let { f -> put("foto", f) } }
        })
        d.atual?.let { put("atual", racha(it)) }
        put("historico", lista(d.historico, ::racha))
    }.toString()

    /** Lança exceção se o texto não for um backup deste app. */
    fun ler(texto: String): Dados {
        val o = JSONObject(texto)
        require(o.optString("app") == "racha-das-lendas") { "Arquivo não é um backup do racha" }
        require(o.optInt("versao", 1) <= VERSAO) { "Backup feito em uma versão mais nova do app" }
        return Dados(
            config = o.optJSONObject("config")?.let(::lerConfig) ?: Config(),
            jogadores = o.objetos("jogadores") {
                Jogador(it.getString("id"), it.getString("nome"), it.optInt("nivel", 3).coerceIn(1, 5), it.optBoolean("ativo", true), it.texto("foto"))
            },
            atual = o.optJSONObject("atual")?.let(::lerRacha),
            historico = o.objetos("historico", ::lerRacha),
        )
    }

    private fun config(c: Config) = JSONObject()
        .put("fimPorTempo", c.fimPorTempo).put("duracaoMin", c.duracaoMin)
        .put("fimPorGols", c.fimPorGols).put("limiteGols", c.limiteGols)
        .put("regraEmpate", c.regraEmpate.name).put("limiteVitorias", c.limiteVitorias)
        .put("jogadoresLinha", c.jogadoresLinha).put("avisoSonoro", c.avisoSonoro)
        .put("narracao", c.narracao).put("nivelAutomatico", c.nivelAutomatico)

    private fun lerConfig(o: JSONObject): Config {
        val p = Config()
        return Config(
            fimPorTempo = o.optBoolean("fimPorTempo", p.fimPorTempo),
            duracaoMin = o.optInt("duracaoMin", p.duracaoMin).coerceIn(1, 90),
            fimPorGols = o.optBoolean("fimPorGols", p.fimPorGols),
            limiteGols = o.optInt("limiteGols", p.limiteGols).coerceIn(1, 20),
            regraEmpate = RegraEmpate.entries.firstOrNull { it.name == o.optString("regraEmpate") } ?: p.regraEmpate,
            limiteVitorias = o.optInt("limiteVitorias", p.limiteVitorias).coerceIn(0, 20),
            jogadoresLinha = o.optInt("jogadoresLinha", p.jogadoresLinha).coerceIn(1, 10),
            avisoSonoro = o.optBoolean("avisoSonoro", p.avisoSonoro),
            narracao = o.optBoolean("narracao", p.narracao),
            nivelAutomatico = o.optBoolean("nivelAutomatico", p.nivelAutomatico),
        )
    }

    private fun racha(r: Racha): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("data", r.data)
        put("presentes", JSONArray(r.presentes))
        put("times", lista(r.times) {
            JSONObject().put("id", it.id).put("nome", it.nome).put("cor", it.cor).put("jogadores", JSONArray(it.jogadores))
        })
        put("fila", JSONArray(r.fila))
        put("partidas", lista(r.partidas, ::partida))
        r.jogo?.let { put("jogo", jogo(it)) }
        r.mvp?.let { put("mvp", it) }
        r.bagre?.let { put("bagre", it) }
    }

    private fun lerRacha(o: JSONObject) = Racha(
        id = o.getString("id"),
        data = o.getLong("data"),
        presentes = o.textos("presentes"),
        times = o.objetos("times") {
            Time(it.getString("id"), it.getString("nome"), it.optInt("cor", 0), it.textos("jogadores"))
        },
        fila = o.textos("fila"),
        partidas = o.objetos("partidas", ::lerPartida),
        jogo = o.optJSONObject("jogo")?.let(::lerJogo),
        mvp = o.texto("mvp"),
        bagre = o.texto("bagre"),
    )

    private fun jogo(j: Jogo): JSONObject = JSONObject().apply {
        put("timeA", j.timeA)
        put("timeB", j.timeB)
        put("linhaA", JSONArray(j.linhaA))
        put("linhaB", JSONArray(j.linhaB))
        put("gols", lista(j.gols, ::gol))
        j.ligadoEm?.let { put("ligadoEm", it) }
        put("acumuladoMs", j.acumuladoMs)
        put("prorrogacaoMs", j.prorrogacaoMs)
        put("ignorarLimites", j.ignorarLimites)
    }

    private fun lerJogo(o: JSONObject) = Jogo(
        timeA = o.getString("timeA"),
        timeB = o.getString("timeB"),
        linhaA = o.textos("linhaA"),
        linhaB = o.textos("linhaB"),
        gols = o.objetos("gols", ::lerGol),
        ligadoEm = if (o.has("ligadoEm")) o.getLong("ligadoEm") else null,
        acumuladoMs = o.optLong("acumuladoMs", 0),
        prorrogacaoMs = o.optLong("prorrogacaoMs", 0),
        ignorarLimites = o.optBoolean("ignorarLimites", false),
    )

    private fun partida(p: Partida): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("data", p.data)
        put("timeA", p.timeA)
        put("timeB", p.timeB)
        put("nomeA", p.nomeA)
        put("nomeB", p.nomeB)
        put("linhaA", JSONArray(p.linhaA))
        put("linhaB", JSONArray(p.linhaB))
        put("gols", lista(p.gols, ::gol))
        put("duracaoMs", p.duracaoMs)
        p.vencedor?.let { put("vencedor", it.name) }
        put("penaltis", p.penaltis)
        put("filaAntes", JSONArray(p.filaAntes))
    }

    private fun lerPartida(o: JSONObject) = Partida(
        id = o.getString("id"),
        data = o.getLong("data"),
        timeA = o.getString("timeA"),
        timeB = o.getString("timeB"),
        nomeA = o.getString("nomeA"),
        nomeB = o.getString("nomeB"),
        linhaA = o.textos("linhaA"),
        linhaB = o.textos("linhaB"),
        gols = o.objetos("gols", ::lerGol),
        duracaoMs = o.optLong("duracaoMs", 0),
        vencedor = o.texto("vencedor")?.let { Lado.valueOf(it) },
        penaltis = o.optBoolean("penaltis", false),
        filaAntes = o.textos("filaAntes"),
    )

    private fun gol(g: Gol): JSONObject = JSONObject().apply {
        put("lado", g.lado.name)
        g.autor?.let { put("autor", it) }
        g.assistencia?.let { put("assistencia", it) }
        put("contra", g.contra)
        put("momentoMs", g.momentoMs)
    }

    private fun lerGol(o: JSONObject) = Gol(
        lado = Lado.valueOf(o.getString("lado")),
        autor = o.texto("autor"),
        assistencia = o.texto("assistencia"),
        contra = o.optBoolean("contra", false),
        momentoMs = o.optLong("momentoMs", 0),
    )

    private fun <T> lista(itens: List<T>, f: (T) -> JSONObject): JSONArray {
        val a = JSONArray()
        itens.forEach { a.put(f(it)) }
        return a
    }

    private fun <T> JSONObject.objetos(chave: String, f: (JSONObject) -> T): List<T> {
        val a = optJSONArray(chave) ?: return emptyList()
        return (0 until a.length()).map { f(a.getJSONObject(it)) }
    }

    private fun JSONObject.textos(chave: String): List<String> {
        val a = optJSONArray(chave) ?: return emptyList()
        return (0 until a.length()).map { a.getString(it) }
    }

    private fun JSONObject.texto(chave: String): String? = if (has(chave)) getString(chave) else null
}
