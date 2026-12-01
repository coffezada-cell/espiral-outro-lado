package dev.espiral.arsenal.client;

import dev.espiral.arsenal.block.RewardChestBlock;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** A white silhouette around marked containers, visible through walls. */
public final class GuidedBlockOutlineRenderer {
    private static final Map<BlockPos, Long> MARKS = new HashMap<>();
    private static ClientLevel markedLevel;

    private GuidedBlockOutlineRenderer() {}

    public static void register() {
        WorldRenderEvents.LAST.register(GuidedBlockOutlineRenderer::render);
    }

    public static void mark(ClientLevel level, List<BlockPos> positions, int durationTicks) {
        if (markedLevel != level) {
            MARKS.clear();
            markedLevel = level;
        }
        long until = level.getGameTime() + durationTicks;
        for (BlockPos pos : positions) MARKS.put(pos.immutable(), until);
    }

    private static void render(WorldRenderContext context) {
        ClientLevel level = context.world();
        if (markedLevel != level) {
            MARKS.clear();
            markedLevel = level;
        }
        if (MARKS.isEmpty()) return;

        Vec3 camera = context.camera().getPosition();
        List<BlockPos> visible = new ArrayList<>();
        Iterator<Map.Entry<BlockPos, Long>> iterator = MARKS.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            BlockPos pos = entry.getKey();
            if (level.getGameTime() >= entry.getValue()) {
                iterator.remove();
                continue;
            }
            if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) continue;
            var state = level.getBlockState(pos);
            if (!state.is(Blocks.CHEST) && !state.is(Blocks.TRAPPED_CHEST)
                    && !state.is(Blocks.BARREL)
                    && !(state.getBlock() instanceof ShulkerBoxBlock)
                    && !(state.getBlock() instanceof RewardChestBlock)) {
                iterator.remove();
                continue;
            }
            if (Vec3.atCenterOf(pos).distanceToSqr(camera) > 64.0D * 64.0D) continue;
            visible.add(pos);
        }
        if (visible.isEmpty()) return;

        PoseStack pose = context.matrixStack();
        pose.pushPose();
        BufferBuilder lines = Tesselator.getInstance().getBuilder();
        lines.begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
        var outlined = new HashSet<BlockPos>();
        for (BlockPos pos : visible) {
            if (!outlined.add(pos)) continue;
            var state = level.getBlockState(pos);
            var shape = state.getShape(level, pos);
            if (shape.isEmpty()) continue;
            AABB outline = shape.bounds().move(pos);
            if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                BlockPos partner = pos.relative(ChestBlock.getConnectedDirection(state));
                var partnerState = level.getBlockState(partner);
                if (partnerState.is(state.getBlock())
                        && partnerState.getValue(ChestBlock.TYPE) == state.getValue(ChestBlock.TYPE).getOpposite()
                        && partnerState.getValue(ChestBlock.FACING) == state.getValue(ChestBlock.FACING)) {
                    outline = outline.minmax(partnerState.getShape(level, partner).bounds().move(partner));
                    outlined.add(partner);
                }
            }
            renderSilhouette(pose, lines, outline.inflate(0.004D)
                    .move(-camera.x, -camera.y, -camera.z));
        }
        pose.popPose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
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
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    private static void renderSilhouette(PoseStack pose, VertexConsumer lines, AABB box) {
        double[] x = {box.minX, box.maxX};
        double[] y = {box.minY, box.maxY};
        double[] z = {box.minZ, box.maxZ};
        boolean[] facingX = {box.minX > 0, box.maxX < 0};
        boolean[] facingY = {box.minY > 0, box.maxY < 0};
        boolean[] facingZ = {box.minZ > 0, box.maxZ < 0};
        // Only edges between a front-facing and a back-facing face belong to the silhouette.
        for (int a = 0; a < 2; a++) {
            for (int b = 0; b < 2; b++) {
                if (facingY[a] != facingZ[b]) {
                    edge(pose, lines, x[0], y[a], z[b], x[1], y[a], z[b], 1, 0, 0);
                }
                if (facingX[a] != facingZ[b]) {
                    edge(pose, lines, x[a], y[0], z[b], x[a], y[1], z[b], 0, 1, 0);
                }
                if (facingX[a] != facingY[b]) {
                    edge(pose, lines, x[a], y[b], z[0], x[a], y[b], z[1], 0, 0, 1);
                }
            }
        }
    }

    private static void edge(PoseStack pose, VertexConsumer lines,
                             double x1, double y1, double z1, double x2, double y2, double z2,
                             float normalX, float normalY, float normalZ) {
        var matrix = pose.last();
        lines.vertex(matrix.pose(), (float) x1, (float) y1, (float) z1).color(255, 255, 255, 255)
                .normal(matrix.normal(), normalX, normalY, normalZ).endVertex();
        lines.vertex(matrix.pose(), (float) x2, (float) y2, (float) z2).color(255, 255, 255, 255)
                .normal(matrix.normal(), normalX, normalY, normalZ).endVertex();
    }
}
