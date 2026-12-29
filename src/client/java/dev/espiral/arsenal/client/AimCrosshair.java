package dev.espiral.arsenal.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.client.firearm.FirearmAnimations;
import dev.espiral.arsenal.item.FirearmController;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class AimCrosshair {
    private static final Path SETTING = FabricLoader.getInstance().getConfigDir()
            .resolve("espiral_arsenal-hide-crosshair.txt");
    private static boolean hideWhileAiming;

    private AimCrosshair() {}

    static void register() {
        try {
            hideWhileAiming = Files.isRegularFile(SETTING) && Boolean.parseBoolean(Files.readString(SETTING).trim());
        } catch (IOException e) {
            EspiralArsenal.LOGGER.warn("Falha ao ler a preferência da mira", e);
        }
        var toggle = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.espiral_arsenal.toggle_aim_crosshair", InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(), "category.espiral_arsenal"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggle.consumeClick()) {
                if (client.player == null || client.screen != null) continue;
                hideWhileAiming = !hideWhileAiming;
                client.player.displayClientMessage(Component.translatable(hideWhileAiming
                        ? "hud.espiral_arsenal.aim_crosshair.hidden"
                        : "hud.espiral_arsenal.aim_crosshair.visible"), true);
                try {
                    Files.writeString(SETTING, Boolean.toString(hideWhileAiming));
                } catch (IOException e) {
                    EspiralArsenal.LOGGER.warn("Falha ao salvar a preferência da mira", e);
                }
            }
        });
    }

    public static boolean hidden(Minecraft client) {
        return hideWhileAiming && client.player != null && (FirearmController.isAiming(client.player)
                || FirearmAnimations.aimProgress(client.player, client.getFrameTime()) > 0.01F);
    }
}
