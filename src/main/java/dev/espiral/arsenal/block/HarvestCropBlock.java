package dev.espiral.arsenal.block;

import java.util.function.Supplier;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.CropBlock;

public final class HarvestCropBlock extends CropBlock {
    private final Supplier<ItemLike> seed;

    public HarvestCropBlock(Properties properties, Supplier<ItemLike> seed) {
        super(properties);
        this.seed = seed;
    }

    @Override protected ItemLike getBaseSeedId() {
        return seed.get();
    }
}
