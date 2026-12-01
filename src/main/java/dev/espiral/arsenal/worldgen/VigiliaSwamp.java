package dev.espiral.arsenal.worldgen;

/*
 * Chaves dos recursos de geração do Pântano da Vigília. Os parâmetros
 * de árvores e terreno ficam nos JSONs de worldgen e a distribuição passa por VigiliaClimateMixin.
 */

import dev.espiral.arsenal.EspiralArsenal;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

public final class VigiliaSwamp {
    public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, EspiralArsenal.id("pantano_da_vigilia"));
    public static final ResourceKey<ConfiguredFeature<?, ?>> TREE = tree("vigilia_tree");
    public static final ResourceKey<ConfiguredFeature<?, ?>> TALL_TREE = tree("tall_vigilia_tree");

    public static final ResourceKey<ConfiguredFeature<?, ?>> COMPACT_TREE = tree("compact_vigilia_tree");

    private static ResourceKey<ConfiguredFeature<?, ?>> tree(String name) {
        return ResourceKey.create(Registries.CONFIGURED_FEATURE, EspiralArsenal.id(name));
    }

    private VigiliaSwamp() {}
}
