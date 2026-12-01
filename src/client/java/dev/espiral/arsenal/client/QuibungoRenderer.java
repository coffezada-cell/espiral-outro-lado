package dev.espiral.arsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.QuibungoEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class QuibungoRenderer extends MobRenderer<QuibungoEntity, QuibungoModel> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(EspiralArsenal.id("quibungo"), "main");
    private static final ResourceLocation TEXTURE =
            EspiralArsenal.id("textures/entity/quibungo.png");

    public QuibungoRenderer(EntityRendererProvider.Context context) {
        super(context, new QuibungoModel(context.bakeLayer(LAYER)), 2.4F);
    }

    @Override protected void scale(QuibungoEntity entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(2.0F, 2.0F, 2.0F);
    }

    @Override public ResourceLocation getTextureLocation(QuibungoEntity entity) {
        return TEXTURE;
    }
}
