package dev.espiral.arsenal.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.espiral.arsenal.entity.MudTentacleEntity;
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

/** Blockbench geometry and its original emergence, grip and descent keyframes. */
public final class MudTentacleModel extends EntityModel<MudTentacleEntity> {
    private static final Map<String, Animation> ANIMATIONS = loadAnimations();
    private final ModelPart root;
    private final Map<String, ModelPart> parts;

    public MudTentacleModel(ModelPart root) {
        this.root = root;
        ModelPart bone2 = root.getChild("bone2");
        ModelPart bone = bone2.getChild("bone");
        ModelPart bone4 = bone.getChild("bone4");
        ModelPart bone3 = bone4.getChild("bone3");
        parts = Map.of("bone2", bone2, "bone", bone, "bone4", bone4, "bone3", bone3);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition bone2 = mesh.getRoot().addOrReplaceChild("bone2",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -7.0F, -2.0F, 4.0F, 7.0F, 4.0F),
                PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition bone = bone2.addOrReplaceChild("bone",
                CubeListBuilder.create().texOffs(0, 11).addBox(-1.5F, -7.0F, -1.5F, 3.0F, 7.0F, 3.0F),
                PartPose.offset(0.0F, -7.0F, 0.0F));
        PartDefinition bone4 = bone.addOrReplaceChild("bone4",
                CubeListBuilder.create().texOffs(12, 11).addBox(-1.0F, -7.0F, -1.0F, 2.0F, 7.0F, 2.0F),
                PartPose.offset(0.0F, -7.0F, 0.0F));
        bone4.addOrReplaceChild("bone3",
                CubeListBuilder.create().texOffs(16, 0).addBox(-0.5F, -7.0F, -0.5F, 1.0F, 7.0F, 1.0F),
                PartPose.offset(0.0F, -7.0F, 0.0F));
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override public void setupAnim(MudTentacleEntity entity, float limbSwing, float limbSwingAmount,
                                    float ageInTicks, float netHeadYaw, float headPitch) {
        parts.values().forEach(ModelPart::resetPose);
        float partialTick = Mth.clamp(ageInTicks - entity.tickCount, 0.0F, 1.0F);
        float age = entity.animationAge(partialTick);
        float release = entity.releaseAge(partialTick);
        if (release >= 0.0F) apply("saindo", Math.min(release / 20.0F, 0.5F));
        else if (age < MudTentacleEntity.EMERGE_TICKS) apply("surgindo", age / 20.0F);
        else apply("segurando", ((age - MudTentacleEntity.EMERGE_TICKS) % 15.0F) / 20.0F);
    }

    private void apply(String name, float time) {
        Animation animation = ANIMATIONS.get(name);
        if (animation == null) return;
        for (var entry : animation.channels.entrySet()) {
            ModelPart part = parts.get(entry.getKey());
            if (part == null) continue;
            List<Keyframe> positions = entry.getValue().get("position");
            if (positions != null) {
                float[] value = sample(positions, time);
                part.x += value[0];
                part.y -= value[1];
                part.z += value[2];
            }
            List<Keyframe> rotations = entry.getValue().get("rotation");
            if (rotations != null) {
                float[] value = sample(rotations, time);
                part.xRot -= value[0] * Mth.DEG_TO_RAD;
                part.yRot += value[1] * Mth.DEG_TO_RAD;
                part.zRot -= value[2] * Mth.DEG_TO_RAD;
            }
        }
    }

    private static float[] sample(List<Keyframe> frames, float time) {
        Keyframe before = frames.get(0);
        Keyframe after = frames.get(frames.size() - 1);
        for (Keyframe frame : frames) {
            if (frame.time <= time) before = frame;
            if (frame.time >= time) { after = frame; break; }
        }
        float span = after.time - before.time;
        float fraction = span <= 0.0F ? 0.0F : Mth.clamp((time - before.time) / span, 0.0F, 1.0F);
        return new float[]{Mth.lerp(fraction, before.x, after.x),
                Mth.lerp(fraction, before.y, after.y), Mth.lerp(fraction, before.z, after.z)};
    }

    private static Map<String, Animation> loadAnimations() {
        String path = "/assets/espiral_arsenal/models/entity/tentaculo_de_lodo.bbmodel";
        try (var stream = MudTentacleModel.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Modelo não encontrado: " + path);
            JsonObject source = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            Map<String, Animation> result = new HashMap<>();
            for (JsonElement rawAnimation : source.getAsJsonArray("animations")) {
                JsonObject animation = rawAnimation.getAsJsonObject();
                Map<String, Map<String, List<Keyframe>>> channels = new HashMap<>();
                for (var animator : animation.getAsJsonObject("animators").entrySet()) {
                    JsonObject data = animator.getValue().getAsJsonObject();
                    String partName = data.get("name").getAsString();
                    Map<String, List<Keyframe>> byChannel = new HashMap<>();
                    for (JsonElement rawFrame : data.getAsJsonArray("keyframes")) {
                        JsonObject frame = rawFrame.getAsJsonObject();
                        JsonObject values = frame.getAsJsonArray("data_points").get(0).getAsJsonObject();
                        byChannel.computeIfAbsent(frame.get("channel").getAsString(), key -> new ArrayList<>())
                                .add(new Keyframe(frame.get("time").getAsFloat(),
                                        values.get("x").getAsFloat(), values.get("y").getAsFloat(),
                                        values.get("z").getAsFloat()));
                    }
                    byChannel.values().forEach(frames -> frames.sort(Comparator.comparing(Keyframe::time)));
                    channels.put(partName, byChannel);
                }
                result.put(animation.get("name").getAsString(), new Animation(channels));
            }
            return result;
        } catch (Exception exception) {
            throw new IllegalStateException("Falha ao ler as animações do tentáculo de lodo", exception);
        }
    }

    @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay,
                                         float red, float green, float blue, float alpha) {
        root.render(pose, vertices, light, overlay, red, green, blue, alpha);
    }

    private record Keyframe(float time, float x, float y, float z) {}
    private record Animation(Map<String, Map<String, List<Keyframe>>> channels) {}
}
