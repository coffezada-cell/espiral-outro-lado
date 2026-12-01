package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.block.LodoBlock;
import dev.espiral.arsenal.block.MudWebBlock;
import dev.espiral.arsenal.client.ClientPowerState;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LodoBlock.class, MudWebBlock.class})
public abstract class DeathWrappedMudClientMixin {
    @Inject(method = "entityInside", at = @At("HEAD"), cancellable = true)
    private void espiral$ignoreMud(BlockState state, Level level, BlockPos pos,
                                   Entity entity, CallbackInfo callback) {
        if (entity instanceof LocalPlayer && ClientPowerState.has("death_wrapped"))
            callback.cancel();
    }
}
