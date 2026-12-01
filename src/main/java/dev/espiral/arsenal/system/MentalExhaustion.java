package dev.espiral.arsenal.system;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.registry.ModEffects;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** One random symptom per low-PE episode; unrelated potion/ritual effects are left alone. */
final class MentalExhaustion {
    private static final int DURATION = 100;
    private static final Map<UUID, AppliedEffect> APPLIED = new HashMap<>();

    private MentalExhaustion() {}

    static void tick(ServerPlayer player) {
        AttachmentTarget data = (AttachmentTarget) player;
        if (!player.isAlive() || player.isCreative() || player.isSpectator()
                || EffortManager.getCurrent(player) * 10L > EffortManager.getMax(player)) {
            clear(player);
            if (data.getAttachedOrCreate(ModAttachments.MENTAL_EXHAUSTION_CHOICE) != -1)
                data.setAttached(ModAttachments.MENTAL_EXHAUSTION_CHOICE, -1);
            return;
        }
        int choice = data.getAttachedOrCreate(ModAttachments.MENTAL_EXHAUSTION_CHOICE);
        if (choice < 0 || choice >= 5) {
            choice = player.getRandom().nextInt(5);
            data.setAttached(ModAttachments.MENTAL_EXHAUSTION_CHOICE, choice);
        }
        MobEffect effect = switch (choice) {
            case 0 -> MobEffects.CONFUSION;
            case 1 -> MobEffects.WEAKNESS;
            case 2 -> MobEffects.DARKNESS;
            case 3 -> ModEffects.FRIGHTENED;
            default -> MobEffects.MOVEMENT_SLOWDOWN;
        };
        int amplifier = choice == 1 ? 1 : 0;
        MobEffectInstance current = player.getEffect(effect);
        AppliedEffect previous = APPLIED.get(player.getUUID());
        // Let an effect from another source expire naturally before taking ownership.
        if (current != null && (previous == null || !previous.owns(player, current))) return;
        if (current != null && current.getDuration() > DURATION - 20) return;
        MobEffectInstance next = new MobEffectInstance(effect, DURATION, amplifier);
        player.addEffect(next);
        MobEffectInstance applied = player.getEffect(effect);
        if (applied == next || current != null && applied == current) {
            APPLIED.put(player.getUUID(), new AppliedEffect(applied, player.tickCount + DURATION));
        }
    }

    static void clear(ServerPlayer player) {
        AppliedEffect applied = APPLIED.remove(player.getUUID());
        if (applied != null && applied.owns(player, player.getEffect(applied.instance.getEffect()))) {
            player.removeEffect(applied.instance.getEffect());
        }
    }

    static void clearAll() { APPLIED.clear(); }

    private record AppliedEffect(MobEffectInstance instance, int expiresAt) {
        boolean owns(ServerPlayer player, MobEffectInstance current) {
            return current == instance && current.getDuration() == expiresAt - player.tickCount;
        }
    }
}
