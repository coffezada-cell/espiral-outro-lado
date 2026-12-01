package dev.espiral.arsenal.client;

/*
 * Layout das missões diárias. A tela apresenta textos, barras e progresso.
 * Consulte DailyQuests para as regras e recompensas das missões.
 */

import dev.espiral.arsenal.EspiralArsenal;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public final class DailyQuestScreen extends Screen {
    public record Entry(String title, int progress, int target) {}
    private static final ResourceLocation BACKGROUND = EspiralArsenal.id("textures/gui/mission_background.png");
    private static final ResourceLocation MISSION_ROW = EspiralArsenal.id("textures/gui/barra_missao_diaria.png");
    private final List<Entry> entries;
    private float scale;
    private int left, top;
    public DailyQuestScreen(List<Entry> entries) {
        super(Component.literal("Missões Diárias"));
        this.entries = List.copyOf(entries);
    }
    @Override protected void init() {
        scale = Math.min(1F, Math.min((width - 16) / 500F, (height - 16) / 327F));
        left = (width - Math.round(500 * scale)) / 2;
        top = (height - Math.round(327 * scale)) / 2;
    }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Cover the whole viewport while preserving the artwork's proportions.
        float backgroundScale = Math.max(width / 1011F, height / 661F);
        int backgroundWidth = Math.round(1011 * backgroundScale);
        int backgroundHeight = Math.round(661 * backgroundScale);
        g.pose().pushPose();
        g.pose().translate((width - backgroundWidth) / 2F, (height - backgroundHeight) / 2F, 0);
        g.pose().scale(backgroundScale, backgroundScale, 1);
        g.blit(BACKGROUND, 0, 0, 0, 0, 1011, 661, 1011, 661);
        g.pose().popPose();
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(font, title, 250, 37, 0xFFF1DDA6);
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            int y = 72 + i * 53;
            g.pose().pushPose();
            g.pose().translate(47, y, 0);
            g.pose().scale(405F / 432F, 405F / 432F, 1F);
            g.blit(MISSION_ROW, 0, 0, 0, 0, 432, 48, 432, 48);
            g.pose().popPose();
            int separator = e.title().indexOf(':');
            String name = separator < 0 ? e.title() : e.title().substring(0, separator + 1);
            String objective = separator < 0 ? "" : e.title().substring(separator + 1).strip();
            drawRowText(g, name, y + 7, 0xFFE7E2DD);
            drawRowText(g, objective, y + 18, 0xFFE7E2DD);
            drawRowText(g, e.progress() + "/" + e.target(), y + 29,
                    e.progress() >= e.target() ? 0xFF84E78A : 0xFFE1BE79);
        }
        g.drawCenteredString(font, "Cada missão: 3 níveis de XP + 6 créditos • renovação a cada 3 horas", 250, 296, 0xFFD8CDD1);
        g.pose().popPose();
        super.render(g, mouseX, mouseY, partialTick);
    }
    private void drawRowText(GuiGraphics graphics, String text, int y, int color) {
        float textScale = Math.min(1F, 375F / Math.max(1, font.width(text)));
        graphics.pose().pushPose();
        graphics.pose().translate(249.5F, y, 0);
        graphics.pose().scale(textScale, textScale, 1);
        graphics.drawCenteredString(font, text, 0, 0, color);
        graphics.pose().popPose();
    }
    @Override public boolean isPauseScreen() { return false; }
}
