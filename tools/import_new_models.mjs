import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const toolsDirectory = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(toolsDirectory, "..");
const sourceItems = path.join(root, "model_sources/item");
const sourceBlocks = path.join(root, "model_sources/block");
const itemTextures = path.join(root, "src/main/resources/assets/espiral_arsenal/textures/item");
const blockTextures = path.join(root, "src/main/resources/assets/espiral_arsenal/textures/block");
for (const directory of [sourceItems, sourceBlocks, itemTextures, blockTextures]) {
  fs.mkdirSync(directory, { recursive: true });
}

const katana = JSON.parse(fs.readFileSync("/home/yuri/Downloads/katana.json", "utf8"));
katana.textures = { 0: "espiral_arsenal:item/katana", particle: "espiral_arsenal:item/katana" };
fs.writeFileSync(path.join(sourceItems, "katana_xeno.json"), `${JSON.stringify(katana, null, 2)}\n`);
fs.copyFileSync("/home/yuri/Imagens/katana.png", path.join(itemTextures, "katana.png"));

const blockFiles = {
  habilidades: {
    model: "/home/yuri/Imagens/habilidades.bbmodel",
    texture: "/home/yuri/Imagens/habilidades.png"
  },
  rituais: {
    model: "/home/yuri/Imagens/rituais.bbmodel",
    texture: "/home/yuri/Imagens/rituais.png"
  }
};
for (const [name, files] of Object.entries(blockFiles)) {
  fs.copyFileSync(files.model, path.join(sourceBlocks, `${name}.bbmodel`));
  fs.copyFileSync(files.texture, path.join(blockTextures, `${name}.png`));
}

const colossoPath = path.join(sourceItems, "colosso.json");
const colosso = JSON.parse(fs.readFileSync(colossoPath, "utf8"));
if (colosso.display?.head) {
  colosso.display.head.rotation = [177, 0, 0];
  colosso.display.head.translation = [0, 0.75, -2];
  colosso.display.head.scale = [0.52, 0.54, 0.56];
}
fs.writeFileSync(colossoPath, `${JSON.stringify(colosso, null, 2)}\n`);
