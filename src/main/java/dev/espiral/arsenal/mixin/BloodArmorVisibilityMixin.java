package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.effect.BloodArmorEffect;
import dev.espiral.arsenal.registry.ModEffects;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla tracking sends the initial state to late observers and only changes thereafter. */
@Mixin(Player.class)
public abstract class BloodArmorVisibilityMixin implements BloodArmorEffect.Visibility {
    @Unique private static final EntityDataAccessor<Boolean> ESPIRAL_BLOOD_ARMOR =
            SynchedEntityData.defineId(Player.class, EntityDataSerializers.BOOLEAN);

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void espiral$defineBloodArmor(CallbackInfo ci) {
        ((Player)(Object)this).getEntityData().define(ESPIRAL_BLOOD_ARMOR, false);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void espiral$updateBloodArmor(CallbackInfo ci) {
        Player player = (Player)(Object)this;
        if (!player.level().isClientSide) {
            player.getEntityData().set(ESPIRAL_BLOOD_ARMOR, player.isAlive() && player.hasEffect(ModEffects.BLOOD_ARMOR));
        }
    }

    @Override public boolean espiral$bloodArmorVisible() {
        return ((Player)(Object)this).getEntityData().get(ESPIRAL_BLOOD_ARMOR);
    }
}
