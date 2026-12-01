package dev.espiral.arsenal.block;

import dev.espiral.arsenal.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class RitualCatalystBlockEntity extends BlockEntity {
    public static final int LIFETIME_TICKS = 800;
    private long expiresAt = -1;

    public RitualCatalystBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RITUAL_CATALYST, pos, state);
    }

    public void initialize(long now) {
        if (expiresAt >= 0) return;
        expiresAt = now + LIFETIME_TICKS;
        setChanged();
    }

    public boolean isActive(long now) {
        return expiresAt >= 0 && now < expiresAt;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, RitualCatalystBlockEntity symbol) {
        symbol.initialize(level.getGameTime());
        if (!symbol.isActive(level.getGameTime())) level.removeBlock(pos, false);
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        expiresAt = tag.contains("ExpiresAt") ? tag.getLong("ExpiresAt") : -1;
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("ExpiresAt", expiresAt);
    }
}
