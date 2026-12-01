package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.menu.NpcTradeSession;
import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;

/** Roaming one-offer merchant: eight credits for eighteen paçocas. */
public final class PacocaVendorEntity extends WanderingTrader {
    public PacocaVendorEntity(EntityType<? extends WanderingTrader> type, Level level) {
        super(type, level);
    }
    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder createVendorAttributes() {
        return createMobAttributes().add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 20.0D)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.5D);
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive() || isBaby() || player.getItemInHand(hand).is(Items.VILLAGER_SPAWN_EGG))
            return super.mobInteract(player, hand);
        if (player instanceof ServerPlayer customer) {
            if (hand == InteractionHand.MAIN_HAND)
                player.awardStat(net.minecraft.stats.Stats.TALKED_TO_VILLAGER);
            NpcTradeSession session = new NpcTradeSession(customer, getOffers(),
                    () -> isAlive() && customer.isAlive() && customer.level() == level()
                            && distanceToSqr(customer) <= 64.0D,
                    offer -> {
                        super.notifyTrade(offer);
                        net.minecraft.advancements.CriteriaTriggers.TRADE.trigger(customer, this, offer.getResult());
                    }, this::notifyTradeUpdated, getNotifyTradeSound());
            session.openTradingScreen(customer, getDisplayName(), 1);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override protected void updateTrades() {
        MerchantOffers offers = getOffers();
        offers.clear();
        offers.add(new MerchantOffer(new ItemStack(ModItems.CREDITOS, 8),
                new ItemStack(ModItems.PACOCA, 18), 9999, 0, 0.0F));
    }
}
