package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.item.CommonFirearmItem;
import dev.espiral.arsenal.menu.UpgradeBenchMenu;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.ModificationType;
import dev.espiral.arsenal.system.WeaponData;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

public final class ItemCorrectionsServerProbe implements ModInitializer {
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            String result;
            try {
                var player = new ServerPlayer(server, server.overworld(), new GameProfile(UUID.randomUUID(), "ItemsProbe"));
                player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player);
                checkBench(player);
                checkReload(player);
                checkSeal(player);
                result = "PASS: bench compatibility, category-4 conversion, metadata and ammo, payment and repeated clicks; rifle reload timing, ammo consumption and interruption; seal disposal and normal item drops";
            } catch (Throwable failure) {
                failure.printStackTrace();
                result = "FAIL: " + failure;
            }
            try { Files.writeString(Path.of("result.txt"), result); }
            catch (Exception failure) { throw new RuntimeException(failure); }
            server.halt(false);
        });
    }

    private static void checkBench(ServerPlayer player) {
        var bench = new UpgradeBenchMenu(1, player.getInventory(), UpgradeBenchMenu.Kind.MODIFICATION);
        var shotgun = new ItemStack(ModItems.DOUBLE_BARREL_SHOTGUN);
        shotgun.setHoverName(Component.literal("Beta"));
        shotgun.getOrCreateTag().putInt("EspiralLoadedAmmo", 1);
        bench.getSlot(0).set(shotgun);
        bench.getSlot(1).set(new ItemStack(ModItems.METAL_PLATE, 4));
        player.giveExperienceLevels(30);
        bench.clickMenuButton(player, ModificationType.EXTENDED_MAGAZINE.ordinal());
        check(player.experienceLevel == 30 && bench.catalyst().getCount() == 4, "forbidden modification charged");
        bench.clickMenuButton(player, ModificationType.PRECISE.ordinal());
        bench.clickMenuButton(player, ModificationType.DANGEROUS.ordinal());
        check(WeaponData.category(shotgun) == 4 && player.experienceLevel == 10, "test weapon at category 4");
        var originalData = shotgun.getTag().copy();
        check(WeaponData.canAddModification(shotgun, ModificationType.SAW_BARREL), "can saw a category-4 weapon");
        bench.clickMenuButton(player, ModificationType.SAW_BARREL.ordinal());
        check(bench.weapon().is(ModItems.SAWED_OFF_SHOTGUN) && originalData.equals(bench.weapon().getTag())
                && WeaponData.category(bench.weapon()) == 4, "conversion preserves weapon data and category");
        check(player.experienceLevel == 0 && bench.catalyst().getCount() == 1, "conversion cost");
        player.giveExperienceLevels(10);
        bench.clickMenuButton(player, ModificationType.SAW_BARREL.ordinal());
        bench.clickMenuButton(player, ModificationType.EXTENDED_MAGAZINE.ordinal());
        check(player.experienceLevel == 10 && bench.catalyst().getCount() == 1, "sawed-off rejects both operations");
        bench.getSlot(0).set(new ItemStack(ModItems.RIFLE));
        check(!WeaponData.isModificationTarget(bench.weapon(), ModificationType.SAW_BARREL)
                && WeaponData.canAddModification(bench.weapon(), ModificationType.EXTENDED_MAGAZINE), "ordinary firearm compatibility");
        bench.getSlot(1).set(ItemStack.EMPTY);
        bench.getSlot(0).set(new ItemStack(ModItems.DOUBLE_BARREL_SHOTGUN));
        bench.clickMenuButton(player, ModificationType.SAW_BARREL.ordinal());
        check(player.experienceLevel == 10 && bench.weapon().is(ModItems.DOUBLE_BARREL_SHOTGUN), "no plate, no conversion");
    }

    private static void checkReload(ServerPlayer player) {
        var gun = (CommonFirearmItem)ModItems.RIFLE;
        var rifle = new ItemStack(gun);
        player.setItemInHand(InteractionHand.MAIN_HAND, rifle);
        var ammo = gun.ammoType().item();
        player.getInventory().add(new ItemStack(ammo, 3));
        check(gun.beginReload(player, rifle), "begin reload");
        long start = player.level().getGameTime();
        for (int tick = 1; tick <= 25; tick++) {
            player.server.getWorldData().overworldData().setGameTime(start + tick);
            gun.inventoryTick(rifle, player.level(), player, 0, true);
            check(gun.getLoadedAmmo(rifle) == tick / 10 && player.getInventory().countItem(ammo) == 3 - tick / 10,
                    "one round per ten ticks at tick " + tick);
        }
        gun.inventoryTick(rifle, player.level(), player, 0, false);
        check(!gun.isReloading(rifle) && gun.getLoadedAmmo(rifle) == 2, "partial reload retained");
        check(gun.beginReload(player, rifle), "resume reload");
        for (int tick = 26; tick <= 35; tick++) {
            player.server.getWorldData().overworldData().setGameTime(start + tick);
            gun.inventoryTick(rifle, player.level(), player, 0, true);
        }
        check(!gun.isReloading(rifle) && gun.getLoadedAmmo(rifle) == 3 && player.getInventory().countItem(ammo) == 0,
                "stops when reserve is empty");
    }

    private static void checkSeal(ServerPlayer player) {
        player.moveTo(0.5, 80, 0.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SELO_COMUNIDADE));
        player.drop(false);
        check(player.getMainHandItem().isEmpty(), "seal removed from hand");
        check(player.drop(new ItemStack(ModItems.SELO_COMUNIDADE), true) == null, "inventory drop");
        check(player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3),
                item -> item.getItem().is(ModItems.SELO_COMUNIDADE)).isEmpty(), "no collectible seal");
        check(player.drop(new ItemStack(Items.APPLE), false) != null, "ordinary item still drops");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
