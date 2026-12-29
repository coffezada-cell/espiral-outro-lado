package dev.espiral.arsenal.client;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.espiral.arsenal.EspiralArsenal;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Precomputed textured faces follow the current avatar bones, including crouching and aiming. */
public final class AaronOutfitRenderer implements ArmorRenderer {
    private record File(List<Quad> quads) {}
    private record Quad(String bone, String texture, float[][] positions, float[][] uvs) {}
    private record Face(float[][] positions, float[][] uvs, Vector3f normal) {}
    private record Part(String bone, RenderType renderType, List<Face> faces) {}
    private final List<Part> parts;
    public AaronOutfitRenderer() { this("traje_aaron"); }
    public AaronOutfitRenderer(String id) { parts = load(id); }
    private static List<Part> load(String id) {
        try (var stream=AaronOutfitRenderer.class.getResourceAsStream("/assets/espiral_arsenal/models/entity/" + id + ".attached.json")) {
            if(stream==null)throw new IllegalStateException("Missing Aaron outfit mesh");
            File data=new Gson().fromJson(new InputStreamReader(stream,StandardCharsets.UTF_8),File.class);
            var faces=new LinkedHashMap<String,List<Face>>();
            var specs=new LinkedHashMap<String,Quad>();
            for(var quad:data.quads) {
                Vector3f normal=new Vector3f(quad.positions[1]).sub(new Vector3f(quad.positions[0]))
                        .cross(new Vector3f(quad.positions[2]).sub(new Vector3f(quad.positions[0])));
                if(normal.lengthSquared()<.0000001F)continue;
                String key=quad.bone+"|"+quad.texture;
                specs.putIfAbsent(key,quad);
                faces.computeIfAbsent(key,ignored->new ArrayList<>()).add(new Face(quad.positions,quad.uvs,normal.normalize()));
            }
            List<Part> result=new ArrayList<>();
            faces.forEach((key,list)->{
                var q=specs.get(key);
                result.add(new Part(q.bone,RenderType.entityCutoutNoCull(EspiralArsenal.id(q.texture)),List.copyOf(list)));
            });
            return List.copyOf(result);
        } catch(Exception error) { throw new IllegalStateException("Could not load Aaron outfit",error); }
    }
    @Override public void render(PoseStack pose, MultiBufferSource buffers, ItemStack stack, LivingEntity entity,
                                 EquipmentSlot slot, int light, HumanoidModel<LivingEntity> model) {
        if (!(stack.getItem() instanceof net.minecraft.world.item.ArmorItem armor) || armor.getEquipmentSlot() != slot) return;
        renderModel(pose, buffers, light, model, clothingColor(stack));
    }

    static int clothingColor(ItemStack stack) {
        return stack.getItem() instanceof net.minecraft.world.item.DyeableLeatherItem dye && dye.hasCustomColor(stack)
                ? dye.getColor(stack) : 0xffffff;
    }

    public void renderModel(PoseStack pose, MultiBufferSource buffers, int light, HumanoidModel<?> model) {
        renderModel(pose, buffers, light, model, 0xffffff);
    }

    private void renderModel(PoseStack pose, MultiBufferSource buffers, int light, HumanoidModel<?> model, int rgb) {
        for(var mesh:parts) {
            var part=switch(mesh.bone) {case "head"->model.head;case "left_leg","left_shoe"->model.leftLeg;case "right_leg","right_shoe"->model.rightLeg;case "left_arm"->model.leftArm;case "right_arm"->model.rightArm;default->model.body;};
            pose.pushPose();part.translateAndRotate(pose);
            var vertices=buffers.getBuffer(mesh.renderType);
            for(var face:mesh.faces) for(int n=0;n<4;n++) {
                var p=face.positions[n];var uv=face.uvs[n];var normal=face.normal;
                vertices.vertex(pose.last().pose(),p[0],p[1],p[2]).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255)
                        .uv(uv[0],uv[1]).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                        .normal(pose.last().normal(),normal.x,normal.y,normal.z).endVertex();
            }
            pose.popPose();
        }
    }
}
