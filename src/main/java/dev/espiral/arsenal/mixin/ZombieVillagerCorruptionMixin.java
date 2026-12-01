package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.system.VillagerCorruptionEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prevents a vanilla zombie villager plus an elemental villager from the same death. */
@Mixin(Zombie.class)
public abstract class ZombieVillagerCorruptionMixin {
    @Inject(method = "killedEntity", at = @At("HEAD"), cancellable = true)
    private void espiral$avoidDoubleConversion(ServerLevel level, LivingEntity victim,
                                                CallbackInfoReturnable<Boolean> callback) {
        if (victim instanceof Villager villager && VillagerCorruptionEvents.hasPending(villager))
            callback.setReturnValue(false);
    }
}
