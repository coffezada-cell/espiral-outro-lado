package dev.espiral.arsenal.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.espiral.arsenal.EspiralArsenal;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

public final class ClientNexHud {
    private static final ResourceLocation BACKGROUND = EspiralArsenal.id("textures/gui/barra_de_nexbg.png");
    private static final ResourceLocation FILL = EspiralArsenal.id("textures/gui/barra_de_nex.png");
    private static final NexHudState STATE = new NexHudState();
    private static final int WIDTH = 182;
    private static final int HEIGHT = 23;
    private static final int FILL_Y = 18;

    private ClientNexHud() {}

    public static void show(int nex) { STATE.show(nex, Util.getMillis()); }
    public static void update(int nex) { STATE.update(nex); }
    public static void togglePinned(int nex) { STATE.update(nex); STATE.togglePinned(); }
    public static void clear() { STATE.clear(); }

    public static boolean isVisible(Minecraft minecraft) {
        return minecraft.player != null && minecraft.player.isAlive()
                && !minecraft.player.isSpectator() && !minecraft.options.hideGui
                && STATE.visible(Util.getMillis());
    }

    public static void render(GuiGraphics graphics, Minecraft minecraft) {
        if (!isVisible(minecraft)) return;
        int x = graphics.guiWidth() / 2 - WIDTH / 2;
        // The last five texture rows occupy the exact vanilla XP-bar position.
        int y = graphics.guiHeight() - 47;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.blit(BACKGROUND, x, y, 0, 0, WIDTH, HEIGHT, WIDTH, HEIGHT);
        int filled = STATE.filledWidth(WIDTH);
        if (filled > 0) graphics.blit(FILL, x, y + FILL_Y, 0, FILL_Y,
                filled, HEIGHT - FILL_Y, WIDTH, HEIGHT);
        RenderSystem.disableBlend();
        String label = STATE.nex() + "%";
        int textX = (graphics.guiWidth() - minecraft.font.width(label)) / 2;
        int textY = graphics.guiHeight() - 35;
        graphics.drawString(minecraft.font, label, textX + 1, textY, 0xFF000000, false);
        graphics.drawString(minecraft.font, label, textX - 1, textY, 0xFF000000, false);
        graphics.drawString(minecraft.font, label, textX, textY + 1, 0xFF000000, false);
        graphics.drawString(minecraft.font, label, textX, textY - 1, 0xFF000000, false);
        graphics.drawString(minecraft.font, label, textX, textY, 0xFFFFFFFF, false);
    }
}
