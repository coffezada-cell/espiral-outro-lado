package dev.espiral.arsenal.system;

/*
 * Transforma acontecimentos do jogo em desbloqueios, como espaços de habilidades
 * e rituais. Usa os dados de ModAttachments e consulta o NEX do jogador.
 */

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.network.ModNetworking;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;

import java.util.ArrayList;
import java.util.List;

public final class ProgressionManager {
    private static final int BASE_RITUAL_LIMIT = 10;
    private static final List<String> SKILL_MILESTONES = List.of(
            "50_hostis", "golem_de_ferro", "5_paranormais", "voo_de_elytra"
    );

    private ProgressionManager() {}
    private static AttachmentTarget data(ServerPlayer player) { return (AttachmentTarget) player; }

    public static void recordKill(ServerPlayer player, LivingEntity killed) {
        if (killed instanceof Enemy) {
            int kills = data(player).getAttachedOrCreate(ModAttachments.HOSTILE_KILLS) + 1;
            data(player).setAttached(ModAttachments.HOSTILE_KILLS, kills);
            if (kills >= 50) unlockSkillSlot(player, "50_hostis");
        }
        if (BuiltInRegistries.ENTITY_TYPE.getKey(killed.getType()).getPath().equals("iron_golem")) {
            unlockSkillSlot(player, "golem_de_ferro");
        }
        var typeId = BuiltInRegistries.ENTITY_TYPE.getKey(killed.getType());
        boolean paranormal = killed.getTags().contains("espiral_paranormal")
                || (typeId.getNamespace().equals(EspiralArsenal.MOD_ID)
                    && (killed.getType().getCategory() == MobCategory.MONSTER
                        || killed.getType().getCategory() == MobCategory.CREATURE));
        paranormal &= !(killed instanceof dev.espiral.arsenal.entity.PacocaVendorEntity)
                && !(killed instanceof dev.espiral.arsenal.entity.OrderNpcEntity);
        if (paranormal) {
            int oldKills = data(player).getAttachedOrCreate(ModAttachments.PARANORMAL_KILLS);
            int kills = oldKills == Integer.MAX_VALUE ? oldKills : oldKills + 1;
            data(player).setAttached(ModAttachments.PARANORMAL_KILLS, kills);
            if (kills >= 5) unlockSkillSlot(player, "5_paranormais");
            NexSystem.recordParanormalKill(player, killed);
        }
    }

    public static void recordElytraFlight(ServerPlayer player) {
        unlockSkillSlot(player, "voo_de_elytra");
    }

    public static void recordRitualHostileKill(ServerPlayer player) {
        int kills = data(player).getAttachedOrCreate(ModAttachments.RITUAL_HOSTILE_KILLS) + 1;
        data(player).setAttached(ModAttachments.RITUAL_HOSTILE_KILLS, kills);
    }

    public static int ritualSlots(ServerPlayer player) {
        int override = data(player).getAttachedOrCreate(ModAttachments.RITUAL_SLOT_OVERRIDE);
        int expansion = ParanormalPowers.has(player, ParanormalPower.KNOWLEDGE_EXPANSION)
                ? ParanormalPowers.affinity(player, ParanormalPower.KNOWLEDGE_EXPANSION) ? 2 : 1 : 0;
        return RitualSlotBudget.calculate(NexSystem.nex(player), NexSystem.playerClass(player), override,
                SkillManager.has(player, SkillDefinition.HIDDEN_KNOWLEDGE), expansion);
    }

    public static Component status(ServerPlayer player) {
        Component result = Component.translatable("command.espiral_arsenal.status",
                EffortManager.getCurrent(player), EffortManager.getMax(player),
                SkillManager.slots(player), ritualSlots(player))
                .append(Component.translatable("command.espiral_arsenal.nex_status",
                        NexSystem.nex(player), NexSystem.availableCircle(player)));
        if (NexSystem.affinity(player) != null) result = result.copy().append(Component.translatable(
                "command.espiral_arsenal.nex_affinity_status",
                Component.translatable(NexSystem.affinity(player).translationKey())));
        return result;
    }

    public static void setSkillSlots(ServerPlayer player, int slots) {
        int safeSlots = Math.max(2, Math.min(6, slots));
        RitualManager.learnedIds(player);
        List<String> equipped = data(player).getAttachedOrCreate(ModAttachments.ACTIVE_SKILLS);
        List<String> completed = SKILL_MILESTONES.subList(0, safeSlots - 2);
        data(player).setAttached(ModAttachments.UNLOCKED_MILESTONES, List.copyOf(completed));
        data(player).setAttached(ModAttachments.HOSTILE_KILLS,
                completed.contains("50_hostis") ? 50 : 0);
        // Administrative skill-slot changes must not rewrite either paranormal kill counter.
        data(player).setAttached(ModAttachments.SKILL_SLOTS, safeSlots);
        SkillManager.save(player, equipped);
        EffortManager.set(player, EffortManager.getCurrent(player), EffortManager.getMax(player));
        ModNetworking.syncRituals(player);
    }

    public static void setRitualSlots(ServerPlayer player, int slots) {
        int safeSlots = Math.max(2, Math.min(BASE_RITUAL_LIMIT, slots));
        RitualManager.learnedIds(player);
        List<String> prepared = data(player).getAttachedOrCreate(ModAttachments.ACTIVE_RITUALS);
        data(player).setAttached(ModAttachments.RITUAL_SLOT_OVERRIDE, safeSlots);
        RitualManager.save(player, prepared);
    }

    private static void unlockSkillSlot(ServerPlayer player, String milestone) {
        List<String> milestones = data(player).getAttachedOrCreate(ModAttachments.UNLOCKED_MILESTONES);
        if (milestones.contains(milestone)) return;
        List<String> updated = new ArrayList<>(milestones);
        updated.add(milestone);
        data(player).setAttached(ModAttachments.UNLOCKED_MILESTONES, List.copyOf(updated));
        int baseSlots = Math.min(6, data(player).getAttachedOrCreate(ModAttachments.SKILL_SLOTS) + 1);
        data(player).setAttached(ModAttachments.SKILL_SLOTS, baseSlots);
        player.displayClientMessage(Component.translatable("message.espiral_arsenal.skill_slot_unlocked",
                SkillManager.slots(player)), false);
        ModNetworking.syncRituals(player);
    }

}
