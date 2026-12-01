package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.AnarchicEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class AnarchicRenderer extends MobRenderer<AnarchicEntity, AnarchicModel> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(EspiralArsenal.id("anarquico"), "main");
    private static final ResourceLocation STANDARD =
            EspiralArsenal.id("textures/entity/anarquico/anarquico.png");
    private static final ResourceLocation UNCONTROLLED =
            EspiralArsenal.id("textures/entity/anarquico/anarquico_descontrolado.png");

    public AnarchicRenderer(EntityRendererProvider.Context context) {
        super(context, new AnarchicModel(context.bakeLayer(LAYER)), 0.5F);
    }

    @Override public ResourceLocation getTextureLocation(AnarchicEntity entity) {
        return entity.isUncontrolled() ? UNCONTROLLED : STANDARD;
    }
}
