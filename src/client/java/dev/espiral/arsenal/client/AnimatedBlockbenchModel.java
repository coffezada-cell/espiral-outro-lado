package dev.espiral.arsenal.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

abstract class AnimatedBlockbenchModel<T extends LivingEntity> extends EntityModel<T> {
    protected final ModelPart root;
    private final Source source;
    private final Map<String, ModelPart> animatedParts = new HashMap<>();
    private final Map<String, ModelPart> namedParts = new HashMap<>();

    protected AnimatedBlockbenchModel(ModelPart root, Source source) {
        this.root = root;
        this.source = source;
        for (JsonElement node : source.data().getAsJsonArray("outliner")) {
            findParts(root, node.getAsJsonObject());
        }
    }

    protected static Source load(String name) {
        String path = "/assets/espiral_arsenal/models/entity/" + name + ".bbmodel";
        try (var stream = AnimatedBlockbenchModel.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Modelo não encontrado: " + path);
            JsonObject data = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            Map<String, JsonObject> groups = index(data.getAsJsonArray("groups"));
            Map<String, JsonObject> elements = index(data.getAsJsonArray("elements"));
            Map<String, Animation> animations = new HashMap<>();
            JsonArray animationData = data.getAsJsonArray("animations");
            if (animationData == null) animationData = new JsonArray();
            for (JsonElement item : animationData) {
                JsonObject animation = item.getAsJsonObject();
                Map<String, Map<String, List<Keyframe>>> channels = new HashMap<>();
                for (var animator : animation.getAsJsonObject("animators").entrySet()) {
                    if (!groups.containsKey(animator.getKey())) continue;
                    Map<String, List<Keyframe>> byChannel = new HashMap<>();
                    JsonArray frames = animator.getValue().getAsJsonObject().getAsJsonArray("keyframes");
                    if (frames == null) continue;
                    for (JsonElement raw : frames) {
                        JsonObject frame = raw.getAsJsonObject();
                        JsonObject values = frame.getAsJsonArray("data_points").get(0).getAsJsonObject();
                        byChannel.computeIfAbsent(frame.get("channel").getAsString(), key -> new ArrayList<>())
                                .add(new Keyframe(frame.get("time").getAsFloat(), values.get("x").getAsFloat(),
                                        values.get("y").getAsFloat(), values.get("z").getAsFloat()));
                    }
                    byChannel.values().forEach(list -> list.sort(Comparator.comparing(Keyframe::time)));
                    channels.put(animator.getKey(), byChannel);
                }
                animations.put(animation.get("name").getAsString(), new Animation(
                        animation.get("length").getAsFloat(),
                        animation.has("loop") && "loop".equals(animation.get("loop").getAsString()),
                        channels));
            }
            return new Source(data, groups, elements, animations);
        } catch (Exception exception) {
            throw new IllegalStateException("Falha ao ler modelo " + path, exception);
        }
    }

    protected static LayerDefinition layer(Source source) {
        return layer(source, false);
    }

