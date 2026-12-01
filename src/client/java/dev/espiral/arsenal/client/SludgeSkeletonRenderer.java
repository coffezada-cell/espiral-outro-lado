package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.SludgeSkeletonEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class SludgeSkeletonRenderer extends MobRenderer<SludgeSkeletonEntity, SludgeSkeletonModel> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(EspiralArsenal.id("esqueleto_de_lodo"), "main");
    private static final ResourceLocation SKELETON =
            EspiralArsenal.id("textures/entity/esqueleto_de_lodo/esqueleto_de_lodo.png");
    private static final ResourceLocation ROOTED =
            EspiralArsenal.id("textures/entity/esqueleto_de_lodo/enraizado.png");

    public SludgeSkeletonRenderer(EntityRendererProvider.Context context) {
        super(context, new SludgeSkeletonModel(context.bakeLayer(LAYER)), 0.5F);
    }

    @Override public ResourceLocation getTextureLocation(SludgeSkeletonEntity entity) {
        return entity.isRooted() ? ROOTED : SKELETON;
    }
}
