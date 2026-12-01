package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.PacocaVendorEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class PacocaVendorRenderer extends HumanoidMobRenderer<PacocaVendorEntity, PlayerModel<PacocaVendorEntity>> {
    public PacocaVendorRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.4F);
    }
    @Override public ResourceLocation getTextureLocation(PacocaVendorEntity entity) {
        return EspiralArsenal.id("textures/entity/npc/vendedor_de_pacocas.png");
    }
}
