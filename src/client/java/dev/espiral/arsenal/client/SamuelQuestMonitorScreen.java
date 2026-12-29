package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Every coordinate is measured inside the supplied 500 x 313 monitor artwork. */
public final class SamuelQuestMonitorScreen extends Screen {
    public record Entry(String key, String title, String task, String subtitle,
                        List<String> description, ItemStack icon, int progress, int target,
                        boolean completed, boolean claimed) {}
    private static final ResourceLocation BACKGROUND = texture("monitor_background");
    private static final ResourceLocation DETAIL = texture("monitor_background_quest");
    private static final ResourceLocation OVERLAY = texture("monitor_overlay");
    private static final ResourceLocation ICON = texture("option_quest");
    private static final ResourceLocation ICON_SELECTED = texture("option_quest_select");
    private static final ResourceLocation BACK = texture("back");
    private static final ResourceLocation CLOSE = texture("close");
    private static final ResourceLocation SCROLL = EspiralArsenal.id("textures/gui/npc/barra_de_rolagem.png");
    private static final int COLUMNS = 6, ROWS = 5, TILE = 32;
    private static final int GRID_X = 124, GRID_Y = 54, STEP_X = 44, STEP_Y = 40;
    private static final int TEXT_X = 233, TEXT_Y = 57, TEXT_WIDTH = 157, TEXT_ROWS = 17;
    private final Screen parent;
    private final List<Entry> entries;
    private int firstRow;
    private int selected = -1;
    private int detailOffset;
    private boolean claimSent;
    private float scale;
    private int left, top;

    private static ResourceLocation texture(String name) {
        return EspiralArsenal.id("textures/gui/samuel_quest/" + name + ".png");
    }

    static java.util.function.Function<Screen, SamuelQuestMonitorScreen> read(net.minecraft.network.FriendlyByteBuf buffer) {
        int count = Math.min(256, buffer.readVarInt());
        List<Entry> entries = new java.util.ArrayList<>();
        for (int i = 0; i < count; i++) {
            String key = buffer.readUtf(64);
            String title = buffer.readUtf(128);
            String task = buffer.readUtf(256);
            String subtitle = buffer.readUtf(256);
            int lineCount = Math.min(32, buffer.readVarInt());
            List<String> description = new java.util.ArrayList<>();
            for (int line = 0; line < lineCount; line++) description.add(buffer.readUtf(512));
            var icon = buffer.readItem();
            entries.add(new Entry(key, title, task, subtitle,
                    description, icon, buffer.readVarInt(), buffer.readVarInt(),
                    buffer.readBoolean(), buffer.readBoolean()));
        }
        return parent -> new SamuelQuestMonitorScreen(entries, parent);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }

    public SamuelQuestMonitorScreen(List<Entry> entries) {
        this(entries, null);
    }

    private SamuelQuestMonitorScreen(List<Entry> entries, Screen parent) {
        super(Component.literal("Missões do Samuel"));
        this.parent = parent;
        this.entries = List.copyOf(entries);
    }

    @Override protected void init() {
        scale = Math.min(1F, Math.min((width - 16) / 500F, (height - 16) / 313F));
        left = (width - Math.round(500 * scale)) / 2;
        top = (height - Math.round(313 * scale)) / 2;
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        double localX = (mouseX - left) / scale, localY = (mouseY - top) / scale;
        int hovered = selected < 0 ? tileAt(localX, localY) : -1;
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(scale, scale, 1);
        g.blit(selected < 0 ? BACKGROUND : DETAIL, 0, 0, 0, 0, 500, 313, 500, 313);
        g.drawCenteredString(font, title, 250, 29, 0xC6F2A9);
        g.blit(CLOSE, 405, 27, 0, 0, 21, 21, 21, 21);
        if (selected < 0) renderGrid(g, hovered);
        else renderDetail(g, entries.get(selected), localX, localY);
        // Keep every item and label behind the monitor's bezel.
        g.blit(OVERLAY, 0, 0, 0, 0, 500, 313, 500, 313);
        g.pose().popPose();
        super.render(g, mouseX, mouseY, partialTick);
        if (hovered >= 0) {
            Entry entry = entries.get(hovered);
            List<Component> tooltip = List.of(Component.literal(entry.title()),
                    Component.literal(entry.claimed() ? "§7Recompensa recebida" : entry.completed()
                            ? (parent == null ? "§aConcluída — abra para resgatar" : "§aConcluída — resgate com Samuel") : "§7Progresso: " + entry.progress() + "/" + entry.target()));
            g.renderTooltip(font, tooltip, Optional.empty(), mouseX, mouseY);
        }
    }

    private void renderGrid(GuiGraphics g, int hovered) {
        for (int row = 0; row < ROWS; row++) for (int column = 0; column < COLUMNS; column++) {
            int index = (firstRow + row) * COLUMNS + column;
            if (index >= entries.size()) continue;
            Entry entry = entries.get(index);
            int x = GRID_X + column * STEP_X, y = GRID_Y + row * STEP_Y;
            g.blit(index == hovered ? ICON_SELECTED : ICON, x, y, 0, 0, TILE, TILE, TILE, TILE);
            g.renderItem(entry.icon(), x + 8, y + 8);
            if (entry.completed()) g.fill(x + 25, y + 3, x + 29, y + 7,
                    entry.claimed() ? 0xFF7E8B76 : 0xFF9EFF45);
        }
        int max = maxFirstRow();
        if (max > 0) {
            g.fill(398, 57, 400, 247, 0xFF314A25);
            g.blit(SCROLL, 395, 57 + firstRow * 183 / max, 0, 0, 7, 7, 7, 7);
        }
    }

