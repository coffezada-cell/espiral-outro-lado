import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";

const root = process.cwd();
const outputPath = path.join(root, "DOCUMENTO_TRANSICAO_0.2.12.md");
const slash = value => value.split(path.sep).join("/");
const relative = value => slash(path.relative(root, value));

function walk(relativeRoot) {
  const absoluteRoot = path.join(root, relativeRoot);
  const result = [];
  const visit = current => {
    const entries = fs.readdirSync(current, { withFileTypes: true })
      .sort((a, b) => a.name.localeCompare(b.name, "en"));
    for (const entry of entries) {
      const full = path.join(current, entry.name);
      if (entry.isDirectory()) visit(full);
      else result.push(full);
    }
  };
  if (fs.existsSync(absoluteRoot)) visit(absoluteRoot);
  return result;
}

function tree(relativeRoot) {
  const absoluteRoot = path.join(root, relativeRoot);
  const lines = [relativeRoot + "/"];
  const visit = (current, prefix) => {
    const entries = fs.readdirSync(current, { withFileTypes: true })
      .sort((a, b) => {
        if (a.isDirectory() !== b.isDirectory()) return a.isDirectory() ? -1 : 1;
        return a.name.localeCompare(b.name, "en");
      });
    entries.forEach((entry, index) => {
      const last = index === entries.length - 1;
      lines.push(`${prefix}${last ? "└── " : "├── "}${entry.name}${entry.isDirectory() ? "/" : ""}`);
      if (entry.isDirectory()) visit(path.join(current, entry.name), prefix + (last ? "    " : "│   "));
    });
  };
  visit(absoluteRoot, "");
  return lines.join("\n");
}

function read(relativePath) {
  return fs.readFileSync(path.join(root, relativePath), "utf8").replace(/\r\n/g, "\n").trimEnd();
}

function sha256(absolutePath) {
  return crypto.createHash("sha256").update(fs.readFileSync(absolutePath)).digest("hex");
}

function fence(language, content) {
  return `\n\`\`\`${language}\n${content}\n\`\`\`\n`;
}

function sourceSection(title, files, languageFor) {
  const parts = [`## ${title}\n`];
  for (const absolutePath of files) {
    const file = relative(absolutePath);
    parts.push(`### \`${file}\`\n`);
    parts.push(fence(languageFor(file), fs.readFileSync(absolutePath, "utf8").replace(/\r\n/g, "\n").trimEnd()));
  }
  return parts.join("\n");
}

const javaFiles = [
  ...walk("src/main/java").filter(file => file.endsWith(".java")),
  ...walk("src/client/java").filter(file => file.endsWith(".java")),
];

const resourceFiles = walk("src/main/resources");
const authorJsonFiles = resourceFiles.filter(file =>
  file.endsWith(".json") && !relative(file).includes("/generated/")
);
const embeddedJsonPaths = new Set(authorJsonFiles.map(relative));
const binaryOrGeneratedFiles = resourceFiles.filter(file => !embeddedJsonPaths.has(relative(file)));

const statusCounts = { modified: 151, deleted: 7, added: 0, renamed: 0, untracked: 498 };

const jarRelative = "outputs/espiral-arsenal-fabric-0.2.12.jar";
const jarAbsolute = path.join(root, jarRelative);
const jarHash = fs.existsSync(jarAbsolute) ? sha256(jarAbsolute) : "arquivo ausente";
const jarSize = fs.existsSync(jarAbsolute) ? fs.statSync(jarAbsolute).size : 0;
const head = "abad83e";
const branch = "main";
const lastCommit = "abad83e release: Espiral Arsenal 0.2.9";
const remote = "https://github.com/coffezada-cell/espiral-mod.git";

