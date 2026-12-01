package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.system.ElementType;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.trading.MerchantOffer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Isolated test mod, excluded from the release JAR. */
public final class NpcTradeQuickMoveServerProbe implements ModInitializer {
    @Override public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            try {
                var vendor = ModEntities.PACOCA_VENDOR.create(server.overworld());
                var alice = player(server, "TradeAlice");
                var bob = player(server, "TradeBob");
                bob.moveTo(alice.getX(), alice.getY(), alice.getZ(), 0, 0);
                vendor.moveTo(alice.getX(), alice.getY(), alice.getZ(), 0, 0);
                for (int attempt = 0; attempt < 10; attempt++) {
                    alice.getInventory().clearContent();
                    alice.getInventory().setItem(0, new ItemStack(ModItems.CREDITOS, 64));
                    vendor.mobInteract(alice, InteractionHand.MAIN_HAND);
                    var menu = (MerchantMenu) alice.containerMenu;
                    menu.setSelectionHint(0);
                    menu.tryMoveItems(0);
                    menu.clicked(2, 0, ClickType.QUICK_MOVE, alice);
                    alice.closeContainer();
                    require(count(alice, ModItems.CREDITOS) == 0, "quick trade charges 64 credits");
                    require(count(alice, ModItems.PACOCA) == 144, "eight paid outputs delivered");
                }

                alice.getInventory().clearContent();
                bob.getInventory().setItem(0, new ItemStack(ModItems.CREDITOS, 8));
                alice.getInventory().setItem(0, new ItemStack(ModItems.CREDITOS, 9));
                vendor.mobInteract(alice, InteractionHand.MAIN_HAND);
                var first = (MerchantMenu) alice.containerMenu;
                vendor.mobInteract(bob, InteractionHand.MAIN_HAND);
                var second = (MerchantMenu) bob.containerMenu;
                first.tryMoveItems(0);
                first.clicked(2, 0, ClickType.PICKUP, alice);
                alice.closeContainer();
                require(count(alice, ModItems.CREDITOS) == 1 && count(alice, ModItems.PACOCA) == 18,
                        "ordinary pickup charges and returns only unspent credit");
                require(second.stillValid(bob), "one buyer closing keeps other buyer's session valid");
                second.tryMoveItems(0);
                second.clicked(2, 0, ClickType.QUICK_MOVE, bob);
                bob.closeContainer();
                require(count(bob, ModItems.CREDITOS) == 0 && count(bob, ModItems.PACOCA) == 18,
                        "simultaneous buyer charges independently");

                alice.getInventory().clearContent();
                alice.getInventory().setItem(0, new ItemStack(ModItems.CREDITOS, 8));
                vendor.mobInteract(alice, InteractionHand.MAIN_HAND);
                var cancelled = (MerchantMenu) alice.containerMenu;
                cancelled.tryMoveItems(0);
                alice.closeContainer();
                require(count(alice, ModItems.CREDITOS) == 8 && count(alice, ModItems.PACOCA) == 0,
                        "closing without purchase refunds input only");

                // The original entity-based vanilla sound path must still work.
                var vanilla = new WanderingTrader(EntityType.WANDERING_TRADER, server.overworld());
                vanilla.setTradingPlayer(alice);
                vanilla.getOffers().clear();
                vanilla.getOffers().add(new MerchantOffer(new ItemStack(ModItems.CREDITOS, 8),
                        new ItemStack(ModItems.PACOCA, 18), 100, 0, 0));
                var vanillaMenu = new MerchantMenu(1, alice.getInventory(), vanilla);
                vanillaMenu.tryMoveItems(0);
                vanillaMenu.quickMoveStack(alice, 2);
                vanillaMenu.removed(alice);
                require(count(alice, ModItems.CREDITOS) == 0 && count(alice, ModItems.PACOCA) == 18,
                        "vanilla merchants still complete quick trades");
                verifyVerissimo(server, alice);
                Files.writeString(Path.of("result.txt"), "TRADE_REFUND_PASS");
                System.out.println("TRADE_REFUND_PASS");
            } catch (Throwable error) {
                error.printStackTrace();
                try { Files.writeString(Path.of("result.txt"), "TRADE_REFUND_FAIL " + error); }
                catch (Exception ignored) {}
            } finally {
                server.halt(false);
            }
        });
    }

    private static void verifyVerissimo(MinecraftServer server, ServerPlayer player) {
        var verissimo = ModEntities.VERISSIMO.create(server.overworld());
        verissimo.moveTo(player.getX(), player.getY(), player.getZ(), 0, 0);
        ((AttachmentTarget) player).setAttached(ModAttachments.COMPLETED_NPC_INTRODUCTIONS,
                java.util.List.of("verissimo"));
        var payments = new java.util.ArrayList<Item>();
        payments.add(ModItems.RELATORIO_DE_MISSAO);
        for (var element : java.util.List.of(ElementType.KNOWLEDGE, ElementType.ENERGY,
                ElementType.DEATH, ElementType.BLOOD)) payments.add(ModItems.elementalFlask(element));
        for (int offerIndex = 0; offerIndex < payments.size(); offerIndex++) {
            Item payment = payments.get(offerIndex);
            for (int amount : new int[]{1, payment.getDefaultInstance().getMaxStackSize()}) {
                player.getInventory().clearContent();
                player.getInventory().setItem(0, new ItemStack(payment, amount));
                require(verissimo.select(player, 1), "actual Verissimo trading entry point opens");
                var menu = (MerchantMenu) player.containerMenu;
                menu.setSelectionHint(offerIndex);
                menu.tryMoveItems(offerIndex);
                require(menu.getSlot(2).hasItem(), "Verissimo offer produces preview");
                menu.clicked(2, 0, ClickType.QUICK_MOVE, player);
                int reward = amount * (offerIndex == 0 ? 3 : 20);
                require(count(player, ModItems.CREDITOS) == reward, "Verissimo quick trade delivers paid credits");
                require(menu.getSlot(0).getItem().isEmpty() && menu.getSlot(1).getItem().isEmpty(),
                        "sold items removed before clicking empty input slots");
                menu.clicked(0, 0, ClickType.PICKUP, player);
                menu.clicked(1, 0, ClickType.PICKUP, player);
                require(menu.getCarried().isEmpty(), "empty payment slots cannot return sold items");
                int emptySlot = 3;
                while (emptySlot < menu.slots.size() && menu.getSlot(emptySlot).hasItem()) emptySlot++;
                require(emptySlot < menu.slots.size(), "test has an empty inventory slot");
                menu.clicked(emptySlot, 0, ClickType.PICKUP, player);
                player.closeContainer();
                require(count(player, payment) == 0 && count(player, ModItems.CREDITOS) == reward,
                        "clicking an empty inventory slot and closing cannot duplicate sold items");
                var loaded = player.getInventory().save(new net.minecraft.nbt.ListTag());
                player.getInventory().clearContent();
                player.getInventory().load(loaded);
                require(count(player, payment) == 0 && count(player, ModItems.CREDITOS) == reward,
                        "balances remain correct after saving and loading inventory");
            }
        }
        System.out.println("VERISSIMO_QUICK_MOVE_PASS 10 sequences across mission reports and four elemental flasks");
    }

    private static ServerPlayer player(MinecraftServer server, String name) {
        var player = new ServerPlayer(server, server.overworld(), new GameProfile(UUID.randomUUID(), name));
        player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player);
        return player;
    }

    private static int count(ServerPlayer player, Item item) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}
