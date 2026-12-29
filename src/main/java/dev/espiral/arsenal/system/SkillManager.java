package dev.espiral.arsenal.system;

/*
 * Gerencia as habilidades equipadas e seus conjuntos. Consulte SkillDefinition
 * para a identidade de cada habilidade e os sistemas de combate para os efeitos aplicados.
 */

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public final class SkillManager {
    public static final int PRESET_COUNT = 4;
    private SkillManager() {}

    private static AttachmentTarget data(ServerPlayer player) { return (AttachmentTarget) player; }

    public static List<String> activeIds(ServerPlayer player) {
        List<String> stored = data(player).getAttachedOrCreate(ModAttachments.ACTIVE_SKILLS);
        List<String> valid = stored.stream()
                .filter(id -> SkillDefinition.byId(id) != null)
                .distinct()
                .limit(slots(player))
                .toList();
        if (!valid.equals(stored)) {
            data(player).setAttached(ModAttachments.ACTIVE_SKILLS, valid);
        }
        return valid;
    }

    public static boolean has(ServerPlayer player, SkillDefinition skill) {
        return activeIds(player).contains(skill.id())
                || data(player).getAttachedOrCreate(ModAttachments.PERMANENT_SKILLS).contains(skill.id());
    }

    public static boolean isCounterAttackReady(ServerPlayer player) {
        return data(player).getAttachedOrCreate(ModAttachments.COUNTER_CRITICAL);
    }

    public static void setCounterAttackReady(ServerPlayer player, boolean ready) {
        if (isCounterAttackReady(player) == ready) return;
        data(player).setAttached(ModAttachments.COUNTER_CRITICAL, ready);
        ModNetworking.syncCounterAttack(player);
    }

    public static int slots(ServerPlayer player) {
        int base = Math.max(2, Math.min(6, data(player).getAttachedOrCreate(ModAttachments.SKILL_SLOTS)));
        NexClass chosen = NexSystem.playerClass(player);
        if (chosen == NexClass.COMBATENTE) return Math.min(7, base + 1);
        if (chosen == NexClass.ESPECIALISTA) return Math.min(8, base + 2);
        return base;
    }

    public static void save(ServerPlayer player, List<String> ids) {
        boolean hadOrderMember = has(player, SkillDefinition.ORDER_MEMBER);
        List<String> valid = new ArrayList<>();
        for (String id : new LinkedHashSet<>(ids)) {
            if (SkillDefinition.byId(id) != null && valid.size() < slots(player)) valid.add(id);
        }
        data(player).setAttached(ModAttachments.ACTIVE_SKILLS, List.copyOf(valid));
        List<String> presets = new ArrayList<>(presets(player));
        presets.set(activePreset(player), String.join(",", valid));
        data(player).setAttached(ModAttachments.SKILL_PRESETS, List.copyOf(presets));
        if (!valid.contains(SkillDefinition.COUNTER_ATTACKER.id())) {
            setCounterAttackReady(player, false);
        }
        RitualManager.save(player, RitualManager.preparedIds(player));
        if (hadOrderMember && !valid.contains(SkillDefinition.ORDER_MEMBER.id())) {
            EffortManager.set(player, EffortManager.getCurrent(player), EffortManager.getMax(player));
        } else {
            EffortManager.sync(player);
        }
    }

    public static int activePreset(ServerPlayer player) {
        return Math.max(0, Math.min(PRESET_COUNT - 1,
                data(player).getAttachedOrCreate(ModAttachments.SELECTED_SKILL_PRESET)));
    }

    public static boolean activatePreset(ServerPlayer player, int selected) {
        if (selected < 0 || selected >= PRESET_COUNT || selected == activePreset(player)) return false;
        List<String> stored = presets(player);
        data(player).setAttached(ModAttachments.SELECTED_SKILL_PRESET, selected);
        String encoded = stored.get(selected);
        save(player, encoded.isEmpty() ? List.of() : List.of(encoded.split(",")));
        ModNetworking.syncRituals(player);
        return true;
    }

    private static List<String> presets(ServerPlayer player) {
        List<String> stored = data(player).getAttachedOrCreate(ModAttachments.SKILL_PRESETS);
        if (stored.size() == PRESET_COUNT) return stored;
        // Keep the three decks saved by older versions when adding the fourth one.
        List<String> initialized = new ArrayList<>(stored.subList(0, Math.min(stored.size(), PRESET_COUNT)));
        if (initialized.isEmpty()) initialized.add(String.join(",", activeIds(player)));
        while (initialized.size() < PRESET_COUNT) initialized.add("");
        data(player).setAttached(ModAttachments.SKILL_PRESETS, List.copyOf(initialized));
        return initialized;
    }

    public static int weaponSkillCost(ServerPlayer player, int baseCost) {
        if (baseCost <= 0) return 0;
        return has(player, SkillDefinition.PARANORMAL_TOOL)
                ? Math.max(1, (int) Math.ceil(baseCost * 0.5D)) : baseCost;
    }

    public static int ritualCost(ServerPlayer player, RitualDefinition ritual) {
        return ritualCost(player, ritual, ritual.effortCost());
    }

    public static int ritualCost(ServerPlayer player, RitualDefinition ritual, int baseCost) {
        int cost = baseCost;
        SkillDefinition specialist = specialistFor(ritual.element());
        if (specialist != null && has(player, specialist)) cost--;
        if (player.hasEffect(dev.espiral.arsenal.registry.ModEffects.CINERARIA)) cost--;
        if (hasLabirinto(player)) cost--;
        return Math.max(0, cost);
    }

    public static float outgoingBonus(ServerPlayer player, boolean ranged, boolean ritual, ElementType element) {
        return (float) DamageCalculator.skillBonus(player, ranged, ritual, element,
                skill -> has(player, skill));
    }

    public static boolean hasAntenna(ServerPlayer player) {
        return player.getMainHandItem().is(ModItems.ANTENA)
                || player.getOffhandItem().is(ModItems.ANTENA);
    }

    public static boolean hasLabirinto(ServerPlayer player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.LABIRINTO);
    }

    public static void onFoodEaten(ServerPlayer player) {
        if (has(player, SkillDefinition.OUTCAST)) {
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 1,
                    false, true, true));
        }
    }

    public static SkillDefinition specialistFor(ElementType element) {
        if (element == null) return null;
        return switch (element) {
            case BLOOD -> SkillDefinition.SPECIALIST_BLOOD;
            case DEATH -> SkillDefinition.SPECIALIST_DEATH;
            case ENERGY -> SkillDefinition.SPECIALIST_ENERGY;
            case KNOWLEDGE -> SkillDefinition.SPECIALIST_KNOWLEDGE;
            case FEAR -> null;
        };
    }
}
