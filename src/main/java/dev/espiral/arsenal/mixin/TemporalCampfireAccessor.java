package dev.espiral.arsenal.mixin;

import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CampfireBlockEntity.class)
public interface TemporalCampfireAccessor {
    @Accessor("cookingProgress") int[] espiral$progress();
    @Accessor("cookingTime") int[] espiral$cookingTime();
}
