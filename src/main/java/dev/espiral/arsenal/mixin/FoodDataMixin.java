package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.system.SaturationSettings;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FoodData.class)
public abstract class FoodDataMixin {
    @Shadow private int tickTimer;
    @Shadow private int foodLevel;
    @Shadow private float saturationLevel;
    @Unique private boolean espiral$saturatedCycle;
    @Unique private boolean espiral$alreadyHealed;

    @Unique private boolean espiral$canHeal(Player player) {
        return foodLevel >= 20 && saturationLevel > 0 && player.isHurt()
                && player.level().getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void espiral$beginCycle(Player player, CallbackInfo callback) {
        if (!(player instanceof ServerPlayer)) return;
        boolean eligible = espiral$canHeal(player);
        if (eligible && !espiral$saturatedCycle) {
            tickTimer = 0;
            espiral$alreadyHealed = false;
        }
        espiral$saturatedCycle = eligible;
    }

    @ModifyConstant(method = "tick", constant = @Constant(intValue = 10))
    private int espiral$regenerationTiming(int vanilla, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return vanilla;
        var settings = SaturationSettings.get(serverPlayer.server);
        return espiral$alreadyHealed ? settings.interludeTicks() : settings.startTicks();
    }

    @Inject(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;heal(F)V", ordinal = 0, shift = At.Shift.AFTER))
    private void espiral$firstHeal(Player player, CallbackInfo callback) {
        espiral$alreadyHealed = true;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void espiral$endCycle(Player player, CallbackInfo callback) {
        if (!espiral$canHeal(player)) {
            espiral$saturatedCycle = false;
            espiral$alreadyHealed = false;
        }
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void espiral$saveCycle(CompoundTag tag, CallbackInfo callback) {
        tag.putBoolean("EspiralSaturatedCycle", espiral$saturatedCycle);
        tag.putBoolean("EspiralSaturatedAlreadyHealed", espiral$alreadyHealed);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void espiral$loadCycle(CompoundTag tag, CallbackInfo callback) {
        espiral$saturatedCycle = tag.getBoolean("EspiralSaturatedCycle");
        espiral$alreadyHealed = tag.getBoolean("EspiralSaturatedAlreadyHealed");
    }
}
