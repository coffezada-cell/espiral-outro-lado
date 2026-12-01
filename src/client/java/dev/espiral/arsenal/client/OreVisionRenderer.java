package dev.espiral.arsenal.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.espiral.arsenal.system.ArmorCurseSystem;
import dev.espiral.arsenal.system.CurseType;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Ganancioso outlines nearby ores through walls without loading chunks. */
public final class OreVisionRenderer {
    private static ClientLevel cachedLevel;
    private static BlockPos cachedCenter;
    private static int cachedRadius;
    private static long cachedTick;
    private static List<BlockPos> cachedOres = List.of();

    private OreVisionRenderer() {}

    public static void register() {
        WorldRenderEvents.LAST.register(OreVisionRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = context.world();
        if (minecraft.player == null || minecraft.player.isSpectator()) return;
        int pieces = ArmorCurseSystem.count(minecraft.player, CurseType.GREEDY);
        if (pieces <= 0) return;
        int radius = 3 + pieces - 1;
        BlockPos center = minecraft.player.blockPosition();
        if (level != cachedLevel || !center.equals(cachedCenter) || radius != cachedRadius
                || level.getGameTime() - cachedTick >= 10) scan(level, center, radius);
        if (cachedOres.isEmpty()) return;

        Vec3 camera = context.camera().getPosition();
        PoseStack pose = context.matrixStack();
        pose.pushPose();
        BufferBuilder lines = Tesselator.getInstance().getBuilder();
        lines.begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
        for (BlockPos pos : cachedOres) {
            LevelRenderer.renderLineBox(pose, lines,
                    new AABB(pos).inflate(-0.04D).move(-camera.x, -camera.y, -camera.z),
                    1.0F, 0.75F, 0.15F, 1.0F);
        }
        pose.popPose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.lineWidth(2.0F);
        RenderSystem.setShader(GameRenderer::getRendertypeLinesShader);
        try {
            BufferUploader.drawWithShader(lines.end());
        } finally {
            RenderSystem.lineWidth(1.0F);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
        }
    }

    private static void scan(ClientLevel level, BlockPos center, int radius) {
        cachedLevel = level;
        cachedCenter = center;
        cachedRadius = radius;
        cachedTick = level.getGameTime();
        List<BlockPos> found = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dy * dy + dz * dz > radius * radius) continue;
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) continue;
                    String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getPath();
                    if (id.endsWith("_ore") || id.equals("ancient_debris")) found.add(pos.immutable());
                }
            }
        }
        cachedOres = List.copyOf(found);
    }
}
