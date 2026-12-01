package dev.espiral.arsenal.client;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.system.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Real client/world/framebuffer probe, loaded from a separate test mod and never shipped. */
public final class RitualStatsClientProbe implements ClientModInitializer {
    private static final List<RitualDefinition> RITUALS = List.of(RitualDefinition.BLOOD_LANCE,
            RitualDefinition.BLOOD_ARMOR, RitualDefinition.CICATRIZATION, RitualDefinition.SHOCKWAVE,
            RitualDefinition.CURSE_WEAPON_BLOOD, RitualDefinition.CURSE_WEAPON_KNOWLEDGE,
            RitualDefinition.TEMPORAL_LEAP, RitualDefinition.DISTURBANCE, RitualDefinition.DEATH_TOUCH,
            RitualDefinition.ENERGY_BLAST, RitualDefinition.OCCULT_SIGHT, RitualDefinition.PHANTOM_LEAP,
            RitualDefinition.CHAOS_BREATHS);
    private static final int[] COUNTS = {1, 5, 13, 13, 8, 5, 5, 5, 3, 13};
    private static final int[] SCALES = {2, 2, 2, 2, 2, 2, 2, 3, 2, 2};
    private static final int[] SELECTED = {0, 4, 5, 1, 2, 0, 3, 0, 0, 8};
    private static final RitualVersion[] VERSIONS = {RitualVersion.PADRAO, RitualVersion.DISCENTE,
            RitualVersion.VERDADEIRO, RitualVersion.VERDADEIRO, RitualVersion.VERDADEIRO,
            RitualVersion.VERDADEIRO, RitualVersion.PADRAO, RitualVersion.VERDADEIRO,
            RitualVersion.DISCENTE, RitualVersion.VERDADEIRO};
    private static final String[] IMAGES = {"01-padrao.png", "02-discente.png", "03-verdadeiro-mais6.png",
            "04-armadura.png", "05-cura.png", "06-lanca.png", "07-dano-area.png", "08-escala-gui3.png",
            "09-janela-menor.png", "10-toque-da-morte.png"};
    private boolean layoutsChecked;
    private volatile String expectedCost;
    private final StringBuilder report = new StringBuilder();
    private static RitualStatsClientProbe instance;
    private long started = System.nanoTime();
    private int phase;
    private int ticks;
    private int frames;
    private boolean requested;
    private volatile boolean prepared;
    private volatile boolean serverConfirmed;
    private boolean checkingServer;
    private boolean finished;
    private final Path output = Path.of("/home/yuri/Documents/Codex/2026-08-25/car/outputs/testes-resumo-rituais");

