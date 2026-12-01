package dev.espiral.arsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.espiral.arsenal.entity.AguiarProjectile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Shows the actual axe model, with its head pointing along the impact direction. */
public final class AguiarProjectileRenderer extends EntityRenderer<AguiarProjectile> {
    public AguiarProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(AguiarProjectile axe, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        Vec3 direction = axe.getViewVector(partialTick);
        pose.pushPose();
        pose.mulPose(new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F,
                (float) direction.x, (float) direction.y, (float) direction.z));
        Minecraft.getInstance().getItemRenderer().renderStatic(axe.getItem(), ItemDisplayContext.NONE,
                light, OverlayTexture.NO_OVERLAY, pose, buffers, axe.level(), axe.getId());
        pose.popPose();
        super.render(axe, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(AguiarProjectile axe) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
