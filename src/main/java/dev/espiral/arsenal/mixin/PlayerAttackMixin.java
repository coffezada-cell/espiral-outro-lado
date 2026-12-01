package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.item.WeaponAbility;
import dev.espiral.arsenal.system.RitualManager;
import dev.espiral.arsenal.system.DamageSystem;
import dev.espiral.arsenal.item.GauntletController;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.network.ModNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerAttackMixin {
    @Inject(method = "hurtCurrentlyUsedShield", at = @At("HEAD"))
    private void espiral$wearSkateOnBlock(float blockedDamage, CallbackInfo callback) {
        Player player = (Player) (Object) this;
        if (player.level().isClientSide || !player.getUseItem().is(ModItems.SKATE)) return;
        InteractionHand hand = player.getUsedItemHand();
        player.getUseItem().hurtAndBreak(1, player, user -> user.broadcastBreakEvent(hand));
    }

    @Redirect(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean espiral$applyMeleeAbility(Entity target, net.minecraft.world.damagesource.DamageSource source,
                                             float damage) {
        return (Object) this instanceof ServerPlayer player
                ? WeaponAbility.meleeHit(player, target, source, damage)
                : target.hurt(source, damage);
    }

    @ModifyArg(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V"), index = 0)
    private double espiral$chaosBreathsKnockback(double strength) {
        return (Object) this instanceof ServerPlayer player
                && RitualManager.isChaosBreathsActive(player) ? strength * 4.0D : strength;
    }

    @Redirect(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getItem()Lnet/minecraft/world/item/Item;", ordinal = 0))
    private Item espiral$disableUnwantedSweep(ItemStack stack) {
        if (stack.is(ModItems.FIGORA) || stack.is(ModItems.MACHADO)
                || stack.is(ModItems.MACHADO_DE_SANGUE) || stack.is(ModItems.MACHADO_DEMONIO)
                || (stack.is(ModItems.MANOPLAS) && GauntletController.isPairEquipped((Player) (Object) this))
                || stack.is(ModItems.COMMON_AXE)
                || stack.is(ModItems.MACE) || stack.is(ModItems.SLEDGEHAMMER)
                || stack.is(ModItems.LEONORA)) {
            return Items.STICK;
        }
        return stack.getItem();
    }

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void espiral$recordHatredAttack(Entity target, CallbackInfo callback) {
        if (!((Object) this instanceof ServerPlayer player)) return;
        if (ModNetworking.isBestialChanneling(player)) {
            callback.cancel();
            return;
        }
        if (target instanceof LivingEntity living && living.isAlive()) {
            DamageSystem.onWeaponAttack(player, player.getMainHandItem());
            RitualManager.recordAttack(player);
        }
    }
}