const document = [];
document.push(`# Documento de Transição — Espiral Arsenal 0.2.12

Gerado em **2026-09-27** a partir da árvore de trabalho local.

Este documento descreve o estado real dos arquivos locais, não apenas o último commit.
Ele reúne informações para a manutenção e continuidade do projeto.

## Resumo executivo

- **Minecraft:** Java Edition 1.20.1.
- **Modloader:** Fabric.
- **Fabric Loader:** 0.19.3 ou superior.
- **Fabric API:** 0.92.11+1.20.1.
- **Versão atual do mod:** 0.2.12.
- **Namespace/mod id:** \`espiral_arsenal\`.
- **Java do mod:** bytecode Java 17; nesta máquina o Gradle/Loom atual deve ser executado com JDK 21.
- **Mapeamentos:** oficiais da Mojang (\`loom.officialMojangMappings()\`).
- **Objetivo:** adicionar ao Minecraft o arsenal e os sistemas inspirados no Espiral RPG:
  armas brancas e de fogo, PE (Pontos de Esforço), habilidades, rituais, modificações,
  maldições, bancadas, HUDs, modelos/efeitos especiais e integração opcional com Better Combat.
- **Create:** não é dependência e não deve ser reintroduzido.
- **Sodium:** opcional; a compatibilidade visual foi implementada convertendo os modelos para
  \`BakedQuad\` vanilla pela API de modelos do Fabric.
- **Último JAR local/publicado:** \`${jarRelative}\`, ${jarSize} bytes,
  SHA-256 \`${jarHash}\`.
- **Release:** https://github.com/coffezada-cell/espiral-mod/releases/tag/v0.2.12

## Aviso crítico sobre o Git

O estado 0.2.12 **não está consolidado no commit atual**. A branch local é \`${branch}\`, o
HEAD é \`${head}\` e o último commit é \`${lastCommit}\`. O repositório remoto é
\`${remote}\`.

No momento da geração havia **${statusCounts.modified} arquivos modificados, ${statusCounts.deleted}
apagados, ${statusCounts.added} adicionados ao índice, ${statusCounts.renamed} renomeados e
${statusCounts.untracked} não rastreados**. O commit local ainda corresponde à linha 0.2.9,
enquanto a implementação 0.2.12 está na árvore de trabalho e no JAR publicado.

**Não execute \`git reset --hard\`, \`git clean\`, \`git checkout -- .\` ou operação equivalente.**
Isso apagaria a maior parte da implementação atual. Antes de qualquer alteração, faça uma cópia
integral e crie um commit/snapshot da árvore exatamente como ela está.

## 1. Contexto e ideia do mod

O Espiral Arsenal é um mod de conteúdo e combate para Minecraft 1.20.1. Ele reproduz armas,
equipamentos e mecânicas paranormais do universo Espiral RPG. O núcleo atual inclui:

- armas corpo a corpo com categorias, atributos, transformações e ações especiais;
- armas de fogo com munição, carregador persistente, mira, dispersão, recarga e recuo;
- PE, progressão, habilidades equipáveis e rituais preparados por jogador;
- elementos Sangue, Morte, Energia, Conhecimento e Medo;
- modificações e maldições aplicadas em bancadas;
- quatro bancadas: treinamento, ritualística, modificadora e amaldiçoadora;
- HUDs de PE, arma, ritual e overlays dos capacetes;
- modelos 3D customizados e efeitos visuais/sonoros;
- pinturas e blocos decorativos;
- Better Combat/Player Animator opcionais, sem tornar o mod dependente deles.

As armas de fogo mantêm o sistema próprio. O Better Combat é usado apenas quando instalado,
principalmente para posturas/combos das armas brancas. O Skate do Xande conserva seu sistema
defensivo próprio.

## 2. Estado funcional e arquitetura

### Inicialização

- \`EspiralArsenal\` é o entrypoint comum. Registra anexos de dados, efeitos, itens, menus,
  blocos, pinturas, loot, entidades, receitas, rede, eventos e comandos; também cria a aba
  criativa do mod.
- \`EspiralArsenalClient\` é o entrypoint cliente. Registra as telas, teclas, pacotes cliente,
  HUD, renderizadores, modelos de malha e propriedades visuais.
- \`ModItems\`, \`ModBlocks\`, \`ModEffects\`, \`ModEntities\`, \`ModMenus\`,
  \`ModPaintings\` e \`ModRecipes\` são os registros centrais.

### Sistemas centrais

- \`EffortManager\`: PE, máximo, consumo e sincronização.
- \`DamageCalculator\`: fonte única dos bônus previstos por combate e HUD. Reconstrói o
  atributo de ataque do item no cliente e inclui Força, Fraqueza, encantamentos e modificadores
  compatíveis sem cadastrá-los um por um.
- \`DamageSystem\`: aplica dano, crítico, vulnerabilidade e efeitos posteriores ao golpe.
- \`WeaponData\`: NBT de elementos, modificações, maldições e efeitos temporários de armas.
- \`SkillManager\`/\`SkillDefinition\`: seleção, remoção e efeitos das habilidades.
- \`RitualManager\`/\`RitualDefinition\`: biblioteca, preparação, custo, recarga e conjuração.
- \`ProgressionManager\`: desbloqueios e progresso.
- \`GameplayEvents\`: processamento por tick e eventos globais.
- \`ModAttachments\`: dados persistentes/sincronizados via Fabric Data Attachment API.

### Interface e renderização

- \`RitualLibraryScreen\`, \`SkillLoadoutScreen\` e \`UpgradeBenchScreen\` implementam as GUIs.
- \`MeshModelLoader\` carrega 88 arquivos \`.mesh.json\` como quads padrão, solução usada para
  compatibilidade com Sodium.
- \`GuiMixin\` injeta o overlay dos capacetes no início de \`Gui.renderHotbar\`. O overlay
  permanece em tela cheia, é enviado para Z = -100 e sofre \`flush\` antes de a hotbar vanilla
  ser desenhada; portanto a hotbar deve aparecer por cima.
- Os símbolos grandes do quadro de informações ficam em
  \`textures/gui/ritual_icons/\`. Os papéis usam, separadamente,
  \`textures/item/ritual_<elemento>.png\`.

### Regras recentes que devem ser preservadas

- Desgarrado: Regeneração II por 40 ticks (2 segundos) ao consumir alimento.
- Contra-atacante: defendendo agachado e sem atacar, o próximo golpe recebe +25% de chance
  crítica e +1 no multiplicador; o bônus é consumido e limpo ao remover a habilidade.
- Desoladora: +3 de Conhecimento por 30 segundos e 30% por golpe de aplicar Desolado por
  180 ticks (9 segundos).
- Decadência Maior: +3 de Morte por 20 segundos e Paralisado por 20 ticks (1 segundo) em golpes.
- Vampírica: todo crítico aceito cura 3 pontos de vida (1,5 coração).
- Miasma Entrópico: recarga de 3 segundos.
- Guiado pelos Sussurros: duração 20 segundos, área 16×16×16 e recarga 10 segundos.
- Bancada Ritualística: sem receita, resistência de obsidiana e sem drop ao quebrar.
- Frascos elementais: sem receitas.

## 3. Onde paramos

Não existe erro de compilação conhecido no estado documentado. O último trabalho concluído foi:

1. manter os cinco símbolos elementais 32×32 no painel de informações da Bancada Ritualística;
2. trocar apenas as texturas 16×16 dos papéis de ritual;
3. manter os overlays do Capacete do Colosso e Capacete do ??? em tela cheia, mas renderizados
   atrás da hotbar;
4. compilar e publicar o JAR 0.2.12 de SHA-256 indicado acima.

Em 2026-09-27, depois da criação deste documento, \`./gradlew clean build\` terminou com
**BUILD SUCCESSFUL** em 33 segundos (9 tarefas executadas). Houve somente um aviso de API
obsoleta em \`ArcadeBlock#getShape\`; não houve erro. O JAR reconstruído ficou byte a byte
igual ao publicado, com o mesmo SHA-256. Todos os JSON em \`src/main/resources\` foram
parseados sem erro. As tarefas de teste ficaram \`NO-SOURCE\`.

O próximo passo é **validação dentro do jogo**, idealmente na instância do Prism Launcher com
Fabric API, Sodium e depois Better Combat/Player Animator:

- equipar cada capacete e confirmar que a hotbar fica por cima do overlay sem reduzir o overlay;
- abrir a Bancada Ritualística e confirmar que o painel usa os ícones 32×32;
- verificar no inventário/mão/chão que os papéis usam as novas texturas 16×16;
- confirmar Desoladora, Decadência Maior e Vampírica em golpes realmente aceitos;
- conferir o dano de todas as armas corpo a corpo no HUD com e sem Força/Fraqueza;
- testar as animações opcionais do Better Combat e os modelos no Sodium.

### Inconsistência documental conhecida

\`CHANGELOG-0.2.12.md\` conserva três frases antigas: Desgarrado por 1 segundo, Decadência
Maior por 2 segundos e Desoladora em todos os golpes. O **código atual e
\`release-notes/v0.2.12.md\` são autoritativos**: 2 segundos, 1 segundo e 30%, respectivamente.
Não altere a lógica para coincidir com essas frases antigas.

## 4. Dependências e configuração fora do padrão

### Dependências compiladas/obrigatórias

- \`com.mojang:minecraft:1.20.1\`;
- mapeamentos oficiais Mojang;
- \`net.fabricmc:fabric-loader:0.19.3\`;
- \`net.fabricmc.fabric-api:fabric-api:0.92.11+1.20.1\`.

### Dependências opcionais apenas em runtime de desenvolvimento

- Better Combat \`1.9.0+1.20.1-fabric\`;
- Player Animator \`1.0.2-rc1+1.20-fabric\`;
- Cloth Config \`11.1.136+fabric\`;
- Sodium 0.5.13, referenciado no Gradle pelo artefato Modrinth
  \`maven.modrinth:AANobbMI:OihdIimA\`.

São \`modRuntimeOnly\`: não entram no JAR e não são obrigatórias para iniciar o mod. Create não
está em nenhuma configuração.

### Ajustes de build importantes

- plugin \`net.fabricmc.fabric-loom-remap\` versão \`1.17-SNAPSHOT\`;
- source sets separados em \`src/main\` e \`src/client\`;
- compilação \`--release 17\`, UTF-8 e avisos \`deprecation\`/\`unchecked\`;
- \`processResources\` expande versão/loader/Minecraft no \`fabric.mod.json\`;
- arquivos OBJ e MTL sob \`assets/.../models/**\` são excluídos do JAR; entram as malhas
  convertidas para quads;
- wrapper Gradle 9.5.1; Loom atual exige JDK 21 para executar o build, embora o resultado seja
  Java 17;
- \`org.gradle.configuration-cache=false\` por compatibilidade com o fluxo atual.

### Comando de build validado nesta máquina

\`\`\`bash
export JAVA_HOME="$PWD/work/tools/jdk-21.0.12.1+1"
export PATH="$JAVA_HOME/bin:$PATH"
export GRADLE_USER_HOME="$PWD/work/gradle-home-fabric"
./gradlew clean build
\`\`\`

O JAR remapeado é criado em \`build/libs/espiral-arsenal-fabric-0.2.12.jar\`. Para testar:
\`./gradlew runClient\`. Não há suíte de testes automatizados; a tarefa \`test\` fica
\`NO-SOURCE\`. A validação de jogo é obrigatória.

### Ferramentas autorais

- \`tools/convert_blockbench_models.mjs\`: converte modelos de item/arma.
- \`tools/convert_blockbench_blocks.mjs\`: converte modelos de blocos/bancadas.
- \`tools/import_new_models.mjs\`: importa os modelos adicionais.
- \`tools/import_ritual_textures.mjs\`: separa/importa texturas dos papéis de ritual.
- \`tools/generate_system_assets.mjs\` e \`generate_system_icons.mjs\`: geram assets do sistema.
- \`tools/update_system_lang.mjs\`: atualiza traduções do sistema.
- \`tools/validate_ritual_assets.mjs\`: valida recursos dos rituais.

Os originais Blockbench ficam em \`model_sources/\`. Edite os originais e regenere; não faça
correções manuais nas malhas geradas sem atualizar a fonte.

## 5. Arquivos de configuração completos
`);

