package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.worldgen.VigiliaSwamp;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import java.util.ArrayList;
import java.util.List;

@Mixin(targets = "net.minecraft.world.level.levelgen.SurfaceRules$BiomeConditionSource")
abstract class VigiliaSurfaceMixin {
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
    private static List<ResourceKey<Biome>> espiral$includeWetland(List<ResourceKey<Biome>> biomes) {
        if (!biomes.contains(Biomes.MANGROVE_SWAMP) || biomes.contains(VigiliaSwamp.BIOME)) return biomes;
        var extended = new ArrayList<>(biomes);
        extended.add(VigiliaSwamp.BIOME);
        return List.copyOf(extended);
    }
}
