package dev.espiral.arsenal.data;

/*
 * Define os dados associados às entidades, incluindo PE, rituais e missões.
 * persistent determina a gravação no mundo e copyOnDeath determina a cópia após a morte.
 */

import com.mojang.serialization.Codec;
import dev.espiral.arsenal.EspiralArsenal;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import java.util.List;
import java.util.Map;

public final class ModAttachments {
    public static final AttachmentType<List<String>> SPEAR_ATTACKERS = AttachmentRegistry.<List<String>>builder()
            .initializer(List::of).persistent(Codec.STRING.listOf())
            .buildAndRegister(EspiralArsenal.id("spear_attackers"));

    public static final AttachmentType<List<String>> CATALYZED_RITUAL_BUFFS = AttachmentRegistry.<List<String>>builder()
            .initializer(List::of).buildAndRegister(EspiralArsenal.id("catalyzed_ritual_buffs"));

    public static final AttachmentType<Integer> INTELLECTUAL_XP_REMAINDER = integer("intellectual_xp_remainder", 0);
    public static final AttachmentType<Integer> ROMAN_HELMET_TICKS = integer("roman_helmet_ticks", 0);

    public static final AttachmentType<Integer> CORRUPTED_VILLAGER_NEX_KILLS = integer("corrupted_villager_nex_kills", 0);

