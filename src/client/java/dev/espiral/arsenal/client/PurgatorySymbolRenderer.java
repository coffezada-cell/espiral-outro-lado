package dev.espiral.arsenal.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.espiral.arsenal.EspiralArsenal;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** A flat, transparent glyph at the Purgatory zone's ground impact. */
public final class PurgatorySymbolRenderer {
    private static final ResourceLocation TEXTURE =
            EspiralArsenal.id("textures/effect/purgatory_symbol.png");
    private static final double HALF_SIZE = 2.5D;
    private static final Map<Vec3, Long> SYMBOLS = new HashMap<>();
    private static ClientLevel symbolLevel;

    private PurgatorySymbolRenderer() {}

    public static void register() {
        WorldRenderEvents.LAST.register(PurgatorySymbolRenderer::render);
    }

    public static void show(ClientLevel level, Vec3 center, int durationTicks) {
        if (symbolLevel != level) {
            SYMBOLS.clear();
            symbolLevel = level;
        }
        if (SYMBOLS.size() >= 32) SYMBOLS.clear();
        SYMBOLS.put(center, level.getGameTime() + Math.max(1, durationTicks));
    }

    private static void render(WorldRenderContext context) {
        ClientLevel level = context.world();
        if (symbolLevel != level) {
            SYMBOLS.clear();
            symbolLevel = level;
        }
        if (SYMBOLS.isEmpty()) return;

        Vec3 camera = context.camera().getPosition();
        PoseStack poses = context.matrixStack();
        poses.pushPose();
        Matrix4f matrix = poses.last().pose();
        BufferBuilder quads = Tesselator.getInstance().getBuilder();
        quads.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        int visible = 0;
        Iterator<Map.Entry<Vec3, Long>> iterator = SYMBOLS.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            if (level.getGameTime() >= entry.getValue()) {
                iterator.remove();
                continue;
            }
            Vec3 center = entry.getKey();
            if (center.distanceToSqr(camera) > 64.0D * 64.0D) continue;
            float x = (float) (center.x - camera.x);
            float y = (float) (center.y + 0.008D - camera.y);
            float z = (float) (center.z - camera.z);
            float half = (float) HALF_SIZE;
            quads.vertex(matrix, x - half, y, z - half).uv(0.0F, 0.0F).endVertex();
            quads.vertex(matrix, x - half, y, z + half).uv(0.0F, 1.0F).endVertex();
            quads.vertex(matrix, x + half, y, z + half).uv(1.0F, 1.0F).endVertex();
            quads.vertex(matrix, x + half, y, z - half).uv(1.0F, 0.0F).endVertex();
            visible++;
        }
        poses.popPose();
        if (visible == 0) {
            quads.end();
            return;
        }

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, TEXTURE);
        try {
            BufferUploader.drawWithShader(quads.end());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }
}
