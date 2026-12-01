import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const scriptDirectory = path.dirname(fileURLToPath(import.meta.url));
const destinationDirectory = path.resolve(
  scriptDirectory,
  "../src/main/resources/assets/espiral_arsenal/textures/item"
);
fs.mkdirSync(destinationDirectory, { recursive: true });

const textures = {
  ritual_morte: "/home/yuri/Imagens/1.png",
  ritual_energia: "/home/yuri/Imagens/2.png",
  ritual_conhecimento: "/home/yuri/Imagens/3.png",
  ritual_medo: "/home/yuri/Imagens/4.png",
  ritual_sangue: "/home/yuri/Imagens/5.png"
};

for (const [name, source] of Object.entries(textures)) {
  if (!fs.existsSync(source)) throw new Error(`Textura não encontrada: ${source}`);
  fs.copyFileSync(source, path.join(destinationDirectory, `${name}.png`));
}
