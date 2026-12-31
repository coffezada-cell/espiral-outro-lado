#!/usr/bin/env node

import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const sourceDirectory = path.join(root, "model_sources/block");
const modelsDirectory = path.join(root, "src/main/resources/assets/espiral_arsenal/models/block");
const generatedDirectory = path.join(modelsDirectory, "generated");
fs.mkdirSync(generatedDirectory, { recursive: true });

const blockIds = {
  habilidades: "bancada_treinamento",
  rituais: "bancada_ritualistica_teste",
  modificador: "bancada_modificadora",
  modificador_sb: "bancada_modificadora_sb",
  copo: "copo",
  ademar: "ademar",
  galao_cheio: "galao_cheio",
  galao_vazio: "galao_vazio",
  maldicao: "bancada_amaldicoadora",
  bau_conhecimento: "bau_conhecimento",
  bau_energia: "bau_energia",
  bau_morte: "bau_morte",
  bau_sangue: "bau_sangue",
  cadeira_van: "cadeira_van",
  corpo_energia: "corpo_energia",
  corpo_conhecimento_2: "corpo_conhecimento_2",
  corpo_conhecimento_1: "corpo_conhecimento_1",
  corpo_morte_2: "corpo_morte_2",
  corpo_morte_1: "corpo_morte_1",
  corpo_sangue_2: "corpo_sangue_2",
  corpo_sangue_1: "corpo_sangue_1",
  banco_cafes_pizzaria: "banco_cafes_pizzaria",
  catalisador_sangue: "catalisador_sangue",
  catalisador_sangue_parede: "catalisador_sangue_parede",
  catalisador_morte: "catalisador_morte",
  catalisador_morte_parede: "catalisador_morte_parede",
  catalisador_conhecimento: "catalisador_conhecimento",
  catalisador_conhecimento_parede: "catalisador_conhecimento_parede",
  catalisador_energia: "catalisador_energia",
  catalisador_energia_parede: "catalisador_energia_parede",
  cranio_de_bufalo: "cranio_de_bufalo",
  cranio_do_carnical: "cranio_do_carnical",
  documento_carnical: "documento_carnical",
  documento_sanatorio: "documento_sanatorio",
  totem_carnical: "totem_carnical",
  totem_sanatorio: "totem_sanatorio"
};
const selectedSources = new Set(process.argv.slice(2));
const selected = sourceName => selectedSources.size === 0 || selectedSources.has(sourceName);
const faceIndices = {
  north: [0, 3, 2, 1], south: [4, 5, 6, 7], west: [0, 4, 7, 3],
  east: [1, 2, 6, 5], down: [0, 1, 5, 4], up: [3, 7, 6, 2]
};
const number = value => String(Math.abs(value) < 1e-9 ? 0 : Math.round(value * 1_000_000) / 1_000_000);

function rotate(point, rotation, origin) {
  if (!rotation) return point;
  let [x, y, z] = point.map((value, index) => value - origin[index]);
  const [rx, ry, rz] = rotation.map(value => value * Math.PI / 180);
  [y, z] = [y * Math.cos(rx) - z * Math.sin(rx), y * Math.sin(rx) + z * Math.cos(rx)];
  [x, z] = [x * Math.cos(ry) + z * Math.sin(ry), -x * Math.sin(ry) + z * Math.cos(ry)];
  [x, y] = [x * Math.cos(rz) - y * Math.sin(rz), x * Math.sin(rz) + y * Math.cos(rz)];
  return [x + origin[0], y + origin[1], z + origin[2]];
}

function faceUvs(face, width, height, direction) {
  const [u1, v1, u2, v2] = face.uv ?? [0, 0, width, height];
  let values = ["north", "east", "up"].includes(direction)
    ? [[u1, v2], [u1, v1], [u2, v1], [u2, v2]]
    : [[u1, v2], [u2, v2], [u2, v1], [u1, v1]];
  const turns = (((face.rotation ?? 0) / 90) % 4 + 4) % 4;
  for (let index = 0; index < turns; index++) values = [values[3], values[0], values[1], values[2]];
  return values.map(([u, v]) => [u / width, v / height]);
}