    @Override public void onInitializeClient() {
        instance = this;
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            client.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0D);
            client.options.pauseOnLostFocus = false;
            client.options.simulationDistance().set(5);
            // Keep the test window out of the user's way; screenshots come from Minecraft's own framebuffer.
            GLFW.glfwHideWindow(client.getWindow().getWindow());
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (finished) return;
            try {
                if (System.nanoTime() - started > 300_000_000_000L) throw new AssertionError("client/world startup timed out: " + client.screen);
                if (client.player == null || client.level == null || client.screen != null || client.getOverlay() != null) return;
                if (!layoutsChecked) { checkLayouts(client); layoutsChecked = true; }
                if (phase >= COUNTS.length) { finish(client, report + "PASS: screenshots reais, seleção/custo/versão confirmados pelo servidor, GUI 2/3, janela 854x480; áudio master zero.\n"); return; }
                if (!requested) {
                    requested = true;
                    client.getWindow().setWindowed(phase == 8 ? 854 : 1280, phase == 8 ? 480 : 720);
                    client.options.guiScale().set(SCALES[phase]);
                    client.resizeDisplay();
                    var server = client.getSingleplayerServer();
                    var playerId = client.player.getUUID();
                    int count = COUNTS[phase];
                    server.execute(() -> {
                        var player = server.getPlayerList().getPlayer(playerId);
                        if (player == null) return;
                        var data = (AttachmentTarget) player;
                        data.setAttached(ModAttachments.NEX_V2_KILLS, 682);
                        data.setAttached(ModAttachments.NEX_V2_CLASS, NexClass.OCULTISTA.id());
                        data.setAttached(ModAttachments.NEX_V2_AFFINITY, ElementType.KNOWLEDGE.id());
                        data.setAttached(ModAttachments.ACTIVE_SKILLS, List.of(SkillDefinition.HIDDEN_KNOWLEDGE.id()));
                        data.setAttached(ModAttachments.PARANORMAL_POWERS, List.of(ParanormalPower.KNOWLEDGE_EXPANSION.id()));
                        player.setGameMode(GameType.CREATIVE);
                        server.overworld().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
                        server.overworld().setDayTime(6000);
                        server.overworld().setWeatherParameters(12000, 0, false, false);
                        if (phase == 0) {
                            var world = server.overworld();
                            var spawn = world.getSharedSpawnPos();
                            int x = spawn.getX() + 40, z = spawn.getZ() + 40;
                            int y = world.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                            player.teleportTo(world, x + 0.5, y, z + 0.5, 0, 8);
                        }
                        player.getInventory().clearContent();
                        RitualManager.learnAll(player, RitualVersion.VERDADEIRO);
                        data.setAttached(ModAttachments.RITUAL_VERSIONS,
                                RITUALS.stream().map(ritual -> ritual.id() + "=" + VERSIONS[phase].ordinal()).toList());
                        RitualManager.save(player, RITUALS.subList(0, count).stream().map(RitualDefinition::id).toList());
                        EffortManager.set(player, 1000, 1000);
                        var selected = RITUALS.get(SELECTED[phase]);
                        try {
                            var method = dev.espiral.arsenal.network.ModNetworking.class.getDeclaredMethod("ritualEffortCost", net.minecraft.server.level.ServerPlayer.class, RitualDefinition.class);
                            method.setAccessible(true);
                            expectedCost = (String) method.invoke(null, player, selected);
                        } catch (Exception e) { throw new RuntimeException(e); }
                        prepared = true;
                    });
                    return;
                }
                if (!prepared || ClientRitualState.active().size() != COUNTS[phase]) return;
                var selectedRitual = RITUALS.get(SELECTED[phase]);
                if (ClientRitualState.version(selectedRitual.id()) != VERSIONS[phase]) return;
                if (!expectedCost.equals(ClientRitualState.effortCost(SELECTED[phase]))) return;
                set(EspiralArsenalClient.class, null, "ritualWheelWasOpen", true);
                KeyMapping key = (KeyMapping) get(EspiralArsenalClient.class, null, "CYCLE_RITUAL");
                key.setDown(true);
                var slot = RitualWheelLayout.slots(COUNTS[phase]).get(SELECTED[phase]);
                var geometry = RitualWheelLayout.geometry(client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight());
                double x = geometry.slotX(slot);
                double y = geometry.slotY(slot);
                client.gui.getChat().clearMessages(false);
                client.getToasts().clear();
                set(client.mouseHandler.getClass(), client.mouseHandler, "xpos", x * client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth());
                set(client.mouseHandler.getClass(), client.mouseHandler, "ypos", y * client.getWindow().getScreenHeight() / client.getWindow().getGuiScaledHeight());
                if (++ticks >= 20 && ClientRitualState.selected() == SELECTED[phase] && !checkingServer) {
                    checkingServer = true;
                    var server = client.getSingleplayerServer();
                    var id = client.player.getUUID();
                    int wanted = SELECTED[phase];
                    server.execute(() -> serverConfirmed = RitualManager.selectedIndex(server.getPlayerList().getPlayer(id)) == wanted);
                }
                captureAtRenderEnd();
                if (ticks > 100 && !serverConfirmed) throw new AssertionError("mouse selection not confirmed by server, phase " + phase);
            } catch (Throwable failure) { failure.printStackTrace(); finish(client, "FAIL: " + failure); }
        });
    }

    public static void captureFrame() {
        if (instance != null) instance.captureAtRenderEnd();
    }

    private void captureAtRenderEnd() {
            if (finished || phase >= COUNTS.length || !serverConfirmed || !EspiralArsenalClient.isRitualSelectorOpen()) return;
            if (++frames < 30) return;
            try {
                Files.createDirectories(output);
                try (var image = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
                    int whitePixels = 0;
                    for (int y = Math.max(0, image.getHeight() / 2 - 180); y < Math.min(image.getHeight(), image.getHeight() / 2 + 180); y++) {
                        for (int x = image.getWidth() / 2 - 260; x < image.getWidth() / 2 + 260; x++) {
                            int pixel = image.getPixelRGBA(x, y);
                            if ((pixel & 255) > 225 && ((pixel >> 8) & 255) > 225 && ((pixel >> 16) & 255) > 225) whitePixels++;
                        }
                    }
                    if (whitePixels < 1000) throw new AssertionError("wheel artwork absent from captured frame");
                    image.writeToFile(output.resolve(IMAGES[phase]));
                }
                Files.writeString(output.resolve("progress.txt"), "Captured " + IMAGES[phase]);
                report.append("PASS ").append(IMAGES[phase]).append("; custo sincronizado ").append(expectedCost).append(" PE; versão ").append(VERSIONS[phase]).append("; ").append(COUNTS[phase]).append(" rituais.\n");
                phase++; ticks = 0; frames = 0; requested = false; prepared = false; serverConfirmed = false; checkingServer = false;
                set(EspiralArsenalClient.class, null, "ritualWheelHoverIndex", -1);
            } catch (Throwable failure) { failure.printStackTrace(); finish(Minecraft.getInstance(), "FAIL: " + failure); }
    }
    private void checkLayouts(Minecraft client) throws Exception {
        int profiles = 0; float minimumScale = 1;
        for (var ritual : RitualDefinition.values()) for (var version : RitualVersion.values()) {
            var card = RitualWheelStats.layout(client, ritual, version, "1–25");
            if (Math.hypot(card.width(), card.height()) * card.scale() > 108.01) throw new AssertionError("outside central circle " + ritual + version);
            if (card.rows().isEmpty()) throw new AssertionError("empty summary");
            for (var row : card.rows()) {
                if (row.width() > RitualWheelStats.MAX_WIDTH) throw new AssertionError("row overflow " + ritual);
                for (var cell : row.cells()) {
                    String value = cell.stat().value().getString();
                    if (value.isBlank() || value.startsWith("hud.")) throw new AssertionError("missing translation " + value);
                    if (client.getResourceManager().getResource(cell.stat().icon().texture).isEmpty()) throw new AssertionError("missing icon");
                }
            }
            minimumScale = Math.min(minimumScale, card.scale()); profiles++;
        }
        for (int i = 0; i < 3; i++) {
            var profile = RitualWheelStats.profile(RitualDefinition.CURSE_WEAPON_KNOWLEDGE, RitualVersion.values()[i]);
            if (!profile.get(0).value().getString().equals(new String[]{"+2", "+3", "+6"}[i])) throw new AssertionError("curse weapon version regression");
            if (!RitualWheelStats.profile(RitualDefinition.BLOOD_ARMOR, RitualVersion.values()[i]).get(0).value().getString().equals(new String[]{"+4", "+6", "+10"}[i])) throw new AssertionError("armor version regression");
        }
        for (int count = 1; count <= 13; count++) for (int index = 0; index < count; index++) {
            var slot = RitualWheelLayout.slots(count).get(index);
            if (RitualWheelLayout.hoveredIndex(count, slot.x() - 128, slot.y() - 128) != index) throw new AssertionError("wheel selection mismatch");
        }
        report.append("PASS ").append(profiles).append(" perfis: fontes reais, limites do círculo, traduções, ícones, +2/+3/+6 e +4/+6/+10, seleção 1–13 rituais. Escala mínima: ").append(minimumScale).append(".\n");
        Files.createDirectories(output); Files.writeString(output.resolve("layout-check.txt"), report.toString());
    }
    private void finish(Minecraft client, String result) {
        if (finished) return;
        finished = true;
        System.out.println(result);
        try { Files.createDirectories(output); Files.writeString(output.resolve("result.txt"), result); }
        catch (Exception failure) { failure.printStackTrace(); }
        client.stop();
    }
    private static Object get(Class<?> type, Object object, String name) throws Exception {
        Field field = type.getDeclaredField(name); field.setAccessible(true); return field.get(object);
    }
    private static void set(Class<?> type, Object object, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name); field.setAccessible(true); field.set(object, value);
    }
}
