package dev.espiral.arsenal.system;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.registry.ModBlocks;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** One persistent deadline per structure, shared by all its consuming flames. */
public final class ConsumingFlames {
    private ConsumingFlames() {}

    public static void update(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).is(ModBlocks.CONSUMING_FLAME)) return;
        String key = StructureMobEntries.structureKeyAt(level, pos);
        if (key == null) return; // World generation may not have registered the start yet.
        AttachmentTarget world = (AttachmentTarget) level;
        var sources = world.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_FLAMES);
        if (!sources.getOrDefault(key, List.of()).contains(pos.asLong())) {
            var updated = new HashMap<>(sources);
            var positions = new ArrayList<>(sources.getOrDefault(key, List.of()));
            positions.add(pos.asLong());
            updated.put(key, List.copyOf(positions));
            world.setAttached(ModAttachments.CONSUMING_STRUCTURE_FLAMES, java.util.Map.copyOf(updated));
        }
        var times = world.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES);
        Long deadline = times.get(key);
        long interval = StructureRespawnSettings.intervalTicks(level.getServer());
        if (deadline == null) {
            setDeadline(level, key, level.getGameTime() + interval);
        } else if (StructureRespawnSettings.enabled(level.getServer()) && level.getGameTime() >= deadline
                && StructureMobEntries.refillFromConsumingFlame(level, pos)) {
            // Deferred while unloaded or unoccupied. A missed interval never queues a catch-up burst.
            setDeadline(level, key, level.getGameTime() + interval);
        }
    }

    /** Keep the last refill/start time while changing its interval. Touches saved metadata only. */
    static void reschedule(MinecraftServer server, long previousTicks, long nextTicks) {
        for (ServerLevel level : server.getAllLevels()) {
            AttachmentTarget world = (AttachmentTarget) level;
            var old = world.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES);
            if (old.isEmpty()) continue;
            var updated = new HashMap<String, Long>();
            old.forEach((key, deadline) -> updated.put(key, deadline - previousTicks + nextTicks));
            world.setAttached(ModAttachments.CONSUMING_STRUCTURE_TIMES, java.util.Map.copyOf(updated));
        }
    }

    private static void setDeadline(ServerLevel level, String key, long deadline) {
        AttachmentTarget world = (AttachmentTarget) level;
        var times = new HashMap<>(world.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES));
        times.put(key, deadline);
        world.setAttached(ModAttachments.CONSUMING_STRUCTURE_TIMES, java.util.Map.copyOf(times));
    }

    public static void remove(ServerLevel level, BlockPos pos) {
        AttachmentTarget world = (AttachmentTarget) level;
        var sources = new HashMap<>(world.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_FLAMES));
        var times = new HashMap<>(world.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES));
        boolean changed = false;
        for (var entry : List.copyOf(sources.entrySet())) {
            if (!entry.getValue().contains(pos.asLong())) continue;
            var remaining = new ArrayList<>(entry.getValue());
            remaining.remove(pos.asLong());
            if (remaining.isEmpty()) {
                sources.remove(entry.getKey());
                times.remove(entry.getKey());
            } else sources.put(entry.getKey(), List.copyOf(remaining));
            changed = true;
        }
        if (changed) {
            world.setAttached(ModAttachments.CONSUMING_STRUCTURE_FLAMES, java.util.Map.copyOf(sources));
            world.setAttached(ModAttachments.CONSUMING_STRUCTURE_TIMES, java.util.Map.copyOf(times));
        }
    }

    public static boolean negatesProtection(ServerLevel level, BlockPos pos) {
        // Most worlds have no consuming flames. Avoid even a structure lookup in that case.
        if (((AttachmentTarget) level).getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_FLAMES).isEmpty())
            return false;
        String key = StructureMobEntries.structureKeyAt(level, pos);
        return key != null && hasFlame(level, key);
    }

    public static boolean hasFlame(ServerLevel level, String key) {
        var sources = ((AttachmentTarget) level).getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_FLAMES)
                .getOrDefault(key, List.of());
        for (long packed : sources) {
            BlockPos pos = BlockPos.of(packed);
            // Persisted unloaded sources remain valid, without loading their chunks to check.
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null
                    || level.getBlockState(pos).is(ModBlocks.CONSUMING_FLAME)) return true;
            remove(level, pos); // Repairs obsolete entries after external world edits.
        }
        return false;
    }
}
