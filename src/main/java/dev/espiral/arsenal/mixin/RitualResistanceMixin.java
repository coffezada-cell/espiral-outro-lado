package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.system.RitualManager;
import dev.espiral.arsenal.system.SkillDefinition;
import dev.espiral.arsenal.system.SkillManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class RitualResistanceMixin {
    @Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), cancellable = true)
    private void espiral$resistHostileRitual(MobEffectInstance effect, Entity source,
                                             CallbackInfoReturnable<Boolean> callback) {
        if (!((Object) this instanceof ServerPlayer player)
                || effect.getEffect().isBeneficial()
                || !RitualManager.isHostileRitualEffect(player)
                || !SkillManager.has(player, SkillDefinition.HARD_TO_FALL)) return;
        if (player.getRandom().nextBoolean()) callback.setReturnValue(false);
    }
}
