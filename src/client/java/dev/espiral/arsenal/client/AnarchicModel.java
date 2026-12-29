package dev.espiral.arsenal.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.espiral.arsenal.entity.AnarchicEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class AnarchicModel extends EntityModel<AnarchicEntity> {
    private static final JsonObject SOURCE = loadSource();
    private static final Map<String, JsonObject> GROUPS = index(SOURCE.getAsJsonArray("groups"));
    private static final Map<String, JsonObject> ELEMENTS = index(SOURCE.getAsJsonArray("elements"));
    private static final Map<String, Animation> ANIMATIONS = loadAnimations();
    private final ModelPart root;
    private final Map<String, ModelPart> animatedParts = new HashMap<>();
    private final Map<AnarchicEntity, MotionState> motionStates = new WeakHashMap<>();

    public AnarchicModel(ModelPart root) {
        this.root = root;
        for (JsonElement element : SOURCE.getAsJsonArray("outliner")) {
            findParts(root, element.getAsJsonObject());
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        int[] cubeIndex = {0};
        for (JsonElement element : SOURCE.getAsJsonArray("outliner")) {
            addGroup(root, element.getAsJsonObject(), new float[]{0.0F, 24.0F, 0.0F}, cubeIndex);
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void addGroup(PartDefinition parent, JsonObject node, float[] parentOrigin, int[] cubeIndex) {
        JsonObject group = GROUPS.get(node.get("uuid").getAsString());
        float[] origin = vector(group.getAsJsonArray("origin"));
        float[] rotation = group.has("rotation") ? vector(group.getAsJsonArray("rotation")) : new float[3];
        PartDefinition part = parent.addOrReplaceChild(group.get("name").getAsString(),
                CubeListBuilder.create(), PartPose.offsetAndRotation(
                        origin[0] - parentOrigin[0], parentOrigin[1] - origin[1], origin[2] - parentOrigin[2],
                        radians(-rotation[0]), radians(rotation[1]), radians(-rotation[2])));
        for (JsonElement child : node.getAsJsonArray("children")) {
            if (child.isJsonObject()) {
                addGroup(part, child.getAsJsonObject(), origin, cubeIndex);
                continue;
            }
            JsonObject cube = ELEMENTS.get(child.getAsString());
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
            CubeListBuilder builder = CubeListBuilder.create().texOffs(u, v)
                    .addBox(from[0] - pivot[0], pivot[1] - to[1], from[2] - pivot[2],
                            to[0] - from[0], to[1] - from[1], to[2] - from[2]);
            part.addOrReplaceChild("cube_" + cubeIndex[0]++, builder, PartPose.offsetAndRotation(
                    pivot[0] - origin[0], origin[1] - pivot[1], pivot[2] - origin[2],
                    radians(-cubeRotation[0]), radians(cubeRotation[1]), radians(-cubeRotation[2])));
        }
    }

    private void findParts(ModelPart parent, JsonObject node) {
        String uuid = node.get("uuid").getAsString();
        JsonObject group = GROUPS.get(uuid);
        ModelPart part = parent.getChild(group.get("name").getAsString());
        animatedParts.put(uuid, part);
        for (JsonElement child : node.getAsJsonArray("children")) {
            if (child.isJsonObject()) findParts(part, child.getAsJsonObject());
        }
    }

    @Override
    public void setupAnim(AnarchicEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        animatedParts.values().forEach(ModelPart::resetPose);
        double dx = entity.getX() - entity.xOld;
        double dz = entity.getZ() - entity.zOld;
        boolean movingNow = limbSwingAmount > 0.015F || dx * dx + dz * dz > 0.0001D
                || entity.getDeltaMovement().horizontalDistanceSqr() > 0.0001D;
        MotionState motion = motionStates.computeIfAbsent(entity,
                ignored -> new MotionState(movingNow ? 1.0F : 0.0F, ageInTicks));
        if (movingNow) motion.lastMovingAge = ageInTicks;
        boolean moving = ageInTicks - motion.lastMovingAge <= 3.0F;
        float elapsed = Mth.clamp(ageInTicks - motion.lastAge, 0.0F, 1.0F);
        motion.lastAge = ageInTicks;
        motion.blend = Mth.clamp(motion.blend + (moving ? elapsed : -elapsed) / 4.0F, 0.0F, 1.0F);
        String movementName = entity.isRunning() ? "correndo" : "andando";
        float movementTime = ageInTicks / 20.0F;
        if (entity.actionAnimationTicks() > 0) {
            String action = switch (entity.actionVariant()) {
                case 1 -> "atacando2";
                case 2 -> "Deflagração";
                case 3 -> "Onda de choque";
                default -> "atacando";
            };
            float partialTick = Mth.clamp(ageInTicks - entity.tickCount, 0.0F, 1.0F);
            float duration = entity.actionAnimationDuration();
            float time = (duration - entity.actionAnimationTicks() + partialTick) * (1.25F / duration);
            applyAnimation(action, time, false, 1.0F);
            if (motion.blend > 0.0F && entity.actionVariant() < 2) {
                animatedParts.entrySet().stream().filter(entry -> isLeg(entry.getKey()))
                        .forEach(entry -> entry.getValue().resetPose());
                applyAnimation(movementName, movementTime, true, motion.blend);
            }
        } else {
            applyAnimation("parado]", ageInTicks / 20.0F, false, 1.0F - motion.blend);
            applyAnimation(movementName, movementTime, false, motion.blend);
        }
        ModelPart head = root.getChild("cabeça");
        head.yRot += netHeadYaw * Mth.DEG_TO_RAD;
        head.xRot += headPitch * Mth.DEG_TO_RAD;
    }

    private void applyAnimation(String name, float time, boolean legsOnly, float weight) {
        if (weight <= 0.0F) return;
        Animation animation = ANIMATIONS.get(name);
        if (animation == null) return;
        if (animation.loop()) time = (time % animation.length() + animation.length()) % animation.length();
        else time = Mth.clamp(time, 0.0F, animation.length());
        for (var animator : animation.channels().entrySet()) {
            if (legsOnly && !isLeg(animator.getKey())) continue;
            ModelPart part = animatedParts.get(animator.getKey());
            if (part == null) continue;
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
        }
    }

    private static boolean isLeg(String uuid) {
        JsonObject group = GROUPS.get(uuid);
        return group != null && ("pernaE".equals(group.get("name").getAsString())
                || "pernaD".equals(group.get("name").getAsString()));
    }

    @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay,
                                         float red, float green, float blue, float alpha) {
        root.render(pose, vertices, light, overlay, red, green, blue, alpha);
    }

    private static JsonObject loadSource() {
        String path = "/assets/espiral_arsenal/models/entity/anarquico.bbmodel";
        try (var stream = AnarchicModel.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Modelo não encontrado: " + path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception exception) {
            throw new IllegalStateException("Falha ao ler o modelo do Anárquico", exception);
        }
    }

    private static Map<String, JsonObject> index(JsonArray array) {
        Map<String, JsonObject> result = new HashMap<>();
        for (JsonElement item : array) {
            JsonObject object = item.getAsJsonObject();
            result.put(object.get("uuid").getAsString(), object);
        }
        return result;
    }

    private static Map<String, Animation> loadAnimations() {
        Map<String, Animation> result = new HashMap<>();
        for (JsonElement item : SOURCE.getAsJsonArray("animations")) {
            JsonObject animation = item.getAsJsonObject();
            Map<String, Map<String, List<Keyframe>>> channels = new HashMap<>();
            for (var animator : animation.getAsJsonObject("animators").entrySet()) {
                Map<String, List<Keyframe>> byChannel = new HashMap<>();
                JsonArray keyframes = animator.getValue().getAsJsonObject().getAsJsonArray("keyframes");
                if (keyframes == null) continue;
                for (JsonElement raw : keyframes) {
                    JsonObject frame = raw.getAsJsonObject();
                    JsonObject values = frame.getAsJsonArray("data_points").get(0).getAsJsonObject();
                    byChannel.computeIfAbsent(frame.get("channel").getAsString(), ignored -> new ArrayList<>())
                            .add(new Keyframe(frame.get("time").getAsFloat(), values.get("x").getAsFloat(),
                                    values.get("y").getAsFloat(), values.get("z").getAsFloat()));
                }
                byChannel.values().forEach(frames -> frames.sort(Comparator.comparing(Keyframe::time)));
                channels.put(animator.getKey(), byChannel);
            }
            result.put(animation.get("name").getAsString(), new Animation(
                    animation.get("length").getAsFloat(),
                    animation.has("loop") && "loop".equals(animation.get("loop").getAsString()), channels));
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
    private record Keyframe(float time, float x, float y, float z) {}
    private record Animation(float length, boolean loop,
                             Map<String, Map<String, List<Keyframe>>> channels) {}
    private static final class MotionState {
        private float blend;
        private float lastAge;
        private float lastMovingAge;

        private MotionState(float blend, float lastAge) {
            this.blend = blend;
            this.lastAge = lastAge;
            this.lastMovingAge = lastAge;
        }
    }
}
