package dev.espiral.arsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.DesovadaSpiderEntity;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SpiderRenderer;
import net.minecraft.client.renderer.entity.layers.SpiderEyesLayer;
import net.minecraft.resources.ResourceLocation;

public final class DesovadaSpiderRenderer extends SpiderRenderer<DesovadaSpiderEntity> {
    private static final ResourceLocation TEXTURE =
            EspiralArsenal.id("textures/entity/aranha_desovada.png");

    public DesovadaSpiderRenderer(EntityRendererProvider.Context context) {
        super(context, ModelLayers.CAVE_SPIDER);
        layers.removeIf(layer -> layer instanceof SpiderEyesLayer);
        shadowRadius *= 0.7F;
    }

    @Override protected void scale(DesovadaSpiderEntity entity, PoseStack stack, float partialTick) {
        stack.scale(0.7F, 0.7F, 0.7F);
    }

    @Override public ResourceLocation getTextureLocation(DesovadaSpiderEntity entity) {
        return TEXTURE;
    }
}
