package dev.espiral.arsenal.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** A vertical spear that emerges at the impact, pauses, then sinks away. */
public final class BloodLanceSpikeParticle extends TextureSheetParticle {
    private static final int RISE_TICKS = 6;
    private static final int HOLD_TICKS = 10;
    private static final int SINK_TICKS = 4;
    private static final float OUTER_HALF_SIZE = 0.575F;
    private static final float CENTER_HALF_SIZE = 0.65F;
    private final double groundY;
    private final float halfSize;

    private BloodLanceSpikeParticle(ClientLevel level, double x, double groundY, double z,
                                   SpriteSet sprites, boolean center) {
        super(level, x, groundY - size(center), z);
        this.groundY = groundY;
        this.halfSize = size(center);
        this.quadSize = halfSize;
        this.lifetime = RISE_TICKS + HOLD_TICKS + SINK_TICKS;
        this.gravity = 0.0F;
        this.hasPhysics = false;
        this.xd = this.yd = this.zd = 0.0D;
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (removed) return;
        float progress;
        if (age <= RISE_TICKS) {
            progress = age / (float) RISE_TICKS;
        } else if (age <= RISE_TICKS + HOLD_TICKS) {
            progress = 1.0F;
        } else {
            progress = 1.0F - (age - RISE_TICKS - HOLD_TICKS) / (float) SINK_TICKS;
        }
        y = groundY - halfSize + progress * halfSize * 2.0D;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return 0xF000F0;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) ->
                new BloodLanceSpikeParticle(level, x, y, z, sprites, dx > 0.5D);
    }

    private static float size(boolean center) {
        return center ? CENTER_HALF_SIZE : OUTER_HALF_SIZE;
    }
}
