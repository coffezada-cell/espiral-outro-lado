import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const scriptDirectory = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(scriptDirectory, "..");
const assets = path.join(root, "src/main/resources/assets/espiral_arsenal");
const data = path.join(root, "src/main/resources/data/espiral_arsenal");

const skills = [
  "balistica_aplicada", "golpe_pesado", "ritual_potente", "golpe_opressor",
  "artista_marcial", "especialista_sangue", "especialista_morte",
  "especialista_energia", "especialista_conhecimento", "segurar_gatilho",
  "ataque_rapido", "armadura_pesada", "primeira_impressao",
  "ferramenta_paranormal", "investigador_perspicaz", "esquivante",
  "bloqueador", "contra_atacante", "alta_velocidade", "saber_oculto",
  "membro_da_ordem", "desgarrado", "cartucheiro"
];
const rituals = {
  lanca_de_sangue_teste: "sangue",
  toque_da_morte_teste: "morte",
  rajada_de_energia_teste: "energia",
  eco_do_medo_teste: "medo",
  amaldicoar_arma_sangue: "sangue",
  amaldicoar_arma_morte: "morte",
  amaldicoar_arma_energia: "energia",
  amaldicoar_arma_conhecimento: "conhecimento",
  visao_do_oculto: "conhecimento",
  desfazer_sinapse: "conhecimento",
  descarnar: "sangue",
  purgatorio: "sangue",
  decadencia: "morte",
  cicatrizacao: "morte",
  deflagracao: "energia",
  onda_de_choque: "energia",
  teletransporte_das_sombras: "conhecimento",
  salto_fantasma: "energia",
  absorver_entropia: "morte",
  dilacerar: "sangue",
  odio_incontrolavel: "sangue",
  tentaculos_de_lodo: "morte",
  velocidade_mortal: "morte",
  guiado_pelos_sussurros: "conhecimento",
  zona_dos_sussurros: "conhecimento",
  vomitar_peste: "sangue",
  forca_do_outro_lado: "conhecimento",
  desoladora: "conhecimento",
  cineraria: "medo",
  apavorar: "medo",
  tela_de_ruido: "energia",
  amaldicoar_tecnologia: "energia",
  miasma_entropico: "morte",
  decadencia_maior: "morte",
  arma_atroz: "sangue"
};
const elements = ["sangue", "morte", "energia", "conhecimento", "medo"];

const writeJson = (relative, value) => {
  const destination = path.join(assets, relative);
  fs.mkdirSync(path.dirname(destination), { recursive: true });
  fs.writeFileSync(destination, `${JSON.stringify(value, null, 2)}\n`);
};
const writeDataJson = (relative, value) => {
  const destination = path.join(data, relative);
  fs.mkdirSync(path.dirname(destination), { recursive: true });
  fs.writeFileSync(destination, `${JSON.stringify(value, null, 2)}\n`);
};

for (const skill of skills) {
  writeJson(`models/item/habilidade_${skill}.json`, {
    parent: "minecraft:item/generated",
    textures: { layer0: "espiral_arsenal:item/papeis_habilidade" }
  });
}
for (const [ritual, texture] of Object.entries(rituals)) {
  writeJson(`models/item/ritual_${ritual}.json`, {
    parent: "minecraft:item/generated",
    textures: { layer0: `espiral_arsenal:item/ritual_${texture}` }
  });
}
for (const element of elements) {
  writeJson(`models/item/frasco_elemental_${element}.json`, {
    parent: "minecraft:item/generated",
    textures: { layer0: "minecraft:item/potion" }
  });
}
writeJson("models/item/slot_bloqueado.json", {
  parent: "minecraft:item/generated",
  textures: { layer0: "espiral_arsenal:item/slot_bloqueado" }
});

const blocks = ["bancada_treinamento_teste", "bancada_ritualistica_teste"];
for (const name of blocks) {
  writeJson(`blockstates/${name}.json`, {
    variants: {
      "facing=north": { model: `espiral_arsenal:block/${name}` },
      "facing=east": { model: `espiral_arsenal:block/${name}`, y: 90 },
      "facing=south": { model: `espiral_arsenal:block/${name}`, y: 180 },
      "facing=west": { model: `espiral_arsenal:block/${name}`, y: 270 }
    }
  });
  writeJson(`models/item/${name}.json`, { parent: `espiral_arsenal:block/${name}` });
  writeDataJson(`loot_tables/blocks/${name}.json`, name === "bancada_ritualistica_teste"
    ? { type: "minecraft:block", pools: [] }
    : {
      type: "minecraft:block",
      pools: [{
        rolls: 1,
        entries: [{ type: "minecraft:item", name: `espiral_arsenal:${name}` }],
        conditions: [{ condition: "minecraft:survives_explosion" }]
      }]
    });
}

writeDataJson("recipes/bancada_treinamento_teste.json", {
  type: "minecraft:crafting_shaped",
  pattern: [" PS", "WWW", "T T"],
  key: {
    P: { item: "minecraft:paper" }, S: { tag: "minecraft:swords" },
    W: { tag: "minecraft:planks" }, T: { item: "minecraft:stick" }
  },
  result: { item: "espiral_arsenal:bancada_treinamento_teste" }
});
