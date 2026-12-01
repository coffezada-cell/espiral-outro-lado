package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.client.firearm.FirearmAnimations;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.espiral.arsenal.client.EspiralArsenalClient;
import dev.espiral.arsenal.item.AimableFirearmItem;
import dev.espiral.arsenal.item.CommonFirearmItem;
import dev.espiral.arsenal.item.FirearmController;
import dev.espiral.arsenal.item.GauntletController;
import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Unique
    private boolean espiral$renderingAdemar;
    @Unique
    private float espiral$ademarAnimationSwing;

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), order = 900, cancellable = true)
    private void espiral$beginAdemarRender(AbstractClientPlayer player, float partialTicks, float pitch,
                                            InteractionHand hand, float swingProgress, ItemStack stack,
                                            float equippedProgress, PoseStack poseStack,
                                            MultiBufferSource buffers, int light, CallbackInfo callback) {
        if (hand == InteractionHand.OFF_HAND && FirearmController.hidesOffhand(player)) {
            callback.cancel();
            return;
        }
        if (hand == InteractionHand.MAIN_HAND && FirearmAnimations
                .renderFirst(player, stack, partialTicks, poseStack, buffers, light)) {
            callback.cancel();
            return;
        }
        espiral$renderingAdemar = stack.is(ModItems.ADEMAR);
        espiral$ademarAnimationSwing = espiral$renderingAdemar ? swingProgress : 0.0F;
        if (espiral$renderingAdemar) {
            EspiralArsenalClient.beginAdemarHandRender(swingProgress);
        }
    }

    @Inject(method = "renderArmWithItem", at = @At("RETURN"))
    private void espiral$endAdemarRender(AbstractClientPlayer player, float partialTicks, float pitch,
                                          InteractionHand hand, float swingProgress, ItemStack stack,
                                          float equippedProgress, PoseStack poseStack,
                                          MultiBufferSource buffers, int light, CallbackInfo callback) {
        if (stack.is(ModItems.ADEMAR)) {
            EspiralArsenalClient.endAdemarHandRender();
        }
        espiral$renderingAdemar = false;
        espiral$ademarAnimationSwing = 0.0F;
    }

    @ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true,
            ordinal = 2, order = 1100)
    private float espiral$hideVanillaAdemarSwing(float vanillaSwing) {
        return espiral$renderingAdemar ? 0.0F : vanillaSwing;
    }

    @Redirect(method = "tick", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;matches(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"
    ))
    private boolean espiral$keepCommonFirearmEquipped(ItemStack renderedStack, ItemStack heldStack) {
        if (!renderedStack.isEmpty() && !heldStack.isEmpty()
                && renderedStack.getItem() instanceof CommonFirearmItem
                && renderedStack.is(heldStack.getItem())) {
            return true;
        }
        return ItemStack.matches(renderedStack, heldStack);
    }

    @Redirect(method = "renderArmWithItem", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z"
    ))
    private boolean espiral$recognizeAimedFirearmAsCrossbow(ItemStack stack, Item expectedItem) {
        if (expectedItem == Items.CROSSBOW && stack.getItem() instanceof AimableFirearmItem) {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            if (stack.getItem() instanceof CommonFirearmItem firearm && firearm.isReloading(stack)) return true;
            if (player != null && player.isUsingItem()
                    && player.getUseItem().getItem() == stack.getItem()) return true;
        }
        return stack.is(expectedItem);
    }

    @Redirect(method = "renderArmWithItem", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/CrossbowItem;isCharged(Lnet/minecraft/world/item/ItemStack;)Z"
    ))
    private boolean espiral$renderAimedFirearmCharged(ItemStack stack) {
        if (stack.getItem() instanceof AimableFirearmItem) {
            return !(stack.getItem() instanceof CommonFirearmItem firearm) || !firearm.isReloading(stack);
        }
        return CrossbowItem.isCharged(stack);
    }

    @Redirect(method = "renderArmWithItem", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/player/AbstractClientPlayer;isUsingItem()Z"
    ))
    private boolean espiral$skipCrossbowChargingBranch(AbstractClientPlayer player) {
        ItemStack mainHand = player.getMainHandItem();
        if (mainHand.getItem() instanceof CommonFirearmItem firearm && firearm.isReloading(mainHand)) {
            return true;
        }
        if (player.getUseItem().getItem() instanceof AimableFirearmItem) return false;
        return player.isUsingItem();
    }

    @Redirect(method = "renderArmWithItem", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/player/AbstractClientPlayer;getUseItemRemainingTicks()I"
    ))
    private int espiral$reloadRemainingTicks(AbstractClientPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.getItem() instanceof CommonFirearmItem firearm && firearm.isReloading(stack)) {
            return firearm.reloadAnimationUseTicksRemaining(stack, player.level().getGameTime());
        }
        return player.getUseItemRemainingTicks();
    }

    @Redirect(method = "renderArmWithItem", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getUseItemRemainingTicks()I"
    ))
    private int espiral$reloadRemainingTicksLocal(LocalPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.getItem() instanceof CommonFirearmItem firearm && firearm.isReloading(stack)) {
            return firearm.reloadAnimationUseTicksRemaining(stack, player.level().getGameTime());
        }
        return player.getUseItemRemainingTicks();
    }

    @Redirect(method = "renderArmWithItem", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/player/AbstractClientPlayer;getUsedItemHand()Lnet/minecraft/world/InteractionHand;"
    ))
    private InteractionHand espiral$reloadUsesMainHand(AbstractClientPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.getItem() instanceof CommonFirearmItem firearm && firearm.isReloading(stack)) {
            return InteractionHand.MAIN_HAND;
        }
        return player.getUsedItemHand();
    }

    @Redirect(method = "renderArmWithItem", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/CrossbowItem;getChargeDuration(Lnet/minecraft/world/item/ItemStack;)I"
    ))
    private int espiral$useConfiguredReloadDuration(ItemStack stack) {
        if (stack.getItem() instanceof CommonFirearmItem firearm && firearm.isReloading(stack)) {
            return firearm.reloadDuration(stack);
        }
        return CrossbowItem.getChargeDuration(stack);
    }

    @Inject(method = "renderArmWithItem", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"
    ))
    private void espiral$applyFinalWeaponPose(AbstractClientPlayer player, float partialTicks, float pitch,
                                              InteractionHand hand, float swingProgress, ItemStack stack,
                                              float equippedProgress, PoseStack poseStack,
                                              MultiBufferSource buffers, int light, CallbackInfo callback) {
        boolean rightArm = hand == InteractionHand.MAIN_HAND
                ? player.getMainArm() == HumanoidArm.RIGHT
                : player.getMainArm() != HumanoidArm.RIGHT;
        float side = rightArm ? 1.0F : -1.0F;

        if (stack.is(ModItems.SKATE) && player.isUsingItem()
                && player.getUseItem().is(ModItems.SKATE)) {
            poseStack.translate(-side * 0.18F, 0.16F, -0.28F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-18.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(side * 24.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * -14.0F));
            return;
        }

    }

    @Inject(method = "renderArmWithItem", at = @At("HEAD"))
    private void espiral$animateWeapons(AbstractClientPlayer player, float partialTicks, float pitch,
                                       InteractionHand hand, float swingProgress, ItemStack stack,
                                       float equippedProgress, PoseStack poseStack,
                                       MultiBufferSource buffers, int light, CallbackInfo callback) {
        if (swingProgress <= 0.001F) {
            return;
        }

        boolean rightArm = hand == InteractionHand.MAIN_HAND
                ? player.getMainArm() == HumanoidArm.RIGHT
                : player.getMainArm() != HumanoidArm.RIGHT;
        float side = rightArm ? 1.0F : -1.0F;
        float curve = Mth.sin(Mth.PI * swingProgress);

        if (stack.is(ModItems.MANOPLAS) && GauntletController.isPairEquipped(player)) {
            float peak = 0.30F;
            float linearThrust = swingProgress < peak
                    ? swingProgress / peak
                    : 1.0F - (swingProgress - peak) / (1.0F - peak);
            float thrust = Mth.clamp(linearThrust, 0.0F, 1.0F);
            thrust = thrust * thrust * (3.0F - 2.0F * thrust);
            float distance = rightArm ? 0.92F : 0.84F;
            poseStack.translate(side * 0.10F * thrust, -0.07F * curve, -distance * thrust);
            poseStack.mulPose(Axis.XP.rotationDegrees(-34.0F * thrust));
            poseStack.mulPose(Axis.YP.rotationDegrees(side * 19.0F * thrust));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-side * 9.0F * curve));
            return;
        }
    }
}
