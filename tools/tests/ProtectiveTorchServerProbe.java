package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.entity.AfogadoEntity;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.registry.ModEntities;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Dedicated-server test mod entry point, excluded from the distributed JAR. */
public final class ProtectiveTorchServerProbe implements ModInitializer {
    @Override public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            String result;
            try {
                ServerLevel level = server.overworld();
                BlockPos origin = level.getSharedSpawnPos().offset(3, 2, 3);
                ServerPlayer player = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "TorchProbe"));
                player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player);
                player.moveTo(origin.getX() + 2, origin.getY(), origin.getZ(), 0, 0);
                level.addNewPlayer(player);
                require(ModBlocks.PROTECTIVE_TORCH.asItem() == ModBlocks.PROTECTIVE_TORCH_ITEM, "ground item mapping");
                require(ModBlocks.WALL_PROTECTIVE_TORCH.asItem() == ModBlocks.PROTECTIVE_TORCH_ITEM, "wall item mapping");
                BlockPos flamePos = origin.offset(-2, 0, 0);
                BlockState flame = ModBlocks.PROTECTIVE_FLAME.defaultBlockState();
                level.setBlockAndUpdate(flamePos.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(flamePos, flame);
                BlockHitResult flameHit = new BlockHitResult(Vec3.atCenterOf(flamePos), Direction.UP, flamePos, false);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                flame.use(level, player, InteractionHand.MAIN_HAND, flameHit);
                require(player.getMainHandItem().is(ModBlocks.PROTECTIVE_TORCH_ITEM), "single stick transforms in hand");
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK, 3));
                int before = torches(player);
                flame.use(level, player, InteractionHand.MAIN_HAND, flameHit);
                require(player.getMainHandItem().getCount() == 2 && torches(player) == before + 1, "stack consumes only one stick");
                player.getAbilities().instabuild = true;
                before = torches(player);
                flame.use(level, player, InteractionHand.MAIN_HAND, flameHit);
                require(player.getMainHandItem().getCount() == 2 && torches(player) == before + 1, "creative preserves the stick");
                player.getAbilities().instabuild = false;
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STICK));
                flame.use(level, player, InteractionHand.OFF_HAND, flameHit);
                require(player.getOffhandItem().is(ModBlocks.PROTECTIVE_TORCH_ITEM), "off-hand conversion");
                player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                require(level.getBlockState(flamePos).is(ModBlocks.PROTECTIVE_FLAME), "craft does not consume the flame");

                // Exercise the actual standing/wall BlockItem placement, not direct block assignment.
                level.setBlockAndUpdate(origin.below(), Blocks.STONE.defaultBlockState());
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.PROTECTIVE_TORCH_ITEM));
                BlockHitResult floorHit = new BlockHitResult(Vec3.atCenterOf(origin.below()).add(0, 0.5, 0),
                        Direction.UP, origin.below(), false);
                ModBlocks.PROTECTIVE_TORCH_ITEM.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, floorHit));
                require(level.getBlockState(origin).is(ModBlocks.PROTECTIVE_TORCH), "standing placement");
                BlockPos support = origin.offset(5, 0, 0);
                level.setBlockAndUpdate(support, Blocks.STONE.defaultBlockState());
                player.moveTo(support.getX() + 2.5, support.getY(), support.getZ() + 0.5, 90, 0);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.PROTECTIVE_TORCH_ITEM));
                BlockHitResult wallHit = new BlockHitResult(Vec3.atCenterOf(support).add(0.5, 0, 0), Direction.EAST, support, false);
                ModBlocks.PROTECTIVE_TORCH_ITEM.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, wallHit));
                BlockPos wallPos = support.east();
                BlockState wall = level.getBlockState(wallPos);
                require(wall.is(ModBlocks.WALL_PROTECTIVE_TORCH) && wall.getValue(WallTorchBlock.FACING) == Direction.EAST,
                        "wall placement and facing");
                for (BlockPos pos : new BlockPos[]{origin, wallPos}) {
                    var state = level.getBlockState(pos);
                    require(state.getLightEmission() == 15, "light level");
                    require(level.getBlockTicks().hasScheduledTick(pos, state.getBlock()), "protection scheduled on placement");
                    require(Block.getDrops(state, level, pos, null).stream().anyMatch(s -> s.is(ModBlocks.PROTECTIVE_TORCH_ITEM)),
                            "both orientations drop the same torch");
                    var monster = ModEntities.BLOOD_ZOMBIE.create(level);
                    monster.setNoAi(true);
                    monster.moveTo(pos.getX() + 2.0, pos.getY(), pos.getZ() + 0.5, 0, 0);
                    level.addFreshEntity(monster);
                    state.getBlock().tick(state, level, pos, level.random);
                    require(monster.hasEffect(ModEffects.FRIGHTENED), "placed torch protects like the flame");
                    monster.tickCount = 20;
                    float health = monster.getHealth();
                    state.getBlock().entityInside(state, level, pos, monster);
                    require(monster.isOnFire() && monster.getHealth() < health, "same contact fire damage as the flame");
                    monster.discard();
                }

                for (boolean crawling : new boolean[]{false, true}) {
                    AfogadoEntity mob = (crawling ? ModEntities.CRAWLING_AFOGADO : ModEntities.AFOGADO).create(level);
                    mob.setNoAi(true);
                    mob.setNoGravity(true);
                    mob.moveTo(origin.getX() + 0.5, origin.getY() + 3, origin.getZ() + 0.5, 0, 0);
                    level.addFreshEntity(mob);
                    for (InteractionHand hand : InteractionHand.values()) {
                        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                        player.setItemInHand(hand, new ItemStack(ModBlocks.PROTECTIVE_TORCH_ITEM));
                        player.moveTo(mob.getX() + 2.5, mob.getY(), mob.getZ(), 0, 0);
                        pulse(mob);
                        require(mob.hasEffect(ModEffects.FRIGHTENED), "held torch frightens each variant in either hand");
                        mob.removeEffect(ModEffects.FRIGHTENED);
                        player.moveTo(mob.getX() + 3.25, mob.getY(), mob.getZ(), 0, 0);
                        pulse(mob);
                        require(!mob.hasEffect(ModEffects.FRIGHTENED), "held radius ends at three blocks");
                    }
                    mob.discard();
                }
                // Full inventory still yields exactly one torch and consumes exactly one stick.
                player.moveTo(origin.getX(), origin.getY() + 3, origin.getZ(), 0, 0);
                for (int slot = 0; slot < 36; slot++) player.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK, 2));
                player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                before = droppedTorches(level, player);
                flame.use(level, player, InteractionHand.MAIN_HAND, flameHit);
                require(player.getMainHandItem().getCount() == 1 && droppedTorches(level, player) == before + 1,
                        "full-inventory conversion drops one torch without loss/duplication");
                result = "PASS: conversion (single/stack/offhand/creative/full inventory), actual floor/wall placement, light/drops, scheduled protection, fire contact and held fear for both Afogados at 2.5 but not 3.25 blocks";
            } catch (Throwable failure) {
                failure.printStackTrace();
                result = "FAIL: " + failure;
            }
            System.out.println(result);
            try { Files.writeString(Path.of(System.getProperty("espiral.probe.result")), result); }
            catch (Exception failure) { throw new RuntimeException(failure); }
            server.halt(false);
        });
    }
    private static void pulse(AfogadoEntity entity) {
        for (int tick = 0; tick < 12; tick++) { entity.tickCount = tick; entity.tick(); }
    }
    private static int torches(ServerPlayer player) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            var stack = player.getInventory().getItem(slot);
            if (stack.is(ModBlocks.PROTECTIVE_TORCH_ITEM)) count += stack.getCount();
        }
        return count;
    }
    private static int droppedTorches(ServerLevel level, ServerPlayer player) {
        return level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3)).stream()
                .filter(item -> item.getItem().is(ModBlocks.PROTECTIVE_TORCH_ITEM)).mapToInt(item -> item.getItem().getCount()).sum();
    }
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
