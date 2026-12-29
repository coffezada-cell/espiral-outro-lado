package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.ImprovisedBottle;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
abstract class DeserticaMiningMixin {
    @Shadow @Final protected ServerPlayer player;
    @Shadow protected ServerLevel level;
    @Unique private ItemStack espiral$miningBottle = ItemStack.EMPTY;

    @Inject(method = "destroyBlock", at = @At("HEAD"))
    private void espiral$rememberBottle(BlockPos pos, CallbackInfoReturnable<Boolean> callback) {
        ItemStack held = player.getMainHandItem();
        espiral$miningBottle = held.is(ModItems.DESERTICA) && !level.getBlockState(pos).isAir()
                ? held : ItemStack.EMPTY;
    }

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void espiral$breakBottle(BlockPos pos, CallbackInfoReturnable<Boolean> callback) {
        ItemStack used = espiral$miningBottle;
        espiral$miningBottle = ItemStack.EMPTY;
        if (callback.getReturnValueZ()) ImprovisedBottle.breakHeldBottle(player, used);
    }
}
