package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.item.Protection;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.WitherRoseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WitherRoseBlock.class)
public abstract class EquipmentRoseMixin {
    @Inject(method="entityInside",at=@At("HEAD"),cancellable=true)
    private void espiral$ignoreRose(BlockState state, Level level, BlockPos pos, Entity entity, CallbackInfo ci) {
        if (entity instanceof LivingEntity mob && Protection.SAPATO_CONSUMIDOR.worn(mob)) ci.cancel();
    }
}
