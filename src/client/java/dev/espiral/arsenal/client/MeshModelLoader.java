package dev.espiral.arsenal.client;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import dev.espiral.arsenal.EspiralArsenal;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

public final class MeshModelLoader {
    private static final Gson GSON = new Gson();
    private static final Map<Direction, List<BakedQuad>> EMPTY_CULLED_FACES = emptyCulledFaces();

    private MeshModelLoader() {}

    public static void register() {
        PreparableModelLoadingPlugin.register(
                (resources, executor) -> CompletableFuture.supplyAsync(
                        () -> loadMeshes(resources), executor),
                (meshes, context) -> context.modifyModelAfterBake().register((original, bakeContext) -> {
                    if (original == null) return null;
                    MeshData mesh = findMesh(meshes, bakeContext.id());
                    if (mesh == null) return original;
                    return bakeMesh(mesh, original, bakeContext.textureGetter(), bakeContext.settings(),
                            bakeContext.id());
                }));
    }

    private static Map<ResourceLocation, MeshData> loadMeshes(ResourceManager resources) {
        Map<ResourceLocation, MeshData> result = new HashMap<>();
        resources.listResources("models", id -> id.getNamespace().equals(EspiralArsenal.MOD_ID)
                        && id.getPath().endsWith(".mesh.json"))
                .forEach((id, resource) -> {
                    try (Reader reader = resource.openAsReader()) {
                        MeshFile file = GSON.fromJson(reader, MeshFile.class);
                        ResourceLocation modelId = file == null ? null : ResourceLocation.tryParse(file.model);
                        if (modelId == null || file.quads == null) {
                            throw new JsonParseException("malha sem model/quads");
                        }
                        result.put(modelId, new MeshData(List.copyOf(file.quads)));
                    } catch (IOException | JsonParseException exception) {
                        EspiralArsenal.LOGGER.error("Não foi possível carregar a malha {}", id, exception);
                    }
                });
        EspiralArsenal.LOGGER.info("Carregadas {} malhas 3D compatíveis com Sodium.", result.size());
        return Map.copyOf(result);
    }

    private static MeshData findMesh(Map<ResourceLocation, MeshData> meshes, ResourceLocation bakedId) {
        if (bakedId.getPath().startsWith("item/corpo_")
                || bakedId instanceof ModelResourceLocation itemVariant
                && itemVariant.getVariant().equals("inventory") && bakedId.getPath().startsWith("corpo_")) return null;
        MeshData direct = meshes.get(bakedId);
        if (direct != null || !bakedId.getNamespace().equals(EspiralArsenal.MOD_ID)) return direct;
        if (bakedId.getPath().equals("aguiar_com_corda")
                || bakedId.getPath().equals("item/aguiar_com_corda")) {
            return meshes.get(EspiralArsenal.id("item/aguiar"));
        }
        if (bakedId instanceof ModelResourceLocation variant) {
            if ("inventory".equals(variant.getVariant())) {
                MeshData item = meshes.get(EspiralArsenal.id("item/" + bakedId.getPath()));
                return item != null ? item : meshes.get(EspiralArsenal.id("block/" + bakedId.getPath()));
            }
            if (bakedId.getPath().equals("bancada_ritualistica_teste")
                    && List.of(variant.getVariant().split(",")).contains("circle=true")) {
                return meshes.get(EspiralArsenal.id("block/bancada_ritualistica_teste_circle"));
            }
            if (bakedId.getPath().equals("monitor")) {
                // Each blockstate references a baked mesh with its own tilt, screen and Y rotation.
                return null;
            }
            if (bakedId.getPath().startsWith("bau_")
                    && List.of(variant.getVariant().split(",")).contains("open=true")) {
                return meshes.get(EspiralArsenal.id("block/" + bakedId.getPath() + "_aberto"));
            }
            if (bakedId.getPath().startsWith("totem_")
                    && List.of(variant.getVariant().split(",")).contains("active=true")) {
                return meshes.get(EspiralArsenal.id("block/" + bakedId.getPath() + "_ativo"));
            }
            return meshes.get(EspiralArsenal.id("block/" + bakedId.getPath()));
        }
        if (bakedId.getPath().startsWith("item/")) {
            return meshes.get(EspiralArsenal.id("block/" + bakedId.getPath().substring("item/".length())));
        }
        return null;
    }

    private static BakedModel bakeMesh(MeshData mesh, BakedModel original,
                                       Function<Material, TextureAtlasSprite> textureGetter,
                                       ModelState state, ResourceLocation bakedId) {
        Integer facingRotation = facingRotation(bakedId);
        List<BakedQuad> quads = new ArrayList<>(mesh.quads.size());
        TextureAtlasSprite particle = original.getParticleIcon();
        for (MeshQuad source : mesh.quads) {
            if (source.positions == null || source.positions.length != 4
                    || source.uvs == null || source.uvs.length != 4) continue;
            ResourceLocation texture = ResourceLocation.tryParse(source.texture);
            if (texture == null) continue;
            TextureAtlasSprite sprite = textureGetter.apply(new Material(InventoryMenu.BLOCK_ATLAS, texture));
            if (quads.isEmpty()) particle = sprite;
            quads.add(bakeQuad(source, sprite, state, facingRotation));
        }
        return new StandardMeshModel(List.copyOf(quads), original.useAmbientOcclusion(),
                original.usesBlockLight(), particle, original.getTransforms(), original.getOverrides());
    }

