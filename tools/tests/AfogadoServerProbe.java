package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.AfogadoEntity;
import dev.espiral.arsenal.entity.DeadSludgeSkeletonEntity;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.system.NexSystem;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Isolated dedicated-server probe; loaded only by the temporary test mod, never shipped. */
public final class AfogadoServerProbe implements ModInitializer {
    @Override public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            String result;
            try {
                var level = server.overworld();
                var player = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "AfogadoProbe"));
                var playerData = (AttachmentTarget) player;
                // Keep the fake player at the cap: no progression/chat packets need a connection.
                playerData.setAttached(ModAttachments.NEX_V2_KILLS, 682);
                for (boolean crawling : new boolean[]{false, true}) {
                    var type = crawling ? ModEntities.CRAWLING_AFOGADO : ModEntities.AFOGADO;
                    AfogadoEntity mob = type.create(level);
                    require(mob != null, "registered entity factory");
                    require(mob.getMaxHealth() == (crawling ? 50 : 40), "live entity health");
                    require(mob.getArmorValue() == (crawling ? 14 : 8), "live entity armor");
                    mob.setTextureVariant(1);
                    CompoundTag saved = new CompoundTag();
                    require(mob.save(saved), "entity saved");
                    AfogadoEntity loaded = type.create(level);
                    loaded.load(saved);
                    require(loaded.textureVariant() == 1 && loaded.isCrawling() == crawling, "skin/type round-trip");
                    require(loaded.getMaxHealth() == (crawling ? 50 : 40), "health after load");
                    require(playerData.getAttachedOrCreate(ModAttachments.AFOGADO_NEX_KILLS) == 0,
                            "cap counter starts empty before a death");
                    var remainsType = crawling ? ModEntities.DEAD_CRAWLING_AFOGADO : ModEntities.DEAD_AFOGADO;
                    DeadSludgeSkeletonEntity remains = remainsType.create(level);
                    require(remains != null && remains.isAfogado(), "afogado remains factory");
                    remains.setAfogadoTexture(1);
                    CompoundTag remainsTag = new CompoundTag();
                    require(remains.save(remainsTag), "remains saved");
                    var loadedRemains = remainsType.create(level);
                    loadedRemains.load(remainsTag);
                    require(loadedRemains.afogadoTexture() == 1 && loadedRemains.isAfogado(), "remains skin round-trip");
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.PROTECTIVE_TORCH));
                    player.moveTo(loaded.getX() + 1, loaded.getY(), loaded.getZ(), 0, 0);
                    require(AfogadoEntity.holdsProtectiveTorch(player), "main-hand protection tag loaded");
                    loaded.setTarget(player);
                    require(loaded.getTarget() == null, "protected player not attacked");
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModBlocks.PROTECTIVE_TORCH));
                    require(AfogadoEntity.holdsProtectiveTorch(player), "off-hand protection");
                    player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                    require(!AfogadoEntity.holdsProtectiveTorch(player), "empty hands do not frighten");
                    var run = AfogadoEntity.class.getDeclaredMethod("mayRun");
                    run.setAccessible(true);
                    require((boolean) run.invoke(loaded) != crawling, "crawler never runs");
                }
                for (int kill = 0; kill < 25; kill++) {
                    var type = kill % 2 == 0 ? ModEntities.AFOGADO : ModEntities.CRAWLING_AFOGADO;
                    NexSystem.recordParanormalKill(player, type.create(level));
                    require(playerData.getAttachedOrCreate(ModAttachments.AFOGADO_NEX_KILLS) == Math.min(10, kill + 1),
                            "combined budget must stop exactly after ten finalizations");
                }
                var second = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "OtherProbe"));
                require(((AttachmentTarget) second).getAttachedOrCreate(ModAttachments.AFOGADO_NEX_KILLS) == 0,
                        "budgets are individual");
                CompoundTag playerTag = new CompoundTag();
                player.saveWithoutId(playerTag);
                second.load(playerTag);
                require(((AttachmentTarget) second).getAttachedOrCreate(ModAttachments.AFOGADO_NEX_KILLS) == 10,
                        "NEX budget survives a player save/load");
                var source = ModEntities.DEAD_CRAWLING_AFOGADO.create(level);
                source.setAfogadoTexture(1);
                var pos = level.getSharedSpawnPos();
                source.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
                var revive = DeadSludgeSkeletonEntity.class.getDeclaredMethod("revive");
                revive.setAccessible(true);
                revive.invoke(source);
                var revived = level.getEntitiesOfClass(AfogadoEntity.class, source.getBoundingBox().inflate(2));
                require(revived.isEmpty() && source.isRemoved(), "legacy drowned corpses cannot revive");
                result = "PASS: real server registration, 40/50 HP, 8/14 armor, both skin NBT round-trips, hands/target protection, no crawler sprint, combined/persistent/personal 10-kill NEX budget and legacy corpse retirement";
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
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
