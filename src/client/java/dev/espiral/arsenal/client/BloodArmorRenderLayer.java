package dev.espiral.arsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.espiral.arsenal.effect.BloodArmorEffect;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.RitualDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Renders the temporary ritual chestpiece without replacing equipped armor. */
public final class BloodArmorRenderLayer
        extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ItemStack VISUAL = createVisual();

    public BloodArmorRenderLayer(RenderLayerParent<AbstractClientPlayer,
            PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    private static ItemStack createVisual() {
        ItemStack stack = new ItemStack(ModItems.ritualPaper(RitualDefinition.BLOOD_ARMOR));
        stack.getOrCreateTag().putInt("CustomModelData", 1);
        return stack;
    }

    private static boolean isActive(AbstractClientPlayer player) {
        if (player == Minecraft.getInstance().player) return player.hasEffect(ModEffects.BLOOD_ARMOR);
        return ((BloodArmorEffect.Visibility) player).espiral$bloodArmorVisible()
                || BloodArmorEffect.hasSyncedArmor(player);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (player.isInvisible() || !player.isAlive() || !isActive(player)) return;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        // Blockbench's model grows upward from the waist; the player torso grows downward.
        pose.translate(0.0D, 0.25D, 0.0D);
        pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
        Minecraft.getInstance().getItemRenderer().renderStatic(VISUAL,
                ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                pose, buffers, player.level(), player.getId());
        pose.popPose();
    }
}
