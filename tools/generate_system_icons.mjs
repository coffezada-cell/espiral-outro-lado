import fs from "node:fs";
import path from "node:path";
import zlib from "node:zlib";
import { fileURLToPath } from "node:url";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const output = path.join(root, "src/main/resources/assets/espiral_arsenal/textures/item");
fs.mkdirSync(output, { recursive: true });

const crcTable = Array.from({ length: 256 }, (_, value) => {
  let crc = value;
  for (let bit = 0; bit < 8; bit++) crc = (crc & 1) ? 0xEDB88320 ^ (crc >>> 1) : crc >>> 1;
  return crc >>> 0;
});

function crc32(buffer) {
  let crc = 0xFFFFFFFF;
  for (const byte of buffer) crc = crcTable[(crc ^ byte) & 0xFF] ^ (crc >>> 8);
  return (crc ^ 0xFFFFFFFF) >>> 0;
}

function chunk(type, data) {
  const name = Buffer.from(type);
  const result = Buffer.alloc(12 + data.length);
  result.writeUInt32BE(data.length, 0);
  name.copy(result, 4);
  data.copy(result, 8);
  result.writeUInt32BE(crc32(Buffer.concat([name, data])), 8 + data.length);
  return result;
}

function writePng(name, pixels) {
  const width = 16;
  const height = 16;
  const scanlines = Buffer.alloc(height * (1 + width * 4));
  for (let y = 0; y < height; y++) {
    const row = y * (1 + width * 4);
    scanlines[row] = 0;
    for (let x = 0; x < width; x++) {
      const color = pixels[y][x];
      const offset = row + 1 + x * 4;
      scanlines[offset] = color[0];
      scanlines[offset + 1] = color[1];
      scanlines[offset + 2] = color[2];
      scanlines[offset + 3] = color[3];
    }
  }
  const signature = Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]);
  const header = Buffer.alloc(13);
  header.writeUInt32BE(width, 0);
  header.writeUInt32BE(height, 4);
  header[8] = 8;
  header[9] = 6;
  fs.writeFileSync(path.join(output, `${name}.png`), Buffer.concat([
    signature, chunk("IHDR", header), chunk("IDAT", zlib.deflateSync(scanlines)), chunk("IEND", Buffer.alloc(0))
  ]));
}

const blank = () => Array.from({ length: 16 }, () => Array.from({ length: 16 }, () => [0, 0, 0, 0]));
const paint = (pixels, x, y, color) => {
  if (x >= 0 && x < 16 && y >= 0 && y < 16) pixels[y][x] = color;
};
const fill = (pixels, x1, y1, x2, y2, color) => {
  for (let y = y1; y <= y2; y++) for (let x = x1; x <= x2; x++) paint(pixels, x, y, color);
};

const lock = blank();
const dark = [47, 38, 31, 255];
const gold = [224, 169, 52, 255];
const light = [255, 220, 103, 255];
fill(lock, 5, 2, 10, 3, dark);
fill(lock, 4, 4, 5, 7, dark);
fill(lock, 10, 4, 11, 7, dark);
fill(lock, 6, 3, 9, 4, light);
fill(lock, 3, 7, 12, 13, dark);
fill(lock, 4, 8, 11, 12, gold);
fill(lock, 5, 8, 10, 8, light);
paint(lock, 7, 9, dark);
paint(lock, 8, 9, dark);
paint(lock, 7, 10, dark);
paint(lock, 8, 10, dark);
paint(lock, 7, 11, dark);
paint(lock, 8, 11, dark);
writePng("slot_bloqueado", lock);