    public static final AttachmentType<Integer> CURRENT_EFFORT = AttachmentRegistry.<Integer>builder()
            .initializer(() -> 2)
            .persistent(Codec.INT)
            .copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("current_effort"));

    public static final AttachmentType<Integer> MAX_EFFORT = AttachmentRegistry.<Integer>builder()
            .initializer(() -> 2)
            .persistent(Codec.INT)
            .copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("max_effort"));

    public static final AttachmentType<List<String>> REWARDED_ADVANCEMENTS = AttachmentRegistry.<List<String>>builder()
            .initializer(List::of)
            .persistent(Codec.STRING.listOf())
            .copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("rewarded_advancements"));

    public static final AttachmentType<List<String>> RELATION_SECONDS = stringList("relation_seconds");
    public static final AttachmentType<Integer> MENTAL_EXHAUSTION_CHOICE = integer("mental_exhaustion_choice", -1);
    public static final AttachmentType<Integer> STARTER_ITEMS_RECEIVED = integer("starter_items_received", 0);
    public static final AttachmentType<List<String>> ACTIVE_SKILLS = stringList("active_skills");
    public static final AttachmentType<List<String>> SKILL_PRESETS = stringList("skill_presets");
    public static final AttachmentType<Integer> SELECTED_SKILL_PRESET = integer("selected_skill_preset", 0);
    public static final AttachmentType<List<String>> ACTIVE_RITUALS = stringList("active_rituals");
    public static final AttachmentType<List<String>> LEARNED_RITUALS = stringList("learned_rituals");
    public static final AttachmentType<List<String>> RITUAL_PAPER_COUNTS = stringList("ritual_paper_counts");
    public static final AttachmentType<List<String>> RITUAL_VERSIONS = stringList("ritual_versions");
    public static final AttachmentType<List<String>> UNLOCKED_MILESTONES = stringList("unlocked_milestones");
    public static final AttachmentType<List<String>> COMPLETED_NPC_INTRODUCTIONS = stringList("completed_npc_introductions");
    public static final AttachmentType<List<String>> SAMUEL_QUEST_PROGRESS = stringList("samuel_quest_progress");
    public static final AttachmentType<List<String>> SAMUEL_SCANNED_AREAS = stringList("samuel_scanned_areas");
    public static final AttachmentType<List<String>> SAMUEL_COLLECTED_ITEMS = stringList("samuel_collected_items");
    public static final AttachmentType<List<Long>> SAMUEL_VILLAGER_KILL_TIMES = AttachmentRegistry.<List<Long>>builder()
            .initializer(List::of)
            .persistent(Codec.LONG.listOf())
            .copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("samuel_villager_kill_times"));
    public static final AttachmentType<Boolean> MELATONIN_PENDING = AttachmentRegistry.<Boolean>builder()
            .initializer(() -> false).persistent(Codec.BOOL)
            .buildAndRegister(EspiralArsenal.id("melatonin_pending"));
    public static final AttachmentType<List<Long>> LISDEX_RECOVERY = AttachmentRegistry.<List<Long>>builder()
            .initializer(List::of).persistent(Codec.LONG.listOf())
            .buildAndRegister(EspiralArsenal.id("lisdex_recovery"));
    public static final AttachmentType<List<Long>> ANTIEMETIC_RECOVERY = AttachmentRegistry.<List<Long>>builder()
            .initializer(List::of).persistent(Codec.LONG.listOf())
            .buildAndRegister(EspiralArsenal.id("antiemetic_recovery"));
    public static final AttachmentType<List<Long>> ADRENALINE_USE_TICKS = AttachmentRegistry.<List<Long>>builder()
            .initializer(List::of)
            .persistent(Codec.LONG.listOf())
            .buildAndRegister(EspiralArsenal.id("adrenaline_use_ticks"));
    public static final AttachmentType<Long> ADRENALINE_DEPENDENCE_UNTIL = persistentLong(
            "adrenaline_dependence_until");
    public static final AttachmentType<Long> ADRENALINE_RELIEF_UNTIL = persistentLong(
            "adrenaline_relief_until");
    public static final AttachmentType<List<String>> VISITED_ELEMENTAL_STRUCTURES =
            stringList("visited_elemental_structures");
    public static final AttachmentType<List<String>> ENTERED_STRUCTURE_MOBS =
            AttachmentRegistry.<List<String>>builder()
                    .initializer(List::of)
                    .persistent(Codec.STRING.listOf())
                    .copyOnDeath()
                    .buildAndRegister(EspiralArsenal.id("entered_structure_mobs"));
    public static final AttachmentType<List<String>> STRUCTURE_VISIT_TIMES =
            stringList("structure_visit_times");
    public static final AttachmentType<List<String>> CLAIMED_STRUCTURE_MOB_BASELINES =
            AttachmentRegistry.<List<String>>builder()
                    .initializer(List::of)
                    .persistent(Codec.STRING.listOf())
                    .buildAndRegister(EspiralArsenal.id("claimed_structure_mob_baselines"));
    public static final AttachmentType<List<String>> SUPPRESSED_STRUCTURE_MOBS =
            AttachmentRegistry.<List<String>>builder()
                    .initializer(List::of)
                    .persistent(Codec.STRING.listOf())
                    .buildAndRegister(EspiralArsenal.id("suppressed_structure_mobs"));
    public static final AttachmentType<Map<String, List<Long>>> CONSUMING_STRUCTURE_FLAMES =
            AttachmentRegistry.<Map<String, List<Long>>>builder().initializer(Map::of)
                    .persistent(Codec.unboundedMap(Codec.STRING, Codec.LONG.listOf()))
                    .buildAndRegister(EspiralArsenal.id("consuming_structure_flames"));
    public static final AttachmentType<Map<String, Long>> CONSUMING_STRUCTURE_TIMES =
            AttachmentRegistry.<Map<String, Long>>builder().initializer(Map::of)
                    .persistent(Codec.unboundedMap(Codec.STRING, Codec.LONG))
                    .buildAndRegister(EspiralArsenal.id("consuming_structure_times"));
    public static final AttachmentType<Integer> ORDO_PREVIOUS_GAME_MODE =
            AttachmentRegistry.<Integer>builder()
                    .initializer(() -> -1)
                    .persistent(Codec.INT)
                    .copyOnDeath()
                    .buildAndRegister(EspiralArsenal.id("ordo_previous_game_mode"));
    public static final AttachmentType<List<String>> MISSION_DOCUMENTS = stringList("mission_documents");
    public static final AttachmentType<List<String>> MISSION_FLAGS = stringList("mission_flags");
    public static final AttachmentType<List<String>> PARANORMAL_POWERS = stringList("paranormal_powers");
    public static final AttachmentType<List<String>> PERMANENT_SKILLS = stringList("permanent_skills");
    public static final AttachmentType<Long> ESCAPE_DEATH_COOLDOWN = AttachmentRegistry.<Long>builder()
            .initializer(() -> -1L).persistent(Codec.LONG).copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("escape_death_cooldown"));
    public static final AttachmentType<Long> ESCAPE_DEATH_REGEN_COOLDOWN = AttachmentRegistry.<Long>builder()
            .initializer(() -> -1L).persistent(Codec.LONG).copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("escape_death_regen_cooldown"));
    public static final AttachmentType<List<String>> DAILY_QUEST_PROGRESS = stringList("daily_quest_progress");
    public static final AttachmentType<Long> CARNICAL_DEVANEIO_UNTIL = AttachmentRegistry.<Long>builder()
            .initializer(() -> -1L).buildAndRegister(EspiralArsenal.id("carnical_devaneio_until"));

    public static final AttachmentType<Integer> SKILL_SLOTS = integer("skill_slots", 2);
    public static final AttachmentType<Integer> RITUAL_SLOTS = integer("ritual_slots", 2);
    public static final AttachmentType<Integer> SELECTED_RITUAL = integer("selected_ritual", 0);
    public static final AttachmentType<Integer> HOSTILE_KILLS = integer("hostile_kills", 0);
    public static final AttachmentType<Integer> PARANORMAL_KILLS = integer("paranormal_kills", 0);
    // Separate from the older skill-slot counter, so existing worlds begin the redesigned NEX at zero.
    public static final AttachmentType<Integer> NEX_V2_KILLS = integer("nex_v2_kills", 0);
    // Hundredths of a kill retained between kills; existing whole-kill progress remains valid.
    public static final AttachmentType<Integer> NEX_V2_KILL_FRACTION = integer("nex_v2_kill_fraction", 0);
    public static final AttachmentType<Integer> AFOGADO_NEX_KILLS = integer("afogado_nex_kills", 0);
    // Retained only to read existing player data; the ritual circle is now always determined by NEX.
    public static final AttachmentType<Integer> RITUAL_CIRCLE_LIMIT = integer("ritual_circle_limit", 0);
    public static final AttachmentType<String> NEX_V2_CLASS = AttachmentRegistry.<String>builder()
            .initializer(() -> "")
            .persistent(Codec.STRING)
            .copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("nex_v2_class"));
    public static final AttachmentType<String> NEX_V2_AFFINITY = AttachmentRegistry.<String>builder()
            .initializer(() -> "")
            .persistent(Codec.STRING)
            .copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("nex_v2_affinity"));
    public static final AttachmentType<Integer> RITUAL_SLOT_OVERRIDE = integer("ritual_slot_override", -1);
    public static final AttachmentType<Integer> RITUAL_HOSTILE_KILLS = integer("ritual_hostile_kills", 0);
    public static final AttachmentType<Integer> COLOSSO_WEAR_TICKS = AttachmentRegistry.<Integer>builder()
            .initializer(() -> 0)
            .buildAndRegister(EspiralArsenal.id("colosso_wear_ticks"));
    public static final AttachmentType<Integer> LABIRINTO_WEAR_TICKS = AttachmentRegistry.<Integer>builder()
            .initializer(() -> 0)
            .buildAndRegister(EspiralArsenal.id("labirinto_wear_ticks"));

    public static final AttachmentType<Boolean> COUNTER_CRITICAL = AttachmentRegistry.<Boolean>builder()
            .initializer(() -> false)
            .persistent(Codec.BOOL)
            .copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("counter_critical"));
    public static final AttachmentType<Long> LAST_GUN_REQUEST_TICK = AttachmentRegistry.<Long>builder()
            .initializer(() -> -1L)
            .buildAndRegister(EspiralArsenal.id("last_gun_request_tick"));
    public static final AttachmentType<Long> HATE_UNTIL_TICK = AttachmentRegistry.<Long>builder()
            .initializer(() -> -1L)
            .buildAndRegister(EspiralArsenal.id("hate_until_tick"));
    public static final AttachmentType<Integer> HATE_RITUAL_TIER = integer("hate_ritual_tier", 0);
    public static final AttachmentType<Long> HATE_LAST_ATTACK_TICK = AttachmentRegistry.<Long>builder()
            .initializer(() -> -1L)
            .buildAndRegister(EspiralArsenal.id("hate_last_attack_tick"));
    public static final AttachmentType<Long> HATE_NEXT_DRAIN_TICK = AttachmentRegistry.<Long>builder()
            .initializer(() -> -1L)
            .buildAndRegister(EspiralArsenal.id("hate_next_drain_tick"));
    public static final AttachmentType<Long> WHISPER_GUIDANCE_UNTIL = AttachmentRegistry.<Long>builder()
            .initializer(() -> -1L)
            .buildAndRegister(EspiralArsenal.id("whisper_guidance_until"));
    public static final AttachmentType<Integer> OTHER_SIDE_STRENGTH_TIER = integer("other_side_strength_tier", 0);
    public static final AttachmentType<Long> MORTAL_SPEED_UNTIL = AttachmentRegistry.<Long>builder()
            .initializer(() -> -1L)
            .persistent(Codec.LONG)
            .buildAndRegister(EspiralArsenal.id("mortal_speed_until"));
    public static final AttachmentType<Integer> MORTAL_SPEED_TIER = integer("mortal_speed_tier", 0);
    public static final AttachmentType<Long> NOISE_SCREEN_HEALTH_UNTIL = persistentLong("noise_screen_health_until");
    public static final AttachmentType<Long> CHAOS_BREATHS_UNTIL = persistentLong(
            "chaos_breaths_until");
    public static final AttachmentType<Integer> CHAOS_BREATHS_TIER = integer("chaos_breaths_tier", 0);
    public static final AttachmentType<Boolean> BESTIAL_HATE_ACTIVE = AttachmentRegistry.<Boolean>builder()
            .initializer(() -> false)
            .buildAndRegister(EspiralArsenal.id("bestial_hate_active"));
    public static final AttachmentType<Integer> BOMBORO_EFFORT = AttachmentRegistry.<Integer>builder()
            .initializer(() -> 4)
            .persistent(Codec.INT)
            .copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("bomboro_effort"));
    public static final AttachmentType<Integer> PACOCA_WINDOW_USES = integer("pacoca_window_uses", 0);
    public static final AttachmentType<Long> PACOCA_WINDOW_END = AttachmentRegistry.<Long>builder()
            .initializer(() -> -1L)
            .persistent(Codec.LONG)
            .copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("pacoca_window_end"));
    public static final AttachmentType<Integer> GANJA_USES_BEFORE_SLEEP = AttachmentRegistry.<Integer>builder()
            .initializer(() -> 0)
            .persistent(Codec.INT)
            .copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("ganja_uses_before_sleep"));
    public static final AttachmentType<Integer> RUBRA_NEXT_DEPENDENCE_TICKS = AttachmentRegistry.<Integer>builder()
            .initializer(() -> 1200)
            .persistent(Codec.INT)
            .copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("rubra_next_dependence_ticks"));
    public static final AttachmentType<Integer> RUBRA_PENDING_DEPENDENCE_TICKS = AttachmentRegistry.<Integer>builder()
            .initializer(() -> 0)
            .persistent(Codec.INT)
            .copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("rubra_pending_dependence_ticks"));
    public static final AttachmentType<Long> RUBRA_DEPENDENCE_AT = AttachmentRegistry.<Long>builder()
            .initializer(() -> -1L)
            .persistent(Codec.LONG)
            .copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("rubra_dependence_at"));
    public static final AttachmentType<Long> DEPENDENCE_NEXT_DRAIN_TICK = AttachmentRegistry.<Long>builder()
            .initializer(() -> -1L)
            .persistent(Codec.LONG)
            .copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("dependence_next_drain_tick"));
    public static final AttachmentType<List<Long>> MANTEIGA_AFTEREFFECTS = AttachmentRegistry.<List<Long>>builder()
            .initializer(List::of)
            .persistent(Codec.LONG.listOf())
            .copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("manteiga_aftereffects"));

    private ModAttachments() {
    }

    public static void register() {
    }

    private static AttachmentType<List<String>> stringList(String name) {
        return AttachmentRegistry.<List<String>>builder()
                .initializer(List::of)
                .persistent(Codec.STRING.listOf())
                .copyOnDeath()
                .buildAndRegister(EspiralArsenal.id(name));
    }

    private static AttachmentType<Integer> integer(String name, int initial) {
        return AttachmentRegistry.<Integer>builder()
                .initializer(() -> initial)
                .persistent(Codec.INT)
                .copyOnDeath()
                .buildAndRegister(EspiralArsenal.id(name));
    }

    private static AttachmentType<Long> persistentLong(String name) {
        return AttachmentRegistry.<Long>builder()
                .initializer(() -> -1L)
                .persistent(Codec.LONG)
                .buildAndRegister(EspiralArsenal.id(name));
    }

}
