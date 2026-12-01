import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const source = fs.readFileSync(path.join(root,
  "src/main/java/dev/espiral/arsenal/system/RitualDefinition.java"), "utf8");
const langPath = path.join(root,
  "src/main/resources/assets/espiral_arsenal/lang/pt_br.json");
const lang = JSON.parse(fs.readFileSync(langPath, "utf8"));
const ids = [...source.matchAll(/^[ ]*[A-Z_]+\("([a-z0-9_]+)",/gm)].map(match => match[1]);

if (ids.length === 0) throw new Error("Nenhum ritual foi encontrado no enum.");
if (new Set(ids).size !== ids.length) throw new Error("Há IDs de ritual duplicados.");

const errors = [];
for (const id of ids) {
  for (const key of [
    `ritual.espiral_arsenal.${id}`,
    `item.espiral_arsenal.ritual_${id}`,
    `ritual.description.espiral_arsenal.${id}`
  ]) {
    if (!lang[key]) errors.push(`tradução ausente: ${key}`);
  }

  const modelPath = path.join(root,
    `src/main/resources/assets/espiral_arsenal/models/item/ritual_${id}.json`);
  if (!fs.existsSync(modelPath)) {
    errors.push(`modelo ausente: ritual_${id}.json`);
    continue;
  }
  const model = JSON.parse(fs.readFileSync(modelPath, "utf8"));
  const layer = model.textures?.layer0;
  if (!layer?.startsWith("espiral_arsenal:item/")) {
    errors.push(`textura inválida no modelo ritual_${id}.json`);
    continue;
  }
  const textureName = layer.slice("espiral_arsenal:item/".length);
  const texturePath = path.join(root,
    `src/main/resources/assets/espiral_arsenal/textures/item/${textureName}.png`);
  if (!fs.existsSync(texturePath)) errors.push(`textura ausente: ${textureName}.png`);
}

if (errors.length) throw new Error(errors.join("\n"));
console.log(`${ids.length} rituais validados: modelos, texturas e traduções completos.`);
