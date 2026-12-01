# Espiral Outro Lado

Minecraft 1.20.1 · Fabric · versão 0.6.3.

Última atualização com ajustes nas miras em primeira e terceira pessoa e na geração do Pântano da Vigília.

Para compilar, instale o JDK 21 e execute `./gradlew build` (`gradlew.bat build` no Windows). O JAR sai em `build/libs/`.

- `src/main/java` contém a lógica do jogo, registros e comunicação com o servidor.
- `src/client/java` contém telas, HUD e animações.
- `src/main/resources` contém texturas, modelos, traduções, receitas e estruturas.
- Comece por `EspiralArsenal.java`. Os principais sistemas têm comentários de orientação no próprio código.
