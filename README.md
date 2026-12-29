# Espiral Outro Lado

Minecraft 1.20.1 · Fabric · versão 0.6.3.

Atualização de 29/12/2026 com atalho para ocultar a cruz ao mirar, descrições das proteções, partícula da Uzi corrigida e novos sons para o Zumbi Espinhento.

Para compilar, instale o JDK 21 e execute `./gradlew build` (`gradlew.bat build` no Windows). O JAR sai em `build/libs/`.

- `src/main/java` contém a lógica do jogo, registros e comunicação com o servidor.
- `src/client/java` contém telas, HUD e animações.
- `src/main/resources` contém texturas, modelos, traduções, receitas e estruturas.
- Comece por `EspiralArsenal.java`. Os principais sistemas têm comentários de orientação no próprio código.
