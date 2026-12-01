package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.system.ParanormalPower;
import dev.espiral.arsenal.system.ParanormalPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class InsaneAnatomyEffectMixin {
    @Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), cancellable = true)
    private void espiral$ignoreInfections(MobEffectInstance instance, Entity source,
                                          CallbackInfoReturnable<Boolean> callback) {
        if (!((Object) this instanceof ServerPlayer player)) return;
        MobEffect effect = instance.getEffect();
        if (effect == MobEffects.WITHER
                && ParanormalPowers.has(player, ParanormalPower.DEATH_WRAPPED)) {
            callback.setReturnValue(false);
            return;
        }
        if (!ParanormalPowers.has(player, ParanormalPower.INSANE_ANATOMY)) return;
        if (effect == MobEffects.POISON || ParanormalPowers.affinity(player, ParanormalPower.INSANE_ANATOMY)
                && (effect == MobEffects.WITHER || effect == ModEffects.BLEEDING
                    || effect == ModEffects.DEBILITATED || effect == ModEffects.DESOLATED))
            callback.setReturnValue(false);
    }
}
