package dev.espiral.arsenal.registry;

import dev.espiral.arsenal.EspiralArsenal;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModParticles {
    public static final SimpleParticleType X_MARK = register("x_mark");
    public static final SimpleParticleType ENERGY_RAY = register("energy_ray");
    public static final SimpleParticleType BLOOD_LANCE_SPIKE = register("blood_lance_spike");
    public static final SimpleParticleType YELLOW_SOUL = register("yellow_soul");
    public static final SimpleParticleType MIND_SOUL = register("mind_soul");
    public static final SimpleParticleType MEMBRANE_MIST = register("membrane_mist");
    public static final SimpleParticleType PROTECTIVE_FLAME_SIGIL = register("protective_flame_sigil");

    private ModParticles() {}

    private static SimpleParticleType register(String id) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                EspiralArsenal.id(id), FabricParticleTypes.simple());
    }

    public static void register() {}
}
