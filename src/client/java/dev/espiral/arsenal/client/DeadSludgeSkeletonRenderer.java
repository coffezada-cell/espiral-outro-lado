package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.DeadSludgeSkeletonEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class DeadSludgeSkeletonRenderer extends
        MobRenderer<DeadSludgeSkeletonEntity, DeadSludgeSkeletonModel> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(EspiralArsenal.id("esqueleto_de_lodo_morto"), "main");
    private static final ResourceLocation SKELETON =
            EspiralArsenal.id("textures/entity/esqueleto_de_lodo/esqueleto_de_lodo_morto.png");
    private static final ResourceLocation ROOTED =
            EspiralArsenal.id("textures/entity/esqueleto_de_lodo/enraizado_morto.png");

    public DeadSludgeSkeletonRenderer(EntityRendererProvider.Context context) {
        super(context, new DeadSludgeSkeletonModel(context.bakeLayer(LAYER)), 0.2F);
    }

    @Override public ResourceLocation getTextureLocation(DeadSludgeSkeletonEntity entity) {
        return entity.isRooted() ? ROOTED : SKELETON;
    }
}
