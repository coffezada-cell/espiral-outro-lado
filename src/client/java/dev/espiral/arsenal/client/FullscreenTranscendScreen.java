package dev.espiral.arsenal.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.espiral.arsenal.EspiralArsenal;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Full-viewport artwork with proportional, centered controls and real screen-space hitboxes. */
abstract class FullscreenTranscendScreen extends Screen {
    private static final ResourceLocation BACKGROUND = texture("transcender");
    private float layoutScale = 1;
    private float layoutX;
    private float layoutY;

    protected FullscreenTranscendScreen(Component title) { super(title); }

    private static ResourceLocation texture(String name) {
        return EspiralArsenal.id("textures/gui/transcender/" + name + ".png");
    }

    protected final void fitControls(int designHeight) {
        layoutScale = Math.min(width / 320F, height / (float) designHeight);
        layoutX = (width - 320 * layoutScale) / 2F;
        layoutY = (height - designHeight * layoutScale) / 2F;
        for (var child : children()) {
            if (!(child instanceof LayoutButton widget)) continue;
            int x = screenX(widget.getX());
            int y = screenY(widget.getY());
            int right = screenX(widget.getX() + widget.getWidth());
            int bottom = screenY(widget.getY() + widget.getHeight());
            widget.setX(x);
            widget.setY(y);
            widget.setWidth(Math.max(1, right - x));
            widget.setLayoutHeight(Math.max(1, bottom - y));
        }
    }

    protected final int screenX(int x) { return Math.round(layoutX + x * layoutScale); }
    protected final int screenY(int y) { return Math.round(layoutY + y * layoutScale); }

    protected final void centeredText(GuiGraphics graphics, Component text, int designY, int color) {
        centeredText(graphics, text, designY, color, 1.0F);
    }

    protected final void centeredText(GuiGraphics graphics, Component text, int designY, int color,
                                      float textScale) {
        graphics.pose().pushPose();
        graphics.pose().translate(layoutX + 160 * layoutScale, layoutY + designY * layoutScale, 0);
        graphics.pose().scale(layoutScale * textScale, layoutScale * textScale, 1);
        graphics.drawCenteredString(font, text, 0, 0, color);
        graphics.pose().popPose();
    }

    protected final void drawBackdrop(GuiGraphics graphics, ResourceLocation overlay) {
        // A solid base prevents the world showing through transparent pixels or ultrawide margins.
        graphics.fill(0, 0, width, height, 0xFF101116);
        graphics.flush();
        float cover = Math.max(width / 160F, height / 90F);
        graphics.pose().pushPose();
        graphics.pose().translate((width - 160 * cover) / 2F, (height - 90 * cover) / 2F, 0);
        graphics.pose().scale(cover, cover, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        try {
            graphics.blit(BACKGROUND, 0, 0, 0, 0, 160, 90, 160, 90);
            if (overlay != null) graphics.blit(overlay, 0, 0, 0, 0, 160, 90, 160, 90);
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            graphics.pose().popPose();
        }
    }

    protected static class LayoutButton extends Button {
        protected LayoutButton(int x, int y, int width, int height, Component label, OnPress onPress) {
            super(x, y, width, height, label, onPress, DEFAULT_NARRATION);
        }
        final void setLayoutHeight(int height) { this.height = height; }
    }

    @Override public boolean isPauseScreen() { return false; }
}
