package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.CarnicalEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class CarnicalRenderer extends MobRenderer<CarnicalEntity, CarnicalModel> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(EspiralArsenal.id("carnical"), "main");
    private static final ResourceLocation TEXTURE = EspiralArsenal.id("textures/entity/carnical.png");

    public CarnicalRenderer(EntityRendererProvider.Context context) {
        super(context, new CarnicalModel(context.bakeLayer(LAYER)), 0.75F);
    }

    @Override public ResourceLocation getTextureLocation(CarnicalEntity entity) { return TEXTURE; }
}
