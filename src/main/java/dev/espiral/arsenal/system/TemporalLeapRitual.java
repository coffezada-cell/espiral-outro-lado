package dev.espiral.arsenal.system;

import dev.espiral.arsenal.mixin.TemporalCampfireAccessor;
import dev.espiral.arsenal.mixin.TemporalFurnaceAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** At most 75 already-loaded blocks and one inventory stack per furnace; no simulated tick loops. */
public final class TemporalLeapRitual {
    private TemporalLeapRitual() {}

    public static int width(RitualVersion version) { return 3 + version.ordinal(); }

    public static BoundingBox area(BlockPos center, RitualVersion version) {
        int width = width(version);
        int offset = (width - 1) / 2;
        int x = center.getX() - offset, z = center.getZ() - offset;
        return new BoundingBox(x, center.getY() - 1, z, x + width - 1, center.getY() + 1, z + width - 1);
    }

    public static int accelerate(ServerPlayer player, RitualVersion version) {
        ServerLevel level = player.serverLevel();
        BoundingBox bounds = area(player.blockPosition(), version);
        int changed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ())) {
            if (level.isOutsideBuildHeight(pos) || level.getChunkSource()
                    .getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) continue;
            BlockState state = level.getBlockState(pos);
            BlockState mature = matureCrop(state);
            if (!mature.equals(state)) {
                if (level.setBlock(pos, mature, 3)) changed++;
                continue;
            }
            if (state.getBlock() instanceof PitcherCropBlock crop
                    && state.getValue(PitcherCropBlock.HALF) == DoubleBlockHalf.LOWER) {
                int age = state.getValue(PitcherCropBlock.AGE);
                for (int step = 0; step < 4 && state.getValue(PitcherCropBlock.AGE) < PitcherCropBlock.MAX_AGE; step++) {
                    if (!crop.isValidBonemealTarget(level, pos, state, false)) break;
                    crop.performBonemeal(level, level.random, pos, state);
                    state = level.getBlockState(pos);
                }
                if (state.getValue(PitcherCropBlock.AGE) > age) changed++;
                continue;
            }
            var blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof AbstractFurnaceBlockEntity furnace) {
                if (finishFurnace(level, furnace)) changed++;
            } else if (blockEntity instanceof CampfireBlockEntity campfire && state.getValue(CampfireBlock.LIT)) {
                var access = (TemporalCampfireAccessor) campfire;
                for (int slot = 0; slot < campfire.getItems().size(); slot++)
                    if (!campfire.getItems().get(slot).isEmpty())
                        access.espiral$progress()[slot] = Math.max(0, access.espiral$cookingTime()[slot] - 1);
                // Vanilla finishes all four slots, consumes their ingredients and drops the cooked results.
                CampfireBlockEntity.cookTick(level, pos, state, campfire);
                CampfireBlock.dowse(player, level, pos, state);
                level.setBlock(pos, state.setValue(CampfireBlock.LIT, false), 3);
                changed++;
            }
        }
        return changed;
    }

    private static boolean finishFurnace(ServerLevel level, AbstractFurnaceBlockEntity furnace) {
        var access = (TemporalFurnaceAccessor) furnace;
        if (access.espiral$litTime() <= 0 || furnace.getItem(0).isEmpty()) return false;
        var recipe = access.espiral$recipes().getRecipeFor(furnace, level).orElse(null);
        if (recipe == null) return false;
        int cooked = TemporalCookingBatch.finish(furnace.getItem(0).getCount(),
                () -> TemporalFurnaceAccessor.espiral$cookOne(level.registryAccess(), recipe,
                        access.espiral$items(), furnace.getMaxStackSize()),
                () -> furnace.setRecipeUsed(recipe));
        if (cooked == 0) return false;
        access.espiral$setCookingProgress(0);
        furnace.setChanged();
        return true;
    }

    public static BlockState matureCrop(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) return crop.getStateForAge(crop.getMaxAge());
        IntegerProperty age = state.getBlock() instanceof NetherWartBlock ? NetherWartBlock.AGE
                : state.getBlock() instanceof CocoaBlock ? CocoaBlock.AGE
                : state.getBlock() instanceof SweetBerryBushBlock ? SweetBerryBushBlock.AGE
                : state.getBlock() instanceof StemBlock ? StemBlock.AGE : null;
        if (age == null) return state;
        return state.setValue(age, age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElseThrow());
    }
}