    private static Integer facingRotation(ResourceLocation bakedId) {
        if (!(bakedId instanceof ModelResourceLocation variant)) return null;
        boolean reverseEastWest = bakedId.getNamespace().equals(EspiralArsenal.MOD_ID)
                && (bakedId.getPath().equals("bancada_modificadora")
                || bakedId.getPath().equals("bancada_modificadora_sb")
                || bakedId.getPath().equals("bancada_amaldicoadora")
                || bakedId.getPath().equals("bancada_ritualistica_teste")
                || bakedId.getPath().equals("cadeira_van")
                || bakedId.getPath().equals("banco_cafes_pizzaria")
                || bakedId.getPath().startsWith("corpo_")
                || bakedId.getPath().startsWith("catalisador_")
                || bakedId.getPath().equals("cranio_de_bufalo")
                || bakedId.getPath().equals("totem_sanatorio")
                || bakedId.getPath().equals("totem_carnical")
                || bakedId.getPath().equals("cranio_do_carnical"));
        List<String> properties = List.of(variant.getVariant().split(","));
        for (String property : properties) {
            if (!property.startsWith("facing=")) continue;
            Integer rotation = switch (property.substring("facing=".length())) {
                case "north" -> 0;
                case "east" -> reverseEastWest ? 270 : 90;
                case "south" -> 180;
                case "west" -> reverseEastWest ? 90 : 270;
                default -> null;
            };
            return rotation;
        }
        return null;
    }

    private static BakedQuad bakeQuad(MeshQuad source, TextureAtlasSprite sprite,
                                     ModelState state, Integer facingRotation) {
        Vector3f[] positions = new Vector3f[4];
        for (int vertex = 0; vertex < 4; vertex++) {
            float[] point = source.positions[vertex];
            Vector3f position = new Vector3f(point[0], point[1], point[2]);
            position.sub(0.5F, 0.5F, 0.5F);
            if (facingRotation == null) {
                state.getRotation().getMatrix().transformPosition(position);
            } else {
                position.rotateY((float) Math.toRadians(facingRotation));
            }
            position.add(0.5F, 0.5F, 0.5F);
            positions[vertex] = position;
        }

        Vector3f edgeA = new Vector3f(positions[1]).sub(positions[0]);
        Vector3f edgeB = new Vector3f(positions[2]).sub(positions[0]);
        Vector3f normal = edgeA.cross(edgeB);
        if (normal.lengthSquared() < 1.0E-8F) normal.set(0.0F, 1.0F, 0.0F);
        else normal.normalize();
        Direction direction = Direction.getNearest(normal.x, normal.y, normal.z);
        int packedNormal = packNormal(normal);

        int[] vertices = new int[4 * 8];
        for (int vertex = 0; vertex < 4; vertex++) {
            int offset = vertex * 8;
            Vector3f position = positions[vertex];
            float[] uv = source.uvs[vertex];
            vertices[offset] = Float.floatToRawIntBits(position.x);
            vertices[offset + 1] = Float.floatToRawIntBits(position.y);
            vertices[offset + 2] = Float.floatToRawIntBits(position.z);
            vertices[offset + 3] = 0xFFFFFFFF;
            vertices[offset + 4] = Float.floatToRawIntBits(sprite.getU(uv[0] * 16.0D));
            vertices[offset + 5] = Float.floatToRawIntBits(sprite.getV(uv[1] * 16.0D));
            vertices[offset + 6] = 0;
            vertices[offset + 7] = packedNormal;
        }
        return new BakedQuad(vertices, -1, direction, sprite, true);
    }

    private static int packNormal(Vector3f normal) {
        int x = ((byte) Math.round(Math.max(-1.0F, Math.min(1.0F, normal.x)) * 127.0F)) & 0xFF;
        int y = ((byte) Math.round(Math.max(-1.0F, Math.min(1.0F, normal.y)) * 127.0F)) & 0xFF;
        int z = ((byte) Math.round(Math.max(-1.0F, Math.min(1.0F, normal.z)) * 127.0F)) & 0xFF;
        return x | (y << 8) | (z << 16);
    }

    private static Map<Direction, List<BakedQuad>> emptyCulledFaces() {
        EnumMap<Direction, List<BakedQuad>> faces = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) faces.put(direction, List.of());
        return Map.copyOf(faces);
    }

    private static final class StandardMeshModel extends SimpleBakedModel {
        private StandardMeshModel(List<BakedQuad> quads, boolean ambientOcclusion,
                                  boolean blockLight, TextureAtlasSprite particle,
                                  ItemTransforms transforms, ItemOverrides overrides) {
            super(quads, EMPTY_CULLED_FACES, ambientOcclusion, true,
                    blockLight, particle, transforms, overrides);
        }
    }

    private record MeshData(List<MeshQuad> quads) {}

    private static final class MeshFile {
        String model;
        List<MeshQuad> quads;
    }

    private static final class MeshQuad {
        String texture;
        float[][] positions;
        float[][] uvs;
    }
}
