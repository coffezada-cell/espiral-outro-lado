package dev.espiral.arsenal.system;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Timing for saturated natural regeneration, stored once in the overworld save. */
public final class SaturationSettings extends SavedData {
    public static final int VANILLA_TICKS = 10;
    public static final int DEFAULT_START_TICKS = 100;
    public static final int DEFAULT_INTERLUDE_TICKS = 25;
    private static final String SAVE_ID = "espiral_saturation";
    private int startTicks = DEFAULT_START_TICKS;
    private int interludeTicks = DEFAULT_INTERLUDE_TICKS;

    public static SaturationSettings get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(SaturationSettings::load,
                SaturationSettings::new, SAVE_ID);
    }

    public int startTicks() { return startTicks; }
    public int interludeTicks() { return interludeTicks; }

    public void setStartTicks(int ticks) {
        if (ticks < 0) throw new IllegalArgumentException("Ticks must be nonnegative");
        startTicks = ticks;
        setDirty();
    }

    public void setInterludeTicks(int ticks) {
        if (ticks < 0) throw new IllegalArgumentException("Ticks must be nonnegative");
        interludeTicks = ticks;
        setDirty();
    }

    public static SaturationSettings load(CompoundTag tag) {
        var settings = new SaturationSettings();
        if (tag.contains("StartTicks", 3)) settings.startTicks = Math.max(0, tag.getInt("StartTicks"));
        if (tag.contains("InterludeTicks", 3)) settings.interludeTicks = Math.max(0, tag.getInt("InterludeTicks"));
        return settings;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        tag.putInt("StartTicks", startTicks);
        tag.putInt("InterludeTicks", interludeTicks);
        return tag;
    }
}
