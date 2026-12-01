package dev.espiral.arsenal.system;

/*
 * Regras de NEX e classes. Consulte este sistema ao alterar os limites
 * de progressão ou a disponibilidade de círculos e escolhas de classe.
 */

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.OrderNpcEntity;
import dev.espiral.arsenal.entity.OrderNpcKind;
import dev.espiral.arsenal.network.ModNetworking;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import dev.espiral.arsenal.registry.ModEntities;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class NexSystem {
    private static final UUID HEALTH_ID = UUID.fromString("990e7931-0219-4192-af55-863e389d23a0");
    private static final UUID ARMOR_ID = UUID.fromString("6880f139-d006-45fb-81ca-cc10c75668e9");
    private static final int[] KILLS_PER_LEVEL = {1, 2, 3, 5, 7, 10, 13, 15};
    private static final int[] LAST_LEVEL = {5, 15, 30, 50, 65, 80, 94, 99};
    private static final Map<UUID, Integer> TRAINING_NPCS = new HashMap<>();
    private static final Map<UUID, Integer> TRANSCEND_NPCS = new HashMap<>();

    private NexSystem() {}
    private static AttachmentTarget data(ServerPlayer player) { return (AttachmentTarget) player; }

    public static int nex(ServerPlayer player) {
        return nexForKills(data(player).getAttachedOrCreate(ModAttachments.NEX_V2_KILLS));
    }

    public static int nexForKills(int kills) {
        int remaining = Math.max(0, kills);
        int level = 0;
        for (int band = 0; band < LAST_LEVEL.length; band++) {
            while (level < LAST_LEVEL[band]) {
                if (remaining < KILLS_PER_LEVEL[band]) return level;
                remaining -= KILLS_PER_LEVEL[band];
                level++;
            }
        }
        return 99;
    }

    public static NexClass playerClass(ServerPlayer player) {
        return NexClass.byId(data(player).getAttachedOrCreate(ModAttachments.NEX_V2_CLASS));
    }

    public static boolean canTrain(ServerPlayer player) {
        return nex(player) >= 5 && playerClass(player) == null;
    }

    public static ElementType affinity(ServerPlayer player) {
        ElementType value = ElementType.findById(
                data(player).getAttachedOrCreate(ModAttachments.NEX_V2_AFFINITY));
        return value == ElementType.FEAR ? null : value;
    }

    public static boolean hasAffinity(ServerPlayer player, ElementType element) {
        return element != null && affinity(player) == element;
    }

    public static boolean canTranscend(ServerPlayer player) {
        return availablePowerPoints(player) > 0 || canChooseAffinity(player);
    }

    public static boolean canChooseAffinity(ServerPlayer player) {
        return nex(player) >= 50 && affinity(player) == null;
    }

    public static int availablePowerPoints(ServerPlayer player) {
        AttachmentTarget target = data(player);
        int spent = target.getAttachedOrCreate(ModAttachments.PARANORMAL_POWERS).size()
                + target.getAttachedOrCreate(ModAttachments.PERMANENT_SKILLS).size();
        return TranscendProgress.availablePoints(nex(player), spent);
    }

    public static void recordParanormalKill(ServerPlayer player, LivingEntity killed) {
        boolean drowned = killed instanceof dev.espiral.arsenal.entity.AfogadoEntity;
        // Skeletons/rooted still revive; drowned now award their capped progress at normal death.
        if (killed instanceof dev.espiral.arsenal.entity.SludgeSkeletonEntity && !drowned
                && !(killed instanceof dev.espiral.arsenal.entity.CorruptedVillager)) return;
        if (killed instanceof dev.espiral.arsenal.entity.DeadSludgeSkeletonEntity remains && remains.isAfogado()) return;
        if (killed.getTags().contains(dev.espiral.arsenal.entity.DesovadaSpiderEntity.ARACNASITA_BROOD_TAG)) return;
        if (killed.getTags().contains(dev.espiral.arsenal.entity.VillagerCorruptionProgress.ORIGIN_TAG)) {
            int count = data(player).getAttachedOrCreate(ModAttachments.CORRUPTED_VILLAGER_NEX_KILLS);
            if (count >= 10) return;
            data(player).setAttached(ModAttachments.CORRUPTED_VILLAGER_NEX_KILLS, count + 1);
        }
        if (drowned) {
            int previousKills = data(player).getAttachedOrCreate(ModAttachments.AFOGADO_NEX_KILLS);
            if (!AfogadoNexBudget.canAward(previousKills)) return;
            data(player).setAttached(ModAttachments.AFOGADO_NEX_KILLS, AfogadoNexBudget.nextCount(previousKills));
        }
        int before = nex(player);
        int kills = data(player).getAttachedOrCreate(ModAttachments.NEX_V2_KILLS);
        int fraction = data(player).getAttachedOrCreate(ModAttachments.NEX_V2_KILL_FRACTION);
        int value = killed.getType() == ModEntities.ARACNASITA
                || killed.getType() == ModEntities.CARNICAL
                ? 1000 : drowned ? 50 : (int) Math.round(MembraneManager.paranormalWeight(killed) * 100.0D);
        int total = fraction + value;
        if (kills < 682) {
            data(player).setAttached(ModAttachments.NEX_V2_KILLS, Math.min(682, kills + total / 100));
            data(player).setAttached(ModAttachments.NEX_V2_KILL_FRACTION, total % 100);
        }
        int after = nex(player);
        if (after == before) return;
        player.sendSystemMessage(Component.translatable("message.espiral_arsenal.nex_up", after));
        applyClassAttributes(player);
        EffortManager.sync(player);
        ModNetworking.syncRituals(player);
        ModNetworking.syncNex(player);
    }

    public static int availableCircle(ServerPlayer player) {
        int value = nex(player);
        boolean occultist = playerClass(player) == NexClass.OCULTISTA;
        if (value >= (occultist ? 70 : 85)) return 4;
        if (value >= (occultist ? 45 : 55)) return 3;
        if (value >= (occultist ? 25 : 35)) return 2;
        return 1;
    }

    public static void setNex(ServerPlayer player, int percent) {
        int wanted = Math.max(0, Math.min(99, percent));
        int kills = 0;
        int level = 0;
        for (int band = 0; band < LAST_LEVEL.length && level < wanted; band++) {
            while (level < LAST_LEVEL[band] && level < wanted) {
                kills += KILLS_PER_LEVEL[band];
                level++;
            }
        }
        data(player).setAttached(ModAttachments.NEX_V2_KILLS, kills);
        data(player).setAttached(ModAttachments.NEX_V2_KILL_FRACTION, 0);
        applyClassAttributes(player);
        EffortManager.sync(player);
        ModNetworking.syncRituals(player);
        ModNetworking.syncNex(player);
    }

    public static boolean beginTraining(ServerPlayer player, OrderNpcEntity npc) {
        if (!canTrain(player) || npc.kind() != OrderNpcKind.VERISSIMO
                || !npc.isAlive() || npc.level() != player.level()
                || npc.distanceToSqr(player) > 64.0D) return false;
        TRAINING_NPCS.put(player.getUUID(), npc.getId());
        ModNetworking.openNexClassSelection(player);
        return true;
    }

    public static boolean chooseClass(ServerPlayer player, String id) {
        NexClass chosen = NexClass.byId(id);
        Integer npcId = TRAINING_NPCS.get(player.getUUID());
        if (chosen == null || npcId == null || !canTrain(player)) return false;
        Entity entity = player.level().getEntity(npcId);
        if (!(entity instanceof OrderNpcEntity npc) || npc.kind() != OrderNpcKind.VERISSIMO
                || !npc.isAlive() || npc.distanceToSqr(player) > 64.0D) {
            TRAINING_NPCS.remove(player.getUUID());
            return false;
        }
        TRAINING_NPCS.remove(player.getUUID());
        data(player).setAttached(ModAttachments.NEX_V2_CLASS, chosen.id());
        applyClassAttributes(player);
        EffortManager.sync(player);
        ModNetworking.syncRituals(player);
        ModNetworking.syncNex(player);
        player.sendSystemMessage(Component.translatable("message.espiral_arsenal.nex_class_chosen",
                Component.translatable("class.espiral_arsenal." + chosen.id())));
        return true;
    }

    /** Command path; normal players still train with Veríssimo. */
    public static void setClassForTesting(ServerPlayer player, NexClass chosen) {
        TRAINING_NPCS.remove(player.getUUID());
        data(player).setAttached(ModAttachments.NEX_V2_CLASS, chosen == null ? "" : chosen.id());
        applyClassAttributes(player);
        EffortManager.sync(player);
        ModNetworking.syncRituals(player);
        ModNetworking.syncNex(player);
    }

    /** Command-only shortcut; ordinary affinity selection uses Agatha. */
    public static void setAffinityForTesting(ServerPlayer player, ElementType chosen) {
        TRANSCEND_NPCS.remove(player.getUUID());
        data(player).setAttached(ModAttachments.NEX_V2_AFFINITY,
                chosen == null || chosen == ElementType.FEAR ? "" : chosen.id());
        applyClassAttributes(player);
        ModNetworking.syncRituals(player);
        ModNetworking.syncNex(player);
    }

    public static boolean beginTranscend(ServerPlayer player, OrderNpcEntity npc) {
        if (!canTranscend(player) || npc.kind() != OrderNpcKind.AGATHA
                || !npc.isAlive() || npc.level() != player.level()
                || npc.distanceToSqr(player) > 64.0D) return false;
        TRANSCEND_NPCS.put(player.getUUID(), npc.getId());
        ModNetworking.openNexAffinitySelection(player);
        return true;
    }

    public static boolean chooseAffinity(ServerPlayer player, String id) {
        ElementType chosen = ElementType.findById(id);
        Integer npcId = TRANSCEND_NPCS.get(player.getUUID());
        if (chosen == null || chosen == ElementType.FEAR || npcId == null
                || !canChooseAffinity(player)) return false;
        Entity entity = player.level().getEntity(npcId);
        if (!(entity instanceof OrderNpcEntity npc) || npc.kind() != OrderNpcKind.AGATHA
                || !npc.isAlive() || npc.distanceToSqr(player) > 64.0D) {
            TRANSCEND_NPCS.remove(player.getUUID());
            return false;
        }
        TRANSCEND_NPCS.remove(player.getUUID());
        data(player).setAttached(ModAttachments.NEX_V2_AFFINITY, chosen.id());
        applyClassAttributes(player);
        EffortManager.sync(player);
        ModNetworking.syncRituals(player);
        ModNetworking.syncNex(player);
        player.sendSystemMessage(Component.translatable("message.espiral_arsenal.nex_affinity_chosen",
                Component.translatable(chosen.translationKey())));
        return true;
    }

    public static void resetPowers(ServerPlayer player) {
        data(player).setAttached(ModAttachments.PARANORMAL_POWERS, java.util.List.of());
        data(player).setAttached(ModAttachments.PERMANENT_SKILLS, java.util.List.of());
        TRANSCEND_NPCS.remove(player.getUUID());
        applyClassAttributes(player);
        EffortManager.sync(player);
        ModNetworking.syncPowers(player);
        ModNetworking.syncRituals(player);
        player.sendSystemMessage(Component.literal("Poderes reiniciados; pontos de transcendência devolvidos."));
    }

    public static boolean choosePower(ServerPlayer player, String id) {
        ParanormalPower power = ParanormalPower.byId(id);
        if (power == null || availablePowerPoints(player) <= 0 || !validTranscendNpc(player)) return false;
        AttachmentTarget target = data(player);
        var current = target.getAttachedOrCreate(ModAttachments.PARANORMAL_POWERS);
        if (current.contains(power.id())) return false;
        var updated = new java.util.ArrayList<>(current);
        updated.add(power.id());
        target.setAttached(ModAttachments.PARANORMAL_POWERS, java.util.List.copyOf(updated));
        EffortManager.set(player, Math.min(EffortManager.getCurrent(player), EffortManager.getMax(player)),
                EffortManager.getMax(player));
        applyClassAttributes(player);
        ModNetworking.syncPowers(player);
        ModNetworking.syncRituals(player);
        player.sendSystemMessage(Component.literal("Poder paranormal adquirido: " + power.title()));
        return true;
    }

    public static boolean choosePermanentSkill(ServerPlayer player, String id) {
        SkillDefinition skill = SkillDefinition.byId(id);
        if (skill == null || availablePowerPoints(player) <= 0 || !validTranscendNpc(player)) return false;
        AttachmentTarget target = data(player);
        var current = target.getAttachedOrCreate(ModAttachments.PERMANENT_SKILLS);
        if (current.contains(skill.id())) return false;
        var updated = new java.util.ArrayList<>(current);
        updated.add(skill.id());
        target.setAttached(ModAttachments.PERMANENT_SKILLS, java.util.List.copyOf(updated));
        EffortManager.sync(player);
        ModNetworking.syncRituals(player);
        player.sendSystemMessage(Component.literal("Habilidade permanente adquirida: " + skill.id()));
        return true;
    }

    private static boolean validTranscendNpc(ServerPlayer player) {
        Integer npcId = TRANSCEND_NPCS.get(player.getUUID());
        if (npcId == null) return false;
        Entity entity = player.level().getEntity(npcId);
        return entity instanceof OrderNpcEntity npc && npc.kind() == OrderNpcKind.AGATHA
                && npc.isAlive() && npc.distanceToSqr(player) <= 64.0D;
    }

    public static void onDisconnect(ServerPlayer player) {
        TRAINING_NPCS.remove(player.getUUID());
        TRANSCEND_NPCS.remove(player.getUUID());
    }

    public static void tick(ServerPlayer player) {
        if (player.tickCount % 20 == 0) applyClassAttributes(player);
    }

    public static void applyClassAttributes(ServerPlayer player) {
        double bonus = playerClass(player) == NexClass.COMBATENTE ? nex(player) / 16 : 0;
        updateModifier(player.getAttribute(Attributes.MAX_HEALTH), HEALTH_ID, "Espiral NEX combatente PV", bonus);
        updateModifier(player.getAttribute(Attributes.ARMOR), ARMOR_ID, "Espiral NEX combatente armadura", bonus);
        ParanormalPowers.updateAttributes(player);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    private static void updateModifier(AttributeInstance attribute, UUID id, String label, double amount) {
        if (attribute == null) return;
        AttributeModifier current = attribute.getModifier(id);
        if (current != null && Math.abs(current.getAmount() - amount) < 0.001D) return;
        if (current != null) attribute.removeModifier(id);
        if (amount != 0) attribute.addTransientModifier(new AttributeModifier(
                id, label, amount, AttributeModifier.Operation.ADDITION));
    }

    public static float attackBonus(ServerPlayer player, boolean ritual) {
        NexClass chosen = playerClass(player);
        if (chosen == NexClass.COMBATENTE && !ritual) return nex(player) / 16;
        if (chosen == NexClass.ESPECIALISTA && player.isCrouching() && !ritual) return nex(player) / 19;
        if (chosen == NexClass.OCULTISTA && ritual) return nex(player) / 19 + (nex(player) >= 50 ? 2 : 0);
        return 0;
    }

    public static float ritualHealingBonus(ServerPlayer player) {
        return playerClass(player) == NexClass.OCULTISTA && nex(player) >= 50 ? 2.0F : 0.0F;
    }

    public static boolean saveAmmunition(ServerPlayer player) {
        if (playerClass(player) != NexClass.ESPECIALISTA) return false;
        return player.getRandom().nextFloat() < Math.min(0.30F, (nex(player) / 15) * 0.05F);
    }
}
