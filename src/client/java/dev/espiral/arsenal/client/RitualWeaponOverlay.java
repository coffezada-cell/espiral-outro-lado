package dev.espiral.arsenal.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.WeaponData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

public final class RitualWeaponOverlay extends RenderType {
    private static final Map<ElementType, RenderType> LAYERS = new EnumMap<>(ElementType.class);

    private RitualWeaponOverlay() {
        super("ritual_weapon_overlay", DefaultVertexFormat.POSITION_COLOR_TEX, VertexFormat.Mode.QUADS,
                256, false, false, () -> {}, () -> {});
    }

    public static void render(ItemStack stack, PoseStack poses, MultiBufferSource buffers,
                              Consumer<VertexConsumer> drawModel) {
        var level = Minecraft.getInstance().level;
        if (!WeaponData.isWeapon(stack)) return;
        long tick = level == null ? 0L : level.getGameTime();
        ElementType element = WeaponData.secondaryTemporaryRitualElement(stack, tick);
        if (element == null) element = WeaponData.temporaryRitualElement(stack, tick);
        if (element == null || element == ElementType.FEAR) return;

        RenderType layer = LAYERS.computeIfAbsent(element, RitualWeaponOverlay::createLayer);
        if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch();
        PoseStack.Pose pose = poses.last();
        VertexConsumer overlay = new SheetedDecalTextureGenerator(translucent(buffers.getBuffer(layer)),
                pose.pose(), pose.normal(), 1.0F);
        drawModel.accept(overlay);
        if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch(layer);
    }

    private static RenderType createLayer(ElementType element) {
        return RenderType.create("espiral_ritual_" + element.id(), DefaultVertexFormat.POSITION_COLOR_TEX,
                VertexFormat.Mode.QUADS, 256, false, false,
                RenderType.CompositeState.builder()
                        .setShaderState(new ShaderStateShard(GameRenderer::getPositionColorTexShader))
                        .setTextureState(new TextureStateShard(EspiralArsenal.id(
                                "textures/gui/weapon_overlays/" + element.id() + ".png"), false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        // Generated item faces include transparent pixels; only shade pixels drawn by the base item.
                        .setDepthTestState(EQUAL_DEPTH_TEST)
                        .setWriteMaskState(COLOR_WRITE)
                        .setCullState(NO_CULL)
                        .setTexturingState(DEFAULT_TEXTURING)
                        .createCompositeState(false));
    }

    private static VertexConsumer translucent(VertexConsumer delegate) {
        return new VertexConsumer() {
            @Override public VertexConsumer vertex(double x, double y, double z) {
                delegate.vertex(x, y, z);
                return this;
            }
            @Override public VertexConsumer color(int red, int green, int blue, int alpha) {
                delegate.color(red, green, blue, Math.round(alpha * 0.55F));
                return this;
            }
            @Override public VertexConsumer uv(float u, float v) {
                delegate.uv(u, v);
                return this;
            }
            @Override public VertexConsumer overlayCoords(int u, int v) {
                delegate.overlayCoords(u, v);
                return this;
            }
            @Override public VertexConsumer uv2(int u, int v) {
                delegate.uv2(u, v);
                return this;
            }
            @Override public VertexConsumer normal(float x, float y, float z) {
                delegate.normal(x, y, z);
                return this;
            }
            @Override public void endVertex() { delegate.endVertex(); }
            @Override public void defaultColor(int red, int green, int blue, int alpha) {
                delegate.defaultColor(red, green, blue, Math.round(alpha * 0.55F));
            }
            @Override public void unsetDefaultColor() { delegate.unsetDefaultColor(); }
        };
    }
}
