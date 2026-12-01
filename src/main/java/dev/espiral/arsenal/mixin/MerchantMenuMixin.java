package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.menu.NpcTradeSession;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.Merchant;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MerchantMenu.class)
public abstract class MerchantMenuMixin {
    @Shadow @Final private Merchant trader;

    @Inject(method = "playTradeSound", at = @At("HEAD"), cancellable = true)
    private void espiral$playSessionTradeSound(CallbackInfo callback) {
        if (!(trader instanceof NpcTradeSession)) return;

        // Vanilla casts the merchant to Entity here, before onTake charges the payment.
        Player customer = trader.getTradingPlayer();
        if (customer != null) {
            customer.level().playSound(null, customer.getX(), customer.getY(), customer.getZ(),
                    trader.getNotifyTradeSound(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
        callback.cancel();
    }
}
