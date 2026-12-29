package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.client.ClientPowerState;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class DeathWrappedWebClientMixin {
    @Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
    private void espiral$ignoreCobweb(BlockState state, Vec3 multiplier, CallbackInfo callback) {
        if (state.is(Blocks.COBWEB) && (Object) this instanceof LocalPlayer player
                && (ClientPowerState.has("death_wrapped") || dev.espiral.arsenal.item.Protection.SAPATO_CONSUMIDOR.worn(player))) callback.cancel();
    }
}
