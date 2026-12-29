package dev.espiral.arsenal.system;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.registry.ModEffects;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.ArrayList;
import java.util.List;

/** Tracks doses in a rolling five-minute window, including across reconnects. */
public final class AdrenalineManager {
    private static final long WINDOW_TICKS = 5L * 60L * 20L;
    private static final long DEPENDENCE_TICKS = 3L * 60L * 20L;
    private static final long RELIEF_TICKS = 20L * 20L;

    private AdrenalineManager() {}

    public static boolean recordUse(ServerPlayer player) {
        return recordUse(player, ModDeathMessages.Cause.ADRENALINE_OVERDOSE);
    }

    public static boolean recordUse(ServerPlayer player, ModDeathMessages.Cause overdoseCause) {
        AttachmentTarget data = (AttachmentTarget) player;
        long now = player.server.overworld().getGameTime();
        List<Long> recent = new ArrayList<>();
        for (long tick : data.getAttachedOrCreate(ModAttachments.ADRENALINE_USE_TICKS)) {
            if (tick > now - WINDOW_TICKS && tick <= now) recent.add(tick);
        }
        recent.add(now);
        data.setAttached(ModAttachments.ADRENALINE_USE_TICKS, List.copyOf(recent));

        if (recent.size() >= 10) {
            player.addEffect(new MobEffectInstance(ModEffects.OVERDOSE, 600));
            player.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.CONFUSION, 600));
            player.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 600));
            return true;
        }

        long until = data.getAttachedOrCreate(ModAttachments.ADRENALINE_DEPENDENCE_UNTIL);
        if (until > now) {
            // Another dose briefly hides withdrawal; the original expiry is not reset.
            data.setAttached(ModAttachments.ADRENALINE_RELIEF_UNTIL, now + RELIEF_TICKS);
            player.removeEffect(ModEffects.DEPENDENT);
        } else if (recent.size() >= 5) {
            until = now + DEPENDENCE_TICKS;
            data.setAttached(ModAttachments.ADRENALINE_DEPENDENCE_UNTIL, until);
            data.setAttached(ModAttachments.ADRENALINE_RELIEF_UNTIL, -1L);
            player.addEffect(new MobEffectInstance(ModEffects.DEPENDENT, (int) DEPENDENCE_TICKS));
        }
        return false;
    }

    public static void tick(ServerPlayer player) {
        AttachmentTarget data = (AttachmentTarget) player;
        long now = player.server.overworld().getGameTime();
        long until = data.getAttachedOrCreate(ModAttachments.ADRENALINE_DEPENDENCE_UNTIL);
        if (until <= 0L) return;
        if (now >= until) {
            data.setAttached(ModAttachments.ADRENALINE_DEPENDENCE_UNTIL, -1L);
            data.setAttached(ModAttachments.ADRENALINE_RELIEF_UNTIL, -1L);
            return;
        }
        long reliefUntil = data.getAttachedOrCreate(ModAttachments.ADRENALINE_RELIEF_UNTIL);
        if (reliefUntil > now) {
            if (player.hasEffect(ModEffects.DEPENDENT)) player.removeEffect(ModEffects.DEPENDENT);
        } else if (!player.hasEffect(ModEffects.DEPENDENT)) {
            player.addEffect(new MobEffectInstance(ModEffects.DEPENDENT, (int) (until - now)));
            data.setAttached(ModAttachments.ADRENALINE_RELIEF_UNTIL, -1L);
        }
    }
}
