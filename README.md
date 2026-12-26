# Racha das Lendas (Android)

App para organizar o racha de futsal. Funciona sem internet.

## Gerar o APK

1. Envie os arquivos para o repositório.
2. Abra a aba **Actions** e espere o "Gerar APK" terminar.
3. Baixe **RachaDasLendas-apk**, extraia e instale o `app-debug.apk` no celular.

## Código

- `dados/Regras.kt`: sorteio, fila, fim de jogo, empate e ranking (sem Android, com testes)
- `dados/Json.kt`: formato salvo no aparelho e no backup
- `dados/Carreira.kt`: temporadas, conquistas, duplas, rivais e nível automático
- `ServicoJogo.kt`: cronômetro na notificação e alarme com a tela apagada; `Narrador.kt`, a voz
- `ui/`: uma tela por arquivo; `Vidro.kt` tem o efeito de vidro e `Futebol.kt`, a quadra e as camisas
- `testes/emulador.py`: joga uma partida no emulador do GitHub Actions e fotografa as telas

A chave `app/debug.keystore` serve só para instalar direto no celular. Para a Play Store, crie outra e não a publique.
