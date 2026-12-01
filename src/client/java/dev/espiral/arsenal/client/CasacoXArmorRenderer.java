package dev.espiral.arsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.item.CasacoXItem;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public final class CasacoXArmorRenderer implements ArmorRenderer {
    private static final ResourceLocation COAT_TEXTURE = EspiralArsenal.id("textures/models/armor/casaco_x.png");
    private static final ResourceLocation HOOD_TEXTURE = EspiralArsenal.id("textures/entity/casaco_x_capuz.png");
    private static final int HOOD_FRAMES = 5;
    private static final int HOOD_FRAME_TICKS = 2;

    private HumanoidModel<LivingEntity> coatModel;
    private ModelPart hood;

    @Override
    public void render(PoseStack matrices, MultiBufferSource vertexConsumers, ItemStack stack,
                       LivingEntity entity, EquipmentSlot slot, int light,
                       HumanoidModel<LivingEntity> contextModel) {
        if (slot != EquipmentSlot.CHEST) return;
        if (coatModel == null) {
            coatModel = new HumanoidModel<>(Minecraft.getInstance().getEntityModels()
                    .bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
        }
        contextModel.copyPropertiesTo(coatModel);
        coatModel.setAllVisible(false);
        coatModel.body.visible = true;
        coatModel.leftArm.visible = true;
        coatModel.rightArm.visible = true;
        ArmorRenderer.renderPart(matrices, vertexConsumers, light, stack, coatModel, COAT_TEXTURE);

        if (!CasacoXItem.isActive(stack)) return;
        if (hood == null) hood = createHood();
        hood.copyFrom(contextModel.head);
        int frame = (entity.tickCount / HOOD_FRAME_TICKS) % HOOD_FRAMES;
        VertexConsumer buffer = vertexConsumers.getBuffer(RenderType.entityTranslucent(HOOD_TEXTURE));
        hood.render(matrices, new HoodFrameConsumer(buffer, frame), light, OverlayTexture.NO_OVERLAY);
    }

    private static ModelPart createHood() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("hood", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F,
                        new CubeDeformation(0.35F)), PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 32).bakeRoot().getChild("hood");
    }

    private static final class HoodFrameConsumer implements VertexConsumer {
        private final VertexConsumer delegate;
        private final int frame;

        private HoodFrameConsumer(VertexConsumer delegate, int frame) {
            this.delegate = delegate;
            this.frame = frame;
        }

        @Override public VertexConsumer vertex(double x, double y, double z) {
            delegate.vertex(x, y, z);
            return this;
        }
        @Override public VertexConsumer color(int red, int green, int blue, int alpha) {
            delegate.color(red, green, blue, alpha);
            return this;
        }
        @Override public VertexConsumer uv(float u, float v) {
            delegate.uv(u, (v + frame) / HOOD_FRAMES);
            return this;
        }
        @Override public VertexConsumer overlayCoords(int u, int v) {
            delegate.overlayCoords(u, v);
            return this;
        }
        @Override public VertexConsumer uv2(int u, int v) {
            delegate.uv2(u, v);
            return this;
        }
        @Override public VertexConsumer normal(float x, float y, float z) {
            delegate.normal(x, y, z);
            return this;
        }
        @Override public void endVertex() { delegate.endVertex(); }
        @Override public void defaultColor(int red, int green, int blue, int alpha) {
            delegate.defaultColor(red, green, blue, alpha);
        }
        @Override public void unsetDefaultColor() { delegate.unsetDefaultColor(); }
    }
}
