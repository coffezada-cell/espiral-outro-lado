package dev.espiral.arsenal.menu;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Server-only merchant owned by one menu. Closing it never releases another player's session. */
public final class NpcTradeSession implements Merchant {
    private Player customer;
    private final MerchantOffers offers;
    private final BooleanSupplier available;
    private final Consumer<MerchantOffer> onTrade;
    private final Consumer<ItemStack> onTradeUpdated;
    private final SoundEvent sound;

    public NpcTradeSession(Player customer, MerchantOffers catalog, BooleanSupplier available,
                           Consumer<MerchantOffer> onTrade, Consumer<ItemStack> onTradeUpdated,
                           SoundEvent sound) {
        this.customer = customer;
        this.offers = new MerchantOffers(catalog.createTag());
        this.available = available;
        this.onTrade = onTrade;
        this.onTradeUpdated = onTradeUpdated;
        this.sound = sound;
    }

    @Override public void setTradingPlayer(Player player) {
        // MerchantMenu calls this with null on close. A session cannot be reassigned.
        if (player == null) customer = null;
    }
    @Override public Player getTradingPlayer() { return customer != null && available.getAsBoolean() ? customer : null; }
    @Override public MerchantOffers getOffers() { return offers; }
    @Override public void overrideOffers(MerchantOffers offers) { /* Server catalog is authoritative. */ }
    @Override public void notifyTrade(MerchantOffer offer) {
        if (getTradingPlayer() != null && offers.contains(offer)) onTrade.accept(offer);
    }
    @Override public void notifyTradeUpdated(ItemStack stack) {
        if (getTradingPlayer() != null) onTradeUpdated.accept(stack);
    }
    @Override public int getVillagerXp() { return 0; }
    @Override public void overrideXp(int xp) {}
    @Override public boolean showProgressBar() { return false; }
    @Override public SoundEvent getNotifyTradeSound() { return sound; }
    @Override public boolean isClientSide() { return false; }
}
