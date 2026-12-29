package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.item.WeaponAbility;
import dev.espiral.arsenal.system.ImprovisedBottle;
import dev.espiral.arsenal.entity.AracnasitaHurtbox;
import dev.espiral.arsenal.entity.CarnicalHeadHurtbox;
import org.spongepowered.asm.mixin.Unique;
import dev.espiral.arsenal.system.RitualManager;
import dev.espiral.arsenal.system.DamageSystem;
import dev.espiral.arsenal.item.GauntletController;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.effect.BleedingEffect;
import net.minecraft.world.damagesource.DamageSource;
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
    @Unique private ItemStack espiral$attackBottle = ItemStack.EMPTY;
    @Unique private boolean espiral$bottleHit;
    @Inject(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
    private void espiral$showBleedingOnDamage(DamageSource source, float amount, CallbackInfo callback) {
        BleedingEffect.showOnDamage((Player) (Object) this);
    }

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
        boolean successful = (Object) this instanceof ServerPlayer player
                ? WeaponAbility.meleeHit(player, target, source, damage)
                : target.hurt(source, damage);
        if (successful && !espiral$attackBottle.isEmpty()
                && (target instanceof LivingEntity || target instanceof AracnasitaHurtbox
                    || target instanceof CarnicalHeadHurtbox)) espiral$bottleHit = true;
        return successful;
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
        espiral$attackBottle = ItemStack.EMPTY;
        espiral$bottleHit = false;
        if (!((Object) this instanceof ServerPlayer player)) return;
        if (player.getMainHandItem().is(ModItems.DESERTICA)) espiral$attackBottle = player.getMainHandItem();
        if (ModNetworking.isBestialChanneling(player)) {
            callback.cancel();
            return;
        }
        if (target instanceof LivingEntity living && living.isAlive()) {
            DamageSystem.onWeaponAttack(player, player.getMainHandItem());
            RitualManager.recordAttack(player);
        }
    }
    @Inject(method = "attack", at = @At("RETURN"))
    private void espiral$finishBottleStrike(Entity target, CallbackInfo callback) {
        ItemStack used = espiral$attackBottle;
        boolean hit = espiral$bottleHit;
        espiral$attackBottle = ItemStack.EMPTY;
        espiral$bottleHit = false;
        if (hit && (Object) this instanceof ServerPlayer player)
            ImprovisedBottle.breakHeldBottle(player, used);
    }

}