for (const file of ["build.gradle", "gradle.properties", "settings.gradle", "src/main/resources/fabric.mod.json", "src/main/resources/espiral_arsenal.mixins.json"]) {
  const language = file.endsWith(".json") ? "json" : file.endsWith(".gradle") ? "groovy" : "properties";
  document.push(`### \`${file}\`\n`);
  document.push(fence(language, read(file)));
}

document.push(`## 6. Estrutura exata de pastas e arquivos

A árvore solicitada de \`src/main/java/\` e \`src/main/resources/\` aparece integralmente abaixo.
Como o projeto usa source sets separados, \`src/client/java/\` também foi incluído para
documentar o entrypoint cliente, telas, HUD, modelos e mixins visuais.

### \`src/main/java/\`
`);
document.push(fence("text", tree("src/main/java")));
document.push(`### \`src/client/java/\` (complemento indispensável)\n`);
document.push(fence("text", tree("src/client/java")));
document.push(`### \`src/main/resources/\`\n`);
document.push(fence("text", tree("src/main/resources")));

document.push(`## 7. Código-fonte Java completo

Esta seção contém os **${javaFiles.length} arquivos Java atuais completos**, incluindo main,
registros, itens, blocos, entidade, menus, combate, rede, sistemas, telas, renderização e mixins.
Ela deliberadamente excede o conjunto mínimo pedido para evitar lacunas na transição.
`);
document.push(sourceSection("Apêndice A — Java", javaFiles, () => "java"));

