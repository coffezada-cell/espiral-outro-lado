package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.item.*;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.*;
import dev.espiral.arsenal.network.AmmoProjectileVisuals;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import java.nio.file.*;
import java.util.*;

public final class Weapons13ServerProbe implements ModInitializer {
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            String result;
            try {
                var level = server.overworld();
                level.getChunkAt(new BlockPos(0, 150, 0));
                var p = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "Weapons13QA"));
                p.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), p);
                p.setGameMode(GameType.SURVIVAL);
                p.moveTo(.5, 150, .5, 0, 0);
                var b = (BateBuchaItem) ModItems.BATE_BUCHA;
                var gun = equip(p, ModItems.BATE_BUCHA);
                check(!b.beginReload(p, gun), "cannot load without powder");
                p.getInventory().add(new ItemStack(Items.GUNPOWDER, 16));
                check(b.beginReload(p, gun) && !b.beginReload(p, gun), "one reload at a time");
                tick(p, gun, 32, true);
                check(b.reloadStage(gun) == BateBuchaItem.POUR && b.powder(gun) == 0, "32 ticks preparing");
                tick(p, gun, 10, true);
                check(b.powder(gun) == 1 && p.getInventory().countItem(Items.GUNPOWDER) == 15, "10 ticks per powder");
                b.reloadInput(p, gun, false);
                check(b.reloadStage(gun) == BateBuchaItem.RAM, "release starts ram");
                tick(p, gun, 39, false);
                check(b.getLoadedAmmo(gun) == 0, "cannot fire before ram ends");
                b.fire(p, InteractionHand.MAIN_HAND, gun);
                check(b.powder(gun) == 1, "firing does not interrupt ram");
                tick(p, gun, 1, false);
                check(!b.isReloading(gun) && b.getLoadedAmmo(gun) == 1 && b.shotRange(gun) == 17, "loaded single charge, increased range");
                var cow = EntityType.COW.create(level);
                cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
                cow.setHealth(500); cow.moveTo(.5, 150.6, 1.3, 0, 0); level.addFreshEntity(cow);
                b.fire(p, InteractionHand.MAIN_HAND, gun);
                float damage = 500 - cow.getHealth();
                check(Math.abs(damage - 7.5) < .02 || Math.abs(damage - 11.25) < .02, "single projectile deals 7.5 base, got " + damage);
                check(b.getLoadedAmmo(gun) == 0 && b.powder(gun) == 0, "firing clears charge");
                cow.discard();
                p.getCooldowns().removeCooldown(b);
                check(b.beginReload(p, gun), "second reload");
                tick(p, gun, 32 + 12 * 10, true);
                check(b.powder(gun) == 12 && b.reloadStage(gun) == BateBuchaItem.RAM, "holding capped at twelve");
                tick(p, gun, 40, true);
                check(b.getLoadedAmmo(gun) == 1 && b.shotRange(gun) == 50, "maximum range and charge");
                check(p.getInventory().countItem(Items.GUNPOWDER) == 7, "exactly nine powders consumed across reloads");
                check(WeaponData.category(gun) == 0 && WeaponData.element(gun) == null, "category zero ordinary weapon");
                check(!WeaponData.isModificationTarget(gun, ModificationType.EXTENDED_MAGAZINE), "single charge stays single");
                // Switching slots preserves powder already paid, but never completes the interrupted reload.
                gun = equip(p, ModItems.BATE_BUCHA);
                b.beginReload(p, gun); tick(p, gun, 42, true);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                b.inventoryTick(gun, level, p, 1, false);
                check(!b.isReloading(gun) && b.getLoadedAmmo(gun) == 0 && b.powder(gun) == 1, "switch cancels, preserves paid powder");
                p.setItemInHand(InteractionHand.MAIN_HAND, gun);
                b.beginReload(p, gun); tick(p, gun, 33, false);
                check(b.reloadStage(gun) == BateBuchaItem.RAM, "expired heartbeat cannot keep pouring");
                tick(p, gun, 40, false);
                check(b.getLoadedAmmo(gun) == 1 && b.powder(gun) == 1, "paid powder reused without duplication");
                // Signal gun accepts exactly the two specified ammunition types.
                var flare = (CommonFirearmItem) ModItems.SIGNAL_FLARE;
                for (var ammo : List.of(Items.FIREWORK_ROCKET, ModItems.FLARE_CARTRIDGE)) {
                    gun = equip(p, ModItems.SIGNAL_FLARE);
                    p.getInventory().clearContent(); p.setItemInHand(InteractionHand.MAIN_HAND, gun);
                    p.getInventory().add(new ItemStack(ammo, 2));
                    check(flare.beginReload(p, gun), "flare starts with " + ammo);
                    tick(p, gun, 39, false);
                    check(flare.getLoadedAmmo(gun) == 0 && p.getInventory().countItem(ammo) == 2, "ammo consumed only at completion");
                    tick(p, gun, 1, false);
                    check(flare.getLoadedAmmo(gun) == 1 && p.getInventory().countItem(ammo) == 1, "40-tick single round reload");
                    cow = EntityType.COW.create(level); cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
                    cow.setHealth(500); cow.moveTo(.5,150.6,1.3,0,0); level.addFreshEntity(cow);
                    flare.fire(p, InteractionHand.MAIN_HAND, gun);
                    damage = 500 - cow.getHealth();
                    check(Math.abs(damage - 26) < .02 || Math.abs(damage - 39) < .02, "flare damage, got " + damage);
                    check(flare.getLoadedAmmo(gun) == 0, "flare consumes one charge");
                    cow.discard();
                }
                gun = equip(p, ModItems.SIGNAL_FLARE); p.getInventory().clearContent();
                p.setItemInHand(InteractionHand.MAIN_HAND, gun);
                for (var ammo : List.of(ModItems.SHELL, ModItems.SHORT_AMMO, ModItems.LONG_AMMO, Items.GUNPOWDER))
                    p.getInventory().add(new ItemStack(ammo));
                check(!flare.beginReload(p, gun), "reject conventional ammunition");
                check(!WeaponData.isModificationTarget(gun, ModificationType.EXTENDED_MAGAZINE)
                        && flare.magazineSize(gun) == 1 && WeaponData.category(gun) == 0, "flare category/capacity/modification restriction");
                check(AmmoProjectileVisuals.Style.forWeapon(gun) == AmmoProjectileVisuals.Style.FLARE, "flare visual");
                // Craft grid exactly matches the supplied compass positions.
                var menu = new net.minecraft.world.inventory.AbstractContainerMenu(null, -1) {
                    public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int slot) { return ItemStack.EMPTY; }
                    public boolean stillValid(net.minecraft.world.entity.player.Player player) { return true; }
                };
                var grid = new net.minecraft.world.inventory.TransientCraftingContainer(menu, 3, 3);
                for (int slot : new int[]{0,1,2}) grid.setItem(slot, new ItemStack(Items.IRON_INGOT));
                grid.setItem(4, new ItemStack(Items.TRIPWIRE_HOOK));
                var recipe = server.getRecipeManager().byKey(dev.espiral.arsenal.EspiralArsenal.id("bate_bucha")).orElseThrow();
                var shaped = (net.minecraft.world.item.crafting.ShapedRecipe) recipe;
                for (var wood : List.of(Items.OAK_LOG, Items.MANGROVE_LOG, Items.CRIMSON_STEM)) {
                    grid.setItem(5, new ItemStack(wood));
                    check(shaped.matches(grid,level) && shaped.assemble(grid,level.registryAccess()).is(ModItems.BATE_BUCHA), "craft with " + wood);
                }
                grid.setItem(8,new ItemStack(Items.STONE));
                check(!shaped.matches(grid,level), "reject incorrect craft");
                result = "PASS: Bate-bucha 32/10/40-tick stages, R release/hold/timeout, 12-powder cap, range 17-50, single 7.5-damage projectile, consumption and interruption; flare 40-tick reload, 26 damage, both ammunition types and rejection of other ammo, single charge and extended magazine blocked.";
            } catch (Throwable error) { error.printStackTrace(); result = "FAIL: " + error; }
            try { Files.writeString(Path.of("result.txt"), result); } catch (Exception error) { throw new RuntimeException(error); }
            System.out.println(result); server.halt(false);
        });
    }
    private static ItemStack equip(ServerPlayer p, Item item) {
        p.stopUsingItem(); p.getCooldowns().removeCooldown(item);
        var stack = new ItemStack(item); p.setItemInHand(InteractionHand.MAIN_HAND, stack); return stack;
    }
    private static void tick(ServerPlayer p, ItemStack stack, int ticks, boolean hold) {
        var gun = (CommonFirearmItem) stack.getItem();
        for (int n=0;n<ticks;n++) {
            p.server.getWorldData().overworldData().setGameTime(p.level().getGameTime()+1);
            if (gun instanceof BateBuchaItem b && hold) b.reloadInput(p, stack, true);
            gun.inventoryTick(stack, p.level(), p, p.getInventory().selected, true);
        }
    }
    private static void check(boolean ok,String message) { if (!ok) throw new AssertionError(message); }
}
