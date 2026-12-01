#!/usr/bin/env node

import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const projectRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const sourceDir = path.join(projectRoot, "model_sources", "item");
const modelsDir = path.join(projectRoot, "src", "main", "resources", "assets", "espiral_arsenal", "models", "item");
const generatedDir = path.join(modelsDir, "generated");

fs.mkdirSync(generatedDir, { recursive: true });

const number = value => {
    const rounded = Math.abs(value) < 1e-9 ? 0 : Math.round(value * 1_000_000) / 1_000_000;
    return String(rounded);
};

function rotatePoint(point, rotation, explicitOrigin) {
    if (!rotation) return point;
    const origin = (explicitOrigin ?? rotation.origin ?? [8, 8, 8]).map(value => value / 16);
    let [x, y, z] = point.map((value, index) => value - origin[index]);

    const degrees = Array.isArray(rotation)
        ? { x: rotation[0] ?? 0, y: rotation[1] ?? 0, z: rotation[2] ?? 0 }
        : rotation.axis
        ? { x: 0, y: 0, z: 0, [rotation.axis]: rotation.angle ?? 0 }
        : { x: rotation.x ?? 0, y: rotation.y ?? 0, z: rotation.z ?? 0 };

    const rx = degrees.x * Math.PI / 180;
    const ry = degrees.y * Math.PI / 180;
    const rz = degrees.z * Math.PI / 180;

    [y, z] = [y * Math.cos(rx) - z * Math.sin(rx), y * Math.sin(rx) + z * Math.cos(rx)];
    [x, z] = [x * Math.cos(ry) + z * Math.sin(ry), -x * Math.sin(ry) + z * Math.cos(ry)];
    [x, y] = [x * Math.cos(rz) - y * Math.sin(rz), x * Math.sin(rz) + y * Math.cos(rz)];

    return [x + origin[0], y + origin[1], z + origin[2]];
}

function faceUvs(face, textureWidth = 16, textureHeight = 16) {
    const [u1, v1, u2, v2] = face.uv ?? [0, 0, 16, 16];
    const baseCoords = [[u1, v1], [u1, v2], [u2, v2], [u2, v1]];
    const turns = (((face.rotation ?? 0) / 90) % 4 + 4) % 4;
    const coords = baseCoords.map((_, index) => baseCoords[(index + turns) % 4]);

    for (const [u, v] of coords) {
        if (!Number.isFinite(u) || !Number.isFinite(v)
                || u < 0 || u > textureWidth || v < 0 || v > textureHeight) {
            throw new Error(`UV inválido fora do atlas 0..${textureWidth}x${textureHeight}: ${JSON.stringify(face.uv)}`);
        }
    }
    return coords.map(([u, v]) => [u / textureWidth, v / textureHeight]);
}

