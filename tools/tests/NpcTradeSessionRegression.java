import dev.espiral.arsenal.menu.NpcTradeSession;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class NpcTradeSessionRegression {
    public static void main(String[] args) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        // Only player identity is used here; no world/network methods run on these test actors.
        var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        var allocator = (sun.misc.Unsafe) field.get(null);
        var alice = (ServerPlayer) allocator.allocateInstance(ServerPlayer.class);
        var bob = (ServerPlayer) allocator.allocateInstance(ServerPlayer.class);
        var catalog = new MerchantOffers();
        catalog.add(new MerchantOffer(new ItemStack(Items.EMERALD), new ItemStack(Items.DIAMOND), 1, 0, 0));
        var alive = new AtomicBoolean(true);
        var firstTrades = new AtomicInteger();
        var secondTrades = new AtomicInteger();
        var first = new NpcTradeSession(alice, catalog, () -> true, offer -> {
            offer.increaseUses(); firstTrades.incrementAndGet();
        }, stack -> {}, SoundEvents.VILLAGER_YES);
        var second = new NpcTradeSession(bob, catalog, alive::get, offer -> {
            offer.increaseUses(); secondTrades.incrementAndGet();
        }, stack -> {}, SoundEvents.VILLAGER_YES);
        check(first.getTradingPlayer() == alice && second.getTradingPlayer() == bob, "Independent buyers");
        first.notifyTrade(first.getOffers().get(0));
        check(first.getOffers().get(0).isOutOfStock(), "Limited purchase honored");
        check(!second.getOffers().get(0).isOutOfStock() && !catalog.get(0).isOutOfStock(), "Other stock unchanged");
        first.setTradingPlayer(bob);
        check(first.getTradingPlayer() == alice, "Session cannot be reassigned");
        first.setTradingPlayer(null);
        check(first.getTradingPlayer() == null && second.getTradingPlayer() == bob, "Closing one leaves the other open");
        first.notifyTrade(first.getOffers().get(0));
        second.notifyTrade(first.getOffers().get(0));
        check(firstTrades.get() == 1 && secondTrades.get() == 0, "Closed/foreign trades rejected");
        second.notifyTrade(second.getOffers().get(0));
        check(secondTrades.get() == 1, "Second player can still buy");
        alive.set(false);
        check(second.getTradingPlayer() == null, "Death/distance invalidates the session");
        second.notifyTrade(second.getOffers().get(0));
        check(secondTrades.get() == 1, "Invalid sessions cannot trade");
        System.out.println("PASS: concurrent buyers, independent stock, closing, ownership and validity");
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
