package dev.espiral.arsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.espiral.arsenal.block.RewardChestBlockEntity;
import dev.espiral.arsenal.block.RewardChestBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import com.mojang.math.Axis;

public final class RewardChestRenderer implements BlockEntityRenderer<RewardChestBlockEntity> {
    public RewardChestRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(RewardChestBlockEntity chest, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        Level level = chest.getLevel();
        if (level == null || !chest.getBlockState().getValue(RewardChestBlock.OPEN)) return;
        float elapsed = level.getGameTime() - chest.openedAt() + partialTick;
        ItemStack reward = chest.displayedReward(level.getGameTime());
        if (reward.isEmpty()) return;

        poseStack.pushPose();
        poseStack.translate(0.5D, 1.23D + Math.sin(elapsed * 0.13D) * 0.07D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(elapsed * 7.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(-12.0F));
        poseStack.scale(0.7F, 0.7F, 0.7F);
        Minecraft.getInstance().getItemRenderer().renderStatic(reward, ItemDisplayContext.FIXED,
                packedLight, OverlayTexture.NO_OVERLAY, poseStack, buffer, level, 0);
        poseStack.popPose();
    }
}
