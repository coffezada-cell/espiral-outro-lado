package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.system.EffortManager;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.FrameType;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerAdvancements.class)
public abstract class PlayerAdvancementsMixin {
    @Shadow
    private ServerPlayer player;

    @Shadow
    public abstract AdvancementProgress getOrStartProgress(Advancement advancement);

    @Inject(method = "award", at = @At("RETURN"))
    private void espiral$rewardEffort(Advancement advancement, String criterion,
                                      CallbackInfoReturnable<Boolean> callback) {
        if (!callback.getReturnValue() || advancement.getDisplay() == null
                || !advancement.getId().getNamespace().equals("minecraft")
                || !getOrStartProgress(advancement).isDone()) {
            return;
        }

        FrameType frame = advancement.getDisplay().getFrame();
        int reward = frame == FrameType.CHALLENGE ? 4 : frame == FrameType.GOAL ? 2 : 1;
        EffortManager.rewardAdvancement(player, advancement.getId().toString(), reward);
    }
}
