package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.worldgen.VigiliaSwamp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SpawnPlacements.class)
public abstract class VigiliaVanillaSpawnMixin {
    @Inject(method = "checkSpawnRules", at = @At("RETURN"), cancellable = true)
    private static <T extends Entity> void espiral$reduceVanillaSpawns(
            EntityType<T> type, ServerLevelAccessor level, MobSpawnType reason,
            BlockPos pos, RandomSource random, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValue() && (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION)
                && BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("minecraft")
                && level.getBiome(pos).is(VigiliaSwamp.BIOME) && random.nextInt(4) != 0) {
            callback.setReturnValue(false);
        }
    }
}