    private void renderDetail(GuiGraphics g, Entry entry, double mouseX, double mouseY) {
        g.blit(BACK, 76, 27, 0, 0, 21, 21, 21, 21);
        var titleLines = font.split(Component.literal(entry.title()), 108);
        int titleY = 92 - Math.min(4, titleLines.size()) * 5;
        for (int i = 0; i < Math.min(4, titleLines.size()); i++)
            g.drawCenteredString(font, titleLines.get(i), 151, titleY + i * 10, 0xD9F5AD);
        g.pose().pushPose();
        g.pose().translate(135, 139, 0);
        g.pose().scale(2, 2, 1);
        g.renderItem(entry.icon(), 0, 0);
        g.pose().popPose();
        String status = entry.claimed() ? "Recebida" : entry.completed() ? "Concluída" : "Progresso";
        g.drawCenteredString(font, status, 153, 231, entry.completed() ? 0x9EEB73 : 0xD8DCC9);
        g.drawCenteredString(font, entry.progress() + "/" + entry.target(), 153, 243, 0xD8DCC9);
        List<FormattedCharSequence> lines = detailLines(entry);
        int maxOffset = Math.max(0, lines.size() - TEXT_ROWS);
        detailOffset = Math.max(0, Math.min(detailOffset, maxOffset));
        for (int row = 0; row < TEXT_ROWS && row + detailOffset < lines.size(); row++)
            g.drawString(font, lines.get(row + detailOffset), TEXT_X, TEXT_Y + row * 10, 0xCCD8C1, false);
        if (maxOffset > 0) {
            g.fill(398, TEXT_Y, 400, 227, 0xFF314A25);
            g.blit(SCROLL, 395, TEXT_Y + detailOffset * 163 / maxOffset, 0, 0, 7, 7, 7, 7);
        }
        if (entry.completed() && !entry.claimed()) {
            if (parent != null) {
                g.drawCenteredString(font, "Resgate com Samuel", 313, 248, 0xD4F5B9);
                return;
            }
            boolean hover = contains(mouseX, mouseY, 235, 241, 156, 23);
            g.fill(235, 241, 391, 264, hover ? 0xFF385D27 : 0xFF243F1B);
            g.drawCenteredString(font, claimSent ? "Recebendo..." : "Resgatar recompensa", 313, 248, 0xD4F5B9);
        }
    }

    private List<FormattedCharSequence> detailLines(Entry entry) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        if (!entry.subtitle().isEmpty()) {
            lines.addAll(font.split(Component.literal("§e" + entry.subtitle()), TEXT_WIDTH));
            lines.add(FormattedCharSequence.EMPTY);
        }
        lines.addAll(font.split(Component.literal("§aObjetivo"), TEXT_WIDTH));
        lines.addAll(font.split(Component.literal(entry.task()), TEXT_WIDTH));
        lines.add(FormattedCharSequence.EMPTY);
        for (String description : entry.description()) {
            // Older quest descriptions used black text for the book's white background.
            lines.addAll(font.split(Component.literal(description.replace("§0", "§r")), TEXT_WIDTH));
            lines.add(FormattedCharSequence.EMPTY);
        }
        return lines;
    }

    private static boolean contains(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    private int tileAt(double x, double y) {
        if (x < GRID_X || y < GRID_Y) return -1;
        int column = (int) (x - GRID_X) / STEP_X, row = (int) (y - GRID_Y) / STEP_Y;
        if (column >= COLUMNS || row >= ROWS
                || !contains(x, y, GRID_X + column * STEP_X, GRID_Y + row * STEP_Y, TILE, TILE)) return -1;
        int index = (firstRow + row) * COLUMNS + column;
        return index < entries.size() ? index : -1;
    }

    private int maxFirstRow() { return Math.max(0, (entries.size() + COLUMNS - 1) / COLUMNS - ROWS); }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        double x = (mx - left) / scale, y = (my - top) / scale;
        if (contains(x, y, 405, 27, 21, 21)) { onClose(); return true; }
        if (selected >= 0) {
            if (contains(x, y, 76, 27, 21, 21)) { selected = -1; return true; }
            Entry entry = entries.get(selected);
            if (parent == null && contains(x, y, 235, 241, 156, 23) && entry.completed() && !entry.claimed() && !claimSent) {
                FriendlyByteBuf buffer = PacketByteBufs.create();
                buffer.writeUtf(entry.key(), 64);
                ClientPlayNetworking.send(ModNetworking.CLAIM_SAMUEL_QUEST, buffer);
                claimSent = true;
                return true;
            }
        } else {
            int index = tileAt(x, y);
            if (index >= 0) { selected = index; detailOffset = 0; return true; }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override public boolean mouseScrolled(double mx, double my, double delta) {
        if (delta == 0) return false;
        if (selected >= 0) detailOffset = Math.max(0, Math.min(
                Math.max(0, detailLines(entries.get(selected)).size() - TEXT_ROWS), detailOffset + (delta < 0 ? 2 : -2)));
        else firstRow = Math.max(0, Math.min(maxFirstRow(), firstRow + (delta < 0 ? 1 : -1)));
        return true;
    }

    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == 259 && selected >= 0) { selected = -1; return true; }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override public boolean isPauseScreen() { return false; }
}
