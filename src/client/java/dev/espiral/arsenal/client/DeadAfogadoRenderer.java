package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.DeadSludgeSkeletonEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class DeadAfogadoRenderer extends MobRenderer<DeadSludgeSkeletonEntity, DeadAfogadoModel> {
    public DeadAfogadoRenderer(EntityRendererProvider.Context context) {
        super(context, new DeadAfogadoModel(context.bakeLayer(AfogadoRenderer.CRAWLING)), 0.3F);
    }

    @Override public ResourceLocation getTextureLocation(DeadSludgeSkeletonEntity entity) {
        return AfogadoRenderer.texture(entity.afogadoTexture());
    }
}
