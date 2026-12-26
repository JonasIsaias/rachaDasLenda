"""Abre o app num emulador, joga uma partida e fotografa as telas."""
import json, re, subprocess, sys, time, base64, os

PACOTE = "com.jonasisaias.racha"
SAIDA = "capturas"
os.makedirs(SAIDA, exist_ok=True)


def adb(*a, entrada=None):
    return subprocess.run(["adb", *a], input=entrada, capture_output=True, timeout=90).stdout


def sh(c, entrada=None):
    return adb("shell", c, entrada=entrada)


def gravar(d):
    sh(f"am force-stop {PACOTE}")
    sh(f"run-as {PACOTE} sh -c 'mkdir -p files; cat > files/racha.json'", json.dumps(d).encode())


def ler():
    return json.loads(adb("exec-out", f"run-as {PACOTE} cat files/racha.json"))


def abrir():
    sh(f"am start -W -n {PACOTE}/.MainActivity")
    time.sleep(4)
    assert sh(f"pidof {PACOTE}").strip(), "O app fechou sozinho"


def tela():
    for _ in range(5):
        sh("uiautomator dump /sdcard/t.xml")
        x = sh("cat /sdcard/t.xml").decode(errors="replace")
        if "<node" in x:
            return x
        time.sleep(1)
    raise AssertionError("Sem leitura da tela")


def tocar(texto, qual=0):
    x = tela()
    achados = re.findall(r'<node[^>]*?(?:text|content-desc)="%s"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % re.escape(texto), x)
    assert len(achados) > qual, f"Não achei '{texto}' na tela: " + str(re.findall(r'text="([^"]+)"', x))
    a, b, c, d = map(int, achados[qual])
    sh(f"input tap {(a + c) // 2} {(b + d) // 2}")
    time.sleep(1.5)


def foto(nome):
    with open(f"{SAIDA}/{nome}.png", "wb") as f:
        f.write(adb("exec-out", "screencap -p"))
    print("foto", nome, flush=True)


def dados():
    nomes = ["Jonas", "Rafa", "Cadu", "Biel", "Léo", "Marquinhos", "Digão", "Tuca",
             "Neto", "Alemão", "Wesley", "Fabinho", "Igor", "Japa", "Thiago", "Zé"]
    js = [dict(id=f"j{i}", nome=n, nivel=1 + i * 7 % 5, ativo=True) for i, n in enumerate(nomes)]
    times = [dict(id=f"t{t}", nome=f"Time {t + 1}", cor=t, jogadores=[f"j{t * 4 + k}" for k in range(4)]) for t in range(4)]
    agora = int(time.time() * 1000)

    def partida(n, a, b, gols, dia):
        ga = sum(g["lado"] == "A" for g in gols)
        p = dict(id=f"p{n}-{dia}", data=agora - dia * 86400000 - n * 600000, timeA=f"t{a}", timeB=f"t{b}",
                 nomeA=f"Time {a + 1}", nomeB=f"Time {b + 1}", linhaA=times[a]["jogadores"], linhaB=times[b]["jogadores"],
                 gols=gols, duracaoMs=420000, penaltis=False, filaAntes=["t0", "t1", "t2", "t3"])
        if ga * 2 != len(gols):
            p["vencedor"] = "A" if ga * 2 > len(gols) else "B"
        return p

    def gol(lado, autor, assist=None):
        return dict(lado=lado, autor=autor, contra=False, momentoMs=130000, **({"assistencia": assist} if assist else {}))

    ps = lambda dia: [partida(1, 0, 1, [gol("A", "j0", "j1"), gol("B", "j5"), gol("A", "j0")], dia),
                      partida(2, 0, 2, [gol("A", "j2", "j0"), gol("A", "j0", "j3")], dia),
                      partida(3, 0, 3, [gol("A", "j3"), gol("B", "j13", "j14")], dia)]
    racha = lambda dia: dict(id=f"r{dia}", data=agora - dia * 86400000, presentes=[j["id"] for j in js], times=times,
                             fila=["t1", "t2", "t3", "t0"], partidas=ps(dia))
    return dict(app="racha-das-lendas", versao=1, config={}, jogadores=js, atual=racha(0),
                historico=[dict(racha(7), mvp="j0", bagre="j9")])


adb("wait-for-device")
sh("settings put global window_animation_scale 0")
abrir()
foto("01-vazio")
gravar(dados())
abrir()
foto("02-proxima")
sh("input swipe 500 1500 500 700 400"); time.sleep(1.5)
foto("03-rolada")
for n, aba in enumerate(["Times", "Jogadores", "Ranking", "Histórico"], 4):
    tocar(aba)
    foto(f"{n:02d}-{aba.lower().replace('ó', 'o')}")
tocar("Ranking"); tocar("Hoje"); foto("08-ranking-hoje")
tocar("Configurações"); foto("09-config")
tocar("Voltar"); tocar("Jogo")

# Partida: marca gol, fecha o app no meio e confere se nada se perdeu.
tocar("Começar partida"); foto("10-partida")
tocar("Pausar")
tocar("GOL"); foto("11-quem-fez")
tocar("Léo"); tocar("Sem assistência")
abertos = ler()["atual"]["jogo"]["gols"]
assert [g["autor"] for g in abertos] == ["j4"], abertos
sh(f"am force-stop {PACOTE}")
abrir()
foto("12-reaberto")
assert ler()["atual"]["jogo"]["gols"] == abertos
tocar("GOL"); tocar("Goleiro"); time.sleep(1); foto("13-limite")
tocar("Finalizar")
time.sleep(1)
r = ler()["atual"]
assert "jogo" not in r and len(r["partidas"]) == 4, r
assert r["fila"] == ["t1", "t3", "t0", "t2"], r["fila"]
foto("14-depois")
falhas = sh("logcat -d -b crash").decode(errors="replace")
assert PACOTE not in falhas, falhas
print("TUDO CERTO")
