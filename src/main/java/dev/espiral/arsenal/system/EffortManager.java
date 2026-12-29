package dev.espiral.arsenal.system;

/*
 * Operações de Pontos de Esforço (PE). Consulte estas rotinas para ler,
 * consumir ou recuperar PE e manter os limites e a sincronização usados pelo mod.
 */

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.network.ModNetworking;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.FrameType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import dev.espiral.arsenal.registry.ModEffects;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class EffortManager {
    private EffortManager() {
    }

    private static AttachmentTarget data(ServerPlayer player) {
        return (AttachmentTarget) player;
    }

    public static int getCurrent(ServerPlayer player) {
        return Math.min(data(player).getAttachedOrCreate(ModAttachments.CURRENT_EFFORT), getMax(player));
    }

    public static int getMax(ServerPlayer player) {
        int base = Math.max(2, data(player).getAttachedOrCreate(ModAttachments.MAX_EFFORT));
        int full = Math.max(2, base + bonusMaximum(player) - ParanormalPowers.effortPenalty(player));
        return player.hasEffect(ModEffects.BROKEN) ? Math.max(1, full * 7 / 10) : full;
    }

    public static void sync(ServerPlayer player) {
        ModNetworking.syncEffort(player, getCurrent(player), getMax(player));
    }

    public static void set(ServerPlayer player, int current, int maximum) {
        // A temporary cap or a helmet penalty can clamp the visible value to the minimum.
        // Never reverse that clamped value into the persistent capacity on a routine update.
        int previous = getMax(player);
        if (previous != maximum) {
            int base = data(player).getAttachedOrCreate(ModAttachments.MAX_EFFORT);
            int adjusted = player.hasEffect(ModEffects.BROKEN) || (previous == 2 && maximum > previous)
                    ? base + maximum - previous
                    : maximum - bonusMaximum(player) + ParanormalPowers.effortPenalty(player);
            data(player).setAttached(ModAttachments.MAX_EFFORT, Math.max(2, adjusted));
        }
        data(player).setAttached(ModAttachments.CURRENT_EFFORT, Math.max(0, Math.min(current, getMax(player))));
        sync(player);
    }

    private static int bonusMaximum(ServerPlayer player) {
        int pieces = ArmorCurseSystem.count(player, CurseType.ADDITIONAL_EFFORT);
        NexClass chosen = NexSystem.playerClass(player);
        int classBonus = chosen == NexClass.ESPECIALISTA ? 4
                : chosen == NexClass.OCULTISTA ? NexSystem.nex(player) / 3 : 0;
        return (SkillManager.has(player, SkillDefinition.ORDER_MEMBER) ? 5 : 0)
                + classBonus + EquipmentBonuses.extraEffort(player)
                + (pieces == 0 ? 0 : 4 + (pieces - 1) * 3);
    }

    public static boolean consume(ServerPlayer player, int amount) {
        amount = effectiveCost(player, amount);
        int current = getCurrent(player);
        if (current < amount) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.not_enough_effort", amount), true);
            return false;
        }

        set(player, current - amount, getMax(player));
        return true;
    }

    public static int effectiveCost(ServerPlayer player, int baseAmount) {
        int safe = Math.max(0, baseAmount);
        return player.hasEffect(ModEffects.DESOLATED) ? safe * 2 : safe;
    }

    public static int affordableBaseAmount(ServerPlayer player) {
        return getCurrent(player) / (player.hasEffect(ModEffects.DESOLATED) ? 2 : 1);
    }

    public static boolean consumeWeaponSkill(ServerPlayer player, int baseAmount) {
        return consume(player, SkillManager.weaponSkillCost(player, baseAmount));
    }

    public static void restore(ServerPlayer player, int amount) {
        if (amount > 0) {
            set(player, getCurrent(player) + amount, getMax(player));
        }
    }

    public static void restoreSleep(ServerPlayer player) {
        double fraction = NexSystem.playerClass(player) == NexClass.OCULTISTA ? 0.5D : 0.25D;
        fraction += MedicationManager.consumeSleepBonus(player);
        if (player.getInventory().countItem(dev.espiral.arsenal.registry.ModItems.SEVERED_FINGER) > 0) fraction = 0.10D;
        int amount = Math.max(1, (int) Math.ceil(getMax(player) * fraction));
        restore(player, amount);
    }

    public static void rewardAdvancement(ServerPlayer player, String advancementId, int amount) {
        AttachmentTarget data = data(player);
        List<String> rewarded = data.getAttachedOrCreate(ModAttachments.REWARDED_ADVANCEMENTS);
        if (rewarded.contains(advancementId)) {
            return;
        }

        List<String> updated = new ArrayList<>(rewarded);
        updated.add(advancementId);
        data.setAttached(ModAttachments.REWARDED_ADVANCEMENTS, List.copyOf(updated));

        int newMaximum = getMax(player) + amount;
        set(player, getCurrent(player) + amount, newMaximum);
        player.displayClientMessage(Component.translatable("message.espiral_arsenal.advancement_effort", amount, newMaximum), false);
    }

    public static void auditCompletedAdvancements(ServerPlayer player) {
        List<String> rewarded = data(player).getAttachedOrCreate(ModAttachments.REWARDED_ADVANCEMENTS);
        Set<String> updated = new LinkedHashSet<>(rewarded);
        int reward = 0;

        for (Advancement advancement : player.server.getAdvancements().getAllAdvancements()) {
            if (!advancement.getId().getNamespace().equals("minecraft")
                    || advancement.getDisplay() == null
                    || !player.getAdvancements().getOrStartProgress(advancement).isDone()
                    || !updated.add(advancement.getId().toString())) {
                continue;
            }
            FrameType frame = advancement.getDisplay().getFrame();
            reward += frame == FrameType.CHALLENGE ? 4 : frame == FrameType.GOAL ? 2 : 1;
        }

        if (reward <= 0) return;
        data(player).setAttached(ModAttachments.REWARDED_ADVANCEMENTS, List.copyOf(updated));
        int newMaximum = getMax(player) + reward;
        set(player, getCurrent(player) + reward, newMaximum);
        player.displayClientMessage(Component.translatable(
                "message.espiral_arsenal.advancement_effort_reconciled", reward, newMaximum), false);
    }
}
