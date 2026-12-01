import fs from "node:fs";
import path from "node:path";

const source = "model_sources/block/aracnasita_totem";
const target = "src/main/resources/assets/espiral_arsenal/models/block";
const faceCorners = {
  north: [0, 3, 2, 1], south: [4, 5, 6, 7], west: [0, 4, 7, 3],
  east: [1, 2, 6, 5], down: [0, 1, 5, 4], up: [3, 7, 6, 2]
};

function rotate(point, rotation) {
  if (!rotation) return point;
  const origin = rotation.origin ?? [8, 8, 8];
  let [x, y, z] = point.map((value, axis) => value - origin[axis]);
  const [rx, ry, rz] = [rotation.x ?? 0, rotation.y ?? 0, rotation.z ?? 0];
  const angle = rotation.angle ?? 0;
  const degrees = rotation.axis === "x" ? [angle, 0, 0]
    : rotation.axis === "y" ? [0, angle, 0]
    : rotation.axis === "z" ? [0, 0, angle] : [rx, ry, rz];
  const [a, b, c] = degrees.map(value => value * Math.PI / 180);
  [y, z] = [y * Math.cos(a) - z * Math.sin(a), y * Math.sin(a) + z * Math.cos(a)];
  [x, z] = [x * Math.cos(b) + z * Math.sin(b), -x * Math.sin(b) + z * Math.cos(b)];
  [x, y] = [x * Math.cos(c) - y * Math.sin(c), x * Math.sin(c) + y * Math.cos(c)];
  return [x + origin[0], y + origin[1], z + origin[2]];
}

function faceUvs(face, direction, size) {
  const [u1, v1, u2, v2] = face.uv;
  let coordinates = ["north", "east", "up"].includes(direction)
    ? [[u1, v2], [u1, v1], [u2, v1], [u2, v2]]
    : [[u1, v2], [u2, v2], [u2, v1], [u1, v1]];
  for (let turn = 0; turn < ((face.rotation ?? 0) / 90) % 4; turn++) {
    coordinates = [coordinates[3], coordinates[0], coordinates[1], coordinates[2]];
  }
  return coordinates.map(([u, v]) => [u / 16, v / 16]);
}

for (let index = 0; index < 2; index++) {
  const model = JSON.parse(fs.readFileSync(path.join(source, index === 0 ? "totem_aracnasita.json" : "totem_aracnasita_ativo.json"), "utf8"));
  const quads = [];
  for (const element of model.elements) {
    const [x0, y0, z0] = element.from;
    const [x1, y1, z1] = element.to;
    const corners = [
      [x0, y0, z0], [x1, y0, z0], [x1, y1, z0], [x0, y1, z0],
      [x0, y0, z1], [x1, y0, z1], [x1, y1, z1], [x0, y1, z1]
    ].map(point => rotate(point, element.rotation).map(value => value / 16));
    for (const [direction, indices] of Object.entries(faceCorners)) {
      const face = element.faces?.[direction];
      if (!face || face.texture === null) continue;
      quads.push({texture: `espiral_arsenal:block/totem_aracnasita${index === 0 ? "" : "_ativo"}`,
        positions: indices.map(corner => corners[corner]),
        uvs: faceUvs(face, direction, model.texture_size)});
    }
  }
  for (const name of [index === 0 ? "totem_aracnasita" : "totem_aracnasita_ativo"]) {
    const file = path.join(target, "generated", `${name}.mesh.json`);
    fs.writeFileSync(file, JSON.stringify({model: `espiral_arsenal:block/${name}`, quads}) + "\n");
  }
}
