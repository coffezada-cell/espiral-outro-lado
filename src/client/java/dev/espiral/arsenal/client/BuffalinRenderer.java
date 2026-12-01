package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.BuffalinEntity;
import dev.espiral.arsenal.registry.ModEntities;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class BuffalinRenderer extends MobRenderer<BuffalinEntity, BuffalinModel> {
    public static final ModelLayerLocation BUFFALIN_LAYER =
            new ModelLayerLocation(EspiralArsenal.id("buffalin"), "main");
    public static final ModelLayerLocation EWELIN_LAYER =
            new ModelLayerLocation(EspiralArsenal.id("ewelin"), "main");
    private static final ResourceLocation BUFFALIN_TEXTURE =
            EspiralArsenal.id("textures/entity/buffalin.png");
    private static final ResourceLocation EWELIN_TEXTURE =
            EspiralArsenal.id("textures/entity/ewelin.png");

    public BuffalinRenderer(EntityRendererProvider.Context context, boolean ewelin) {
        super(context, new BuffalinModel(context.bakeLayer(ewelin ? EWELIN_LAYER : BUFFALIN_LAYER),
                ewelin), 0.7F);
    }

    @Override public ResourceLocation getTextureLocation(BuffalinEntity entity) {
        return entity.getType() == ModEntities.EWELIN ? EWELIN_TEXTURE : BUFFALIN_TEXTURE;
    }
}