function elementCorners(element, parents = []) {
  const [x0, y0, z0] = element.from;
  const [x1, y1, z1] = element.to;
  const origin = element.origin ?? [0, 0, 0];
  return [
    [x0, y0, z0], [x1, y0, z0], [x1, y1, z0], [x0, y1, z0],
    [x0, y0, z1], [x1, y0, z1], [x1, y1, z1], [x0, y1, z1]
  ].map(point => rotate(point, element.rotation ?? [0, 0, 0], origin))
    .map(point => parents.reduce((transformed, group) =>
      rotate(transformed, group.rotation ?? [0, 0, 0], group.origin ?? [0, 0, 0]), point));
}

function buildElementParents(model) {
  const groups = new Map((model.groups ?? []).map(group => [group.uuid, group]));
  const parents = new Map();
  const visit = (node, chain) => {
    if (typeof node === "string") {
      parents.set(node, [...chain].reverse());
      return;
    }
    const group = groups.get(node.uuid);
    const next = group ? [...chain, group] : chain;
    for (const child of node.children ?? []) visit(child, next);
  };
  for (const rootNode of model.outliner ?? []) visit(rootNode, []);
  return parents;
}

function convert(sourceName, model, circle = false, options = {}) {
  const blockId = options.blockId ?? blockIds[sourceName] + (circle ? "_circle" : "");
  const textureName = options.textureName ?? sourceName;
  if (!blockId) return;
  const elements = (model.elements ?? []).filter(element =>
    element.type === "cube" && element.visibility !== false && element.export !== false
  );
  const parents = buildElementParents(model);
  const allCorners = elements.flatMap(element => elementCorners(element, parents.get(element.uuid)));
  const minimum = [0, 1, 2].map(axis => Math.min(...allCorners.map(point => point[axis])));
  const maximum = [0, 1, 2].map(axis => Math.max(...allCorners.map(point => point[axis])));
  const centerX = (minimum[0] + maximum[0]) / 2;
  const centerZ = (minimum[2] + maximum[2]) / 2;
  const [textureWidth, textureHeight] = options.uvSize
    ?? [model.resolution?.width ?? 16, model.resolution?.height ?? 16];

  const obj = ["# Gerado do BBModel recebido", `mtllib ${blockId}.mtl`, `o ${blockId}`];
  const mtl = ["# Textura do bloco", "", "newmtl texture_0", "Kd 1.0 1.0 1.0",
    `map_Kd ../../../textures/block/${textureName}.png`];
  const textureMaterials = new Map();
  const materialFor = texture => {
    if (!textureMaterials.has(texture)) {
      const name = `texture_${textureMaterials.size}`;
      textureMaterials.set(texture, name);
      if (texture !== `espiral_arsenal:block/${textureName}`) {
        const location = texture.replace(/^espiral_arsenal:/, "");
        mtl.push("", `newmtl ${name}`, "Kd 1.0 1.0 1.0", `map_Kd ../../../textures/${location}.png`);
      }
    }
    return textureMaterials.get(texture);
  };
  materialFor(`espiral_arsenal:block/${textureName}`);
  const meshQuads = [];
  let vertexOffset = 0;
  let uvOffset = 0;
  elements.forEach((element, elementIndex) => {
    if (sourceName === "rituais" && !circle
        && element.uuid === "d20a0f24-6246-60ce-4c6b-50c001261fe0") return;
    const unscaledCorners = elementCorners(element, parents.get(element.uuid)).map(point =>
      options.openLidElements?.has(elementIndex)
        ? rotate(point, [90, 0, 0], options.lidPivot)
        : point);
    const corners = unscaledCorners.map(([x, y, z]) => [
      options.keepOrigin ? x / 16 : (x - centerX) / 16 + 0.5,
      options.keepOrigin ? y / 16 : (y - minimum[1]) / 16,
      options.keepOrigin ? z / 16 : (z - centerZ) / 16 + 0.5
    ]);
    obj.push("", `g element_${elementIndex}`);
    corners.forEach(([x, y, z]) => obj.push(`v ${number(x)} ${number(y)} ${number(z)}`));
    // Cubos com um número ímpar de eixos invertidos precisam da ordem dos vértices corrigida.
    const inverted = [0, 1, 2].filter(axis => element.from[axis] > element.to[axis]).length % 2 !== 0;
    for (const [direction, faceCorners] of Object.entries(faceIndices)) {
      const face = element.faces?.[direction];
      if (!face || face.texture === null) continue;
      const indices = inverted
        ? [faceCorners[0], faceCorners[3], faceCorners[2], faceCorners[1]] : faceCorners;
      const faceCoordinates = faceUvs(face, textureWidth, textureHeight, direction);
      const uvs = inverted
        ? [faceCoordinates[0], faceCoordinates[3], faceCoordinates[2], faceCoordinates[1]]
        : faceCoordinates;
      uvs.forEach(([u, v]) => obj.push(`vt ${number(u)} ${number(v)}`));
      const texture = options.textureMap?.[face.texture] ?? `espiral_arsenal:block/${textureName}`;
      obj.push(`usemtl ${materialFor(texture)}`);
      obj.push(`f ${indices.map((corner, index) => `${vertexOffset + corner + 1}/${uvOffset + index + 1}`).join(" ")}`);
      meshQuads.push({
        texture,
        positions: indices.map(corner => corners[corner]),
        uvs
      });
      uvOffset += 4;
    }
    vertexOffset += 8;
  });

  if (sourceName === "ademar") {
    const itemDir = path.resolve(modelsDirectory, "../item");
    fs.writeFileSync(path.join(itemDir, "generated/ademar.mesh.json"),
      JSON.stringify({model: "espiral_arsenal:item/ademar", quads: meshQuads}) + "\n");
    fs.writeFileSync(path.join(itemDir, "ademar.json"), JSON.stringify({
      parent: "minecraft:item/handheld", textures: {layer0: "espiral_arsenal:item/ademar"},
      display: model.display
    }, null, 2) + "\n");
    return;
  }
  fs.writeFileSync(path.join(generatedDirectory, `${blockId}.obj`), `${obj.join("\n")}\n`);
  fs.writeFileSync(path.join(generatedDirectory, `${blockId}.mtl`), `${mtl.join("\n")}\n`);
  fs.writeFileSync(path.join(generatedDirectory, `${blockId}.mesh.json`), `${JSON.stringify({
    model: `espiral_arsenal:block/${sourceName === "habilidades" ? "bancada_treinamento_teste" : blockId}`,
    quads: meshQuads
  })}\n`);
  const display = { ...model.display };
  if (sourceName === "cranio_de_bufalo") {
    display.head = { rotation: [180, 180, 0], translation: [0, -4, 0], scale: [0.9, 0.9, 0.9] };
  }
  const wrapper = {
    parent: "minecraft:block/cube_all",
    textures: {
      all: `espiral_arsenal:block/${textureName}`,
      particle: `espiral_arsenal:block/${textureName}`,
      ...Object.fromEntries(Object.entries(options.textureMap ?? {}).map(([key, value]) => [key.replace(/^#/, ""), value]))
    },
    ...(Object.keys(display).length ? { display } : {})
  };
  fs.writeFileSync(path.join(modelsDirectory, `${blockId}.json`), `${JSON.stringify(wrapper, null, 2)}\n`);
}

for (const file of fs.readdirSync(sourceDirectory).filter(file => file.endsWith(".bbmodel")).sort()) {
  const sourceName = path.basename(file, ".bbmodel");
  if (!blockIds[sourceName] || !selected(sourceName)) continue;
  if (sourceName === "habilidades" && fs.existsSync(path.join(sourceDirectory, "exported/bancada_habilidade.json"))) continue;
  const model = JSON.parse(fs.readFileSync(path.join(sourceDirectory, file), "utf8"));
  convert(sourceName, model);
  if (sourceName === "rituais") convert(sourceName, model, true);
  if (sourceName === "totem_carnical" || sourceName === "totem_sanatorio") {
    convert(sourceName, model, false, {
      blockId: `${sourceName}_ativo`, textureName: `${sourceName}_ativo`
    });
  }
}

const exportedDirectory = path.join(sourceDirectory, "exported");
for (const [file, sourceName, circle] of [
  ["bancada_habilidade.json", "habilidades", false],
  ["ademar.json", "ademar", false],
  ["galao_cheio.json", "galao_cheio", false],
  ["galao_vazio.json", "galao_vazio", false],
  ["maldicao.json", "maldicao", false],
  ["modificador.json", "modificador", false],
  ["modificador_sb.json", "modificador_sb", false],
  ["copo.json", "copo", false],
  ["rituais.json", "rituais", false],
  ["rituais_circle.json", "rituais", true],
  ["cadeira_van.json", "cadeira_van", false],
  ["banco_cafes_pizzaria.json", "banco_cafes_pizzaria", false],
  ["catalisador_sangue.json", "catalisador_sangue", false],
  ["catalisador_sangue_parede.json", "catalisador_sangue_parede", false],
  ["catalisador_morte.json", "catalisador_morte", false],
  ["catalisador_morte_parede.json", "catalisador_morte_parede", false],
  ["catalisador_conhecimento.json", "catalisador_conhecimento", false],
  ["catalisador_conhecimento_parede.json", "catalisador_conhecimento_parede", false],
  ["catalisador_energia.json", "catalisador_energia", false],
  ["catalisador_energia_parede.json", "catalisador_energia_parede", false],
  ["corpo_sangue_1.json", "corpo_sangue_1", false],
  ["corpo_sangue_2.json", "corpo_sangue_2", false],
  ["corpo_morte_1.json", "corpo_morte_1", false],
  ["corpo_morte_2.json", "corpo_morte_2", false],
  ["corpo_conhecimento_1.json", "corpo_conhecimento_1", false],
  ["corpo_conhecimento_2.json", "corpo_conhecimento_2", false],
  ["corpo_energia.json", "corpo_energia", false],
  ["cranio_do_carnical.json", "cranio_do_carnical", false]
]) {
  if (!selected(sourceName)) continue;
  const filename = path.join(exportedDirectory, file);
  if (!fs.existsSync(filename)) continue;
  const exported = JSON.parse(fs.readFileSync(filename, "utf8"));
  const elements = exported.elements.map((element, index) => {
    const rotation = element.rotation ?? {};
    const angles = rotation.axis
      ? { x: 0, y: 0, z: 0, [rotation.axis]: rotation.angle ?? 0 }
      : rotation;
    return {
      ...element,
      type: "cube",
      uuid: `exported_${index}`,
      origin: rotation.origin ?? [8, 8, 8],
      rotation: [angles.x ?? 0, angles.y ?? 0, angles.z ?? 0]
    };
  });
  // Nos exports Java da cadeira e do crânio, as UVs já estão na escala padrão 0–16.
  convert(sourceName, { elements, resolution: {
      width: exported.texture_size?.[0] ?? 16,
      height: exported.texture_size?.[1] ?? 16
    },
    display: exported.display }, circle,
    sourceName === "habilidades" ? {
      uvSize: [16, 16], keepOrigin: true
    } : ["modificador", "modificador_sb", "maldicao", "copo", "ademar", "galao_cheio", "galao_vazio"].includes(sourceName) ? {
      keepOrigin: sourceName === "ademar" || sourceName === "copo" || sourceName.startsWith("galao_"),
      uvSize: [16, 16],
      textureMap: Object.fromEntries(Object.entries(exported.textures).filter(([key]) => key !== "particle").map(([key, value]) => ["#" + key, value]))
    } : ["cadeira_van", "cranio_do_carnical", "banco_cafes_pizzaria"].includes(sourceName)
      || sourceName.startsWith("corpo_") || sourceName.startsWith("catalisador_") ? {
        uvSize: [16, 16], textureName: sourceName.replace(/_[12]$/, "").replace(/_parede$/, ""),
        keepOrigin: sourceName.startsWith("catalisador_")
      } : {});
}

const rewardChestDirectory = path.join(sourceDirectory, "reward_chests");
for (const [name, lidElements, lidPivot] of [
  ["bau_conhecimento", [1, 2], [8, 9, 15]],
  ["bau_energia", [0, 1, 2, 3], [8, 9, 15]],
  ["bau_morte", [1, 2, 3, 4], [8, 8.75, 14.75]],
  ["bau_sangue", [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10], [8, 9, 15]]
]) {
  if (!selected(name)) continue;
  const filename = path.join(rewardChestDirectory, `${name}.json`);
  if (!fs.existsSync(filename)) continue;
  const source = JSON.parse(fs.readFileSync(filename, "utf8"));
  const elements = source.elements.map((element, index) => {
    const rotation = element.rotation ?? {};
    const angles = rotation.axis
      ? { x: 0, y: 0, z: 0, [rotation.axis]: rotation.angle ?? 0 }
      : rotation;
    return {
      ...element,
      type: "cube",
      uuid: `chest_${index}`,
      origin: rotation.origin ?? [8, 8, 8],
      rotation: [angles.x ?? 0, angles.y ?? 0, angles.z ?? 0]
    };
  });
  const model = { elements, resolution: { width: 16, height: 16 }, display: source.display };
  convert(name, model);
  convert(name, model, false, {
    blockId: `${name}_aberto`,
    openLidElements: new Set(lidElements),
    lidPivot
  });
}
