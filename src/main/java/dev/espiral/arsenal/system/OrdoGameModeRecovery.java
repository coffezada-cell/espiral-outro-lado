package dev.espiral.arsenal.system;

import dev.espiral.arsenal.data.ModAttachments;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/** Only repairs game modes left by old releases. Ordo blocks use normal breaking rules. */
public final class OrdoGameModeRecovery {
    private OrdoGameModeRecovery() {}

    public static void register() {
        // Migrate players who were left in Adventure by previous mod versions.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                AttachmentTarget data = (AttachmentTarget) player;
                int previous = data.getAttachedOrCreate(ModAttachments.ORDO_PREVIOUS_GAME_MODE);
                if (previous == -1) continue;
                data.setAttached(ModAttachments.ORDO_PREVIOUS_GAME_MODE, -1);
                if (player.gameMode.getGameModeForPlayer() == GameType.ADVENTURE) {
                    GameType restore = GameType.byId(previous);
                    if (restore != GameType.ADVENTURE) player.setGameMode(restore);
                }
            }
        });
    }

}