    protected static LayerDefinition layer(Source source, boolean honorUvMirroring) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        int[] cubeIndex = {0};
        for (JsonElement node : source.data().getAsJsonArray("outliner")) {
            addGroup(source, root, node.getAsJsonObject(), new float[]{0.0F, 24.0F, 0.0F}, cubeIndex,
                    honorUvMirroring);
        }
        JsonObject resolution = source.data().getAsJsonObject("resolution");
        return LayerDefinition.create(mesh, resolution.get("width").getAsInt(),
                resolution.get("height").getAsInt());
    }

    private static void addGroup(Source source, PartDefinition parent, JsonObject node,
                                 float[] parentOrigin, int[] cubeIndex, boolean honorUvMirroring) {
        JsonObject group = source.groups().get(node.get("uuid").getAsString());
        float[] origin = vector(group.getAsJsonArray("origin"));
        float[] rotation = group.has("rotation") ? vector(group.getAsJsonArray("rotation")) : new float[3];
        PartDefinition part = parent.addOrReplaceChild(group.get("name").getAsString(),
                CubeListBuilder.create(), PartPose.offsetAndRotation(
                        origin[0] - parentOrigin[0], parentOrigin[1] - origin[1], origin[2] - parentOrigin[2],
                        radians(-rotation[0]), radians(rotation[1]), radians(-rotation[2])));
        for (JsonElement child : node.getAsJsonArray("children")) {
            if (child.isJsonObject()) {
                addGroup(source, part, child.getAsJsonObject(), origin, cubeIndex, honorUvMirroring);
                continue;
            }
            JsonObject cube = source.elements().get(child.getAsString());
            if (cube == null || cube.has("export") && !cube.get("export").getAsBoolean()) continue;
            float[] from = vector(cube.getAsJsonArray("from"));
            float[] to = vector(cube.getAsJsonArray("to"));
            float[] pivot = cube.has("origin") ? vector(cube.getAsJsonArray("origin")) : origin;
            float[] cubeRotation = cube.has("rotation") ? vector(cube.getAsJsonArray("rotation")) : new float[3];
            int u = 0;
            int v = 0;
            if (cube.has("uv_offset") && cube.get("uv_offset").isJsonArray()) {
                JsonArray uv = cube.getAsJsonArray("uv_offset");
                u = uv.get(0).getAsInt();
                v = uv.get(1).getAsInt();
            }
            part.addOrReplaceChild("cube_" + cubeIndex[0]++, CubeListBuilder.create().texOffs(u, v)
                            .mirror(honorUvMirroring && cube.has("mirror_uv")
                                    && cube.get("mirror_uv").getAsBoolean())
                            .addBox(from[0] - pivot[0], pivot[1] - to[1], from[2] - pivot[2],
                                    to[0] - from[0], to[1] - from[1], to[2] - from[2]),
                    PartPose.offsetAndRotation(pivot[0] - origin[0], origin[1] - pivot[1],
                            pivot[2] - origin[2], radians(-cubeRotation[0]),
                            radians(cubeRotation[1]), radians(-cubeRotation[2])));
        }
    }

    private void findParts(ModelPart parent, JsonObject node) {
        String uuid = node.get("uuid").getAsString();
        JsonObject group = source.groups().get(uuid);
        String name = group.get("name").getAsString();
        ModelPart part = parent.getChild(name);
        animatedParts.put(uuid, part);
        namedParts.put(name, part);
        for (JsonElement child : node.getAsJsonArray("children")) {
            if (child.isJsonObject()) findParts(part, child.getAsJsonObject());
        }
    }

    protected ModelPart part(String name) { return namedParts.get(name); }

    protected void reset() {
        animatedParts.values().forEach(ModelPart::resetPose);
    }

    protected void animate(String name, float time, float weight, boolean legsOnly) {
        if (weight <= 0.0F) return;
        Animation animation = source.animations().get(name);
        if (animation == null) return;
        if (animation.loop()) time = (time % animation.length() + animation.length()) % animation.length();
        else time = Mth.clamp(time, 0.0F, animation.length());
        for (var animator : animation.channels().entrySet()) {
            ModelPart part = animatedParts.get(animator.getKey());
            if (part == null) continue;
            String partName = source.groups().get(animator.getKey()).get("name").getAsString();
            if (legsOnly && !partName.startsWith("perna")) continue;
            List<Keyframe> positions = animator.getValue().get("position");
            if (positions != null) {
                float[] sampled = sample(positions, time);
                part.x += sampled[0] * weight;
                part.y -= sampled[1] * weight;
                part.z += sampled[2] * weight;
            }
            List<Keyframe> rotations = animator.getValue().get("rotation");
            if (rotations != null) {
                float[] sampled = sample(rotations, time);
                part.xRot -= radians(sampled[0]) * weight;
                part.yRot += radians(sampled[1]) * weight;
                part.zRot -= radians(sampled[2]) * weight;
            }
            List<Keyframe> scales = animator.getValue().get("scale");
            if (scales != null) {
                float[] sampled = sample(scales, time);
                part.xScale += (sampled[0] - 1.0F) * weight;
                part.yScale += (sampled[1] - 1.0F) * weight;
                part.zScale += (sampled[2] - 1.0F) * weight;
            }
        }
    }

    @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay,
                                         float red, float green, float blue, float alpha) {
        root.render(pose, vertices, light, overlay, red, green, blue, alpha);
    }

    private static Map<String, JsonObject> index(JsonArray array) {
        Map<String, JsonObject> result = new HashMap<>();
        for (JsonElement item : array) {
            JsonObject object = item.getAsJsonObject();
            result.put(object.get("uuid").getAsString(), object);
        }
        return result;
    }

    private static float[] sample(List<Keyframe> frames, float time) {
        Keyframe before = frames.get(0);
        Keyframe after = frames.get(frames.size() - 1);
        for (Keyframe frame : frames) {
            if (frame.time() <= time) before = frame;
            if (frame.time() >= time) {
                after = frame;
                break;
            }
        }
        float span = after.time() - before.time();
        float t = span <= 0.0F ? 0.0F : Mth.clamp((time - before.time()) / span, 0.0F, 1.0F);
        return new float[]{Mth.lerp(t, before.x(), after.x()), Mth.lerp(t, before.y(), after.y()),
                Mth.lerp(t, before.z(), after.z())};
    }

    private static float[] vector(JsonArray values) {
        return new float[]{values.get(0).getAsFloat(), values.get(1).getAsFloat(), values.get(2).getAsFloat()};
    }

    private static float radians(float degrees) { return degrees * Mth.DEG_TO_RAD; }
    protected record Source(JsonObject data, Map<String, JsonObject> groups,
                            Map<String, JsonObject> elements, Map<String, Animation> animations) {}
    private record Keyframe(float time, float x, float y, float z) {}
    protected record Animation(float length, boolean loop,
                               Map<String, Map<String, List<Keyframe>>> channels) {}
}
