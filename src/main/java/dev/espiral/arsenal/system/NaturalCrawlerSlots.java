package dev.espiral.arsenal.system;

import dev.espiral.arsenal.entity.ShadowCrawlerEntity;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class NaturalCrawlerSlots extends SavedData {
    private final Map<UUID, UUID> byPlayer = new HashMap<>();

    public static void register() {
        // Claim only after insertion. A failed spawn or collision check cannot consume a slot.
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof ShadowCrawlerEntity crawler) crawler.registerNaturalSpawn(level);
        });
    }

    public static NaturalCrawlerSlots get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                NaturalCrawlerSlots::load, NaturalCrawlerSlots::new, "espiral_natural_crawlers");
    }

    @Nullable public UUID availablePlayer(ServerLevel level, ShadowCrawlerEntity crawler) {
        double range = MobCategory.MONSTER.getDespawnDistance();
        double closest = range * range;
        UUID owner = null;
        for (var player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || byPlayer.containsKey(player.getUUID())) continue;
            double distance = player.distanceToSqr(crawler);
            if (distance <= closest) {
                closest = distance;
                owner = player.getUUID();
            }
        }
        return owner;
    }

    public boolean claim(UUID player, UUID crawler) {
        UUID previous = byPlayer.putIfAbsent(player, crawler);
        if (previous == null) setDirty();
        return previous == null || previous.equals(crawler);
    }

    public void release(UUID player, UUID crawler) {
        if (byPlayer.remove(player, crawler)) setDirty();
    }

    private static NaturalCrawlerSlots load(CompoundTag tag) {
        var slots = new NaturalCrawlerSlots();
        for (Tag entry : tag.getList("Slots", Tag.TAG_COMPOUND)) {
            var pair = (CompoundTag) entry;
            if (pair.hasUUID("Player") && pair.hasUUID("Crawler"))
                slots.byPlayer.put(pair.getUUID("Player"), pair.getUUID("Crawler"));
        }
        return slots;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        var entries = new ListTag();
        byPlayer.forEach((player, crawler) -> {
            var pair = new CompoundTag();
            pair.putUUID("Player", player);
            pair.putUUID("Crawler", crawler);
            entries.add(pair);
        });
        tag.put("Slots", entries);
        return tag;
    }
}
