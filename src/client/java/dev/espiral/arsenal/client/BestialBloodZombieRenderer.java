package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.BloodZombieEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class BestialBloodZombieRenderer extends MobRenderer<BloodZombieEntity, BestialBloodZombieModel> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(EspiralArsenal.id("zumbi_bestial"), "main");
    private static final ResourceLocation TEXTURE =
            EspiralArsenal.id("textures/entity/zumbi_bestial.png");

    public BestialBloodZombieRenderer(EntityRendererProvider.Context context) {
        super(context, new BestialBloodZombieModel(context.bakeLayer(LAYER)), 1.0F);
    }

    @Override public ResourceLocation getTextureLocation(BloodZombieEntity entity) {
        return TEXTURE;
    }
}
