package dev.espiral.arsenal.system;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.joml.Vector3f;

public final class RewardChestEffects {
    private RewardChestEffects() {}

    public static void opening(ServerLevel level, BlockPos pos, ElementType element) {
        level.playSound(null, pos, sound(element), SoundSource.BLOCKS, 0.8F, 0.8F);
        burst(level, pos, element, 20);
    }

    public static void cycling(ServerLevel level, BlockPos pos, ElementType element, int index) {
        level.playSound(null, pos, sound(element), SoundSource.BLOCKS, 0.35F, 1.05F + index * 0.08F);
        burst(level, pos, element, 7);
    }

    public static void ambient(ServerLevel level, BlockPos pos, ElementType element, long elapsed) {
        double phase = elapsed * 0.16D;
        for (int index = 0; index < 4; index++) {
            double angle = phase + index * Math.PI / 2.0D;
            double x = pos.getX() + 0.5D + Math.cos(angle) * 0.43D;
            double z = pos.getZ() + 0.5D + Math.sin(angle) * 0.43D;
            double y = pos.getY() + 0.96D + index * 0.12D;
            level.sendParticles(dust(element), x, y, z, 1, 0.01D, 0.01D, 0.01D, 0.01D);
        }
        level.sendParticles(accent(element), pos.getX() + 0.5D, pos.getY() + 1.32D,
                pos.getZ() + 0.5D, 2, 0.22D, 0.15D, 0.22D, 0.025D);
    }

    public static void closing(ServerLevel level, BlockPos pos, ElementType element) {
        level.playSound(null, pos, sound(element), SoundSource.BLOCKS, 0.65F, 0.65F);
        burst(level, pos, element, 15);
    }

    private static void burst(ServerLevel level, BlockPos pos, ElementType element, int count) {
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 1.15D;
        double z = pos.getZ() + 0.5D;
        level.sendParticles(dust(element), x, y, z, count, 0.4D, 0.28D, 0.4D, 0.06D);
        level.sendParticles(accent(element), x, y, z, Math.max(3, count / 3),
                0.3D, 0.22D, 0.3D, 0.04D);
    }

    private static DustParticleOptions dust(ElementType element) {
        return switch (element) {
            case BLOOD -> new DustParticleOptions(new Vector3f(0.72F, 0.03F, 0.07F), 1.1F);
            case DEATH -> new DustParticleOptions(new Vector3f(0.24F, 0.30F, 0.29F), 1.1F);
            case ENERGY -> new DustParticleOptions(new Vector3f(0.70F, 0.12F, 0.91F), 1.1F);
            case KNOWLEDGE -> new DustParticleOptions(new Vector3f(0.95F, 0.75F, 0.08F), 1.1F);
            case FEAR -> DustParticleOptions.REDSTONE;
        };
    }

    private static ParticleOptions accent(ElementType element) {
        return switch (element) {
            case BLOOD -> ParticleTypes.CRIMSON_SPORE;
            case DEATH -> ParticleTypes.SOUL;
            case ENERGY -> ParticleTypes.ELECTRIC_SPARK;
            case KNOWLEDGE -> ParticleTypes.ENCHANT;
            case FEAR -> ParticleTypes.SMOKE;
        };
    }

    private static SoundEvent sound(ElementType element) {
        return switch (element) {
            case BLOOD -> SoundEvents.WARDEN_HEARTBEAT;
            case DEATH -> SoundEvents.SOUL_ESCAPE;
            case ENERGY -> SoundEvents.RESPAWN_ANCHOR_CHARGE;
            case KNOWLEDGE -> SoundEvents.ENCHANTMENT_TABLE_USE;
            case FEAR -> SoundEvents.CHEST_OPEN;
        };
    }
}
