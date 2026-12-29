package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.OrderNpcEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class OrderNpcRenderer extends HumanoidMobRenderer<OrderNpcEntity, PlayerModel<OrderNpcEntity>> {
    public OrderNpcRenderer(EntityRendererProvider.Context context, boolean slim) {
        this(context, slim, false);
    }

    public OrderNpcRenderer(EntityRendererProvider.Context context, boolean slim, boolean aaronOutfit) {
        super(context, new PlayerModel<>(context.bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim), 0.4F);
        if (aaronOutfit) addLayer(new net.minecraft.client.renderer.entity.layers.RenderLayer<OrderNpcEntity, PlayerModel<OrderNpcEntity>>(this) {
            private final AaronOutfitRenderer outfit = new AaronOutfitRenderer();
            @Override public void render(com.mojang.blaze3d.vertex.PoseStack pose,
                    net.minecraft.client.renderer.MultiBufferSource buffers, int light, OrderNpcEntity npc,
                    float limbSwing, float limbAmount, float partialTick, float age, float yaw, float pitch) {
                outfit.renderModel(pose, buffers, light, getParentModel());
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(OrderNpcEntity npc) {
        String skin = npc.kind() == dev.espiral.arsenal.entity.OrderNpcKind.IVETE_BARISTA
                ? "ivete" : npc.kind().id();
        return EspiralArsenal.id("textures/entity/npc/" + skin + ".png");
    }

    @Override
    protected boolean shouldShowName(OrderNpcEntity npc) {
        return entityRenderDispatcher.distanceToSqr(npc) < 256.0D;
    }
}
