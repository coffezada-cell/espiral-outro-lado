package dev.espiral.arsenal.mixin.client;

import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.injection.Inject;
import dev.espiral.arsenal.client.firearm.FirearmAnimations;
import dev.espiral.arsenal.item.FirearmController;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void espiral$animatedGun(LivingEntity entity, ItemStack stack, ItemDisplayContext context,
                                     HumanoidArm arm, PoseStack pose,
                                     MultiBufferSource buffers, int light,
                                     CallbackInfo callback) {
        if (entity instanceof AbstractClientPlayer player && arm == player.getMainArm()
                && !stack.isEmpty() && FirearmAnimations.renderThird(player, pose, buffers, light))
            callback.cancel();
    }

    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getOffhandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack espiral$visibleOffhand(LivingEntity entity) {
        return entity instanceof Player player && FirearmController.hidesOffhand(player)
                ? ItemStack.EMPTY : entity.getOffhandItem();
    }
}
