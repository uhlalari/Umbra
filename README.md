# Umbra

Jogo Android de exploração no escuro feito para a S Pen do Galaxy S25 Ultra. O jardim fica 100% apagado e a ponta da caneta, flutuando a cerca de 1 cm da tela, vira uma lanterna.

## Como se joga

- **Lanterna (hover):** aproxime a S Pen sem encostar para iluminar o jardim.
- **Luz UV (botão lateral):** segure o botão da caneta durante o hover para revelar o cogumelo e o pergaminho.
- **Coletar (toque):** quando um artefato brilha sob a luz, encoste a ponta da caneta nele.
- **Chave e baú:** o baú só abre depois que a chave de cristal foi coletada. Abrir o baú encerra a fase.
- **Gnomos:** o celular pulsa como um coração quando a luz chega perto deles. O gnomo sábio foge quando é iluminado. O gnomo cyber drena a lanterna se ficar mais de 1 segundo na luz normal; com a luz UV ele foge.
- **Bônus:** a lanterna etérea aumenta o alcance da luz, e o pergaminho mostra por 2 segundos onde está a chave.

Só a S Pen interage com o jogo. Toques de dedo são ignorados.

## Arquitetura

MVI com camadas separadas por pacote:

| Pacote | Responsabilidade |
|---|---|
| `domain` | Regras do jogo em Kotlin puro, sem Android (colisão, proximidade, fuga, chave e baú) |
| `data` | Persistência do progresso, cifrada |
| `core/security` | Keystore, verificação de integridade e política de confiança |
| `core/hardware`, `core/audio` | Vibração e sons sintetizados (`ToneGenerator`), sem arquivos de áudio |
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
