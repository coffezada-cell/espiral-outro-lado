package dev.espiral.arsenal.system;

import dev.espiral.arsenal.data.ModAttachments;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.server.level.ServerPlayer;
import java.util.ArrayList;
import java.util.List;

/** Slow server-side sampling; only nearby online pairs are visited. No runtime player references retained. */
public final class MentalStrain {
    private static final double RADIUS_SQUARED = 32 * 32;
    private MentalStrain() {}

    public static void tick(ServerPlayer player) {
        MentalExhaustion.tick(player);
        if (player.tickCount % 200 != 0 || !player.isAlive() || player.isSpectator()) return;
        AttachmentTarget data = (AttachmentTarget) player;
        List<String> times = new ArrayList<>(data.getAttachedOrCreate(ModAttachments.RELATION_SECONDS));
        for (ServerPlayer other : player.serverLevel().getPlayers(other -> other != player
                && other.isAlive() && !other.isSpectator() && player.distanceToSqr(other) <= RADIUS_SQUARED)) {
            String prefix = other.getUUID() + "=";
            int previous = seconds(times, prefix);
            if (previous >= 10800) continue;
            times.removeIf(value -> value.startsWith(prefix));
            times.add(prefix + Math.min(10800, previous + 10));
        }
        data.setAttached(ModAttachments.RELATION_SECONDS, List.copyOf(times));
    }

    private static int seconds(List<String> values, String prefix) {
        for (String value : values) if (value.startsWith(prefix)) {
            try { return Math.max(0, Integer.parseInt(value.substring(prefix.length()))); }
            catch (NumberFormatException ignored) { return 0; }
        }
        return 0;
    }

    public static void onDeath(ServerPlayer deceased) {
        if (!deceased.serverLevel().getGameRules().getBoolean(
                dev.espiral.arsenal.registry.ModGameRules.ALLY_DEATH_PE_LOSS)) return;
        for (ServerPlayer witness : deceased.serverLevel().getPlayers(player -> player != deceased
                && player.isAlive() && !player.isCreative() && !player.isSpectator()
                && player.distanceToSqr(deceased) <= RADIUS_SQUARED)) {
            int seconds = seconds(((AttachmentTarget) witness).getAttachedOrCreate(ModAttachments.RELATION_SECONDS),
                    deceased.getUUID() + "=");
            int penalty = Math.min(20, 2 + seconds / 600);
            EffortManager.set(witness, EffortManager.getCurrent(witness) - penalty,
                    EffortManager.getMax(witness));
            witness.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "A perda de alguém próximo reduziu seus PE atuais em " + penalty + "."));
        }
    }
}
