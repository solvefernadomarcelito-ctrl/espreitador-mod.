# Espreitador (mod para Minecraft Forge 1.20.1)

Funciona junto com o EvilHunter (ou sozinho). Basta colocar o .jar deste mod na pasta `mods`.

## O que ele faz
- Quando o mundo/servidor carrega, aparece um **bau perto do spawn** com um livro "Bilhete":
  *"Se tem 3 noites ate ele vim, gulosos"* (so e colocado uma vez por mundo).
- Na **3a noite** (e nas seguintes) o Espreitador aparece longe (32 a 48 blocos), fora da sua visao, e fica parado so observando.
- Se voce **olhar pra ele**, ele sai correndo atras de voce e da **20 de dano** ao encostar.
- Se voce **nao reparar nele**, depois de ~15s ele vem andando devagar atras de voce.
- Se voce **entrar numa casa**, ele abre a porta e fica escondido ao lado dela, do lado de fora, esperando voce sair.
- Se voce **fechar a porta**, depois de **10 segundos** ele a quebra e corre atras de voce.
- **De dia ele some.**

## Comandos (precisa ser OP)
- `/espreitador spawn`  -> invoca ele perto de voce (ele so fica de noite: use `/time set 14000`)
- `/espreitador bau`    -> coloca o bau do bilhete de novo perto do spawn
- Tambem tem o ovo de spawn na aba "Ovos de Spawn" do criativo.

## Como compilar (sem instalar nada) - GitHub Actions
1. Crie um repositorio no GitHub e suba TODOS os arquivos desta pasta (inclusive a pasta oculta `.github`).
2. Va na aba **Actions** -> "Compilar mod" -> espere ficar verde.
3. Abra a execucao e baixe o artefato **espreitador-jar**: la dentro esta o `espreitador-1.0.0.jar`.

## Como compilar no PC
1. Baixe o MDK do Forge 1.20.1 (47.3.0) em files.minecraftforge.net e extraia.
2. Copie a pasta `src` deste projeto por cima da `src` do MDK (e use o `build.gradle`, `gradle.properties` e `settings.gradle` daqui).
3. Rode `gradlew build` (precisa de Java 17). O jar sai em `build/libs`.

## Ajustes
Tudo fica no comeco de `EspreitadorEntity.java` e `NightSpawner.java`: distancia que ele repara, velocidades,
tempo pra quebrar a porta (10s), dano (20), qual noite comeca (3) e se repete toda noite.