document.push(`## 8. JSON autoral completo

Esta seção contém os **${authorJsonFiles.length} JSON autorais completos** de
\`src/main/resources\`, incluindo \`blockstates\`, modelos de bloco/item que apontam para as
malhas, traduções, receitas restantes, loot tables, tags, pinturas e atributos do Better Combat.
JSON sob uma pasta \`generated/\` não é repetido aqui: é saída de conversão, possui mais de
10 MB e está inventariado com SHA-256 no próximo apêndice.
`);
document.push(sourceSection("Apêndice B — JSON autoral", authorJsonFiles, () => "json"));

document.push(`## 9. Inventário de recursos gerados e binários

Cada recurso não incorporado como texto acima está listado com tamanho e SHA-256. Isso inclui
as 88 malhas geradas, OBJ/MTL mantidos como artefatos de conversão, texturas PNG, sons e demais
arquivos binários. A árvore da seção 6 continua sendo a referência exata de localização.

| Arquivo | Bytes | SHA-256 |
|---|---:|---|`);
for (const file of binaryOrGeneratedFiles) {
  const stat = fs.statSync(file);
  document.push(`| \`${relative(file)}\` | ${stat.size} | \`${sha256(file)}\` |`);
}

document.push(`
## 10. Estado Git resumido

O snapshot auditado continha ${statusCounts.modified} arquivos modificados, ${statusCounts.deleted}
apagados e ${statusCounts.untracked} arquivos não rastreados. Entre os sete apagamentos estão as
receitas da Bancada Ritualística e dos cinco frascos elementais, removidas intencionalmente; o sétimo
apagamento é o modelo-fonte JSON antigo do Ademar, substituído pelo fluxo atual. Rode
\`git status --short -uall\`
antes de assumir o projeto para obter a lista operacional atual. A árvore e os apêndices deste
documento representam os arquivos que efetivamente existiam no momento desta transição.

## 11. Ambiente Gradle

- Gradle wrapper: 9.5.1.
- JDK que executou o build: Temurin 21.0.12.1+1 portátil em \`work/tools/\`.
- Compatibilidade do JAR: Java 17.

## 12. Checklist de assunção

1. Copiar a pasta inteira e preservar arquivos não rastreados.
2. Criar um commit/snapshot da 0.2.12 antes de editar.
3. Executar o build com JDK 21 e confirmar o JAR remapeado.
4. Comparar o SHA do JAR com o release somente se nenhum código tiver sido alterado.
5. Fazer a validação em jogo descrita na seção 3.
6. Corrigir apenas a documentação antiga do changelog; não regredir os valores do código.
7. Ao mudar modelos, regenerar a partir de \`model_sources/\` e testar com e sem Sodium.
8. Ao mudar dano, usar \`DamageCalculator\` tanto no combate quanto na apresentação do HUD.
9. Ao mudar dados do jogador, manter servidor autoritativo e sincronização por anexos/pacotes.
10. Não tornar Better Combat, Player Animator, Cloth Config ou Sodium obrigatórios sem pedido explícito.
`);

fs.writeFileSync(outputPath, document.join("\n"));
console.log(`${relative(outputPath)} gerado: ${fs.statSync(outputPath).size} bytes`);
