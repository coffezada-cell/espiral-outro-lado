package dev.espiral.arsenal.mixin;

import com.mojang.datafixers.util.Pair;
import dev.espiral.arsenal.worldgen.VigiliaSwamp;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.OverworldBiomeBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Consumer;

@Mixin(OverworldBiomeBuilder.class)
abstract class VigiliaClimateMixin {
    @ModifyVariable(method = "addBiomes", at = @At("HEAD"), argsOnly = true)
    private Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> espiral$expandWetlands(
            Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> output) {
        return entry -> {
            var climate = entry.getFirst();
            var biome = entry.getSecond();
            if (biome.equals(Biomes.MANGROVE_SWAMP) || biome.equals(Biomes.SWAMP)) {
                long threshold = Climate.quantizeCoord(biome.equals(Biomes.MANGROVE_SWAMP) ? -0.25F : 0.1F);
                var humidity = climate.humidity();
                if (humidity.min() < threshold) {
                    var dry = new Climate.Parameter(humidity.min(), Math.min(humidity.max(), threshold - 1));
                    output.accept(Pair.of(new Climate.ParameterPoint(climate.temperature(), dry, climate.continentalness(),
                            climate.erosion(), climate.depth(), climate.weirdness(), climate.offset()), biome));
                }
                if (humidity.max() >= threshold) {
                    var wet = new Climate.Parameter(Math.max(threshold, humidity.min()), humidity.max());
                    output.accept(Pair.of(new Climate.ParameterPoint(climate.temperature(), wet, climate.continentalness(),
                            climate.erosion(), climate.depth(), climate.weirdness(), climate.offset()), VigiliaSwamp.BIOME));
                }
                return;
            }

            // Include neighboring warm, humid lowlands across the vanilla erosion bands.
            // Coast, ocean, cave and river entries have separate climate ranges.
            if (climate.temperature().min() >= Climate.quantizeCoord(0.2F)
                    && climate.humidity().min() >= Climate.quantizeCoord(0.1F)
                    && climate.continentalness().min() >= Climate.quantizeCoord(-0.11F)
                    && climate.erosion().min() >= Climate.quantizeCoord(0.05F)
                    && !biome.equals(Biomes.RIVER) && !biome.equals(Biomes.FROZEN_RIVER)) {
                output.accept(Pair.of(climate, VigiliaSwamp.BIOME));
            } else {
                output.accept(entry);
            }
        };
    }
}
