package dev.espiral.arsenal.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.particles.SimpleParticleType;

/** Ordered animation frames, with the supplied alpha channel and a bounded lifetime. */
public final class AuthoredEffectParticle extends TextureSheetParticle {
    private boolean cloud;
    private final SpriteSet sprites;
    private final int frames;
    private final int variant;

    private AuthoredEffectParticle(ClientLevel level, double x, double y, double z,
                                   double dx, double dy, double dz, SpriteSet sprites,
                                   int frames, int ticksPerFrame, float size, boolean smoke) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.frames = frames;
        variant = frames == 10 ? random.nextInt(3) : 0;
        lifetime = frames * ticksPerFrame + (frames == 10 ? random.nextInt(7) - 3 : 0);
        quadSize = size;
        xd = dx;
        yd = dy + (smoke ? 0.015D : 0);
        zd = dz;
        friction = smoke ? 0.94F : 0.9F;
        hasPhysics = false;
        updateSprite();
    }

    private void updateSprite() {
        int frame = Math.min(frames - 1, age * frames / lifetime);
        setSprite(sprites.get(frame + variant * frames, (frames == 10 ? 3 : 1) * frames - 1));
    }

    @Override public void tick() {
        super.tick();
        if (!removed) {
            updateSprite();
            alpha = cloud ? .42F * Math.min(1, (lifetime - age) / 12F) : Math.min(1, (lifetime - age) / 3F);
        }
    }

    @Override public int getLightColor(float partialTick) { return 0xF000F0; }

    @Override public ParticleRenderType getRenderType() {
        return cloud ? GrenadeSmokeSheet.INSTANCE : ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static ParticleProvider<SimpleParticleType> energyRay(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) ->
                new AuthoredEffectParticle(level, x, y, z, dx, dy, dz, sprites, 10, 2, .18F, false);
    }

    public static ParticleProvider<SimpleParticleType> grenade(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) -> {
            var puff = new AuthoredEffectParticle(level, x, y, z, dx, dy, dz, sprites, 8, 6, 1.35F, true);
            puff.cloud = true;
            puff.alpha = .42F;
            if (type == dev.espiral.arsenal.registry.ModParticles.POISON_SMOKE) puff.setColor(.39F, 1F, .24F);
            return puff;
        };
    }

    public static ParticleProvider<SimpleParticleType> deathSmoke(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) ->
                new AuthoredEffectParticle(level, x, y, z, dx, dy, dz, sprites, 8, 3, .20F, true);
    }

    public static ParticleProvider<SimpleParticleType> longMuzzle(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) ->
                new AuthoredEffectParticle(level, x, y, z, dx, dy, dz, sprites, 8, 1, .30F, false);
    }

    public static ParticleProvider<SimpleParticleType> shortMuzzle(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) ->
                new AuthoredEffectParticle(level, x, y, z, dx, dy, dz, sprites, 3, 2, .22F, false);
    }
}
