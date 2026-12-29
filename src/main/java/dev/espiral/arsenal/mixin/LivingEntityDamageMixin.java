package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.effect.BleedingEffect;
import dev.espiral.arsenal.system.DamageSystem;
import dev.espiral.arsenal.system.ArmorCurseSystem;
import dev.espiral.arsenal.system.RitualManager;
import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityDamageMixin {
    private static final ThreadLocal<Boolean> ESPIRAL_REENTRY = ThreadLocal.withInitial(() -> false);

    @org.spongepowered.asm.mixin.injection.ModifyArg(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"), index = 0)
    private float espiral$surviveLethalHit(float remaining) {
        if (remaining <= 0 && (Object) this instanceof dev.espiral.arsenal.entity.LurdeteEAninhaEntity boss
                && boss.getHealth() > 1.0F) return 1.0F;
        return remaining;
    }

    // Player overrides actuallyHurt and handles its own health change in PlayerAttackMixin.
    @Inject(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
    private void espiral$showBleedingOnDamage(DamageSource source, float amount, CallbackInfo callback) {
        BleedingEffect.showOnDamage((LivingEntity) (Object) this);
    }

    @Redirect(method = "hurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V"))
    private void espiral$firearmKnockback(LivingEntity victim, double strength, double x, double z,
                                          DamageSource source, float amount) {
        victim.knockback(strength * DamageSystem.firearmKnockbackMultiplier(source), x, z);
    }

    @Inject(method = "isDamageSourceBlocked", at = @At("HEAD"), cancellable = true)
    private void espiral$ritualBypassesSkate(DamageSource source,
                                             CallbackInfoReturnable<Boolean> callback) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (DamageSystem.isCurrentRitualAttack() && self.isUsingItem()
                && self.getUseItem().is(ModItems.SKATE)) callback.setReturnValue(false);
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void espiral$applyDamageSystems(DamageSource source, float amount,
                                            CallbackInfoReturnable<Boolean> callback) {
        if (ESPIRAL_REENTRY.get()) return;
        LivingEntity self = (LivingEntity) (Object) this;
        float adjusted = DamageSystem.adjust(self, source, amount);
        if (Math.abs(adjusted - amount) < 0.0001F) return;
        if (adjusted <= 0.0F) {
            callback.setReturnValue(false);
            return;
        }
        ESPIRAL_REENTRY.set(true);
        boolean successful;
        try {
            successful = self.hurt(source, adjusted);
        } finally {
            ESPIRAL_REENTRY.set(false);
        }
        espiral$finishAttack(self, source, successful);
        callback.setReturnValue(successful);
    }

    @Inject(method = "hurt", at = @At("RETURN"))
    private void espiral$recordSuccessfulAttack(DamageSource source, float amount,
                                                CallbackInfoReturnable<Boolean> callback) {
        if (ESPIRAL_REENTRY.get()) return;
        LivingEntity victim = (LivingEntity) (Object) this;
        espiral$finishAttack(victim, source, callback.getReturnValueZ());
    }

    private static void espiral$finishAttack(LivingEntity victim, DamageSource source,
                                             boolean successful) {
        DamageSystem.finishHit(victim, source, successful);
        if (!successful) return;
        if (victim instanceof ServerPlayer defender) ArmorCurseSystem.afterHurt(defender);
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != victim) {
            ArmorCurseSystem.afterAttack(attacker, victim, source);
            RitualManager.recordAttack(attacker);
        }
    }
}
