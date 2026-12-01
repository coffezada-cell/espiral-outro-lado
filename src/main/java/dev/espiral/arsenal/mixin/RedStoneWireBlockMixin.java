package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.block.RitualBenchBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RedStoneWireBlock.class)
public abstract class RedStoneWireBlockMixin {
    @Inject(method = "onPlace", at = @At("TAIL"))
    private void espiral$checkRitualCircle(BlockState state, Level level, BlockPos pos,
                                          BlockState previous, boolean moving, CallbackInfo callback) {
        if (!previous.is(state.getBlock())) RitualBenchBlock.redstonePlaced(level, pos);
    }
}
