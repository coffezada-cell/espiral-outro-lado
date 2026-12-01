package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.ExistidoEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class ExistidoRenderer extends MobRenderer<ExistidoEntity, ExistidoModel> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(EspiralArsenal.id("existido"), "main");
    private static final ResourceLocation EXISTIDO =
            EspiralArsenal.id("textures/entity/existido/existido.png");
    private static final ResourceLocation LEMBRADO =
            EspiralArsenal.id("textures/entity/existido/lembrado.png");

    public ExistidoRenderer(EntityRendererProvider.Context context) {
        super(context, new ExistidoModel(context.bakeLayer(LAYER)), 0.5F);
    }

    @Override public ResourceLocation getTextureLocation(ExistidoEntity entity) {
        return entity.isRemembered() ? LEMBRADO : EXISTIDO;
    }
}
