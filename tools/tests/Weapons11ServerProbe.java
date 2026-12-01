package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.entity.OrderNpcKind;
import dev.espiral.arsenal.item.*;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.util.RandomSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

public final class Weapons11ServerProbe implements ModInitializer {
    @Override public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() != 1) return;
            String result;
            try {
                ServerPlayer player = new ServerPlayer(server, server.overworld(),
                        new GameProfile(UUID.randomUUID(), "Weapons11"));
                player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player);
                player.moveTo(0.5, 140, 0.5, 0, 0);
                player.setYHeadRot(0);
                checkMeleeAndTrades(player);
                checkNewWeapons(player);
                checkGlaive(player);
                checkGun(player, ModItems.AK47, 9, 13, 6, 16, 48, CommonAmmoType.LONG);
                checkGun(player, ModItems.UZI, 5, 5, 4, 4, 40, CommonAmmoType.SHORT);
                for (Item item : List.of(ModItems.DOUBLE_BARREL_SHOTGUN, ModItems.SAWED_OFF_SHOTGUN)) {
                    checkShotgun(player, item);
                }
                checkShotgun(player, ModItems.SHOTGUN);
                checkLegacy(player);
                result = "PASS: 1911 stats, reload, critical stacks/cost/expiry, Machete wood speed/durability, brass knuckles and Ivete prices; category-0 melee stats, two-credit Ivete offers, Glaive dash/bonus/price, AK47/Uzi damage and cadence, "
                        + "8/16/7 pellet hits, per-target ritual bonus, magazine consumption, one-shell fallback, "
                        + "reload duration and offhand protection; existing Fuzil and Revolver behavior.";
            } catch (Throwable error) {
                error.printStackTrace();
                result = "FAIL: " + error;
            }
            System.out.println(result);
            try { Files.writeString(Path.of("result.txt"), result); }
            catch (Exception error) { throw new RuntimeException(error); }
            server.halt(false);
        });
    }

    private static ItemStack equip(ServerPlayer player, Item item, int loaded, boolean aiming) {
        player.stopUsingItem();
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.getCooldowns().removeCooldown(item);
        ItemStack stack = new ItemStack(item);
        stack.getOrCreateTag().putInt("EspiralLoadedAmmo", loaded);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        if (aiming) item.use(player.level(), player, InteractionHand.MAIN_HAND);
        return stack;
    }

    private static Cow target(ServerPlayer player) {
        Cow cow = EntityType.COW.create(player.level());
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        cow.setHealth(500);
        cow.moveTo(player.getX(), player.getY() + 0.6, player.getZ() + 0.8, 0, 0);
        player.serverLevel().addFreshEntity(cow);
        return cow;
    }

    private static void checkDamage(float actual, float expected, String label) {
        require(Math.abs(actual - expected) < 0.02 || Math.abs(actual - expected * 1.5) < 0.02,
                label + " expected base " + expected + ", got " + actual);
    }

    private static void checkMeleeAndTrades(ServerPlayer player) {
        var offers = NpcTrades.create(OrderNpcKind.IVETE, 1, RandomSource.create(3), false);
        for (Item item : List.of(ModItems.MACHETE, ModItems.POCKET_KNIFE)) {
            var stack = new ItemStack(item);
            boolean machete = item == ModItems.MACHETE;
            require(Math.abs(DamageCalculator.itemAttributeValue(stack, Attributes.ATTACK_DAMAGE, 1)
                    - (machete ? 6 : 5)) < 0.001, "melee damage");
            require(Math.abs(DamageCalculator.itemAttributeValue(stack, Attributes.ATTACK_SPEED, 4)
                    - (machete ? 1.7 : 1.9)) < 0.001, "melee attack speed");
            require(WeaponData.element(stack) == null && WeaponData.category(stack) == 0, "melee category and element");
            require(offers.stream().anyMatch(offer -> offer.getResult().is(item)
                    && offer.getBaseCostA().is(ModItems.CREDITOS) && offer.getBaseCostA().getCount() == 2), "Ivete price");
        }
    }

    private static void checkNewWeapons(ServerPlayer player) throws ReflectiveOperationException {
        var offers = NpcTrades.create(OrderNpcKind.IVETE, 1, RandomSource.create(3), false);
        for (Item item : List.of(ModItems.WOOD_MACHETE, ModItems.BRASS_KNUCKLES, ModItems.PISTOL_1911)) {
            int price = item == ModItems.PISTOL_1911 ? 4 : 2;
            require(offers.stream().anyMatch(o -> o.getResult().is(item) && o.getBaseCostA().is(ModItems.CREDITOS)
                    && o.getBaseCostA().getCount() == price), "Ivete offer " + item);
        }
        for (Item item : List.of(ModItems.WOOD_MACHETE, ModItems.BRASS_KNUCKLES)) {
            var stack = new ItemStack(item);
            boolean machete = item == ModItems.WOOD_MACHETE;
            require(Math.abs(DamageCalculator.itemAttributeValue(stack, Attributes.ATTACK_DAMAGE, 1)
                    - (machete ? 6 : 4)) < .001, "new melee damage " + item);
            require(Math.abs(DamageCalculator.itemAttributeValue(stack, Attributes.ATTACK_SPEED, 4)
                    - (machete ? 1.6 : 1.9)) < .001, "new melee speed " + item);
            require(WeaponData.category(stack) == 0 && WeaponData.element(stack) == null, "new melee category");
            var attributes = Class.forName("net.bettercombat.logic.WeaponRegistry").getMethod("getAttributes", ItemStack.class).invoke(null, stack);
            require(attributes != null && (machete ? "cutlass" : "fist").equals(attributes.getClass().getMethod("category").invoke(attributes)),
                    "Better Combat preset " + item);
            Object[] attacks = (Object[]) attributes.getClass().getMethod("attacks").invoke(attributes);
            for (var attack : attacks) require(attack.getClass().getMethod("animation").invoke(attack) != null, "missing melee clip");
            if (machete) {
                var log = net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState();
                require(stack.getMaxDamage() == 648 && stack.getDestroySpeed(log) == Items.IRON_AXE.getDefaultInstance()
                        .getDestroySpeed(log), "machete durability and wood speed");
                stack.mineBlock(player.level(), log, player.blockPosition(), player);
                require(stack.getDamageValue() == 1, "durability consumed by chopping wood");
            }
        }
        var stack = equip(player, ModItems.PISTOL_1911, 8, false);
        var gun = (CommonFirearmItem) stack.getItem();
        require(WeaponData.category(stack) == 1 && gun.damage() == 12 && gun.magazineSize() == 8
                && gun.range() == 20 && gun.shotIntervalTicks() == 24, "1911 stats");
        EffortManager.set(player, 100, 100);
        long now = player.level().getGameTime();
        for (int i = 0; i < 5; i++) WeaponAbility.activate(player);
        require(WeaponAbility.PISTOL_1911.stacks(stack, now + 59) == 4 && EffortManager.getCurrent(player) == 84,
                "1911 critical cap and cost");
        require(WeaponAbility.PISTOL_1911.stacks(stack, now + 60) == 0, "1911 critical expiry");
        var cow = target(player);
        gun.fire(player, InteractionHand.MAIN_HAND, stack);
        checkDamage(500 - cow.getHealth(), 12, "1911 shot");
        require(gun.getLoadedAmmo(stack) == 7, "1911 uses one cartridge");
        cow.discard();
        reload(player, ModItems.PISTOL_1911, 40, 8);
    }

    private static void checkGlaive(ServerPlayer player) {
        var stack = equip(player, ModItems.GLAIVE, 0, false);
        EffortManager.set(player, 100, 100);
        WeaponAbility.activate(player);
        require(EffortManager.getCurrent(player) == 100, "dash without target is free");
        require(WeaponData.category(stack) == 2 && WeaponData.element(stack) == null, "Glaive category");
        require(DamageCalculator.itemAttributeValue(stack, Attributes.ATTACK_DAMAGE, 1) == 8, "Glaive damage");
        require(DamageCalculator.itemAttributeValue(stack, Attributes.ATTACK_SPEED, 4) == 1.5, "Glaive speed");
        var offers = NpcTrades.create(OrderNpcKind.IVETE, 1, RandomSource.create(3), false);
        require(offers.stream().anyMatch(o -> o.getResult().is(ModItems.GLAIVE)
                && o.getBaseCostA().is(ModItems.CREDITOS) && o.getBaseCostA().getCount() == 6), "Glaive price");
        Cow cow = target(player);
        cow.moveTo(player.getX(),player.getY()+0.6,player.getZ()+5,0,0);
        var barrier = new net.minecraft.core.BlockPos(0,141,2);
        player.serverLevel().setBlockAndUpdate(barrier, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        WeaponAbility.activate(player);
        require(EffortManager.getCurrent(player) == 100, "dash cannot target through blocks");
        player.serverLevel().removeBlock(barrier, false);
        WeaponAbility.activate(player);
        require(EffortManager.getCurrent(player) == 98, "dash costs 2 PE");
        require(player.getDeltaMovement().z > 1 && Math.abs(player.getDeltaMovement().x) < 0.001, "dash faces target");
        WeaponAbility.activate(player);
        require(EffortManager.getCurrent(player) == 98, "dash cannot stack");
        require(WeaponAbility.damageBonus(stack, player.level().getGameTime()) == 2, "dash adds next-hit bonus");
        player.getRandom().setSeed(123);
        WeaponAbility.meleeHit(player, cow, player.damageSources().playerAttack(player), 8);
        checkDamage(500-cow.getHealth(),10,"Glaive enhanced hit");
        require(WeaponAbility.damageBonus(stack, player.level().getGameTime()) == 0,"dash charge consumed");
        cow.discard();
        player.setDeltaMovement(0,0,0);
    }

    private static void checkGun(ServerPlayer player, Item item, float hip, float aimed,
                                  int hipInterval, int aimedInterval, int reload, CommonAmmoType ammo) {
        CommonFirearmItem gun = (CommonFirearmItem) item;
        require(gun.automatic() && gun.magazineSize() == 30 && gun.ammoType() == ammo, "automatic magazine " + item);
        require(gun.reloadTicks() == reload, "reload configuration " + item);
        for (boolean aiming : new boolean[]{false, true}) {
            ItemStack stack = equip(player, item, 2, aiming);
            require(WeaponData.category(stack) == 2 && WeaponData.element(stack) == null, "gun category " + item);
            Cow cow = target(player);
            gun.fire(player, InteractionHand.MAIN_HAND, stack);
            checkDamage(500 - cow.getHealth(), aiming ? aimed : hip, "gun hit " + item);
            require(gun.getLoadedAmmo(stack) == 1, "one round " + item);
            int expected = aiming ? aimedInterval : hipInterval;
            require(gun.shotIntervalTicks(aiming) == expected, "cadence configuration");
            for (int i = 0; i < expected; i++) {
                require(player.getCooldowns().isOnCooldown(item), "cadence still active at " + i);
                player.getCooldowns().tick();
            }
            require(!player.getCooldowns().isOnCooldown(item), "cadence ends");
            cow.discard();
        }
        reload(player, item, reload, 30);
    }

    private static void checkShotgun(ServerPlayer player, Item item) {
        CommonFirearmItem gun = (CommonFirearmItem) item;
        boolean common = item == ModItems.SHOTGUN;
        for (boolean aiming : new boolean[]{false, true}) {
            for (int loaded : new int[]{1, 2}) {
                ItemStack stack = equip(player, item, loaded, aiming);
                int pellets = common ? 7 : (!aiming && loaded == 2 ? 16 : 8);
                int cost = common ? 1 : (!aiming && loaded == 2 ? 2 : 1);
                float damage = common ? 2.5F : item == ModItems.SAWED_OFF_SHOTGUN
                        ? (pellets == 16 ? 3 : 3.5F) : (pellets == 16 ? 2.5F : 3);
                require(gun.pelletCount(stack, aiming) == pellets, "pellet count");
                require(gun.roundsPerShot(stack, player.level().getGameTime(), aiming) == cost, "shell cost");
                Cow cow = target(player);
                WeaponData.applyTemporaryRitualElement(stack, ElementType.BLOOD, player.level().getGameTime() + 400);
                gun.fire(player, InteractionHand.MAIN_HAND, stack);
                float actual = 500 - cow.getHealth();
                float base = pellets * damage;
                require(Math.abs(actual - (base + 2)) < 0.02 || Math.abs(actual - (base * 1.5 + 2)) < 0.02,
                        "pellets and ritual applied once " + item + " aim=" + aiming + " got=" + actual);
                require(gun.getLoadedAmmo(stack) == loaded - cost, "consumed shells " + item);
                cow.discard();
            }
        }
        if (!common) {
            reload(player, item, 20, 2);
            ItemStack stack = equip(player, item, 2, false);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            item.use(player.level(), player, InteractionHand.MAIN_HAND);
            require(!FirearmController.isAiming(player) && FirearmController.hidesOffhand(player), "offhand blocks aim");
            gun.fire(player, InteractionHand.OFF_HAND, stack);
            require(gun.getLoadedAmmo(stack) == 2, "offhand fire rejected");
            gun.fire(player, InteractionHand.MAIN_HAND, stack);
            require(gun.getLoadedAmmo(stack) == 0, "hip fire still consumes both shells");
        }
    }

    private static void reload(ServerPlayer player, Item item, int ticks, int loaded) {
        var gun = (CommonFirearmItem) item;
        ItemStack stack = equip(player, item, 0, false);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.getInventory().add(new ItemStack(gun.ammoType().item(), loaded));
        require(gun.beginReload(player, stack), "begin reload " + item);
        long now = player.level().getGameTime();
        for (int tick = 1; tick <= ticks; tick++) {
            player.server.getWorldData().overworldData().setGameTime(now + tick);
            gun.inventoryTick(stack, player.level(), player, 0, true);
            require(gun.getLoadedAmmo(stack) == (tick < ticks ? 0 : loaded), "reload completion " + item);
        }
        require(!gun.isReloading(stack), "reload state cleared");
    }

    private static void checkLegacy(ServerPlayer player) {
        CommonFirearmItem fuzil = (CommonFirearmItem) ModItems.ASSAULT_RIFLE;
        var fuzilStack = new ItemStack(fuzil);
        require(fuzil.shotDamage(fuzilStack, 0, false) == 8 && fuzil.shotDamage(fuzilStack, 0, true) == 12,
                "Fuzil damage preserved");
        require(fuzil.shotIntervalTicks(false) == 4 && fuzil.shotIntervalTicks(true) == 14, "Fuzil cadence");
        var stack = equip(player, ModItems.REVOLVER, 3, false);
        EffortManager.set(player, 100, 100);
        WeaponAbility.activate(player);
        var gun = (CommonFirearmItem) stack.getItem();
        gun.fire(player, InteractionHand.MAIN_HAND, stack);
        require(gun.getLoadedAmmo(stack) == 1, "Revolver double shot");
        require(gun.shotDamage(stack, player.level().getGameTime(), false) == 12, "Revolver last round");
        stack.getOrCreateTag().putInt("EspiralLoadedAmmo", 2);
        player.server.getWorldData().overworldData().setGameTime(player.level().getGameTime() + 80);
        require(gun.roundsPerShot(stack, player.level().getGameTime(), false) == 1, "Revolver charge expires");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
