package dev.espiral.arsenal.client;

import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.item.GauntletController;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;

public final class GauntletClientController {
    private static final boolean BETTER_COMBAT_LOADED = FabricLoader.getInstance().isModLoaded("bettercombat");
    private static boolean nextPhysicalLeft = true;

    private GauntletClientController() {}

    public static boolean isEquipped(Minecraft client) {
        return client.player != null && GauntletController.isPairEquipped(client.player);
    }

    public static boolean usesBetterCombat() {
        return BETTER_COMBAT_LOADED;
    }

    public static void tick(Minecraft client) {
        if (client.player != null) GauntletController.updateAttackSpeed(client.player);
        if (BETTER_COMBAT_LOADED) return;
        if (!isEquipped(client) || client.screen != null || client.player.isSpectator()) {
            nextPhysicalLeft = true;
            return;
        }

        boolean left = client.options.keyAttack.isDown();
        boolean right = client.options.keyUse.isDown();
        if ((!left && !right) || client.player.getAttackStrengthScale(0.5F) < 1.0F) return;

        boolean physicalLeft = left && !right;
        if (left && right) {
            physicalLeft = nextPhysicalLeft;
            nextPhysicalLeft = !nextPhysicalLeft;
        }
        boolean offhand = physicalLeft == (client.player.getMainArm() == HumanoidArm.RIGHT);

        var buffer = PacketByteBufs.create();
        buffer.writeBoolean(offhand);
        ClientPlayNetworking.send(ModNetworking.GAUNTLET_PUNCH, buffer);

        client.player.swing(offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        client.player.resetAttackStrengthTicker();
    }
}
