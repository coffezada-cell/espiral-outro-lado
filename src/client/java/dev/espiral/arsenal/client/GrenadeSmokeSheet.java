package dev.espiral.arsenal.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tesselator;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.texture.TextureManager;

/** Keep terrain depth testing, but let the translucent puffs blend through each other. */
public enum GrenadeSmokeSheet implements ParticleRenderType {
    INSTANCE;

    @Override public void begin(BufferBuilder buffer, TextureManager textures) {
        PARTICLE_SHEET_TRANSLUCENT.begin(buffer, textures);
        RenderSystem.depthMask(false);
        RenderSystem.setShaderColor(1.32F, 1.32F, 1.32F, 1);
    }

    @Override public void end(Tesselator tessellator) {
        try {
            PARTICLE_SHEET_TRANSLUCENT.end(tessellator);
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.depthMask(true);
        }
    }
}
