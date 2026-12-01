package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.AberradoEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class AberradoRenderer extends MobRenderer<AberradoEntity, AberradoModel> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(EspiralArsenal.id("aberrado"), "main");
    private static final ResourceLocation TEXTURE =
            EspiralArsenal.id("textures/entity/aberrado.png");

    public AberradoRenderer(EntityRendererProvider.Context context) {
        super(context, new AberradoModel(context.bakeLayer(LAYER)), 0.5F);
    }

    @Override public ResourceLocation getTextureLocation(AberradoEntity entity) {
        return TEXTURE;
    }
}
