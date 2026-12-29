package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.system.ParanormalPower;
import dev.espiral.arsenal.system.ParanormalPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class DeathWrappedWebMixin {
    @Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
    private void espiral$ignoreCobweb(BlockState state, Vec3 multiplier, CallbackInfo callback) {
        if (state.is(Blocks.COBWEB) && (Object) this instanceof ServerPlayer player
                && (ParanormalPowers.has(player, ParanormalPower.DEATH_WRAPPED) || dev.espiral.arsenal.item.Protection.SAPATO_CONSUMIDOR.worn(player)))
            callback.cancel();
    }
}
