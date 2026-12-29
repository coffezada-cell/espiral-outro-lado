package dev.espiral.arsenal.block;

import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.entity.ShadowCrawlerEntity;
import dev.espiral.arsenal.entity.ElementalCreature;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.registry.ModParticles;
import dev.espiral.arsenal.system.StructureMobEntries;
import dev.espiral.arsenal.system.ConsumingFlames;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Identical placed-block protection for the flame and both torch orientations. */
public final class ProtectiveLightBehavior {
    private ProtectiveLightBehavior() {}

    static void animateTorch(BlockState state, Level level, BlockPos pos, RandomSource random) {
        Direction facing = state.hasProperty(WallTorchBlock.FACING) ? state.getValue(WallTorchBlock.FACING) : null;
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 0.7D;
        double z = pos.getZ() + 0.5D;
        if (facing != null) {
            x -= 0.27D * facing.getStepX();
            y += 0.22D;
            z -= 0.27D * facing.getStepZ();
        }
        level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0, 0);
        if (random.nextInt(5) != 0) return;
        double angle = facing == null ? random.nextDouble() * 2 * Math.PI
                : Math.atan2(facing.getStepZ(), facing.getStepX()) + (random.nextDouble() - 0.5) * Math.PI;
        emitSigil(level, x, y, z, angle, 0.03 + random.nextDouble() * 0.06,
                0.018 + random.nextDouble() * 0.012, 0.025 + random.nextDouble() * 0.015);
    }

    static void animateFlame(Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) != 0) return;
        double angle = random.nextDouble() * 2 * Math.PI;
        emitSigil(level, pos.getX() + 0.5, pos.getY() + 0.4 + random.nextDouble() * 0.25,
                pos.getZ() + 0.5, angle, 0.1 + random.nextDouble() * 0.35,
                0.03 + random.nextDouble() * 0.025, 0.035 + random.nextDouble() * 0.02);
    }

    private static void emitSigil(Level level, double x, double y, double z, double angle,
                                  double radius, double drift, double rise) {
        double dx = Math.cos(angle);
        double dz = Math.sin(angle);
        level.addParticle(ModParticles.PROTECTIVE_FLAME_SIGIL, x + dx * radius, y, z + dz * radius,
                dx * drift, rise, dz * drift);
    }

    public static void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous) {
        if (previous.is(state.getBlock()) || !(level instanceof ServerLevel server)) return;
        StructureMobEntries.suppressAt(server, pos);
        server.scheduleTick(pos, state.getBlock(), 20);
    }

    public static void tick(BlockState state, ServerLevel level, BlockPos pos) {
        if (ConsumingFlames.negatesProtection(level, pos)) {
            level.scheduleTick(pos, state.getBlock(), 20);
            return;
        }
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class,
                new AABB(pos).inflate(3), entity -> entity instanceof ElementalCreature)) {
            if (living.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 9.0D) {
                if (state.is(ModBlocks.PROTECTIVE_FLAME)
                        && living instanceof ShadowCrawlerEntity crawler)
                    crawler.fleeProtectiveFlame(pos);
                living.addEffect(new MobEffectInstance(ModEffects.FRIGHTENED, 40, 0));
            }
        }
        level.scheduleTick(pos, state.getBlock(), 20);
    }

    public static void burn(Level level, BlockPos pos, Entity entity) {
        if (level instanceof ServerLevel server && ConsumingFlames.negatesProtection(server, pos)) return;
        if (!level.isClientSide && entity instanceof LivingEntity && entity.tickCount % 20 == 0) {
            entity.setSecondsOnFire(2);
            entity.hurt(level.damageSources().inFire(), 1.0F);
        }
    }
}
