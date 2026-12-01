package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.entity.OrderNpcEntity;
import java.util.Optional;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.ExpirableValue;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Brain.class)
public abstract class BrainNpcTargetMixin {
    @Inject(method = "setMemoryInternal", at = @At("HEAD"), cancellable = true)
    private void espiral$ignoreOrderNpcAttackTarget(MemoryModuleType<?> type,
            Optional<? extends ExpirableValue<?>> memory, CallbackInfo callback) {
        if (type == MemoryModuleType.ATTACK_TARGET && memory.isPresent()
                && memory.get().getValue() instanceof OrderNpcEntity) {
            callback.cancel();
        }
    }
}
