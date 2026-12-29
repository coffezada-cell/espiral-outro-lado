package dev.espiral.arsenal.system;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.item.MedicationItem;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;
import java.util.List;

/** Fixed-size player data; no entity references, global maps or offline catch-up bursts. */
public final class MedicationManager {
    private MedicationManager() {}
    private record Recovery(AttachmentType<List<Long>> state, int seconds) {}
    private static final Recovery LISDEX = new Recovery(ModAttachments.LISDEX_RECOVERY, 10);
    private static final Recovery ANTIEMETIC = new Recovery(ModAttachments.ANTIEMETIC_RECOVERY, 2);

    public static void use(ServerPlayer player, MedicationItem.Kind kind) {
        AttachmentTarget data = (AttachmentTarget) player;
        switch (kind) {
            case MELATONIN -> data.setAttached(ModAttachments.MELATONIN_PENDING, true);
            case LISDEXAMFETAMINE -> {
                EffortManager.restore(player, 5);
                start(player, LISDEX);
            }
            case ANTIEMETIC -> {
                EffortManager.restore(player, 2);
                start(player, ANTIEMETIC);
            }
        }
    }

    private static void start(ServerPlayer player, Recovery recovery) {
        // Another dose refreshes this medicine's schedule; different medicines remain independent.
        ((AttachmentTarget) player).setAttached(recovery.state,
                List.of(player.server.overworld().getGameTime() + 20, (long) recovery.seconds));
    }

    public static void tick(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return;
        pulse(player, LISDEX);
        pulse(player, ANTIEMETIC);
    }

    private static void pulse(ServerPlayer player, Recovery recovery) {
        AttachmentTarget data = (AttachmentTarget) player;
        List<Long> state = data.getAttachedOrCreate(recovery.state);
        if (state.size() != 2 || state.get(1) <= 0) return;
        long now = player.server.overworld().getGameTime();
        if (now < state.get(0)) return;
        EffortManager.restore(player, 1);
        long left = Math.min(recovery.seconds, state.get(1)) - 1;
        data.setAttached(recovery.state, left > 0 ? List.of(now + 20, left) : List.of());
    }

    /** Ten additional percentage points of maximum PE, consumed only by a completed sleep. */
    public static double consumeSleepBonus(ServerPlayer player) {
        AttachmentTarget data = (AttachmentTarget) player;
        if (!data.getAttachedOrCreate(ModAttachments.MELATONIN_PENDING)) return 0;
        data.setAttached(ModAttachments.MELATONIN_PENDING, false);
        return .10D;
    }
}
