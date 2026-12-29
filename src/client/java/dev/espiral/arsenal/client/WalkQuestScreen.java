package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.network.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Function;

public final class WalkQuestScreen extends Screen {
    private static final int LEFT = 86, TOP = 71, SIZE = 28;
    private static final ResourceLocation OFF = texture("walk_quest_0"), ON = texture("walk_quest_1");
    private record Tab(String label, ResourceLocation icon, ResourceLocation selected) {
        Tab(String label, String name) {
            this(label, texture(name), texture(name + "_select"));
        }
    }
    private static final List<Tab> TABS = List.of(new Tab("Diárias", "daily_quest"),
            new Tab("Samuel", "sam_quest"), new Tab("Veríssimo", "mission"));
    private final List<Screen> pages;
    private float scale, left, top;

    private WalkQuestScreen(Function<Screen, DailyQuestScreen> daily,
                            Function<Screen, SamuelQuestMonitorScreen> samuel,
                            Function<Screen, CampaignScreen> campaign) {
        super(Component.translatable("item.espiral_arsenal.walk_quest"));
        pages = List.of(daily.apply(this), samuel.apply(this), campaign.apply(this));
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.OPEN_DAILY_QUESTS, (client, handler, buf, sender) -> {
            var daily = DailyQuestScreen.read(buf);
            client.execute(() -> {
                if (client.getConnection() == handler) client.setScreen(daily.apply(null));
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.OPEN_SAMUEL_MONITOR, (client, handler, buf, sender) -> {
            var samuel = SamuelQuestMonitorScreen.read(buf);
            client.execute(() -> {
                if (client.getConnection() == handler) client.setScreen(samuel.apply(null));
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.OPEN_WALK_QUEST, (client, handler, buf, sender) -> {
            var daily = DailyQuestScreen.read(buf);
            var samuel = SamuelQuestMonitorScreen.read(buf);
            var campaign = CampaignScreen.read(buf, -1);
            client.execute(() -> {
                if (client.getConnection() == handler && client.player != null && client.player.isAlive())
                    client.setScreen(new WalkQuestScreen(daily, samuel, campaign));
            });
        });
    }

    private static ResourceLocation texture(String name) {
        return EspiralArsenal.id("textures/gui/walk_quest/" + name + ".png");
    }

    @Override protected void init() {
        // The radio is centered in a transparent 256 x 144 image and extends below the screen.
        scale = Math.min(width / 136F, height / 144F);
        left = width / 2F - 128 * scale;
        top = height - 144 * scale;
    }

    private int tabAt(double mx, double my) {
        double x = (mx - left) / scale - LEFT, y = (my - top) / scale - TOP;
        return x >= 0 && x < SIZE * TABS.size() && y >= 0 && y < SIZE ? (int)(x / SIZE) : -1;
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partialTick) {
        renderBackground(g);
        int hovered = tabAt(mx, my);
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(scale, scale, 1);
        g.blit(hovered < 0 ? OFF : ON, 0, 0, 0, 0, 256, 144, 256, 144);
        label(g, "MISSÕES", 58);
        for (int i = 0; i < TABS.size(); i++) {
            Tab tab = TABS.get(i);
            g.blit(i == hovered ? tab.selected : tab.icon, LEFT + i * SIZE, TOP, SIZE, SIZE,
                    0, 0, 32, 32, 32, 32);
        }
        label(g, hovered < 0 ? "Escolha 1–3" : TABS.get(hovered).label, 102);
        g.pose().popPose();
    }

    private void label(GuiGraphics g, String value, int y) {
        g.drawString(font, value, 128 - font.width(value) / 2, y, 0x20360c, false);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        int tab = tabAt(mx, my);
        if (button != 0 || tab < 0) return super.mouseClicked(mx, my, button);
        minecraft.setScreen(pages.get(tab));
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_3) {
            minecraft.setScreen(pages.get(key - GLFW.GLFW_KEY_1));
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public boolean isPauseScreen() { return false; }
}
