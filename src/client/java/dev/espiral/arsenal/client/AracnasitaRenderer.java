package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.AracnasitaEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class AracnasitaRenderer extends MobRenderer<AracnasitaEntity, AracnasitaModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(EspiralArsenal.id("aracnasita"), "main");
    private static final ResourceLocation TEXTURE = EspiralArsenal.id("textures/entity/aracnasita.png");
    public AracnasitaRenderer(EntityRendererProvider.Context context) {
        super(context, new AracnasitaModel(context.bakeLayer(LAYER)), 1.0F);
    }
    @Override public ResourceLocation getTextureLocation(AracnasitaEntity entity) { return TEXTURE; }
}
