package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.LurdeteEAninhaEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class LurdeteEAninhaRenderer extends MobRenderer<LurdeteEAninhaEntity, LurdeteEAninhaModel> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(EspiralArsenal.id("lurdete_e_aninha"), "main");
    private static final ResourceLocation TEXTURE = EspiralArsenal.id("textures/entity/lurdete_e_aninha.png");

    public LurdeteEAninhaRenderer(EntityRendererProvider.Context context) {
        super(context, new LurdeteEAninhaModel(context.bakeLayer(LAYER)), 0.5F);
    }

    @Override public ResourceLocation getTextureLocation(LurdeteEAninhaEntity entity) { return TEXTURE; }
}
