# Umbra: Arquiteto do Abismo

Jogo Android de ação e construção em tempo real feito para a S Pen do Galaxy S25 Ultra. Você é o faroleiro de um núcleo de luz no centro da tela e defende esse núcleo de enxames de sombras que saem dos quatro cantos da tela, cortando inimigos e fechando gaiolas geométricas com a caneta.

## Como se joga

- **Acender o farol:** encoste a S Pen na tela para começar. A partida dura enquanto o núcleo tiver integridade.
- **Filamentos de luz:** o traço da caneta vira filamentos que duram cerca de 2 segundos e gastam energia. A energia aparece num anel em volta da ponta e recarrega com a caneta fora da tela.
- **Corte:** riscar uma sombra a corta. Filamentos deixados no caminho também cortam quem atravessar e seguram projéteis.
- **Gaiola:** desenhe um círculo (voltando perto de onde começou) ou cruze o próprio traço, e tudo que estiver dentro do laço explode. É a única forma de derrubar os blindados. O maior número de sombras numa gaiola vira o combo.
- **Escudo:** com a caneta no ar, um arco de luz protege o núcleo. Incline a caneta para girar o escudo; ele reflete os projéteis, que voltam acertando as sombras.
- **Luz UV (segurar o botão lateral):** revela todas as sombras no escuro e as sombras-fantasma, que só aparecem e só podem ser cortadas sob a UV. Gasta energia enquanto estiver acesa.
- **Sobrecarga (dois cliques no botão lateral):** detona todos os filamentos ativos de uma vez, derrubando as sombras perto deles.
- **Jardim:** o fundo é um jardim no escuro, iluminado em volta da caneta e do núcleo.
- **Abates:** o HUD conta as sombras derrotadas e cada gaiola mostra quantas pegou de uma vez.
- **Radar:** fora da luz da caneta, do núcleo e dos filamentos, as sombras aparecem só como um contorno fraco. O celular pulsa como um coração, mais rápido conforme elas chegam perto do núcleo.
- **Ondas:** cada onda traz mais sombras, mais rápidas e com intervalos menores.

### Sombras

| Sombra | Forma | Comportamento |
|---|---|---|
| Rastejador | Triângulo roxo | Rápido, morre com um corte |
| Blindado | Hexágono ciano com anel roxo | Lento, imune a corte, só morre preso numa gaiola |
| Atirador | Estrela azul com detalhes laranja | Para a meia distância e dispara projéteis lentos |
| Cristal | Poliedro amarelado | Elite das ondas avançadas, aguenta três cortes |
| Fantasma | Chama lilás | Só aparece e só morre sob a luz UV |

Todos os inimigos, o núcleo e as partículas são desenhados por código no `Canvas`; a única imagem é a foto do jardim ao fundo. Os efeitos sonoros (corte, acorde da gaiola, explosão) e a música ambiente são sintetizados em PCM.

Ficam salvos como recorde o maior tempo sobrevivido, o maior combo de gaiola e a onda máxima.

Só a S Pen interage com o jogo. Toques de dedo são ignorados.

## Arquitetura

MVI com camadas separadas por pacote:

| Pacote | Responsabilidade |
|---|---|
| `domain` | Regras do jogo em Kotlin puro, sem Android: geometria (interseção, laço fechado, point-in-polygon, reflexão), simulação por tick, ondas e recordes |
| `data` | Persistência cifrada dos recordes |
| `core/security` | Keystore, verificação de integridade e política de confiança |
| `core/hardware`, `core/audio` | Háptica (arrasto, corte, gaiola, batimento), efeitos e música ambiente gerados em PCM (`AudioTrack`), sem arquivos de áudio |
| `presentation` | `GameViewModel` com o loop de simulação (State, Intent, Event) e telas em Compose com `Canvas` neon |

Dependências: somente AndroidX core, activity, lifecycle e Compose (ui, graphics, foundation). Sem Material, sem engine de jogo, sem rede.

## Segurança

- **Sem permissão de internet:** o app é totalmente offline.
- **Recordes cifrados:** AES-256-GCM com chave no Android Keystore (StrongBox quando disponível), com associated data e escrita atômica. Arquivo adulterado é descartado.
- **Backup desligado:** `allowBackup=false` e regras de extração excluindo todos os domínios.
- **Integridade em release:** bloqueia o jogo se o app for depurável, tiver depurador conectado, rodar em emulador, tiver framework de hooking carregado ou se a assinatura não for a esperada. Sem assinatura configurada, o release falha fechado.
- **Tela protegida:** `FLAG_SECURE` em release.
- **R8:** minificação, remoção de recursos e reempacotamento de classes em release.
- **Anti-cheat:** só eventos de stylus contam, e o traço só começa se houve hover recente no mesmo ponto.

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