function normalizedTextures(textures = {}, modelName = "") {
    if (Array.isArray(textures)) {
        const mapped = Object.fromEntries(textures.map((texture, index) => {
            const file = texture.name ?? texture.relative_path ?? `${modelName}.png`;
            return [String(index), `espiral_arsenal:item/${path.basename(file, path.extname(file))}`];
        }));
        if (mapped["0"]) mapped.particle = mapped["0"];
        return mapped;
    }
    return Object.fromEntries(Object.entries(textures).map(([key, value]) => {
        if (typeof value !== "string") return [key, value];
        const cleaned = value.replace(/^\.\//, "");
        if (cleaned.startsWith("custom/")) {
            return [key, `espiral_arsenal:item/${cleaned.slice("custom/".length)}`];
        }
        if (!cleaned.includes(":")) {
            return [key, `espiral_arsenal:item/${cleaned}`];
        }
        return [key, cleaned];
    }));
}

function convert(name, model, options = {}) {
    const textures = normalizedTextures(model.textures, name);
    if (model.parent === "minecraft:item/generated" && !model.elements?.length) {
        for (const extension of ["mesh.json", "obj", "mtl"]) {
            fs.rmSync(path.join(generatedDir, `${name}.${extension}`), { force: true });
        }
        const wrapper = { ...model, textures };
        fs.writeFileSync(path.join(modelsDir, `${name}.json`),
            `${JSON.stringify(wrapper, null, 2)}\n`);
        return wrapper;
    }
    const nativeBbmodelUvs = Array.isArray(model.textures);
    const textureWidth = nativeBbmodelUvs ? (model.resolution?.width ?? 16) : 16;
    const textureHeight = nativeBbmodelUvs ? (model.resolution?.height ?? 16) : 16;
    let preservedDisplay;
    let preservedOverrides;
    const existingWrapperPath = path.join(modelsDir, `${name}.json`);
    if (fs.existsSync(existingWrapperPath)) {
        try {
            const existing = JSON.parse(fs.readFileSync(existingWrapperPath, "utf8"));
            preservedDisplay = existing.display;
            preservedOverrides = existing.overrides;
        } catch {
            preservedDisplay = undefined;
            preservedOverrides = undefined;
        }
    }
    const display = model.display ?? options.display ?? preservedDisplay;
    const obj = ["# Gerado automaticamente de um modelo Blockbench", `mtllib ${name}.mtl`, `o ${name}`];
    const mtl = ["# Materiais do modelo convertido"];
    const meshQuads = [];
    const materialNames = new Map();

    for (const key of Object.keys(textures)) {
        const safe = `texture_${key.replace(/[^a-zA-Z0-9_]/g, "_")}`;
        materialNames.set(`#${key}`, safe);
        mtl.push("", `newmtl ${safe}`, "Kd 1.0 1.0 1.0", `map_Kd #${key}`);
    }

    const faceIndices = {
        down: [4, 0, 1, 5],
        up: [3, 7, 6, 2],
        north: [2, 1, 0, 3],
        south: [7, 4, 5, 6],
        west: [3, 0, 4, 7],
        east: [6, 5, 1, 2]
    };

    let vertexOffset = 0;
    let uvOffset = 0;
    for (const [elementIndex, element] of (model.elements ?? []).entries()) {
        const [x0, y0, z0] = element.from.map(value => value / 16);
        const [x1, y1, z1] = element.to.map(value => value / 16);
        const corners = [
            [x0, y0, z0], [x1, y0, z0], [x1, y1, z0], [x0, y1, z0],
            [x0, y0, z1], [x1, y0, z1], [x1, y1, z1], [x0, y1, z1]
        ].map(point => rotatePoint(point, element.rotated ?? element.rotation,
            element.rotation?.origin ?? element.origin))
            .map(point => options.transformPoint ? options.transformPoint(point, element) : point);

        obj.push("", `g element_${elementIndex}`);
        for (const [x, y, z] of corners) obj.push(`v ${number(x)} ${number(y)} ${number(z)}`);

        for (const [direction, indices] of Object.entries(faceIndices)) {
            const face = element.faces?.[direction];
            if (!face || face.texture === null) continue;
            const textureReference = typeof face.texture === "number" ? `#${face.texture}` : face.texture;
            const material = materialNames.get(textureReference) ?? materialNames.values().next().value;
            if (!material) continue;

            const uvs = faceUvs(face, textureWidth, textureHeight);
            for (const [u, v] of uvs) obj.push(`vt ${number(u)} ${number(v)}`);
            obj.push(`usemtl ${material}`);
            const refs = indices.map((corner, index) => `${vertexOffset + corner + 1}/${uvOffset + index + 1}`);
            obj.push(`f ${refs.join(" ")}`);
            meshQuads.push({
                texture: textures[String(typeof face.texture === "number" ? face.texture
                    : String(face.texture).replace(/^#/, ""))]
                    ?? textures["0"] ?? textures.particle,
                positions: indices.map(corner => corners[corner]),
                uvs
            });
            uvOffset += 4;
        }
        vertexOffset += 8;
    }

    fs.writeFileSync(path.join(generatedDir, `${name}.obj`), `${obj.join("\n")}\n`);
    fs.writeFileSync(path.join(generatedDir, `${name}.mtl`), `${mtl.join("\n")}\n`);
    fs.writeFileSync(path.join(generatedDir, `${name}.mesh.json`), `${JSON.stringify({
        model: `espiral_arsenal:item/${name}`,
        quads: meshQuads
    })}\n`);

    const firstTexture = textures["0"] ?? textures.particle
        ?? Object.values(textures).find(value => typeof value === "string");
    const wrapper = {
        parent: "minecraft:item/handheld",
        textures: { ...textures, layer0: firstTexture, particle: textures.particle ?? firstTexture },
        ...(model.gui_light ? { gui_light: model.gui_light } : {}),
        ...(display ? { display } : {}),
        ...(preservedOverrides ? { overrides: preservedOverrides } : {})
    };
    if (name === "punhal_x") {
        for (const element of ["sangue", "morte", "energia", "conhecimento"]) {
            wrapper.textures[`ritual_overlay_${element}`] =
                `espiral_arsenal:gui/weapon_overlays/${element}`;
        }
    }
    fs.writeFileSync(path.join(modelsDir, `${name}.json`), `${JSON.stringify(wrapper, null, 2)}\n`);
    return wrapper;
}

function keyframeVector(keyframe, fallback) {
    const point = keyframe?.data_points?.[0];
    if (!point) return [...fallback];
    return [point.x, point.y, point.z].map((value, index) => {
        const parsed = Number.parseFloat(value);
        return Number.isFinite(parsed) ? parsed : fallback[index];
    });
}

function catmullRom(a, b, c, d, amount) {
    return 0.5 * ((2 * b) + (-a + c) * amount
        + (2 * a - 5 * b + 4 * c - d) * amount * amount
        + (-a + 3 * b - 3 * c + d) * amount * amount * amount);
}

function sampleChannel(animation, groupUuid, channel, time, fallback) {
    const keyframes = (animation.animators?.[groupUuid]?.keyframes ?? [])
        .filter(keyframe => keyframe.channel === channel)
        .sort((first, second) => first.time - second.time);
    if (keyframes.length === 0) return [...fallback];
    if (keyframes.length === 1 || time <= keyframes[0].time) return keyframeVector(keyframes[0], fallback);
    if (time >= keyframes.at(-1).time) return keyframeVector(keyframes.at(-1), fallback);

    const upperIndex = keyframes.findIndex(keyframe => keyframe.time >= time);
    const lowerIndex = Math.max(0, upperIndex - 1);
    const lower = keyframes[lowerIndex];
    const upper = keyframes[upperIndex];
    const span = Math.max(1e-6, upper.time - lower.time);
    const amount = (time - lower.time) / span;
    const lowerValue = keyframeVector(lower, fallback);
    const upperValue = keyframeVector(upper, fallback);
    if (lower.interpolation !== "catmullrom" && upper.interpolation !== "catmullrom") {
        return lowerValue.map((value, axis) => value + (upperValue[axis] - value) * amount);
    }

    const before = keyframeVector(keyframes[Math.max(0, lowerIndex - 1)], fallback);
    const after = keyframeVector(keyframes[Math.min(keyframes.length - 1, upperIndex + 1)], fallback);
    return lowerValue.map((value, axis) => catmullRom(
        before[axis], value, upperValue[axis], after[axis], amount));
}

function buildElementParents(model) {
    const groups = new Map((model.groups ?? []).map(group => [group.uuid, group]));
    const result = new Map();
    const visit = (node, parents) => {
        if (typeof node === "string") {
            result.set(node, [...parents].reverse());
            return;
        }
        const group = groups.get(node.uuid);
        const nextParents = group ? [...parents, group] : parents;
        for (const child of node.children ?? []) visit(child, nextParents);
    };
    for (const root of model.outliner ?? []) visit(root, []);
    return result;
}

function buildGroupParents(model) {
    const groups = new Map((model.groups ?? []).map(group => [group.uuid, group]));
    const result = new Map();
    const visit = (node, parents) => {
        if (typeof node === "string") return;
        const group = groups.get(node.uuid);
        if (!group) return;
        const hierarchy = [...parents, group];
        result.set(group.uuid, [...hierarchy].reverse());
        for (const child of node.children ?? []) visit(child, hierarchy);
    };
    for (const root of model.outliner ?? []) visit(root, []);
    return result;
}

function applyAnimatedGroups(point, groups, animation, time, excludedAnimatedGroups) {
    let transformed = point;
    for (const group of groups) {
        const excluded = excludedAnimatedGroups.has(group.name);
        const position = excluded ? [0, 0, 0]
            : sampleChannel(animation, group.uuid, "position", time, [0, 0, 0]);
        const rotation = excluded ? [0, 0, 0]
            : sampleChannel(animation, group.uuid, "rotation", time, [0, 0, 0]);
        const scale = excluded ? [1, 1, 1]
            : sampleChannel(animation, group.uuid, "scale", time, [1, 1, 1]);
        const origin = (group.origin ?? [0, 0, 0]).map(value => value / 16);
        transformed = transformed.map((value, axis) =>
            origin[axis] + (value - origin[axis]) * scale[axis]);
        const baseRotation = group.rotation ?? [0, 0, 0];
        transformed = rotatePoint(transformed,
            baseRotation.map((value, axis) => value + rotation[axis]), group.origin);
        transformed = transformed.map((value, axis) => value + position[axis] / 16);
    }
    return transformed;
}

function animatedElementTransform(model, animation, time, excludedAnimatedGroups) {
    const parents = buildElementParents(model);
    const groupParents = buildGroupParents(model);
    const grip = (model.groups ?? []).find(group => group.name === "Grip");
    const gripOrigin = (grip?.origin ?? [8, 8, 8]).map(value => value / 16);
    const animatedGripAnchor = grip
        ? applyAnimatedGroups(gripOrigin, groupParents.get(grip.uuid) ?? [grip],
            animation, time, excludedAnimatedGroups)
        : gripOrigin;
    const handAnchor = [0.5, 0.5, 0.5];

    return (point, element) => {
        const transformed = applyAnimatedGroups(point, parents.get(element.uuid) ?? [],
            animation, time, excludedAnimatedGroups);
        return transformed.map((value, axis) =>
            value - animatedGripAnchor[axis] + handAnchor[axis]);
    };
}

function buildElementBranches(model) {
    const groups = new Map((model.groups ?? []).map(group => [group.uuid, group]));
    const branches = new Map();
    const visit = (node, branch) => {
        if (typeof node === "string") {
            branches.set(node, branch);
            return;
        }
        const name = groups.get(node.uuid)?.name;
        const nextBranch = branch ?? (name === "tudo" ? null : name);
        for (const child of node.children ?? []) visit(child, nextBranch);
    };
    for (const root of model.outliner ?? []) visit(root, null);
    return branches;
}

function closestOffset(vertices, sourceIndices, targetIndices) {
    let bestDistance = Number.POSITIVE_INFINITY;
    let bestOffset = [0, 0, 0];
    for (const sourceIndex of sourceIndices) {
        for (const targetIndex of targetIndices) {
            const source = vertices[sourceIndex];
            const target = vertices[targetIndex];
            const distance = Math.hypot(
                source[0] - target[0], source[1] - target[1], source[2] - target[2]);
            if (distance < bestDistance) {
                bestDistance = distance;
                bestOffset = target.map((value, axis) => value - source[axis]);
            }
        }
    }
    return bestOffset;
}

function enforceAdemarConnections(objPath, model) {
    const lines = fs.readFileSync(objPath, "utf8").split("\n");
    const vertexLineIndices = [];
    const vertices = [];
    for (const [lineIndex, line] of lines.entries()) {
        if (!line.startsWith("v ")) continue;
        vertexLineIndices.push(lineIndex);
        vertices.push(line.split(/\s+/).slice(1).map(Number));
    }

    const branches = buildElementBranches(model);
    const indices = { ademar: [], Grip: [], corrente: [] };
    for (let vertexIndex = 0; vertexIndex < vertices.length; vertexIndex++) {
        const element = model.elements[Math.floor(vertexIndex / 8)];
        const branch = branches.get(element.uuid);
        if (indices[branch]) indices[branch].push(vertexIndex);
    }
    const move = (selected, offset) => {
        for (const index of selected) {
            vertices[index] = vertices[index].map((value, axis) => value + offset[axis]);
        }
    };

    const chainToGrip = closestOffset(vertices, indices.corrente, indices.Grip);
    move(indices.corrente, chainToGrip);
    move(indices.ademar, chainToGrip);
    const ballToChain = closestOffset(vertices, indices.ademar, indices.corrente);
    move(indices.ademar, ballToChain);

    for (const [vertexIndex, lineIndex] of vertexLineIndices.entries()) {
        lines[lineIndex] = `v ${vertices[vertexIndex].map(number).join(" ")}`;
    }
    fs.writeFileSync(objPath, `${lines.join("\n").replace(/\n+$/, "")}\n`);
}

function convertAnimatedAdemar(model, baseWrapper) {
    const animationSpecs = [
        { animation: "parado", state: "idle", frames: 8, code: 0.01, includeEnd: false },
        { animation: "parado pov", state: "idle_pov", frames: 8, code: 0.11, includeEnd: false },
        { animation: "ataque", state: "attack", frames: 6, code: 0.21, includeEnd: true },
        { animation: "ataque pov", state: "attack_pov", frames: 6, code: 0.31, includeEnd: true },
        { animation: "carregado", state: "charge", frames: 12, code: 0.41, includeEnd: false },
        { animation: "ademar GUI", state: "gui", frames: 1, code: 0.91, includeEnd: false }
    ];
    const excluded = new Set();
    const ademarDisplay = {
        ...(baseWrapper.display ?? {}),
        firstperson_righthand: {
            rotation: [174.65, -9.42, -165.26],
            translation: [-0.75, 2.25, 1.25],
            scale: [0.66, 0.66, 0.66]
        },
        firstperson_lefthand: {
            rotation: [144.59, -2.87, -177.64],
            translation: [0.75, 2.25, 1.25],
            scale: [0.66, 0.66, 0.66]
        }
    };
    const overrides = [];
    for (const spec of animationSpecs) {
        const animation = model.animations.find(candidate => candidate.name.trim() === spec.animation);
        if (!animation) throw new Error(`Animação ${spec.animation} ausente no modelo do Ademar.`);
        for (let frame = 0; frame < spec.frames; frame++) {
            const divisor = spec.includeEnd ? Math.max(1, spec.frames - 1) : spec.frames;
            const time = animation.length * frame / divisor;
            const frameName = `ademar_${spec.state}_${frame}`;
            convert(frameName, model, {
                display: ademarDisplay,
                transformPoint: animatedElementTransform(model, animation, time, excluded)
            });
            overrides.push({
                predicate: { "espiral_arsenal:ademar_animation": spec.code + frame * 0.01 },
                model: `espiral_arsenal:item/${frameName}`
            });
        }
    }
    const animatedWrapper = { ...baseWrapper, display: ademarDisplay, overrides };
    fs.writeFileSync(path.join(modelsDir, "ademar.json"), `${JSON.stringify(animatedWrapper, null, 2)}\n`);
}

const selectedNames = new Set(process.argv.slice(2));
const files = fs.readdirSync(sourceDir)
    .filter(file => file.endsWith(".json") || file.endsWith(".bbmodel"))
    .filter(file => selectedNames.size === 0
        || selectedNames.has(file.replace(/\.(?:json|bbmodel)$/, "")))
    .sort();
for (const file of files) {
    const model = JSON.parse(fs.readFileSync(path.join(sourceDir, file), "utf8"));
    const name = file.replace(/\.(?:json|bbmodel)$/, "");
    if (name === "medidor_de_membrana") {
        const withTexture = texture => ({
            ...model,
            textures: { "0": texture, particle: texture }
        });
        const wrapper = convert(name, withTexture("medidornivel0"));
        const overrides = [];
        for (let stage = 0; stage <= 5; stage++) {
            const variant = `${name}_nivel${stage}`;
            convert(variant, withTexture(`medidornivel${stage}`));
            if (stage > 0) overrides.push({
                predicate: { custom_model_data: stage },
                model: `espiral_arsenal:item/${variant}`
            });
        }
        fs.writeFileSync(path.join(modelsDir, `${name}.json`),
            `${JSON.stringify({ ...wrapper, overrides }, null, 2)}\n`);
        continue;
    }
    const wrapper = convert(name, model);
    if (name === "ademar" && model.animations) convertAnimatedAdemar(model, wrapper);
}

console.log(`Convertidos ${files.length} modelos Blockbench para OBJ compatível com Minecraft 1.20.1.`);
