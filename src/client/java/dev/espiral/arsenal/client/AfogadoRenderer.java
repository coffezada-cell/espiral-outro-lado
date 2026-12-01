package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.AfogadoEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class AfogadoRenderer extends MobRenderer<AfogadoEntity, AfogadoModel> {
    public static final ModelLayerLocation STANDING = new ModelLayerLocation(EspiralArsenal.id("afogado"), "main");
    public static final ModelLayerLocation CRAWLING = new ModelLayerLocation(EspiralArsenal.id("afogado_rastejante"), "main");
    private static final ResourceLocation[] TEXTURES = {
            EspiralArsenal.id("textures/entity/afogado/afogado_0.png"),
            EspiralArsenal.id("textures/entity/afogado/afogado_1.png")
    };

    public AfogadoRenderer(EntityRendererProvider.Context context, boolean crawling) {
        super(context, new AfogadoModel(context.bakeLayer(crawling ? CRAWLING : STANDING), crawling), 0.5F);
    }

    static ResourceLocation texture(int variant) { return TEXTURES[Math.floorMod(variant, TEXTURES.length)]; }
    @Override public ResourceLocation getTextureLocation(AfogadoEntity entity) { return texture(entity.textureVariant()); }
}
