package dev.espiral.arsenal.system;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Server-wide structure respawn controls, persisted with the overworld save. */
public final class StructureRespawnSettings extends SavedData {
    private static final String SAVE_ID = "espiral_structure_respawn";
    public static final int DEFAULT_INTERVAL_MINUTES = 120;
    private boolean enabled = true;
    private int intervalMinutes = DEFAULT_INTERVAL_MINUTES;

    private static StructureRespawnSettings data(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(StructureRespawnSettings::load,
                StructureRespawnSettings::new, SAVE_ID);
    }

    public static boolean enabled(MinecraftServer server) {
        return data(server).enabled;
    }

    public static int intervalMinutes(MinecraftServer server) {
        return data(server).intervalMinutes;
    }

    public static long intervalTicks(MinecraftServer server) {
        return intervalMinutes(server) * 60L * 20L;
    }

    public static void setEnabled(MinecraftServer server, boolean enabled) {
        var settings = data(server);
        if (settings.enabled == enabled) return;
        settings.enabled = enabled;
        settings.setDirty();
    }

    public static void setIntervalMinutes(MinecraftServer server, int minutes) {
        if (minutes < 1) throw new IllegalArgumentException("Respawn interval must be positive");
        var settings = data(server);
        if (settings.intervalMinutes == minutes) return;
        long previousTicks = intervalTicks(server);
        settings.intervalMinutes = minutes;
        settings.setDirty();
        // Existing flames must use the new interval immediately, without loading chunks.
        ConsumingFlames.reschedule(server, previousTicks, intervalTicks(server));
    }

    private static StructureRespawnSettings load(CompoundTag tag) {
        var settings = new StructureRespawnSettings();
        if (tag.contains("Enabled", net.minecraft.nbt.Tag.TAG_BYTE)) settings.enabled = tag.getBoolean("Enabled");
        int minutes = tag.getInt("IntervalMinutes");
        if (minutes > 0) settings.intervalMinutes = minutes;
        return settings;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("Enabled", enabled);
        tag.putInt("IntervalMinutes", intervalMinutes);
        return tag;
    }
}
