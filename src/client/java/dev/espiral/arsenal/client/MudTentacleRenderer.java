package dev.espiral.arsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.MudTentacleEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public final class MudTentacleRenderer extends EntityRenderer<MudTentacleEntity> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(EspiralArsenal.id("tentaculo_de_lodo"), "main");
    private static final ResourceLocation TEXTURE =
            EspiralArsenal.id("textures/entity/tentaculo_de_lodo.png");
    private final MudTentacleModel model;

    public MudTentacleRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new MudTentacleModel(context.bakeLayer(LAYER));
    }

    @Override public void render(MudTentacleEntity entity, float yaw, float partialTick,
                                 PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0.0D, 1.5D, 0.0D);
        pose.scale(1.0F, -1.0F, -1.0F);
        model.setupAnim(entity, 0.0F, 0.0F, entity.tickCount + partialTick, 0.0F, 0.0F);
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(MudTentacleEntity entity) {
        return TEXTURE;
    }
}
