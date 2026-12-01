# Umbra

Jogo Android de exploração no escuro feito para a S Pen do Galaxy S25 Ultra. O jardim fica 100% apagado e a ponta da caneta, flutuando a cerca de 1 cm da tela, vira uma lanterna.

## Como se joga

O objetivo de cada fase é encontrar os 5 artefatos e os 2 gnomos escondidos no jardim.

- **Lanterna (hover):** aproxime a S Pen sem encostar para iluminar o jardim. Inclinar a caneta estica e alarga o feixe.
- **Luz UV (botão lateral):** dois artefatos só aparecem com a luz UV. Na luz normal eles deixam um brilho roxo fraco no lugar, e o jogo avisa para segurar o botão da caneta.
- **Coletar (toque):** quando encontrar um artefato sob a luz, encoste a ponta da caneta nele.
- **Bateria:** a lanterna gasta energia acesa (a UV gasta o dobro) e recarrega com a caneta longe da tela. Sem energia, o jardim fica escuro até recarregar.
- **Gnomos:** ficam parados, escondidos pelo jardim. O celular pulsa como um coração, cada vez mais rápido, conforme a luz chega perto de um gnomo que ainda não foi encontrado.
- **Bônus:** a lanterna etérea aumenta o alcance da luz.
- **Música:** uma trilha ambiente sintetizada por código (sem arquivo de áudio) toca em loop e respeita o botão de som.
- **Fases:** são 3 jardins, cada um com a bateria gastando mais rápido. O tempo de cada fase fica salvo como recorde.

Só a S Pen interage com o jogo. Toques de dedo são ignorados.

## Arquitetura

MVI com camadas separadas por pacote:

| Pacote | Responsabilidade |
|---|---|
| `domain` | Regras do jogo em Kotlin puro, sem Android (colisão, proximidade, gnomos, bateria, fases) |
| `data` | Persistência do progresso, cifrada |
| `core/security` | Keystore, verificação de integridade e política de confiança |
| `core/hardware`, `core/audio` | Vibração, efeitos (`ToneGenerator`) e música ambiente gerada em PCM (`AudioTrack`), sem arquivos de áudio |
| `presentation` | `GameViewModel` (State, Intent, Event) e telas em Compose com `Canvas` |

Dependências: somente AndroidX core, activity, lifecycle e Compose (ui, graphics, foundation). Sem Material, sem engine de jogo, sem rede.

## Segurança

- **Sem permissão de internet:** o app é totalmente offline.
- **Progresso cifrado:** AES-256-GCM com chave no Android Keystore (StrongBox quando disponível), com associated data e escrita atômica. Arquivo adulterado é descartado.
- **Backup desligado:** `allowBackup=false` e regras de extração excluindo todos os domínios.
- **Integridade em release:** bloqueia o jogo se o app for depurável, tiver depurador conectado, rodar em emulador, tiver framework de hooking carregado ou se a assinatura não for a esperada. Sem assinatura configurada, o release falha fechado.
- **Tela protegida:** `FLAG_SECURE` em release.
- **R8:** minificação, remoção de recursos e reempacotamento de classes em release.
- **Anti-cheat:** coleta só por evento de stylus, precedida de hover recente no mesmo ponto.

## Build

Requer JDK 17+ e Android SDK 36.

```bash
./gradlew testDebugUnitTest assembleDebug
```

### Release assinado

Crie `keystore.properties` na raiz (já está no `.gitignore`):

```properties
storeFile=caminho/para/umbra.jks
storePassword=...
keyAlias=...
keyPassword=...
signingSha256=<SHA-256 do certificado de assinatura>
```

Para obter o SHA-256 do certificado:

```bash
keytool -list -v -keystore caminho/para/umbra.jks -alias <alias> | grep SHA256
```
