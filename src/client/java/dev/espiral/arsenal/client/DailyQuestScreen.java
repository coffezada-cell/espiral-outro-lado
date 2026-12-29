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
    private static final int CLOCK_X = 242, CLOCK_Y = 51, CLOCK_SIZE = 16;
    private final net.minecraft.world.item.ItemStack clock = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CLOCK);
    private final long cycleEndsAt;
    private final Screen parent;
    private final List<Entry> entries;
    private float scale;
    private int left, top;
    static java.util.function.Function<Screen, DailyQuestScreen> read(net.minecraft.network.FriendlyByteBuf buffer) {
        int count = Math.min(4, buffer.readVarInt());
        List<Entry> entries = new java.util.ArrayList<>();
        for (int i = 0; i < count; i++)
            entries.add(new Entry(buffer.readUtf(256), buffer.readVarInt(), buffer.readVarInt()));
        long remainingMillis = buffer.readLong();
        return parent -> new DailyQuestScreen(entries, remainingMillis, parent);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }

    public DailyQuestScreen(List<Entry> entries, long remainingMillis) {
        this(entries, remainingMillis, null);
    }

    private DailyQuestScreen(List<Entry> entries, long remainingMillis, Screen parent) {
        super(Component.literal("Missões Diárias"));
        this.parent = parent;
        this.entries = List.copyOf(entries);
        // A server-supplied duration plus a monotonic client clock avoids mismatched PC/server wall clocks.
        this.cycleEndsAt = net.minecraft.Util.getMillis() + Math.max(0, Math.min(10_800_000L, remainingMillis));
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
        g.renderItem(clock, CLOCK_X, CLOCK_Y);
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
        double localX = (mouseX - left) / scale, localY = (mouseY - top) / scale;
        if (localX >= CLOCK_X && localX < CLOCK_X + CLOCK_SIZE
                && localY >= CLOCK_Y && localY < CLOCK_Y + CLOCK_SIZE) {
            long seconds = (remainingCycleMillis() + 999) / 1000;
            Component tooltip = seconds == 0
                    ? Component.translatable("gui.espiral_arsenal.daily_cycle_ready")
                    : Component.translatable("gui.espiral_arsenal.daily_cycle_remaining",
                            String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60));
            g.renderTooltip(font, tooltip, mouseX, mouseY);
        }
    }
    public long remainingCycleMillis() { return Math.max(0, cycleEndsAt - net.minecraft.Util.getMillis()); }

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
