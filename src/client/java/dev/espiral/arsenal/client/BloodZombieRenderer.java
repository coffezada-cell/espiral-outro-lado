package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.BloodZombieEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class BloodZombieRenderer extends MobRenderer<BloodZombieEntity, BloodZombieModel> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(EspiralArsenal.id("blood_zombie"), "main");
    private static final ResourceLocation BLOOD_TEXTURE =
            EspiralArsenal.id("textures/entity/blood_zombie/blood_zombie.png");
    private static final ResourceLocation SPINY_TEXTURE =
            EspiralArsenal.id("textures/entity/blood_zombie/spiny_zombie.png");

    public BloodZombieRenderer(EntityRendererProvider.Context context) {
        super(context, new BloodZombieModel(context.bakeLayer(LAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(BloodZombieEntity entity) {
        return entity.isSpiny() ? SPINY_TEXTURE : BLOOD_TEXTURE;
    }
}
