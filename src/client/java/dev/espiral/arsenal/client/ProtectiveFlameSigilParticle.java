package dev.espiral.arsenal.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** Plays sigil_0 through sigil_25 in order while rising and fading, without server packets. */
public final class ProtectiveFlameSigilParticle extends TextureSheetParticle {
    private static final int FRAME_COUNT = KnowledgeGlyphResources.GLYPH_COUNT;
    private static final int TICKS_PER_FRAME = 2;
    private final SpriteSet sprites;

    private ProtectiveFlameSigilParticle(ClientLevel level, double x, double y, double z,
                                         double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        xd = dx;
        yd = dy;
        zd = dz;
        lifetime = FRAME_COUNT * TICKS_PER_FRAME;
        quadSize = 0.10F + random.nextFloat() * 0.05F;
        gravity = -0.001F;
        friction = 0.97F;
        hasPhysics = false;
        setColor(1.0F, 0.8F, 0.2F);
        updateFrame();
    }

    @Override public void tick() {
        super.tick();
        if (!removed) {
            updateFrame();
            alpha = Math.min(1.0F, (lifetime - age) / 10.0F);
        }
    }

    private void updateFrame() {
        int frame = Math.min(FRAME_COUNT - 1, age / TICKS_PER_FRAME);
        setSprite(sprites.get(frame, FRAME_COUNT - 1));
    }

    @Override public int getLightColor(float partialTick) { return 0xF000F0; }

    @Override public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) ->
                new ProtectiveFlameSigilParticle(level, x, y, z, dx, dy, dz, sprites);
    }
}
