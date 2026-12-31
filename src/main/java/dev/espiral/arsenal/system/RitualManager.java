package dev.espiral.arsenal.system;

/*
 * Execução dos rituais e aplicação de seus efeitos no jogo.
 * Os parâmetros e versões estão em RitualDefinition e RitualVersion, enquanto as telas ficam no cliente.
 */

import dev.espiral.arsenal.combat.CombatHelper;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.network.RitualAnimationEvents;
import dev.espiral.arsenal.entity.MudTentacleEntity;
import dev.espiral.arsenal.entity.ElementalCreature;
import dev.espiral.arsenal.registry.ModBlockEntities;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.registry.ModParticles;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.item.FirearmController;
import dev.espiral.arsenal.item.FearBladeItem;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class RitualManager {
    private static final double TARGET_RANGE = 12.0D;
    private static final double AREA_RADIUS = 3.0D;
    private static final float MISS_CHANCE = 0.15F;
    private static final int WEAPON_CURSE_DURATION = 20 * 60;
    private static final int HATE_DURATION = 20 * 60;
    private static final int HATE_GRACE_TICKS = 40;
    private static final int PESTILENCE_MAX_MARKS = 3;
    private static final int PESTILENCE_DURATION_TICKS = 800;
    private static final int PESTILENCE_MAX_DISTANCE_SQUARED = 9;
    private static final float PESTILENCE_DAMAGE = 32.0F;
    private static final DustParticleOptions PESTILENCE_RED =
            new DustParticleOptions(new Vector3f(0.78F, 0.03F, 0.06F), 0.46F);
    private static final DustParticleOptions PESTILENCE_EDGE =
            new DustParticleOptions(new Vector3f(0.96F, 0.10F, 0.13F), 0.30F);
    private static final Set<String> BLOOD_CREATURE_TAGS = Set.of(
            "espiral_criatura_sangue", "espiral_elemento_sangue", "espiral_sangue");
    private static final List<PurgatoryZone> PURGATORY_ZONES = new ArrayList<>();
    private static final List<TentacleVictim> TENTACLE_VICTIMS = new ArrayList<>();
    private static final List<WhisperZone> WHISPER_ZONES = new ArrayList<>();
    private static final List<PestilenceMark> PESTILENCE_ZONES = new ArrayList<>();
    private static final List<PendingShockwave> PENDING_SHOCKWAVES = new ArrayList<>();
    private static final List<PendingPhantomLeap> PENDING_PHANTOM_LEAPS = new ArrayList<>();
    private static final List<WhisperZone> CINERARIA_ZONES = new ArrayList<>();
    private static final Set<UUID> WHISPER_ZONE_PLAYERS = new HashSet<>();
    private static final Set<UUID> OTHER_SIDE_ACTIVE_PLAYERS = new HashSet<>();
    private static final java.util.Map<UUID, String> HELD_ITEM_RITUALS = new java.util.HashMap<>();
    private static final ThreadLocal<RitualVersion> CAST_VERSION = new ThreadLocal<>();
    private static final ThreadLocal<ServerPlayer> CASTING_PLAYER = new ThreadLocal<>();

    public static boolean isHostileRitualEffect(ServerPlayer target) {
        ServerPlayer caster = CASTING_PLAYER.get();
        return caster != null && caster != target;
    }

    private RitualManager() {}

    private static AttachmentTarget data(ServerPlayer player) {
        return (AttachmentTarget) player;
    }

    public static List<String> preparedIds(ServerPlayer player) {
        List<String> stored = data(player).getAttachedOrCreate(ModAttachments.ACTIVE_RITUALS);
        List<String> valid = stored.stream()
                .filter(id -> RitualDefinition.byId(id) != null)
                .distinct()
                .toList();
        if (!valid.equals(stored)) data(player).setAttached(ModAttachments.ACTIVE_RITUALS, valid);
        return valid.stream().limit(ProgressionManager.ritualSlots(player)).toList();
    }

    public static List<String> activeIds(ServerPlayer player) {
        List<String> result = new ArrayList<>(preparedIds(player));
        String itemRitual = heldItemRitualId(player);
        if (!itemRitual.isEmpty() && !result.contains(itemRitual)) result.add(itemRitual);
        return List.copyOf(result);
    }

    public static String heldItemRitualId(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            RitualDefinition ritual = WeaponData.itemRitual(player.getItemInHand(hand));
            if (ritual != null) return ritual.id();
        }
        return "";
    }

    public static boolean isItemOnlyRitual(ServerPlayer player, RitualDefinition ritual) {
        return ritual != null && ritual.id().equals(heldItemRitualId(player))
                && !preparedIds(player).contains(ritual.id());
    }

    public static List<String> learnedIds(ServerPlayer player) {
        List<String> stored = data(player).getAttachedOrCreate(ModAttachments.LEARNED_RITUALS);
        LinkedHashSet<String> valid = new LinkedHashSet<>();
        for (String id : stored) if (RitualDefinition.byId(id) != null) valid.add(id);
        for (String id : preparedIds(player)) if (RitualDefinition.byId(id) != null) valid.add(id);
        List<String> result = valid.stream().sorted().toList();
        if (!result.equals(stored)) data(player).setAttached(ModAttachments.LEARNED_RITUALS, result);
        return result;
    }

    public static void resetLibrary(ServerPlayer player) {
        data(player).setAttached(ModAttachments.ACTIVE_RITUALS, List.of());
        data(player).setAttached(ModAttachments.LEARNED_RITUALS, List.of());
        data(player).setAttached(ModAttachments.RITUAL_PAPER_COUNTS, List.of());
        data(player).setAttached(ModAttachments.RITUAL_VERSIONS, List.of());
        data(player).setAttached(ModAttachments.SELECTED_RITUAL, 0);
        ModNetworking.syncRituals(player);
    }

    public static int learnAll(ServerPlayer player) {
        return learnAll(player, RitualVersion.PADRAO);
    }

    public static int learnAll(ServerPlayer player, RitualVersion version) {
        List<String> all = Arrays.stream(RitualDefinition.values())
                .map(RitualDefinition::id).sorted().toList();
        data(player).setAttached(ModAttachments.LEARNED_RITUALS, all);
        List<String> counts = new ArrayList<>(data(player).getAttachedOrCreate(ModAttachments.RITUAL_PAPER_COUNTS));
        for (RitualDefinition ritual : RitualDefinition.values()) {
            int wanted = RitualVersion.documented(ritual) ? version.papers() : 1;
            if (ritual.element() == ElementType.FEAR) wanted = Math.max(3, wanted);
            if (paperCount(player, ritual) >= wanted) continue;
            counts.removeIf(entry -> entry.startsWith(ritual.id() + "="));
            counts.add(ritual.id() + "=" + wanted);
        }
        data(player).setAttached(ModAttachments.RITUAL_PAPER_COUNTS, List.copyOf(counts));
        ModNetworking.syncRituals(player);
        return all.size();
    }

    public static boolean learn(ServerPlayer player, RitualDefinition ritual) {
        if (ritual == null) return false;
        int oldCount = paperCount(player, ritual);
        int maximum = RitualVersion.documented(ritual) ? 6 : ritual.element() == ElementType.FEAR ? 3 : 1;
        if (oldCount >= maximum) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.ritual_already_learned",
                    Component.translatable(ritual.translationKey())), true);
            return false;
        }
        List<String> learned = new ArrayList<>(learnedIds(player));
        if (!learned.contains(ritual.id())) learned.add(ritual.id());
        learned.sort(String::compareTo);
        data(player).setAttached(ModAttachments.LEARNED_RITUALS, List.copyOf(learned));
        int count = oldCount + 1;
        List<String> counts = new ArrayList<>(data(player).getAttachedOrCreate(ModAttachments.RITUAL_PAPER_COUNTS));
        counts.removeIf(entry -> entry.startsWith(ritual.id() + "="));
        counts.add(ritual.id() + "=" + count);
        data(player).setAttached(ModAttachments.RITUAL_PAPER_COUNTS, List.copyOf(counts));
        if (ritual.element() == ElementType.FEAR && count <= 3) {
            player.displayClientMessage(Component.translatable(
                    count >= 3 ? "message.espiral_arsenal.ritual_fear_unlocked"
                            : "message.espiral_arsenal.ritual_fear_progress",
                    Component.translatable(ritual.translationKey()), count), true);
        } else if (count == 1) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.ritual_learned",
                    Component.translatable(ritual.translationKey())), true);
        } else if (count == 3 || count == 6) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.ritual_version_unlocked",
                    Component.translatable(ritual.translationKey()),
                    Component.translatable(RitualVersion.forCopies(count).translationKey())), true);
        } else {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.ritual_paper_count",
                    Component.translatable(ritual.translationKey()), count), true);
        }
        ModNetworking.syncRituals(player);
        return true;
    }

    public static int paperCount(ServerPlayer player, RitualDefinition ritual) {
        String prefix = ritual.id() + "=";
        for (String entry : data(player).getAttachedOrCreate(ModAttachments.RITUAL_PAPER_COUNTS)) {
            if (!entry.startsWith(prefix)) continue;
            try { return Math.max(0, Math.min(6, Integer.parseInt(entry.substring(prefix.length())))); }
            catch (NumberFormatException ignored) { break; }
        }
        // Migration: an already-learned ritual in an older world represents its first paper.
        return data(player).getAttachedOrCreate(ModAttachments.LEARNED_RITUALS).contains(ritual.id())
                || data(player).getAttachedOrCreate(ModAttachments.ACTIVE_RITUALS).contains(ritual.id()) ? 1 : 0;
    }

    public static RitualVersion selectedVersion(ServerPlayer player, RitualDefinition ritual) {
        if (!RitualVersion.documented(ritual)) return RitualVersion.PADRAO;
        String prefix = ritual.id() + "=";
        for (String entry : data(player).getAttachedOrCreate(ModAttachments.RITUAL_VERSIONS)) {
            if (!entry.startsWith(prefix)) continue;
            try {
                RitualVersion selected = RitualVersion.byIndex(Integer.parseInt(entry.substring(prefix.length())));
                return paperCount(player, ritual) >= selected.papers() ? selected : RitualVersion.PADRAO;
            } catch (NumberFormatException ignored) { break; }
        }
        return RitualVersion.PADRAO;
    }

    public static boolean cycleVersion(ServerPlayer player, RitualDefinition ritual) {
        if (!RitualVersion.documented(ritual) || paperCount(player, ritual) < 3) return false;
        RitualVersion current = selectedVersion(player, ritual);
        RitualVersion next = current;
        for (int attempt = 0; attempt < RitualVersion.values().length; attempt++) {
            next = RitualVersion.byIndex((next.ordinal() + 1) % RitualVersion.values().length);
            if (paperCount(player, ritual) >= next.papers()
                    && next.circle(ritual) <= NexSystem.availableCircle(player)) break;
        }
        if (next == current || next.circle(ritual) > NexSystem.availableCircle(player)) return false;
        return selectVersion(player, ritual, next);
    }

    public static boolean changeVersion(ServerPlayer player, RitualDefinition ritual, int direction) {
        if (ritual == null) return false;
        RitualVersion next = RitualVersion.nextAvailable(ritual, selectedVersion(player, ritual),
                direction, paperCount(player, ritual), NexSystem.availableCircle(player));
        return next != null && selectVersion(player, ritual, next);
    }

    private static boolean selectVersion(ServerPlayer player, RitualDefinition ritual, RitualVersion next) {
        List<String> versions = new ArrayList<>(data(player).getAttachedOrCreate(ModAttachments.RITUAL_VERSIONS));
        versions.removeIf(entry -> entry.startsWith(ritual.id() + "="));
        versions.add(ritual.id() + "=" + next.ordinal());
        data(player).setAttached(ModAttachments.RITUAL_VERSIONS, List.copyOf(versions));
        player.displayClientMessage(Component.translatable("message.espiral_arsenal.ritual_version_selected",
                Component.translatable(ritual.translationKey()),
                Component.translatable(next.translationKey())), true);
        ModNetworking.syncRituals(player);
        return true;
    }

    public static boolean activateLearned(ServerPlayer player, String id) {
        RitualDefinition ritual = RitualDefinition.byId(id);
        if (ritual == null || !learnedIds(player).contains(id)) return false;
        int requiredCircle = selectedVersion(player, ritual).circle(ritual);
        if (requiredCircle > NexSystem.availableCircle(player)) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.ritual_circle_locked", requiredCircle,
                    NexSystem.availableCircle(player)), true);
            return false;
        }
        if (ritual.element() == ElementType.FEAR && paperCount(player, ritual) < 3) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.ritual_fear_requires_papers"), true);
            return false;
        }
        List<String> active = new ArrayList<>(preparedIds(player));
        if (active.contains(id)) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.ritual_already_active",
                    Component.translatable(ritual.translationKey())), true);
            return false;
        }
        int limit = ProgressionManager.ritualSlots(player);
        if (active.size() >= limit) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.ritual_active_limit", limit), true);
            return false;
        }
        active.add(id);
        save(player, active);
        player.displayClientMessage(Component.translatable(
                "message.espiral_arsenal.ritual_activated",
                Component.translatable(ritual.translationKey())), true);
        return true;
    }

    public static boolean deactivate(ServerPlayer player, String id) {
        RitualDefinition ritual = RitualDefinition.byId(id);
        List<String> active = new ArrayList<>(preparedIds(player));
        if (ritual == null || !active.remove(id)) return false;
        save(player, active);
        player.displayClientMessage(Component.translatable(
                "message.espiral_arsenal.ritual_deactivated",
                Component.translatable(ritual.translationKey())), true);
        return true;
    }

    public static void save(ServerPlayer player, List<String> ids) {
        Set<String> learned = new LinkedHashSet<>(learnedIds(player));
        List<String> valid = new ArrayList<>();
        for (String id : new LinkedHashSet<>(ids)) {
            if (learned.contains(id) && RitualDefinition.byId(id) != null
                    && valid.size() < ProgressionManager.ritualSlots(player)) valid.add(id);
        }
        data(player).setAttached(ModAttachments.ACTIVE_RITUALS, List.copyOf(valid));
        int selected = data(player).getAttachedOrCreate(ModAttachments.SELECTED_RITUAL);
        if (selected >= valid.size()) data(player).setAttached(ModAttachments.SELECTED_RITUAL, 0);
        ModNetworking.syncRituals(player);
    }

    public static int selectedIndex(ServerPlayer player) {
        List<String> active = activeIds(player);
        if (active.isEmpty()) return 0;
        return Math.floorMod(data(player).getAttachedOrCreate(ModAttachments.SELECTED_RITUAL), active.size());
    }

    public static void cycle(ServerPlayer player, int direction) {
        List<String> active = activeIds(player);
        if (active.isEmpty()) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.no_ritual_equipped"), true);
            return;
        }
        int selected = Math.floorMod(selectedIndex(player) + (direction < 0 ? -1 : 1), active.size());
        data(player).setAttached(ModAttachments.SELECTED_RITUAL, selected);
        ModNetworking.syncRituals(player);
        RitualDefinition ritual = RitualDefinition.byId(active.get(selected));
        if (ritual != null) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.ritual_selected",
                    Component.translatable(ritual.translationKey())), true);
        }
    }

    public static void select(ServerPlayer player, int selected) {
        List<String> active = activeIds(player);
        if (selected < 0 || selected >= active.size()) return;
        data(player).setAttached(ModAttachments.SELECTED_RITUAL, selected);
        ModNetworking.syncRituals(player);
    }

    public static void castSelected(ServerPlayer player) {
        if (RitualCastPreparation.isPreparing(player) || !player.isAlive()) return;
        List<String> active = activeIds(player);
        if (active.isEmpty()) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.no_ritual_equipped"), true);
            return;
        }
        RitualDefinition ritual = RitualDefinition.byId(active.get(selectedIndex(player)));
        if (ritual == null) return;
        if (ritual.element() == ElementType.FEAR && paperCount(player, ritual) < 3) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.ritual_fear_requires_papers"), true);
            return;
        }
        RitualVersion version = isItemOnlyRitual(player, ritual)
                ? RitualVersion.PADRAO : selectedVersion(player, ritual);
        if (!RitualCastPreparation.matches(ritual, version)) return;
        if (version.circle(ritual) > NexSystem.availableCircle(player)) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.ritual_circle_locked", version.circle(ritual),
                    NexSystem.availableCircle(player)), true);
            return;
        }
        ItemStack affinityFlask = ItemStack.EMPTY;
        net.minecraft.world.entity.EquipmentSlot flaskSlot = null;
        if (version.requiresAffinity(ritual) && !player.isCreative()
                && !NexSystem.hasAffinity(player, ritual.element())) {
            if (player.getMainHandItem().is(ModItems.elementalFlask(ritual.element()))) {
                affinityFlask = player.getMainHandItem();
                flaskSlot = net.minecraft.world.entity.EquipmentSlot.MAINHAND;
            } else if (player.getOffhandItem().is(ModItems.elementalFlask(ritual.element()))) {
                affinityFlask = player.getOffhandItem();
                flaskSlot = net.minecraft.world.entity.EquipmentSlot.OFFHAND;
            }
        }
        if (version.requiresAffinity(ritual) && !player.isCreative()
                && !NexSystem.hasAffinity(player, ritual.element()) && affinityFlask.isEmpty()) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.ritual_version_requires_flask",
                    Component.translatable(ritual.element().translationKey())), true);
            return;
        }
        if (player.getCooldowns().isOnCooldown(ModItems.ritualPaper(ritual))) return;

        var requiredBag = ModItems.ritualComponentBag(ritual);
        ItemStack componentBag = ItemStack.EMPTY;
        if (requiredBag != null && !player.isCreative()
                && !NexSystem.hasAffinity(player, ritual.element())) {
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                ItemStack candidate = player.getInventory().getItem(slot);
                if (requiredBag.canSupply(candidate, ritual)) {
                    componentBag = candidate;
                    break;
                }
            }
            if (componentBag.isEmpty()) {
                player.displayClientMessage(Component.translatable(
                        "message.espiral_arsenal.ritual_requires_component_bag", requiredBag.getDescription()), true);
                return;
            }
        }

        CastBudget budget = castBudget(player, ritual, version);
        if (budget.power() <= 0) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.not_enough_effort", 1), true);
            return;
        }
        if (budget.paidEffort() > 0
                && EffortManager.getCurrent(player) < EffortManager.effectiveCost(player, budget.paidEffort())) {
            EffortManager.consume(player, budget.paidEffort());
            return;
        }
        if (RitualCastPreparation.prepare(player, ritual, version)) return;
        if (budget.paidEffort() > 0 && !EffortManager.consume(player, budget.paidEffort())) return;

        boolean success;
        CAST_VERSION.set(version);
        CASTING_PLAYER.set(player);
        try (var catalyst = RitualCatalysts.capture(player, ritual.element())) {
        success = switch (ritual) {
            case BLOOD_LANCE -> castBloodLance(player);
            case DEATH_TOUCH, ENERGY_BLAST ->
                    castLegacyAimedArea(player, ritual);
            case LACERATE -> castSingleDamage(player, ritual, 6.0F, ModEffects.BLEEDING, 120);
            case CURSE_WEAPON_BLOOD, CURSE_WEAPON_DEATH,
                    CURSE_WEAPON_ENERGY, CURSE_WEAPON_KNOWLEDGE -> castCurseWeapon(player, ritual);
            case OCCULT_SIGHT -> castOccultSight(player, ritual);
            case UNMAKE_SYNAPSE -> castSingleDamage(player, ritual, 20.0F, null, 0);
            case FLAY -> castSingleDamage(player, ritual, 16.0F, ModEffects.BLEEDING, 60);
            case PURGATORY -> castPurgatory(player, ritual);
            case DECAY -> castDecay(player, ritual);
            case CICATRIZATION -> castCicatrization(player, ritual);
            case DEFLAGRATION -> castDeflagration(player, ritual, budget.power());
            case SHOCKWAVE -> castShockwave(player, ritual);
            case SHADOW_TELEPORT -> castShadowTeleport(player, ritual);
            case PHANTOM_LEAP -> castPhantomLeap(player, ritual,
                    EffortManager.effectiveCost(player, budget.paidEffort()));
            case ABSORB_ENTROPY -> castAbsorbEntropy(player, ritual);
            case UNCONTROLLABLE_HATE -> castUncontrollableHate(player, ritual);
            case BLOOD_ARMOR -> castBloodArmor(player, ritual);
            case MUD_TENTACLES -> castMudTentacles(player, ritual);
            case MORTAL_SPEED -> castMortalSpeed(player, ritual);
            case GUIDED_BY_WHISPERS -> castGuidedByWhispers(player, ritual);
            case WHISPER_ZONE -> castWhisperZone(player, ritual);
            case VOMIT_PLAGUE -> castVomitPlague(player, ritual);
            case OTHER_SIDE_STRENGTH -> castOtherSideStrength(player, ritual);
            case DESOLATING -> castWeaponRitual(player, ritual, 3.0F,
                    "desolating", 600, List.of(), List.of());
            case CINERARIA -> castCineraria(player, ritual);
            case TERRIFY -> castTerrify(player, ritual);
            case FEAR_BLADE -> castFearBlade(player, ritual);
            case NOISE_SCREEN -> castNoiseScreen(player, ritual);
            case CURSE_TECHNOLOGY -> castCurseTechnology(player, ritual);
            case ENTROPIC_MIASMA -> castEntropicMiasma(player, ritual);
            case ATROCIOUS_WEAPON -> castWeaponRitual(player, ritual, 2.0F,
                    "atrocious", 400, List.of(), List.of());
            case DISTURBANCE -> castDisturbance(player, ritual);
            case CHAOS_BREATHS -> castChaosBreaths(player, ritual);
            case DISPEL_SPIRITS -> castDispelSpirits(player, ritual);
            case MUD_WEBS -> castMudWebs(player);
            case TEMPORAL_LEAP -> castTemporalLeap(player, ritual);
        };
        } finally {
            CAST_VERSION.remove();
            CASTING_PLAYER.remove();
        }

        if (!success) {
            EffortManager.restore(player, EffortManager.effectiveCost(player, budget.paidEffort()));
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.no_ritual_target"), true);
            return;
        }
        if (!RitualCastPreparation.isExecuting())
            RitualAnimationEvents.cast(player, ritual, player.isShiftKeyDown());
        if (requiredBag != null && !player.isCreative()
                && !NexSystem.hasAffinity(player, ritual.element())
                && !ParanormalPowers.skipRitualComponent(player)) {
            requiredBag.consumeForRitual(componentBag);
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        }
        if (!affinityFlask.isEmpty()) {
            net.minecraft.world.entity.EquipmentSlot usedSlot = flaskSlot;
            affinityFlask.hurtAndBreak(1, player, broken -> broken.broadcastBreakEvent(usedSlot));
        }
        player.getCooldowns().addCooldown(ModItems.ritualPaper(ritual), cooldownTicks(ritual));
        SamuelQuests.recordRitualCast(player, ritual);
    }

    private static RitualVersion variant() {
        RitualVersion version = CAST_VERSION.get();
        return version == null ? RitualVersion.PADRAO : version;
    }

    private static MobEffectInstance ritualEffect(MobEffect effect, int ticks, int amplifier) {
        return ritualEffect(effect, ticks, amplifier, false, true, true);
    }

    private static MobEffectInstance ritualEffect(MobEffect effect, int ticks, int amplifier,
                                                   boolean ambient, boolean particles) {
        return ritualEffect(effect, ticks, amplifier, ambient, particles, particles);
    }

    private static MobEffectInstance ritualEffect(MobEffect effect, int ticks, int amplifier,
                                                   boolean ambient, boolean particles, boolean icon) {
        return new MobEffectInstance(effect, RitualCatalysts.duration(ticks), amplifier, ambient, particles, icon);
    }

    private static CastBudget castBudget(ServerPlayer player, RitualDefinition ritual,
                                         RitualVersion version) {
        int itemSurcharge = isItemOnlyRitual(player, ritual) ? 1 : 0;
        if (ritual != RitualDefinition.DEFLAGRATION) {
            return new CastBudget(SkillManager.ritualCost(player, ritual,
                    version.effortCost(ritual)) + itemSurcharge, 1);
        }
        if (version == RitualVersion.VERDADEIRO) {
            return new CastBudget(SkillManager.ritualCost(player, ritual, 25) + itemSurcharge, 25);
        }
        int minimum = version == RitualVersion.DISCENTE ? 2 : 1;
        int maximum = version == RitualVersion.DISCENTE ? 6 : 4;
        int discount = minimum - SkillManager.ritualCost(player, ritual, minimum);
        int maximumPower = Math.min(maximum, EffortManager.affordableBaseAmount(player) + discount);
        int power = maximumPower < minimum ? 0
                : minimum + player.getRandom().nextInt(maximumPower - minimum + 1);
        return new CastBudget(Math.max(0, power - discount) + itemSurcharge, power);
    }

    public static int cooldownTicks(RitualDefinition ritual) {
        return switch (ritual) {
            case PURGATORY -> 100;
            case MUD_TENTACLES -> 80;
            case UNCONTROLLABLE_HATE -> 1200;
            case BLOOD_ARMOR -> 200;
            case SHOCKWAVE -> 40;
            case MORTAL_SPEED -> 400;
            case GUIDED_BY_WHISPERS -> 200;
            case WHISPER_ZONE -> 600;
            case VOMIT_PLAGUE -> 60;
            case CINERARIA -> 600;
            case DESOLATING, CURSE_TECHNOLOGY, ATROCIOUS_WEAPON,
                    CHAOS_BREATHS -> 200;
            case ENTROPIC_MIASMA -> 60;
            default -> 20;
        };
    }

    public static boolean castMudWebs(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        var hit = player.pick(TARGET_RANGE, 0, false);
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) return false;
        BlockPos center = blockHit.getBlockPos().relative(blockHit.getDirection());
        boolean placed = false;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 2, 1))) {
            if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
                    || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.mayInteract(player, pos) || !level.getBlockState(pos).isAir()) continue;
            level.setBlock(pos, dev.espiral.arsenal.registry.ModBlocks.MUD_WEB.defaultBlockState(), 3);
            level.scheduleTick(pos.immutable(), dev.espiral.arsenal.registry.ModBlocks.MUD_WEB, 60);
            placed = true;
        }
        if (placed) {
            Vec3 target = Vec3.atCenterOf(center.above());
            level.sendParticles(ParticleTypes.HEART, target.x, target.y, target.z, 6, .55, .45, .55, 0);
            level.sendParticles(ModParticles.DEATH_SMOKE, target.x, target.y, target.z, 14, .7, .55, .7, .025);
        }
        return placed;
    }

    private static boolean castTemporalLeap(ServerPlayer player, RitualDefinition ritual) {
        if (TemporalLeapRitual.accelerate(player, variant()) == 0) return false;
        Vec3 center = player.position().add(0.0D, 0.5D, 0.0D);
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        return true;
    }

    public static int durationTicks(RitualDefinition ritual) {
        return switch (ritual) {
            case DEATH_TOUCH -> 40;
            case DECAY -> 60;
            case TERRIFY -> 160;
            case FEAR_BLADE -> FearBladeItem.DURATION_TICKS;
            case CURSE_WEAPON_BLOOD, CURSE_WEAPON_DEATH,
                    CURSE_WEAPON_ENERGY, CURSE_WEAPON_KNOWLEDGE,
                    UNCONTROLLABLE_HATE -> 1200;
            case BLOOD_ARMOR -> 1800;
            case OCCULT_SIGHT, NOISE_SCREEN -> 200;
            case VOMIT_PLAGUE -> PESTILENCE_DURATION_TICKS;
            case GUIDED_BY_WHISPERS -> 400;
            case FLAY -> 60;
            case LACERATE -> 120;
            case PURGATORY -> 100;
            case SHADOW_TELEPORT -> 40;
            case MUD_TENTACLES -> 80;
            case MORTAL_SPEED, ATROCIOUS_WEAPON, CHAOS_BREATHS -> 400;
            case WHISPER_ZONE, DESOLATING,
                    CINERARIA, CURSE_TECHNOLOGY -> 600;
            case OTHER_SIDE_STRENGTH -> 900;
            case ENTROPIC_MIASMA -> 80;
            default -> 0;
        };
    }

    private static boolean castLegacyAimedArea(ServerPlayer player, RitualDefinition ritual) {
        Vec3 center = aimedImpact(player, TARGET_RANGE, true);
        if (ritual == RitualDefinition.ENERGY_BLAST && variant() == RitualVersion.VERDADEIRO) {
            Vec3 forward = player.getViewVector(1.0F).normalize();
            Vec3 side = forward.cross(new Vec3(0.0D, 1.0D, 0.0D));
            if (side.lengthSqr() < 0.01D) side = new Vec3(1.0D, 0.0D, 0.0D);
            side = side.normalize();
            Vec3 up = forward.cross(side).normalize();
            List<Vec3> firstWave = new ArrayList<>(4);
            List<Vec3> secondWave = new ArrayList<>(16);
            for (int direction = 0; direction < 4; direction++) {
                Vec3 offset = switch (direction) {
                    case 0 -> side.scale(2.0D);
                    case 1 -> side.scale(-2.0D);
                    case 2 -> up.scale(2.0D);
                    default -> up.scale(-2.0D);
                };
                Vec3 first = center.add(offset);
                firstWave.add(first);
                for (int x = -1; x <= 1; x += 2) {
                    for (int y = -1; y <= 1; y += 2) {
                        secondWave.add(first.add(side.scale(x * 1.7D)).add(up.scale(y * 1.7D)));
                    }
                }
            }
            // One entity query and one hit per target keep the branching ritual bounded on servers.
            List<Vec3> blasts = new ArrayList<>(21);
            blasts.add(center);
            blasts.addAll(firstWave);
            blasts.addAll(secondWave);
            List<Vec3> positions = new ArrayList<>();
            for (LivingEntity target : livingInSphere(player, center, 7.0D, false)) {
                Vec3 position = target.getBoundingBox().getCenter();
                boolean inBlast = false;
                for (Vec3 blast : blasts) {
                    if (position.distanceToSqr(blast) <= 2.25D * 2.25D) {
                        inBlast = true;
                        break;
                    }
                }
                if (inBlast && damage(player, target, ritual,
                        14.0F + player.getRandom().nextFloat() * 14.0F)) {
                    positions.add(hitPosition(target));
                }
            }
            visualAndSound(player, ritual, ritualOrigin(player), center, positions);
            for (Vec3 blast : firstWave) ModNetworking.sendRitualVisual(
                    player.serverLevel(), ritual, center, blast, List.of());
            // The second wave is logical damage area; a few particles convey it without 16 packets.
            for (int index = 0; index < secondWave.size(); index += 4) {
                Vec3 blast = secondWave.get(index);
                player.serverLevel().sendParticles(dev.espiral.arsenal.registry.ModParticles.ENERGY_RAY,
                        blast.x, blast.y, blast.z, 5, 0.45D, 0.45D, 0.45D, 0.02D);
            }
            return true;
        }
        float base = switch (ritual) {
            case DEATH_TOUCH -> variant() == RitualVersion.DISCENTE ? 14.0F : 7.0F;
            case ENERGY_BLAST -> variant() == RitualVersion.VERDADEIRO
                    ? 14.0F + player.getRandom().nextFloat() * 14.0F
                    : variant() == RitualVersion.DISCENTE
                    ? 10.0F + player.getRandom().nextFloat() * 9.0F
                    : 6.0F + player.getRandom().nextFloat() * 10.0F;
            default -> 0.0F;
        };
        double radius = ritual == RitualDefinition.ENERGY_BLAST ? AREA_RADIUS
                : variant() == RitualVersion.VERDADEIRO ? 3.0D
                : variant() == RitualVersion.DISCENTE ? 2.0D : 2.5D;
        List<LivingEntity> targets = livingInSphere(player, center, radius, false);
        List<Vec3> positions = new ArrayList<>();
        for (LivingEntity target : targets) {
            if (!damage(player, target, ritual, base)) continue;
            positions.add(hitPosition(target));
            if (ritual == RitualDefinition.DEATH_TOUCH) {
                target.addEffect(ritualEffect(MobEffects.WITHER,
                        variant() == RitualVersion.VERDADEIRO ? 400
                                : variant() == RitualVersion.DISCENTE ? 80 : 40, 0));
            }
        }
        visualAndSound(player, ritual, ritualOrigin(player), center, positions);
        return true;
    }

    private static boolean castBloodLance(ServerPlayer player) {
        RitualVersion version = variant();
        LivingEntity aimed = version == RitualVersion.DISCENTE ? aimedLiving(player, TARGET_RANGE) : null;
        Vec3 center = aimed != null ? hitPosition(aimed) : aimedImpact(player, TARGET_RANGE, true);
        List<LivingEntity> targets = aimed != null ? List.of(aimed) : version == RitualVersion.DISCENTE ? List.of()
                : livingInSphere(player, center, version == RitualVersion.VERDADEIRO ? 3.0D : 2.5D, false);
        float totalDamage = version == RitualVersion.VERDADEIRO ? 40.0F
                : version == RitualVersion.DISCENTE ? 24.0F : 16.0F;
        float dividedDamage = targets.isEmpty() ? 0.0F : totalDamage / targets.size();
        List<Vec3> positions = new ArrayList<>();
        for (LivingEntity target : targets) {
            if (damage(player, target, RitualDefinition.BLOOD_LANCE, dividedDamage)) {
                positions.add(hitPosition(target));
                RitualAnimationEvents.effect(player.serverLevel(), "lance_effect", target.position());
                if (version == RitualVersion.DISCENTE && player.getRandom().nextFloat() < 0.15F) {
                    target.addEffect(ritualEffect(ModEffects.DEBILITATED, 100, 0));
                }
            }
        }
        if (!positions.isEmpty()) {
            float healing = version == RitualVersion.DISCENTE ? 4.0F
                    : version == RitualVersion.VERDADEIRO ? 2.0F * positions.size() : 2.0F;
            player.heal(healing + (SkillManager.has(player, SkillDefinition.POTENT_RITUAL) ? 2.0F : 0.0F)
                    + NexSystem.ritualHealingBonus(player));
        }
        if (positions.isEmpty()) RitualAnimationEvents.effect(player.serverLevel(), "lance_effect", center);
        visualAndSound(player, RitualDefinition.BLOOD_LANCE,
                ritualOrigin(player), center, positions);
        return true;
    }

    private static boolean castDisturbance(ServerPlayer player, RitualDefinition ritual) {
        LivingEntity target = aimedLiving(player, TARGET_RANGE);
        if (target == null) return false;
        int outcome = player.getRandom().nextInt(variant() == RitualVersion.PADRAO ? 3 : 4);
        if (variant() == RitualVersion.VERDADEIRO) {
            outcome = player.isShiftKeyDown() ? player.getRandom().nextBoolean() ? 0 : 2
                    : player.getRandom().nextBoolean() ? 1 : 3;
        }
        if (outcome != 3) {
            LivingEntity protectedTarget = ArmorCurseSystem.ritualEffectTarget(player, target);
            if (protectedTarget != null) {
                switch (outcome) {
                    case 0 -> protectedTarget.addEffect(ritualEffect(ModEffects.PARALYZED,
                            variant() == RitualVersion.PADRAO ? 100 : variant() == RitualVersion.DISCENTE ? 120 : 100, 0));
                    case 1 -> protectedTarget.addEffect(ritualEffect(MobEffects.WEAKNESS,
                            variant() == RitualVersion.PADRAO ? 80 : 100,
                            variant() == RitualVersion.PADRAO ? 1 : 2));
                    default -> protectedTarget.addEffect(ritualEffect(ModEffects.FRIGHTENED,
                            variant() == RitualVersion.PADRAO ? 60
                                    : variant() == RitualVersion.DISCENTE ? 80 : 100, 0));
                }
            }
        } else {
            damage(player, target, ritual, 36.0F);
        }
        Vec3 center = hitPosition(target);
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        return true;
    }

    private static boolean castChaosBreaths(ServerPlayer player, RitualDefinition ritual) {
        int duration = variant() == RitualVersion.DISCENTE ? 700 : 400;
        data(player).setAttached(ModAttachments.CHAOS_BREATHS_UNTIL,
                player.level().getGameTime() + RitualCatalysts.duration(duration));
        data(player).setAttached(ModAttachments.CHAOS_BREATHS_TIER, variant().ordinal());
        RitualCatalysts.recordBuff(player, ritual);
        Vec3 center = player.position().add(0.0D, 1.0D, 0.0D);
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        return true;
    }

    public static boolean isChaosBreathsActive(ServerPlayer player) {
        return player.level().getGameTime()
                < data(player).getAttachedOrCreate(ModAttachments.CHAOS_BREATHS_UNTIL);
    }

    public static int chaosBreathsTier(ServerPlayer player) {
        return isChaosBreathsActive(player)
                ? data(player).getAttachedOrCreate(ModAttachments.CHAOS_BREATHS_TIER) : -1;
    }

    private static boolean castDispelSpirits(ServerPlayer player, RitualDefinition ritual) {
        Vec3 center = groundedImpact(player.serverLevel(), aimedImpact(player, TARGET_RANGE, false));
        List<Vec3> positions = new ArrayList<>();
        double radius = variant() == RitualVersion.VERDADEIRO ? 3.0D
                : variant() == RitualVersion.DISCENTE ? 2.0D : 1.5D;
        for (LivingEntity target : livingInBox(player.level(), player, center, radius, 2.5D)) {
            if (!(target instanceof Mob)) continue;
            double x = target.getX() - center.x;
            double z = target.getZ() - center.z;
            double reach = radius + target.getBbWidth() * 0.5D;
            if (x * x + z * z > reach * reach) continue;
            boolean energy = target instanceof ElementalCreature creature
                    && creature.element() == ElementType.ENERGY;
            float damage = energy ? variant() == RitualVersion.VERDADEIRO ? 45.0F
                    : variant() == RitualVersion.DISCENTE ? 38.0F : 26.0F
                    : variant() == RitualVersion.VERDADEIRO ? 20.0F : 10.0F;
            if (damage(player, target, ritual, damage)) {
                positions.add(hitPosition(target));
            }
        }
        player.serverLevel().sendParticles(ParticleTypes.CHERRY_LEAVES,
                center.x, center.y + 2.5D, center.z, 48,
                radius, 0.3D, radius, 0.02D);
        visualAndSound(player, ritual, ritualOrigin(player), center, positions);
        return true;
    }

    private static boolean castFear(ServerPlayer player, RitualDefinition ritual) {
        Vec3 center = player.position().add(0.0D, 0.12D, 0.0D);
        List<LivingEntity> targets = livingInSphere(player, center, 5.0D, true);
        List<Vec3> positions = new ArrayList<>();
        for (LivingEntity target : targets) {
            damage(player, target, ritual, 4.0F);
            target.addEffect(ritualEffect(ModEffects.FRIGHTENED, 100, 0));
            positions.add(hitPosition(target));
        }
        visualAndSound(player, ritual, ritualOrigin(player), center, positions);
        return true;
    }

    private static boolean castCurseWeapon(ServerPlayer player, RitualDefinition ritual) {
        ItemStack rightHand = player.getMainArm() == HumanoidArm.RIGHT
                ? player.getMainHandItem() : player.getOffhandItem();
        ItemStack leftHand = player.getMainArm() == HumanoidArm.RIGHT
                ? player.getOffhandItem() : player.getMainHandItem();
        ItemStack weapon = WeaponData.isWeapon(rightHand) ? rightHand : leftHand;
        if (!WeaponData.isWeapon(weapon)) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.ritual_requires_held_weapon"), true);
            return false;
        }
        float bonus = variant() == RitualVersion.VERDADEIRO ? 6.0F
                : variant() == RitualVersion.DISCENTE ? 3.0F : 2.0F;
        int duration = variant() == RitualVersion.DISCENTE ? 1000 : WEAPON_CURSE_DURATION;
        WeaponData.applyTemporaryWeaponEffect(weapon, ritual.element(), bonus + RitualCatalysts.weaponBonus(), "elemental",
                player.level().getGameTime() + RitualCatalysts.duration(duration), List.of(), List.of());
        Vec3 center = player.position().add(0.0D, 1.0D, 0.0D);
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        player.displayClientMessage(Component.translatable(
                "message.espiral_arsenal.weapon_element_cursed",
                Component.translatable(ritual.element().translationKey()),
                Float.toString(RitualCatalysts.duration(duration) / 20.0F).replaceAll("\\.0$", "")), false);
        return true;
    }

    private static boolean castOccultSight(ServerPlayer player, RitualDefinition ritual) {
        Vec3 center = player.position().add(0.0D, 0.9D, 0.0D);
        RitualVersion version = variant();
        double radius = version == RitualVersion.VERDADEIRO ? 9.0D : 8.0D;
        int glowDuration = version == RitualVersion.VERDADEIRO ? 800 : 600;
        List<LivingEntity> targets = player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(radius, 8.0D, radius),
                target -> target != player && target.isAlive());
        List<Vec3> positions = new ArrayList<>();
        for (LivingEntity target : targets) {
            target.addEffect(ritualEffect(MobEffects.GLOWING, glowDuration, 0));
            if (version != RitualVersion.PADRAO) {
                LivingEntity affected = ArmorCurseSystem.ritualEffectTarget(player, target);
                if (affected != null) {
                    int effectDuration = version == RitualVersion.VERDADEIRO ? 600 : 200;
                    affected.addEffect(ritualEffect(MobEffects.BLINDNESS, effectDuration, 0));
                    affected.addEffect(ritualEffect(MobEffects.WEAKNESS, effectDuration, 0));
                }
            }
            positions.add(hitPosition(target));
        }
        if (version == RitualVersion.VERDADEIRO) {
            player.addEffect(ritualEffect(MobEffects.NIGHT_VISION, 800, 0));
        }
        visualAndSound(player, ritual, ritualOrigin(player), center, positions);
        return true;
    }

    private static boolean castSingleDamage(ServerPlayer player, RitualDefinition ritual, float amount,
                                            MobEffect effect, int duration) {
        RitualVersion version = variant();
        if (ritual == RitualDefinition.LACERATE) {
            amount = version == RitualVersion.VERDADEIRO ? 12.0F
                    : version == RitualVersion.DISCENTE ? 18.0F : 6.0F;
            duration = version == RitualVersion.VERDADEIRO ? 160
                    : version == RitualVersion.DISCENTE ? 140 : 80;
        } else if (ritual == RitualDefinition.FLAY) {
            amount = version == RitualVersion.VERDADEIRO ? 40.0F
                    : version == RitualVersion.DISCENTE ? 28.0F : 18.0F;
            duration = version == RitualVersion.VERDADEIRO ? 140 : 60;
        } else if (ritual == RitualDefinition.UNMAKE_SYNAPSE) {
            amount = version == RitualVersion.VERDADEIRO ? 34.0F
                    : version == RitualVersion.DISCENTE ? 24.0F : 14.0F;
        }
        LivingEntity target = aimedLiving(player, TARGET_RANGE);
        if (target == null || (ritual == RitualDefinition.FLAY
                && target.getType().is(EntityTypeTags.SKELETONS))) return false;
        boolean hit = damage(player, target, ritual, amount);
        if (effect != null && hit && target.isAlive()) {
            target.addEffect(ritualEffect(effect, duration,
                    ritual == RitualDefinition.LACERATE && version == RitualVersion.VERDADEIRO ? 1 : 0));
        }
        if (hit && target.isAlive() && ritual == RitualDefinition.FLAY
                && version == RitualVersion.VERDADEIRO && player.getRandom().nextFloat() < 0.10F) {
            target.addEffect(ritualEffect(ModEffects.DEBILITATED, 100, 0));
        }
        if (hit && target.isAlive() && ritual == RitualDefinition.UNMAKE_SYNAPSE
                && version != RitualVersion.PADRAO
                && player.getRandom().nextFloat() < (version == RitualVersion.VERDADEIRO ? 0.50F : 0.25F)) {
            target.addEffect(ritualEffect(player.getRandom().nextBoolean()
                    ? ModEffects.FRIGHTENED : ModEffects.DESOLATED, 200, 0));
        }
        Vec3 center = hitPosition(target);
        if (ritual == RitualDefinition.FLAY) {
            var wool = new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, Blocks.RED_WOOL.defaultBlockState());
            player.serverLevel().sendParticles(wool, center.x, center.y, center.z, 20, 0.35, 0.5, 0.35, 0.08);
        }
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        return true;
    }

    private static boolean castPurgatory(ServerPlayer player, RitualDefinition ritual) {
        Vec3 center = groundedImpact(player.serverLevel(), aimedImpact(player, TARGET_RANGE, true));
        long now = player.level().getGameTime();
        PURGATORY_ZONES.add(new PurgatoryZone(player.level().dimension(), player.getUUID(), center,
                now + RitualCatalysts.duration(101), now + 20L, variant().ordinal()));
        ModNetworking.sendPurgatorySymbol(player.serverLevel(), center, RitualCatalysts.duration(101));
        for (LivingEntity target : livingInBox(player.level(), player, center,
                variant() == RitualVersion.VERDADEIRO ? 3.5D : 2.5D, 1.5D)) {
            LivingEntity affected = ArmorCurseSystem.ritualEffectTarget(player, target);
            if (affected == null) continue;
            if (variant() == RitualVersion.DISCENTE) {
                affected.addEffect(ritualEffect(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
            } else if (variant() == RitualVersion.VERDADEIRO) {
                affected.addEffect(ritualEffect(ModEffects.PARALYZED, 40, 0));
            }
            affected.addEffect(ritualEffect(ModEffects.PURGATORY_BOUND, 40, 0,
                    true, false, false));
            affected.addEffect(ritualEffect(ModEffects.DEBILITATED, 40, 0,
                    true, true, true));
        }
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of());
        return true;
    }

    private static boolean castDecay(ServerPlayer player, RitualDefinition ritual) {
        if (variant() == RitualVersion.DISCENTE) {
            return castWeaponRitual(player, ritual, 20.0F,
                    "decay_discente", 400, List.of(), List.of());
        }
        LivingEntity target = aimedLiving(player, TARGET_RANGE);
        if (target == null) return false;
        if (damage(player, target, ritual, variant() == RitualVersion.VERDADEIRO ? 35.0F : 12.0F)) {
            if (variant() == RitualVersion.VERDADEIRO) {
                target.addEffect(ritualEffect(MobEffects.POISON, 100, 4));
            } else {
                target.addEffect(ritualEffect(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                target.addEffect(ritualEffect(MobEffects.CONFUSION, 60, 0));
            }
        }
        Vec3 center = hitPosition(target);
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        return true;
    }

    private static boolean castCicatrization(ServerPlayer player, RitualDefinition ritual) {
        float healing = (variant() == RitualVersion.VERDADEIRO ? 20.0F
                : variant() == RitualVersion.DISCENTE ? 13.0F : 8.0F)
                + (SkillManager.has(player, SkillDefinition.POTENT_RITUAL) ? 2.0F : 0.0F)
                + NexSystem.ritualHealingBonus(player);
        LivingEntity target;
        if (RitualCastPreparation.self(player)) {
            target = player;
            player.heal(healing);
        } else {
            target = aimedLiving(player, TARGET_RANGE);
            if (target == null) return false;
            SamuelQuests.recordCicatrizationTarget(player, target);
            if (isBloodCreature(target)) damage(player, target, ritual,
                    variant() == RitualVersion.VERDADEIRO ? 22.0F
                            : variant() == RitualVersion.DISCENTE ? 14.0F : 18.0F);
            else target.heal(healing);
        }
        int seconds = variant() == RitualVersion.VERDADEIRO ? 4 : variant() == RitualVersion.DISCENTE ? 8 : 10;
        if (target.isAlive()) target.addEffect(new MobEffectInstance(ModEffects.BROKEN, 20 * seconds, 0));
        Vec3 center = hitPosition(target);
        player.serverLevel().sendParticles(ParticleTypes.HEART, center.x, center.y, center.z, 6, 0.3, 0.4, 0.3, 0.02);
        player.serverLevel().sendParticles(ParticleTypes.SMOKE, center.x, center.y, center.z, 4, 0.3, 0.4, 0.3, 0.02);
        player.serverLevel().sendParticles(dev.espiral.arsenal.registry.ModParticles.DEATH_SMOKE,
                center.x, center.y, center.z, 4, 0.3, 0.4, 0.3, 0.02);
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        return true;
    }

    private static boolean castDeflagration(ServerPlayer player, RitualDefinition ritual, int power) {
        RitualVersion version = variant();
        Vec3 center = aimedImpact(player, version == RitualVersion.DISCENTE ? 20.0D : TARGET_RANGE, true);
        List<Vec3> positions = new ArrayList<>();
        if (version == RitualVersion.VERDADEIRO) {
            for (LivingEntity target : livingInSphere(player, center, 6.0D, false)) {
                float damage = 25.0F + player.getRandom().nextInt(276);
                if (damage(player, target, ritual, damage)) positions.add(hitPosition(target));
            }
        } else if (version == RitualVersion.DISCENTE) {
            Vec3 look = player.getViewVector(1.0F).normalize();
            Vec3 eye = player.getEyePosition();
            AABB coneBounds = new AABB(eye, eye.add(look.scale(20.0D))).inflate(3.0D);
            for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class,
                    coneBounds, entity -> entity != player && entity.isAlive())) {
                Vec3 offset = hitPosition(target).subtract(eye);
                if (offset.lengthSqr() > 400.0D || offset.lengthSqr() < 0.01D) continue;
                Vec3 toTarget = offset.normalize();
                if (look.dot(toTarget) < 0.88D) continue;
                if (damage(player, target, ritual, 8.0F * power)) positions.add(hitPosition(target));
            }
        } else {
            LivingEntity target = aimedLiving(player, TARGET_RANGE);
            if (target == null) return false;
            center = hitPosition(target);
            if (damage(player, target, ritual, 5.0F * power)) positions.add(center);
        }
        visualAndSound(player, ritual, ritualOrigin(player), center, positions);
        return true;
    }

    private static boolean castShockwave(ServerPlayer player, RitualDefinition ritual) {
        Vec3 center = player.position().add(0.0D, 0.15D, 0.0D);
        PENDING_SHOCKWAVES.add(new PendingShockwave(player.level().dimension(), player.getUUID(),
                center, player.level().getGameTime() + 10L, variant().ordinal()));
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of());
        return true;
    }

    private static boolean castShadowTeleport(ServerPlayer player, RitualDefinition ritual) {
        Vec3 origin = player.getEyePosition();
        Vec3 destination = safeTeleportDestination(player,
                variant() == RitualVersion.VERDADEIRO ? 24.0D
                        : variant() == RitualVersion.DISCENTE ? 15.0D : 10.0D);
        if (destination == null) return false;
        teleport(player, destination);
        player.addEffect(ritualEffect(MobEffects.INVISIBILITY,
                variant() == RitualVersion.VERDADEIRO ? 100
                        : variant() == RitualVersion.DISCENTE ? 60 : 40, 0));
        Vec3 center = player.getEyePosition();
        visualAndSound(player, ritual, origin, center, List.of(center));
        return true;
    }

    private static boolean castPhantomLeap(ServerPlayer player, RitualDefinition ritual,
                                           int paidEffort) {
        double range = variant() == RitualVersion.VERDADEIRO ? 18.0D
                : variant() == RitualVersion.DISCENTE ? 8.0D : 6.0D;
        Vec3 origin = player.getEyePosition();
        Vec3 direction = player.getViewVector(1.0F).normalize();
        BlockHitResult hit = player.serverLevel().clip(new ClipContext(origin,
                origin.add(direction.scale(range)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.MISS) return false;
        Vec3 destination = safePhantomLanding(player, hit, direction);
        if (destination == null) return false;
        finishPhantomLeap(player, destination, variant().ordinal(), origin);
        return true;
    }

    private static void finishPhantomLeap(ServerPlayer player, Vec3 destination, int tier,
                                          Vec3 origin) {
        Vec3 startCenter = player.getBoundingBox().getCenter();
        Vec3 movement = destination.subtract(player.position());
        Vec3 endCenter = startCenter.add(movement);
        AABB corridor = new AABB(startCenter, endCenter).inflate(0.85D);
        List<LivingEntity> targets = player.level().getEntitiesOfClass(LivingEntity.class, corridor,
                target -> target != player && target.isAlive()
                        && (target.getBoundingBox().inflate(0.35D).contains(startCenter)
                        || target.getBoundingBox().inflate(0.35D).clip(startCenter, endCenter).isPresent()));
        List<Vec3> positions = new ArrayList<>();
        for (LivingEntity target : targets) {
            damage(player, target, RitualDefinition.PHANTOM_LEAP,
                    tier >= 2 ? 28.0F : tier == 1 ? 16.0F : 12.0F);
            positions.add(hitPosition(target));
        }
        teleport(player, destination);
        visualAndSound(player, RitualDefinition.PHANTOM_LEAP,
                origin, player.getEyePosition(), positions);
    }

    private static boolean castAbsorbEntropy(ServerPlayer player, RitualDefinition ritual) {
        double radius = variant() == RitualVersion.VERDADEIRO ? 3.0D
                : variant() == RitualVersion.DISCENTE ? 2.5D : 1.5D;
        float amount = variant() == RitualVersion.VERDADEIRO ? 12.0F
                : variant() == RitualVersion.DISCENTE ? 20.0F : 8.0F;
        float healing = variant() == RitualVersion.VERDADEIRO ? 6.0F
                : variant() == RitualVersion.DISCENTE ? 10.0F : 5.0F;
        Vec3 center = player.position().add(0.0D, 0.4D, 0.0D);
        List<Vec3> positions = new ArrayList<>();
        for (LivingEntity target : livingInSphere(player, center, radius, false)) {
            if (damage(player, target, ritual, amount)) positions.add(hitPosition(target));
        }
        player.heal(healing + NexSystem.ritualHealingBonus(player));
        BlockPos origin = player.blockPosition();
        int extent = (int) Math.ceil(radius);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-extent, -1, -extent),
                origin.offset(extent, 1, extent))) {
            if (Vec3.atCenterOf(pos).distanceToSqr(center) > radius * radius) continue;
            var state = player.level().getBlockState(pos);
            if (state.is(Blocks.GRASS_BLOCK)) {
                player.serverLevel().setBlock(pos, Blocks.COARSE_DIRT.defaultBlockState(), 3);
            } else if (state.is(Blocks.TALL_GRASS)) {
                player.serverLevel().setBlock(pos, Blocks.DEAD_BUSH.defaultBlockState(), 3);
            } else if (state.is(Blocks.GRASS)) {
                player.serverLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        visualAndSound(player, ritual, ritualOrigin(player), center, positions);
        return true;
    }

    public static void applyLarvaHatred(ServerPlayer player) {
        long now = player.level().getGameTime();
        var data = data(player);
        if (!isHatredActive(player)) data.setAttached(ModAttachments.HATE_RITUAL_TIER, 0);
        data.setAttached(ModAttachments.HATE_UNTIL_TICK, Math.max(now + 1000, data.getAttachedOrCreate(ModAttachments.HATE_UNTIL_TICK)));
        data.setAttached(ModAttachments.HATE_LAST_ATTACK_TICK, now);
        data.setAttached(ModAttachments.HATE_NEXT_DRAIN_TICK, now + hateGraceTicks(player));
    }

    private static boolean castUncontrollableHate(ServerPlayer player, RitualDefinition ritual) {
        long now = player.level().getGameTime();
        AttachmentTarget playerData = data(player);
        playerData.setAttached(ModAttachments.HATE_UNTIL_TICK,
                now + RitualCatalysts.duration(variant() == RitualVersion.PADRAO ? 800 : HATE_DURATION));
        playerData.setAttached(ModAttachments.HATE_RITUAL_TIER, variant().ordinal());
        RitualCatalysts.recordBuff(player, ritual);
        playerData.setAttached(ModAttachments.HATE_LAST_ATTACK_TICK, now);
        playerData.setAttached(ModAttachments.HATE_NEXT_DRAIN_TICK, now + hateGraceTicks(player));
        Vec3 center = player.position().add(0.0D, 1.0D, 0.0D);
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        return true;
    }

    private static boolean castBloodArmor(ServerPlayer player, RitualDefinition ritual) {
        int duration = variant() == RitualVersion.VERDADEIRO ? 600
                : variant() == RitualVersion.DISCENTE ? 700 : 400;
        player.addEffect(ritualEffect(ModEffects.BLOOD_ARMOR, duration, variant().ordinal(),
                false, true, true));
        Vec3 center = player.position().add(0.0D, 1.0D, 0.0D);
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        return true;
    }

    private static boolean castMudTentacles(ServerPlayer player, RitualDefinition ritual) {
        LivingEntity target = aimedLiving(player, TARGET_RANGE);
        if (target == null) return false;
        LivingEntity affected = ArmorCurseSystem.ritualEffectTarget(player, target);
        if (affected == null) return true;
        long now = player.level().getGameTime();
        int duration = variant() == RitualVersion.VERDADEIRO ? 200
                : variant() == RitualVersion.DISCENTE ? 140 : 80;
        float pulseDamage = variant() == RitualVersion.VERDADEIRO ? 6.0F
                : variant() == RitualVersion.DISCENTE ? 4.0F : 3.0F;
        affected.addEffect(ritualEffect(ModEffects.PARALYZED, duration, 0));
        affected.addEffect(ritualEffect(MobEffects.WEAKNESS, duration, 10,
                false, false, false));
        TENTACLE_VICTIMS.removeIf(existing -> {
            if (!existing.dimension.equals(player.level().dimension())
                    || !existing.targetId.equals(affected.getUUID())) return false;
            releaseTentacle(player.serverLevel(), existing);
            return true;
        });
        MudTentacleEntity visual = new MudTentacleEntity(ModEntities.MUD_TENTACLE, player.serverLevel());
        visual.bind(affected, RitualCatalysts.duration(duration));
        player.serverLevel().addFreshEntity(visual);
        TENTACLE_VICTIMS.add(new TentacleVictim(player.level().dimension(), player.getUUID(),
                affected.getUUID(), visual.getId(), now + RitualCatalysts.duration(duration), now + 20L, pulseDamage));
        Vec3 center = hitPosition(affected);
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        return true;
    }

    private static boolean castMortalSpeed(ServerPlayer player, RitualDefinition ritual) {
        int duration = variant() == RitualVersion.VERDADEIRO ? 800
                : variant() == RitualVersion.DISCENTE ? 500 : 400;
        player.addEffect(ritualEffect(MobEffects.MOVEMENT_SPEED, duration,
                variant() == RitualVersion.PADRAO ? 1 : 2,
                false, false, true));
        if (variant() != RitualVersion.PADRAO) {
            player.addEffect(ritualEffect(MobEffects.DIG_SPEED, duration,
                    variant() == RitualVersion.VERDADEIRO ? 1 : 0,
                    false, false, true));
        }
        data(player).setAttached(ModAttachments.MORTAL_SPEED_UNTIL,
                player.level().getGameTime() + RitualCatalysts.duration(duration));
        data(player).setAttached(ModAttachments.MORTAL_SPEED_TIER, variant().ordinal());
        Vec3 center = player.position().add(0.0D, 0.9D, 0.0D);
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        return true;
    }

    private static boolean castGuidedByWhispers(ServerPlayer player, RitualDefinition ritual) {
        Vec3 center = player.position().add(0.0D, 1.0D, 0.0D);
        List<Vec3> marked = new ArrayList<>();
        List<BlockPos> markedBlocks = new ArrayList<>();
        List<Integer> glowingEntities = new ArrayList<>();
        BlockPos origin = player.blockPosition();
        int radius = variant() == RitualVersion.VERDADEIRO ? 9
                : variant() == RitualVersion.DISCENTE ? 9 : 8;
        int height = variant() == RitualVersion.VERDADEIRO ? 13
                : variant() == RitualVersion.DISCENTE ? 12 : 8;
        int duration = variant() == RitualVersion.VERDADEIRO ? 1800
                : variant() == RitualVersion.DISCENTE ? 1000 : 400;
        int upperRadius = variant() == RitualVersion.VERDADEIRO ? radius : radius - 1;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-radius, -height, -radius),
                origin.offset(upperRadius, height - 1, upperRadius))) {
            if (player.serverLevel().getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null)
                continue;
            BlockEntity blockEntity = player.level().getBlockEntity(pos);
            if (blockEntity != null && (blockEntity.getType() == BlockEntityType.CHEST
                    || blockEntity.getType() == BlockEntityType.TRAPPED_CHEST
                    || blockEntity.getType() == BlockEntityType.BARREL
                    || blockEntity instanceof ShulkerBoxBlockEntity
                    || blockEntity.getType() == ModBlockEntities.REWARD_CHEST)) {
                marked.add(Vec3.atCenterOf(pos));
                markedBlocks.add(pos.immutable());
            }
        }
        for (ItemFrame frame : player.level().getEntitiesOfClass(ItemFrame.class,
                player.getBoundingBox().inflate(radius), Entity::isAlive)) {
            glowingEntities.add(frame.getId());
            marked.add(frame.getBoundingBox().getCenter());
        }
        ModNetworking.sendEntityGlow(player.serverLevel(), center, glowingEntities, RitualCatalysts.duration(duration));
        ModNetworking.sendGuidedBlocks(player, markedBlocks, RitualCatalysts.duration(duration));
        if (variant() == RitualVersion.VERDADEIRO) {
            player.addEffect(ritualEffect(MobEffects.LUCK, 500, 4));
        }
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of());
        player.displayClientMessage(Component.translatable(
                "message.espiral_arsenal.whispers_marked", marked.size()), true);
        return true;
    }

    private static boolean castWhisperZone(ServerPlayer player, RitualDefinition ritual) {
        Vec3 center = groundedImpact(player.serverLevel(), aimedImpact(player, TARGET_RANGE, false));
        long now = player.level().getGameTime();
        WHISPER_ZONES.add(new WhisperZone(player.level().dimension(), player.getUUID(),
                center, now + RitualCatalysts.duration(601), now + 20L, variant().ordinal()));
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of());
        return true;
    }

    private static boolean castVomitPlague(ServerPlayer player, RitualDefinition ritual) {
        if (PESTILENCE_ZONES.stream().filter(mark -> mark.ownerId.equals(player.getUUID())).count()
                >= PESTILENCE_MAX_MARKS) {
            return false;
        }
        HitResult hit = player.pick(8.0D, 0.0F, false);
        BlockPos center = hit instanceof BlockHitResult blockHit
                ? blockHit.getBlockPos().above() : player.blockPosition();
        BlockPos origin = player.blockPosition();
        int dx = center.getX() - origin.getX();
        int dy = center.getY() - origin.getY();
        int dz = center.getZ() - origin.getZ();
        if (dx * dx + dy * dy + dz * dz > PESTILENCE_MAX_DISTANCE_SQUARED) return false;
        FoodEffectManager.resetDependence(player);
        PESTILENCE_ZONES.add(new PestilenceMark(player.level().dimension(), player.getUUID(),
                center, player.level().getGameTime() + RitualCatalysts.duration(variant() == RitualVersion.VERDADEIRO ? 300
                        : variant() == RitualVersion.DISCENTE ? 200 : PESTILENCE_DURATION_TICKS),
                variant().ordinal(), player.level().getGameTime() + 10L));
        Vec3 visualCenter = Vec3.atCenterOf(center).add(0.0D, -0.45D, 0.0D);
        visualAndSound(player, ritual, ritualOrigin(player), visualCenter, List.of());
        return true;
    }

    private static boolean castOtherSideStrength(ServerPlayer player, RitualDefinition ritual) {
        data(player).setAttached(ModAttachments.WHISPER_GUIDANCE_UNTIL,
                player.level().getGameTime() + RitualCatalysts.duration(variant() == RitualVersion.PADRAO ? 800 : 1200));
        data(player).setAttached(ModAttachments.OTHER_SIDE_STRENGTH_TIER, variant().ordinal());
        ModNetworking.syncRituals(player);
        Vec3 center = player.position().add(0.0D, 1.35D, 0.0D);
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        return true;
    }

    private static boolean castWeaponRitual(ServerPlayer player, RitualDefinition ritual,
                                             float bonus, String effect, int duration,
                                             List<ModificationType> modifications,
                                             List<CurseType> curses) {
        ItemStack weapon = ritualWeapon(player, ritual);
        if (weapon.isEmpty()) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.ritual_requires_offhand_weapon"), true);
            return false;
        }
        if (ritual == RitualDefinition.ATROCIOUS_WEAPON && WeaponData.isRangedWeapon(weapon)) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.ritual_requires_melee_weapon"), true);
            return false;
        }
        if (ritual == RitualDefinition.ATROCIOUS_WEAPON) {
            bonus = variant() == RitualVersion.VERDADEIRO ? 4.0F : 2.0F;
            duration = variant() == RitualVersion.VERDADEIRO ? 1000
                    : variant() == RitualVersion.DISCENTE ? 600 : 400;
            effect = variant() == RitualVersion.VERDADEIRO ? "atrocious_verdadeiro"
                    : variant() == RitualVersion.DISCENTE ? "atrocious_discente" : "atrocious";
        } else if (ritual == RitualDefinition.DESOLATING) {
            bonus = variant() == RitualVersion.VERDADEIRO ? 7.0F
                    : variant() == RitualVersion.DISCENTE ? 4.0F : 3.0F;
            duration = variant() == RitualVersion.VERDADEIRO ? 400 : 600;
            effect = variant() == RitualVersion.VERDADEIRO ? "desolating_verdadeiro"
                    : variant() == RitualVersion.DISCENTE ? "desolating_discente" : "desolating";
        }
        WeaponData.applyTemporaryWeaponEffect(weapon, ritual.element(), bonus + RitualCatalysts.weaponBonus(), effect,
                player.level().getGameTime() + RitualCatalysts.duration(duration), modifications, curses);
        Vec3 center = player.position().add(0.0D, 1.0D, 0.0D);
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        return true;
    }

    private static boolean castCineraria(ServerPlayer player, RitualDefinition ritual) {
        Vec3 center = player.position().add(0.0D, 0.03D, 0.0D);
        long now = player.level().getGameTime();
        CINERARIA_ZONES.add(new WhisperZone(player.level().dimension(), player.getUUID(),
                center, now + RitualCatalysts.duration(601), now + 20L));
        List<Vec3> targets = new ArrayList<>();
        for (LivingEntity target : livingInBox(player.level(), null, center, 7.0D, 4.0D)) {
            LivingEntity affected = ArmorCurseSystem.ritualEffectTarget(player, target);
            if (affected != null) affected.addEffect(ritualEffect(
                    ModEffects.CINERARIA, 30, 0, false, true, true));
            targets.add(hitPosition(target));
        }
        visualAndSound(player, ritual, ritualOrigin(player), center, targets);
        return true;
    }

    private static boolean castTerrify(ServerPlayer player, RitualDefinition ritual) {
        LivingEntity target = aimedLiving(player, TARGET_RANGE);
        if (target == null) return false;
        LivingEntity protectedTarget = ArmorCurseSystem.ritualEffectTarget(player, target);
        if (protectedTarget != null) protectedTarget.addEffect(ritualEffect(
                ModEffects.FRIGHTENED, 160, 0, false, true, true));
        Vec3 center = hitPosition(target);
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        return true;
    }

    private static boolean castFearBlade(ServerPlayer player, RitualDefinition ritual) {
        int selectedSlot = player.getInventory().selected;
        ItemStack held = player.getInventory().getItem(selectedSlot);
        int freeSlot = held.isEmpty() ? -1 : player.getInventory().getFreeSlot();
        if (!held.isEmpty() && freeSlot < 0) return false;

        if (!held.isEmpty()) player.getInventory().setItem(freeSlot, held.copy());
        ItemStack blade = new ItemStack(ModItems.FEAR_BLADE);
        FearBladeItem.setExpiration(blade, player.level().getGameTime());
        player.getInventory().setItem(selectedSlot, blade);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        MembraneManager.fearBladeCast(player);
        Vec3 center = player.position().add(0.0D, 1.0D, 0.0D);
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        return true;
    }

    private static boolean castNoiseScreen(ServerPlayer player, RitualDefinition ritual) {
        int duration = variant() == RitualVersion.PADRAO ? 200 : 300;
        player.addEffect(ritualEffect(ModEffects.NOISE_SCREEN, duration, 0,
                false, true, true));
        if (variant() != RitualVersion.PADRAO) {
            player.addEffect(ritualEffect(MobEffects.REGENERATION, duration,
                    variant() == RitualVersion.VERDADEIRO ? 2 : 0,
                    false, true, true));
        }
        data(player).setAttached(ModAttachments.NOISE_SCREEN_HEALTH_UNTIL,
                variant() == RitualVersion.VERDADEIRO
                        ? player.level().getGameTime() + RitualCatalysts.duration(duration) : -1L);
        Vec3 center = player.position().add(0.0D, 1.0D, 0.0D);
        visualAndSound(player, ritual, ritualOrigin(player), center, List.of(center));
        return true;
    }

    private static boolean castCurseTechnology(ServerPlayer player, RitualDefinition ritual) {
        ItemStack weapon = ritualWeapon(player, ritual);
        if (weapon.isEmpty()) {
            player.displayClientMessage(Component.translatable(
                    variant() == RitualVersion.PADRAO
                            ? "message.espiral_arsenal.ritual_requires_firearm"
                            : "message.espiral_arsenal.ritual_requires_held_weapon"), true);
            return false;
        }
        List<ModificationType> modifications = new ArrayList<>(Arrays.stream(ModificationType.values())
                .filter(type -> WeaponData.isModificationTarget(weapon, type))
                .filter(type -> type != ModificationType.ARMORED && type != ModificationType.SAW_BARREL)
                .toList());
        Collections.shuffle(modifications, new java.util.Random(player.getRandom().nextLong()));
        List<CurseType> energyCurses = Arrays.stream(CurseType.values())
                .filter(type -> type.element() == ElementType.ENERGY)
                .filter(type -> WeaponData.isCurseTarget(weapon, type))
                .filter(type -> !WeaponData.has(weapon, type))
                .filter(type -> WeaponData.curses(weapon).stream()
                        .noneMatch(existing -> existing.element().conflictsWith(type.element())))
                .toList();
        List<CurseType> curses = List.of();
        if (variant() == RitualVersion.PADRAO || energyCurses.isEmpty()
                || (variant() == RitualVersion.DISCENTE
                && player.getRandom().nextBoolean() && !modifications.isEmpty())) {
            modifications = modifications.subList(0, Math.min(2, modifications.size()));
        } else {
            if (variant() == RitualVersion.DISCENTE) modifications = List.of();
            else modifications = modifications.subList(0, Math.min(2, modifications.size()));
            curses = List.of(energyCurses.get(player.getRandom().nextInt(energyCurses.size())));
        }
        float bonus = variant() == RitualVersion.PADRAO
                ? 1.0F + player.getRandom().nextInt(3)
                : 2.0F + player.getRandom().nextInt(3);
        int duration = variant() == RitualVersion.DISCENTE ? 400 : 600;
        return castWeaponRitual(player, ritual, bonus, "technology", duration,
                List.copyOf(modifications), curses);
    }

    private static ItemStack ritualWeapon(ServerPlayer player, RitualDefinition ritual) {
        ItemStack mainHand = player.getMainHandItem();
        ItemStack offHand = player.getOffhandItem();
        if (ritual == RitualDefinition.CURSE_TECHNOLOGY) {
            if (variant() != RitualVersion.PADRAO) {
                if (WeaponData.isWeapon(mainHand)) return mainHand;
                return WeaponData.isWeapon(offHand) ? offHand : ItemStack.EMPTY;
            }
            if (FirearmController.isFirearm(mainHand)) return mainHand;
            return FirearmController.isFirearm(offHand) ? offHand : ItemStack.EMPTY;
        }
        if (WeaponData.isWeapon(mainHand)) return mainHand;
        return WeaponData.isWeapon(offHand) ? offHand : ItemStack.EMPTY;
    }

    private static boolean castEntropicMiasma(ServerPlayer player, RitualDefinition ritual) {
        Vec3 center = groundedImpact(player.serverLevel(), aimedImpact(player, TARGET_RANGE, true));
        List<Vec3> positions = new ArrayList<>();
        double radius = 1.75D;
        float amount = variant() == RitualVersion.VERDADEIRO ? 34.0F
                : variant() == RitualVersion.DISCENTE ? 26.0F : 18.0F;
        for (LivingEntity target : livingInBox(player.level(), player, center, radius, 1.75D)) {
            if (dev.espiral.arsenal.item.Protection.gasMask(target)) continue;
            if (!damage(player, target, ritual, amount)) continue;
            if (variant() == RitualVersion.VERDADEIRO) {
                target.addEffect(ritualEffect(ModEffects.DEBILITATED, 80, 0,
                        false, true, true));
            } else if (variant() != RitualVersion.VERDADEIRO) {
                target.addEffect(ritualEffect(MobEffects.POISON,
                        variant() == RitualVersion.DISCENTE ? 100 : 60, 0));
            }
            positions.add(hitPosition(target));
        }
        visualAndSound(player, ritual, ritualOrigin(player), center, positions);
        return true;
    }

    public static void tick(MinecraftServer server) {
        RitualCastPreparation.tick(server);
        tickPhantomLeaps(server);
        tickShockwaves(server);
        tickPurgatory(server);
        tickTentacles(server);
        tickWhisperZones(server);
        tickPestilenceZones(server);
        tickCinerariaZones(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) tickHatred(player);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean inside = isInsideWhisperZone(player);
            boolean tracked = WHISPER_ZONE_PLAYERS.contains(player.getUUID());
            if (inside != tracked) {
                if (inside) WHISPER_ZONE_PLAYERS.add(player.getUUID());
                else WHISPER_ZONE_PLAYERS.remove(player.getUUID());
                ModNetworking.syncRituals(player);
            }
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean active = isOtherSideStrengthActive(player);
            boolean tracked = OTHER_SIDE_ACTIVE_PLAYERS.contains(player.getUUID());
            if (active != tracked) {
                if (active) OTHER_SIDE_ACTIVE_PLAYERS.add(player.getUUID());
                else OTHER_SIDE_ACTIVE_PLAYERS.remove(player.getUUID());
                ModNetworking.syncRituals(player);
            }
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            String current = heldItemRitualId(player);
            String previous = HELD_ITEM_RITUALS.getOrDefault(player.getUUID(), "");
            if (!current.equals(previous)) {
                if (current.isEmpty()) HELD_ITEM_RITUALS.remove(player.getUUID());
                else HELD_ITEM_RITUALS.put(player.getUUID(), current);
                ModNetworking.syncRituals(player);
            }
        }
    }

    public static void clearRuntimeState() {
        RitualCastPreparation.clear();
        PENDING_PHANTOM_LEAPS.clear();
        PENDING_SHOCKWAVES.clear();
        PURGATORY_ZONES.clear();
        TENTACLE_VICTIMS.clear();
        WHISPER_ZONES.clear();
        PESTILENCE_ZONES.clear();
        CINERARIA_ZONES.clear();
        WHISPER_ZONE_PLAYERS.clear();
        OTHER_SIDE_ACTIVE_PLAYERS.clear();
        HELD_ITEM_RITUALS.clear();
    }

    private static void tickPhantomLeaps(MinecraftServer server) {
        Iterator<PendingPhantomLeap> iterator = PENDING_PHANTOM_LEAPS.iterator();
        while (iterator.hasNext()) {
            PendingPhantomLeap leap = iterator.next();
            try (var catalyst = RitualCatalysts.use(leap.catalyzed)) {
                ServerLevel level = server.getLevel(leap.dimension);
                ServerPlayer player = server.getPlayerList().getPlayer(leap.ownerId);
                if (level == null || player == null || !player.isAlive() || player.level() != level) {
                    iterator.remove();
                    continue;
                }
                double nextDistance = Math.min(leap.range, leap.travelled + 2.0D);
                Vec3 from = leap.origin.add(leap.direction.scale(leap.travelled));
                Vec3 to = leap.origin.add(leap.direction.scale(nextDistance));
                // Never force an ungenerated chunk just to resolve a short ritual projectile.
                BlockPos nextBlock = BlockPos.containing(to);
                if (!level.getChunkSource().hasChunk(nextBlock.getX() >> 4, nextBlock.getZ() >> 4)) {
                    refundMissedPhantomLeap(player, leap.paidEffort);
                    iterator.remove();
                    continue;
                }
                BlockHitResult hit = level.clip(new ClipContext(from, to,
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                if (hit.getType() != HitResult.Type.MISS) {
                    Vec3 destination = safePhantomLanding(player, hit, leap.direction);
                    if (destination == null) refundMissedPhantomLeap(player, leap.paidEffort);
                    else finishPhantomLeap(player, destination, leap.tier, leap.origin);
                    iterator.remove();
                    continue;
                }
                leap.travelled = nextDistance;
                level.sendParticles(ParticleTypes.PORTAL, to.x, to.y, to.z,
                        3, 0.05D, 0.05D, 0.05D, 0.01D);
                if (nextDistance >= leap.range) {
                    refundMissedPhantomLeap(player, leap.paidEffort);
                    iterator.remove();
                }
            }
        }
    }

    private static void refundMissedPhantomLeap(ServerPlayer player, int paidEffort) {
        int refund = paidEffort / 2;
        if (refund > 0) EffortManager.restore(player, refund);
        player.displayClientMessage(Component.translatable(
                "message.espiral_arsenal.phantom_leap_missed", refund), true);
    }

    private static void tickShockwaves(MinecraftServer server) {
        Iterator<PendingShockwave> iterator = PENDING_SHOCKWAVES.iterator();
        while (iterator.hasNext()) {
            PendingShockwave wave = iterator.next();
            try (var catalyst = RitualCatalysts.use(wave.catalyzed)) {
                ServerLevel level = server.getLevel(wave.dimension);
                if (level == null) {
                    iterator.remove();
                    continue;
                }
                if (level.getGameTime() < wave.nextTick) continue;
                ServerPlayer owner = server.getPlayerList().getPlayer(wave.ownerId);
                if (owner == null || owner.level() != level) {
                    iterator.remove();
                    continue;
                }
                float minimum = wave.tier >= 2 ? 16.0F : wave.tier == 1 ? 13.0F : 14.0F;
                float maximum = wave.tier >= 2 ? 32.0F : wave.tier == 1 ? 28.0F : 25.0F;
                List<Vec3> positions = new ArrayList<>();
                for (LivingEntity target : livingInSphere(owner, wave.center, 4.0D, false)) {
                    if (damage(owner, target, RitualDefinition.SHOCKWAVE,
                            minimum + owner.getRandom().nextFloat() * (maximum - minimum))) {
                        positions.add(hitPosition(target));
                    }
                }
                ModNetworking.sendRitualVisual(level, RitualDefinition.SHOCKWAVE,
                        wave.center.add(0.0D, 1.0D, 0.0D), wave.center, positions);
                wave.pulsesRemaining--;
                if (wave.pulsesRemaining <= 0) iterator.remove();
                else wave.nextTick = level.getGameTime() + 12L;
            }
        }
    }

    private static void tickPurgatory(MinecraftServer server) {
        Iterator<PurgatoryZone> iterator = PURGATORY_ZONES.iterator();
        while (iterator.hasNext()) {
            PurgatoryZone zone = iterator.next();
            try (var catalyst = RitualCatalysts.use(zone.catalyzed)) {
                ServerLevel level = server.getLevel(zone.dimension);
                ServerPlayer owner = server.getPlayerList().getPlayer(zone.ownerId);
                if (level == null || owner == null || !owner.isAlive() || owner.serverLevel() != level
                        || level.getGameTime() > zone.untilTick) {
                    iterator.remove();
                    continue;
                }
                long now = level.getGameTime();
                boolean refreshEffects = now % 8L == 0L;
                boolean pulseDamage = now >= zone.nextPulseTick;
                if (!refreshEffects && !pulseDamage) continue;
                List<LivingEntity> targets = livingInBox(level, owner, zone.center,
                        zone.tier >= 2 ? 3.5D : 2.5D, 1.5D);
                if (refreshEffects) {
                    for (LivingEntity target : targets) {
                        LivingEntity affected = ArmorCurseSystem.ritualEffectTarget(owner, target);
                        if (affected == null) continue;
                        if (zone.tier == 1) {
                            affected.addEffect(ritualEffect(MobEffects.MOVEMENT_SLOWDOWN, 24, 1));
                        } else if (zone.tier >= 2) {
                            affected.addEffect(ritualEffect(ModEffects.PARALYZED, 24, 0));
                        }
                        affected.addEffect(ritualEffect(ModEffects.PURGATORY_BOUND, 24, 0,
                                true, false, false));
                        affected.addEffect(ritualEffect(ModEffects.DEBILITATED, 24, 0,
                                true, true, true));
                    }
                }
                if (!pulseDamage) continue;
                zone.nextPulseTick = now + 20L;
                List<Vec3> positions = new ArrayList<>();
                for (LivingEntity target : targets) {
                    boolean moving = target.getDeltaMovement().horizontalDistanceSqr() > 0.0025D;
                    // Debilitado doubles these base values to the damage shown in the ritual text.
                    float amount = zone.tier >= 2 ? moving ? 14.0F : 6.0F
                            : zone.tier == 1 ? moving ? 10.0F : 5.0F
                            : moving ? 9.0F : 4.0F;
                    damage(owner, target, RitualDefinition.PURGATORY, amount);
                    positions.add(hitPosition(target));
                }
                ModNetworking.sendRitualVisual(level, RitualDefinition.PURGATORY,
                        zone.center.add(0.0D, 2.0D, 0.0D), zone.center, positions);
            }
        }
    }

    private static void tickTentacles(MinecraftServer server) {
        Iterator<TentacleVictim> iterator = TENTACLE_VICTIMS.iterator();
        while (iterator.hasNext()) {
            TentacleVictim effect = iterator.next();
            try (var catalyst = RitualCatalysts.use(effect.catalyzed)) {
                ServerLevel level = server.getLevel(effect.dimension);
                ServerPlayer owner = server.getPlayerList().getPlayer(effect.ownerId);
                Entity entity = level == null ? null : level.getEntity(effect.targetId);
                if (level == null || owner == null || !owner.isAlive() || owner.serverLevel() != level
                        || !(entity instanceof LivingEntity target)
                        || !target.isAlive() || level.getGameTime() > effect.untilTick) {
                    iterator.remove();
                    continue;
                }
                long now = level.getGameTime();
                if (now < effect.nextDamageTick) continue;
                effect.nextDamageTick += 20L;
                damage(owner, target, RitualDefinition.MUD_TENTACLES, effect.pulseDamage);
                Vec3 center = hitPosition(target);
                ModNetworking.sendRitualVisual(level, RitualDefinition.MUD_TENTACLES,
                        center.add(0.0D, 1.0D, 0.0D), center, List.of(center));
            }
        }
    }

    private static void releaseTentacle(ServerLevel level, TentacleVictim effect) {
        if (level.getEntity(effect.visualId) instanceof MudTentacleEntity visual) visual.beginRelease();
    }

    private static void tickWhisperZones(MinecraftServer server) {
        Iterator<WhisperZone> iterator = WHISPER_ZONES.iterator();
        while (iterator.hasNext()) {
            WhisperZone zone = iterator.next();
            try (var catalyst = RitualCatalysts.use(zone.catalyzed)) {
                ServerLevel level = server.getLevel(zone.dimension);
                ServerPlayer owner = server.getPlayerList().getPlayer(zone.ownerId);
                if (level == null || owner == null || !owner.isAlive() || owner.serverLevel() != level
                        || level.getGameTime() > zone.untilTick) {
                    iterator.remove();
                    continue;
                }
                long now = level.getGameTime();
                if (now < zone.nextPulseTick) continue;
                zone.nextPulseTick = now + 20L;
                ModNetworking.sendRitualVisual(level, RitualDefinition.WHISPER_ZONE,
                        zone.center.add(0.0D, 2.0D, 0.0D), zone.center, List.of());
            }
        }
    }

    private static void tickPestilenceZones(MinecraftServer server) {
        Iterator<PestilenceMark> iterator = PESTILENCE_ZONES.iterator();
        while (iterator.hasNext()) {
            PestilenceMark mark = iterator.next();
            try (var catalyst = RitualCatalysts.use(mark.catalyzed)) {
                ServerLevel level = server.getLevel(mark.dimension);
                if (level == null || level.getGameTime() >= mark.untilTick) {
                    iterator.remove();
                    continue;
                }
                BlockPos center = mark.center;
                int radius = mark.tier >= 2 ? 2 : 1;
                if (level.getGameTime() % 8L == 0L) {
                    for (int x = -radius; x <= radius; x++) {
                        for (int z = -radius; z <= radius; z++) {
                            level.sendParticles(PESTILENCE_RED,
                                    center.getX() + x + 0.5D, center.getY() + 0.3D,
                                    center.getZ() + z + 0.5D, 2,
                                    0.17D, 0.07D, 0.17D, 0.0D);
                        }
                    }
                    for (int edge = 0; edge < 4; edge++) {
                        for (int step = 0; step <= 3; step++) {
                            double offset = -1.0D + step;
                            double x = center.getX() + (edge < 2 ? offset : edge == 2 ? -1.0D : 2.0D);
                            double z = center.getZ() + (edge >= 2 ? offset : edge == 0 ? -1.0D : 2.0D);
                            level.sendParticles(PESTILENCE_EDGE,
                                    x, center.getY() + 0.15D, z, 1,
                                    0.0D, 0.025D, 0.0D, 0.0D);
                        }
                    }
                }
                AABB area = new AABB(center.getX() - radius, center.getY(), center.getZ() - radius,
                        center.getX() + radius + 1.0D, center.getY() + 2.0D, center.getZ() + radius + 1.0D);
                List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, area,
                        entity -> entity.isAlive() && !entity.getUUID().equals(mark.ownerId));
                if (targets.isEmpty() || level.getGameTime() < mark.nextPulseTick) continue;
                mark.nextPulseTick = level.getGameTime() + (mark.tier == 0 ? 20L : 10L);
                ServerPlayer owner = server.getPlayerList().getPlayer(mark.ownerId);
                for (LivingEntity target : mark.tier == 0 ? List.of(targets.get(0)) : targets) {
                    if (owner != null) {
                        float strengthenedDamage = RitualCatalysts.damageBonus()
                                + WeaponData.fingerBonus(owner, RitualDefinition.VOMIT_PLAGUE) + (mark.tier >= 2 ? 5.0F
                                : mark.tier == 1 ? 4.0F : 28.0F)
                                + (otherSideStrengthTier(owner) >= 1 ? 4.0F
                                        : isOtherSideStrengthActive(owner) ? 2.0F : 0.0F)
                                + NexSystem.attackBonus(owner, true)
                                + ParanormalPowers.attackBonus(owner, true, false);
                        DamageSystem.withoutAdjustments(() -> target.hurt(ModDeathMessages.ritual(owner),
                                strengthenedDamage));
                        if (mark.tier > 0) {
                            LivingEntity affected = ArmorCurseSystem.ritualEffectTarget(owner, target);
                            if (affected != null) affected.addEffect(ritualEffect(
                                    ModEffects.PURGATORY_BOUND, 16, 0, true, false, false));
                        }
                    } else {
                        float amount = RitualCatalysts.damageBonus() + (mark.tier >= 2 ? 5.0F : mark.tier == 1 ? 4.0F : 28.0F);
                        DamageSystem.withoutAdjustments(() -> target.hurt(level.damageSources().magic(), amount));
                    }
                    level.sendParticles(PESTILENCE_RED, target.getX(), target.getY() + 0.7D,
                            target.getZ(), 18, 0.25D, 0.25D, 0.25D, 0.0D);
                }
                level.playSound(null, center, SoundEvents.PLAYER_ATTACK_CRIT,
                        SoundSource.PLAYERS, 1.0F, 0.7F);
                if (mark.tier == 0) iterator.remove();
            }
        }
    }

    private static void tickCinerariaZones(MinecraftServer server) {
        Iterator<WhisperZone> iterator = CINERARIA_ZONES.iterator();
        while (iterator.hasNext()) {
            WhisperZone zone = iterator.next();
            try (var catalyst = RitualCatalysts.use(zone.catalyzed)) {
                ServerLevel level = server.getLevel(zone.dimension);
                ServerPlayer owner = server.getPlayerList().getPlayer(zone.ownerId);
                if (level == null || owner == null || !owner.isAlive() || owner.serverLevel() != level
                        || level.getGameTime() > zone.untilTick) {
                    iterator.remove();
                    continue;
                }
                long now = level.getGameTime();
                if (now < zone.nextPulseTick) continue;
                zone.nextPulseTick = now + 20L;
                List<Vec3> targets = new ArrayList<>();
                for (LivingEntity target : livingInBox(level, null, zone.center, 7.0D, 4.0D)) {
                    LivingEntity affected = ArmorCurseSystem.ritualEffectTarget(owner, target);
                    if (affected != null) affected.addEffect(ritualEffect(
                            ModEffects.CINERARIA, 30, 0, false, true, true));
                    targets.add(hitPosition(target));
                }
                ModNetworking.sendRitualVisual(level, RitualDefinition.CINERARIA,
                        zone.center.add(0.0D, 2.0D, 0.0D), zone.center, targets);
            }
        }
    }

    public static int whisperZoneTier(ServerPlayer player) {
        if (!player.isShiftKeyDown()) return -1;
        long now = player.level().getGameTime();
        int highest = -1;
        for (WhisperZone zone : WHISPER_ZONES) {
            if (zone.untilTick < now || !zone.dimension.equals(player.level().dimension())
                    || !zone.ownerId.equals(player.getUUID())) continue;
            if (Math.abs(player.getX() - zone.center.x) <= 2.5D
                    && Math.abs(player.getZ() - zone.center.z) <= 2.5D
                    && Math.abs(player.getY() - zone.center.y) <= 2.0D) {
                highest = Math.max(highest, zone.tier);
            }
        }
        return highest;
    }

    public static boolean isWhisperZoneCriticalBoosted(ServerPlayer player) {
        return whisperZoneTier(player) >= 0;
    }

    public static boolean isInsideWhisperZone(ServerPlayer player) {
        long now = player.level().getGameTime();
        for (WhisperZone zone : WHISPER_ZONES) {
            if (zone.untilTick < now || !zone.dimension.equals(player.level().dimension())
                    || !zone.ownerId.equals(player.getUUID())) continue;
            if (Math.abs(player.getX() - zone.center.x) <= 2.5D
                    && Math.abs(player.getZ() - zone.center.z) <= 2.5D
                    && Math.abs(player.getY() - zone.center.y) <= 2.0D) return true;
        }
        return false;
    }

    private static void tickHatred(ServerPlayer player) {
        long now = player.level().getGameTime();
        AttachmentTarget playerData = data(player);
        boolean bestialHeld = player.getMainHandItem().is(ModItems.BESTIAL_DESCONTROLADA);
        boolean bestialWasActive = playerData.getAttachedOrCreate(ModAttachments.BESTIAL_HATE_ACTIVE);
        int grace = hateGraceTicks(player);
        if (bestialHeld && !bestialWasActive) {
            playerData.setAttached(ModAttachments.HATE_LAST_ATTACK_TICK, now);
            playerData.setAttached(ModAttachments.HATE_NEXT_DRAIN_TICK, now + grace);
        }
        if (bestialHeld != bestialWasActive) {
            playerData.setAttached(ModAttachments.BESTIAL_HATE_ACTIVE, bestialHeld);
        }
        boolean hatredActive = isHatredActive(player);
        ModNetworking.syncHatredState(player, hatredActive);
        if (!hatredActive) return;

        long lastAttack = playerData.getAttachedOrCreate(ModAttachments.HATE_LAST_ATTACK_TICK);
        long nextDrain = playerData.getAttachedOrCreate(ModAttachments.HATE_NEXT_DRAIN_TICK);
        if (now - lastAttack < grace) {
            if (nextDrain < lastAttack + grace) {
                playerData.setAttached(ModAttachments.HATE_NEXT_DRAIN_TICK,
                        lastAttack + grace);
            }
            return;
        }
        if (now < nextDrain) return;
        playerData.setAttached(ModAttachments.HATE_NEXT_DRAIN_TICK, now + 20L);
        EffortManager.set(player, Math.max(0, EffortManager.getCurrent(player) - 1),
                EffortManager.getMax(player));
        player.hurt(ModDeathMessages.selfInflicted(player,
                ModDeathMessages.Cause.UNCONTROLLABLE_HATE), 1.0F);
    }

    public static boolean isHatredActive(ServerPlayer player) {
        return player.getMainHandItem().is(ModItems.BESTIAL_DESCONTROLADA)
                || player.level().getGameTime()
                < data(player).getAttachedOrCreate(ModAttachments.HATE_UNTIL_TICK);
    }

    public static int hatredTier(ServerPlayer player) {
        if (player.level().getGameTime()
                >= data(player).getAttachedOrCreate(ModAttachments.HATE_UNTIL_TICK)) return -1;
        return data(player).getAttachedOrCreate(ModAttachments.HATE_RITUAL_TIER);
    }

    private static int hateGraceTicks(ServerPlayer player) {
        return hatredTier(player) >= 2 ? 60 : HATE_GRACE_TICKS;
    }

    public static boolean isMortalSpeedActive(ServerPlayer player) {
        return player.level().getGameTime()
                < data(player).getAttachedOrCreate(ModAttachments.MORTAL_SPEED_UNTIL);
    }

    public static int mortalSpeedTier(ServerPlayer player) {
        return isMortalSpeedActive(player)
                ? data(player).getAttachedOrCreate(ModAttachments.MORTAL_SPEED_TIER) : -1;
    }

    public static boolean hasNoiseScreenHealth(ServerPlayer player) {
        return player.level().getGameTime()
                < data(player).getAttachedOrCreate(ModAttachments.NOISE_SCREEN_HEALTH_UNTIL);
    }

    public static void recordAttack(ServerPlayer player) {
        if (!isHatredActive(player)) return;
        long now = player.level().getGameTime();
        data(player).setAttached(ModAttachments.HATE_LAST_ATTACK_TICK, now);
        data(player).setAttached(ModAttachments.HATE_NEXT_DRAIN_TICK, now + hateGraceTicks(player));
    }

    private static boolean damage(ServerPlayer player, LivingEntity target,
                                  RitualDefinition ritual, float amount) {
        boolean hit = DamageSystem.withRitual(ritual.element(),
                () -> target.hurt(ModDeathMessages.ritual(player), amount + WeaponData.fingerBonus(player, ritual)));
        if (hit && !target.isAlive() && target instanceof Enemy) {
            ProgressionManager.recordRitualHostileKill(player);
        }
        return hit;
    }

    private static LivingEntity aimedLiving(ServerPlayer player, double range) {
        if (RitualCastPreparation.hasCapturedTarget()) return RitualCastPreparation.target(player);
        Entity entity = CombatHelper.aim(player, range).entity();
        return entity instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    private static Vec3 aimedImpact(ServerPlayer player, double range, boolean canMiss) {
        Vec3 impact = CombatHelper.aim(player, range).location();
        if (!canMiss || isWhisperGuided(player)
                || player.getRandom().nextFloat() >= MISS_CHANCE) return impact;
        Vec3 direction = player.getViewVector(1.0F).normalize();
        Vec3 side = direction.cross(new Vec3(0.0D, 1.0D, 0.0D));
        if (side.lengthSqr() < 0.01D) side = new Vec3(1.0D, 0.0D, 0.0D);
        side = side.normalize();
        Vec3 vertical = side.cross(direction).normalize();
        double sideOffset = 2.8D + player.getRandom().nextDouble() * 1.4D;
        if (player.getRandom().nextBoolean()) sideOffset *= -1.0D;
        player.displayClientMessage(Component.translatable(
                "message.espiral_arsenal.ritual_missed"), true);
        return impact.add(side.scale(sideOffset))
                .add(vertical.scale((player.getRandom().nextDouble() - 0.5D) * 1.5D));
    }

    private static Vec3 groundedImpact(ServerLevel level, Vec3 impact) {
        BlockPos origin = BlockPos.containing(impact);
        for (int offset = 2; offset >= -7; offset--) {
            BlockPos blockPos = origin.offset(0, offset, 0);
            var shape = level.getBlockState(blockPos).getCollisionShape(level, blockPos);
            if (shape.isEmpty()) continue;
            double surfaceY = blockPos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
            if (surfaceY <= impact.y + 2.25D) {
                return new Vec3(impact.x, surfaceY + 0.03D, impact.z);
            }
        }
        return impact;
    }

    private static boolean isWhisperGuided(ServerPlayer player) {
        return player.level().getGameTime()
                < data(player).getAttachedOrCreate(ModAttachments.WHISPER_GUIDANCE_UNTIL);
    }

    public static boolean isOtherSideStrengthActive(LivingEntity attacker) {
        return attacker instanceof ServerPlayer player && isWhisperGuided(player);
    }

    public static int otherSideStrengthTier(ServerPlayer player) {
        return isWhisperGuided(player)
                ? data(player).getAttachedOrCreate(ModAttachments.OTHER_SIDE_STRENGTH_TIER) : -1;
    }

    private static List<LivingEntity> livingInSphere(ServerPlayer player, Vec3 center,
                                                      double radius, boolean enemiesOnly) {
        AABB area = new AABB(center, center).inflate(radius);
        return player.level().getEntitiesOfClass(LivingEntity.class, area,
                target -> target != player && target.isAlive()
                        && (!enemiesOnly || target instanceof Enemy)
                        && target.getBoundingBox().getCenter().distanceToSqr(center) <= radius * radius);
    }

    private static List<LivingEntity> livingInBox(Level level, Entity excluded, Vec3 center,
                                                   double horizontalRadius, double verticalRadius) {
        AABB area = new AABB(center.x - horizontalRadius, center.y - verticalRadius,
                center.z - horizontalRadius, center.x + horizontalRadius,
                center.y + verticalRadius, center.z + horizontalRadius);
        return level.getEntitiesOfClass(LivingEntity.class, area,
                target -> target != excluded && target.isAlive());
    }

    private static boolean isBloodCreature(LivingEntity target) {
        if (target instanceof ElementalCreature creature && creature.element() == ElementType.BLOOD) return true;
        for (String tag : BLOOD_CREATURE_TAGS) if (target.getTags().contains(tag)) return true;
        return false;
    }

    private static Vec3 safeTeleportDestination(ServerPlayer player, double range) {
        ServerLevel level = player.serverLevel();
        Vec3 direction = player.getViewVector(1.0F).normalize();
        Vec3 eye = player.getEyePosition();
        Vec3 intendedEye = eye.add(direction.scale(range));
        BlockHitResult blockHit = level.clip(new ClipContext(eye, intendedEye,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));

        if (blockHit.getType() != HitResult.Type.MISS) {
            Vec3 normal = new Vec3(blockHit.getDirection().getStepX(),
                    blockHit.getDirection().getStepY(), blockHit.getDirection().getStepZ());
            double clearance = player.getBbWidth() * 0.5D + 0.08D;
            Vec3 face = blockHit.getLocation().add(normal.scale(clearance));
            double feetY = switch (blockHit.getDirection()) {
                case UP -> blockHit.getLocation().y + 0.01D;
                case DOWN -> blockHit.getLocation().y - player.getBbHeight() - 0.01D;
                default -> blockHit.getLocation().y - player.getEyeHeight();
            };
            Vec3 surface = new Vec3(face.x, feetY, face.z);
            for (double verticalOffset : new double[]{0.0D, 0.25D, -0.25D, 0.5D, -0.5D}) {
                Vec3 candidate = surface.add(0.0D, verticalOffset, 0.0D);
                if (hasBlockClearance(level, player, candidate)) return candidate;
            }
        }

        double maximum = blockHit.getType() == HitResult.Type.MISS
                ? range : Math.max(0.0D, eye.distanceTo(blockHit.getLocation()) - 0.75D);
        Vec3 start = player.position();
        for (double distance = maximum; distance >= 0.5D; distance -= 0.25D) {
            Vec3 candidate = start.add(direction.scale(distance));
            if (hasBlockClearance(level, player, candidate)) return candidate;
        }
        return null;
    }

    private static Vec3 safePhantomLanding(ServerPlayer player, BlockHitResult hit,
                                           Vec3 direction) {
        ServerLevel level = player.serverLevel();
        Vec3 normal = new Vec3(hit.getDirection().getStepX(),
                hit.getDirection().getStepY(), hit.getDirection().getStepZ());
        double clearance = player.getBbWidth() * 0.5D + 0.08D;
        Vec3 face = hit.getLocation().add(normal.scale(clearance));
        double feetY = switch (hit.getDirection()) {
            case UP -> hit.getLocation().y + 0.01D;
            case DOWN -> hit.getLocation().y - player.getBbHeight() - 0.01D;
            default -> hit.getLocation().y - player.getEyeHeight();
        };
        Vec3 surface = new Vec3(face.x, feetY, face.z);
        for (double offset : new double[]{0.0D, 0.25D, -0.25D, 0.5D, -0.5D}) {
            Vec3 candidate = surface.add(0.0D, offset, 0.0D);
            if (hasBlockClearance(level, player, candidate)) return candidate;
        }
        Vec3 nearFace = hit.getLocation().subtract(direction.scale(clearance + 0.5D))
                .subtract(0.0D, player.getEyeHeight(), 0.0D);
        return hasBlockClearance(level, player, nearFace) ? nearFace : null;
    }

    private static boolean hasBlockClearance(ServerLevel level, ServerPlayer player, Vec3 candidate) {
        AABB moved = player.getBoundingBox().move(candidate.subtract(player.position())).deflate(1.0E-4D);
        if (!level.getWorldBorder().isWithinBounds(moved)) return false;
        for (var collision : level.getBlockCollisions(player, moved)) {
            if (!collision.isEmpty()) return false;
        }
        return true;
    }

    private static void teleport(ServerPlayer player, Vec3 destination) {
        player.teleportTo(destination.x, destination.y, destination.z);
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
    }

    private static Vec3 hitPosition(LivingEntity target) {
        return target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
    }

    private static void visualAndSound(ServerPlayer player, RitualDefinition ritual,
                                       Vec3 source, Vec3 center, List<Vec3> targets) {
        ModNetworking.sendRitualVisual(player.serverLevel(), ritual, source, center, targets);
        playRitualSound(player, ritual, center);
    }

    private static void playRitualSound(ServerPlayer player, RitualDefinition ritual, Vec3 center) {
        ServerLevel level = player.serverLevel();
        float jitter = (player.getRandom().nextFloat() - 0.5F) * 0.08F;
        switch (ritual.element()) {
            case BLOOD -> {
                sound(level, center, SoundEvents.WARDEN_HEARTBEAT, 0.62F, 0.76F + jitter);
                sound(level, center, SoundEvents.SLIME_SQUISH_SMALL, 0.72F, 0.56F + jitter);
                sound(level, center, SoundEvents.PLAYER_ATTACK_CRIT, 0.48F, 0.70F + jitter);
            }
            case DEATH -> {
                sound(level, center, SoundEvents.MUD_BREAK, 0.64F, 0.52F + jitter);
                sound(level, center, SoundEvents.SOUL_ESCAPE, 0.58F, 0.48F + jitter);
                sound(level, center, SoundEvents.WITHER_AMBIENT, 0.20F, 0.64F + jitter);
            }
            case ENERGY -> {
                sound(level, center, SoundEvents.WARDEN_SONIC_BOOM, 0.58F, 1.36F + jitter);
                sound(level, center, SoundEvents.BEACON_POWER_SELECT, 0.52F, 0.82F + jitter);
                sound(level, center, SoundEvents.FIRECHARGE_USE, 0.38F, 1.28F + jitter);
            }
            case KNOWLEDGE -> {
                sound(level, center, SoundEvents.EVOKER_PREPARE_SUMMON, 0.36F, 1.22F + jitter);
                sound(level, center, SoundEvents.AMETHYST_BLOCK_CHIME, 0.68F, 0.84F + jitter);
                sound(level, center, SoundEvents.ENCHANTMENT_TABLE_USE, 0.46F, 1.08F + jitter);
            }
            case FEAR -> {
                sound(level, center, SoundEvents.WARDEN_HEARTBEAT, 0.70F, 0.52F + jitter);
                sound(level, center, SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.24F, 0.62F + jitter);
                sound(level, center, SoundEvents.SOUL_ESCAPE, 0.42F, 0.38F + jitter);
            }
        }
    }

    private static void sound(ServerLevel level, Vec3 center, net.minecraft.sounds.SoundEvent event,
                              float volume, float pitch) {
        level.playSound(null, center.x, center.y, center.z, event,
                SoundSource.PLAYERS, volume, pitch);
    }

    private static Vec3 ritualOrigin(ServerPlayer player) {
        return player.getEyePosition().add(player.getViewVector(1.0F).scale(1.45D));
    }

    private record CastBudget(int paidEffort, int power) {}
    private static final class PendingPhantomLeap {
        private final boolean catalyzed = RitualCatalysts.enhanced();
        private final ResourceKey<Level> dimension;
        private final UUID ownerId;
        private final Vec3 origin;
        private final Vec3 direction;
        private final double range;
        private final int tier;
        private final int paidEffort;
        private double travelled;

        private PendingPhantomLeap(ResourceKey<Level> dimension, UUID ownerId,
                                   Vec3 origin, Vec3 direction, double range,
                                   int tier, int paidEffort) {
            this.dimension = dimension;
            this.ownerId = ownerId;
            this.origin = origin;
            this.direction = direction;
            this.range = range;
            this.tier = tier;
            this.paidEffort = paidEffort;
        }
    }
    private static final class PendingShockwave {
        private final boolean catalyzed = RitualCatalysts.enhanced();
        private final ResourceKey<Level> dimension;
        private final UUID ownerId;
        private final Vec3 center;
        private final int tier;
        private long nextTick;
        private int pulsesRemaining;

        private PendingShockwave(ResourceKey<Level> dimension, UUID ownerId,
                                 Vec3 center, long firstTick, int tier) {
            this.dimension = dimension;
            this.ownerId = ownerId;
            this.center = center;
            this.nextTick = firstTick;
            this.tier = tier;
            this.pulsesRemaining = tier + 1;
        }
    }

    private static final class PurgatoryZone {
        private final boolean catalyzed = RitualCatalysts.enhanced();
        private final ResourceKey<Level> dimension;
        private final UUID ownerId;
        private final Vec3 center;
        private final long untilTick;
        private final int tier;
        private long nextPulseTick;

        private PurgatoryZone(ResourceKey<Level> dimension, UUID ownerId, Vec3 center,
                              long untilTick, long nextPulseTick, int tier) {
            this.dimension = dimension;
            this.ownerId = ownerId;
            this.center = center;
            this.untilTick = untilTick;
            this.nextPulseTick = nextPulseTick;
            this.tier = tier;
        }
    }

    private static final class TentacleVictim {
        private final boolean catalyzed = RitualCatalysts.enhanced();
        private final ResourceKey<Level> dimension;
        private final UUID ownerId;
        private final UUID targetId;
        private final int visualId;
        private final long untilTick;
        private final float pulseDamage;
        private long nextDamageTick;

        private TentacleVictim(ResourceKey<Level> dimension, UUID ownerId, UUID targetId,
                               int visualId, long untilTick, long nextDamageTick, float pulseDamage) {
            this.dimension = dimension;
            this.ownerId = ownerId;
            this.targetId = targetId;
            this.visualId = visualId;
            this.untilTick = untilTick;
            this.nextDamageTick = nextDamageTick;
            this.pulseDamage = pulseDamage;
        }
    }

    private static final class WhisperZone {
        private final boolean catalyzed = RitualCatalysts.enhanced();
        private final ResourceKey<Level> dimension;
        private final UUID ownerId;
        private final Vec3 center;
        private final long untilTick;
        private final int tier;
        private long nextPulseTick;

        private WhisperZone(ResourceKey<Level> dimension, UUID ownerId, Vec3 center,
                            long untilTick, long nextPulseTick) {
            this(dimension, ownerId, center, untilTick, nextPulseTick, 0);
        }

        private WhisperZone(ResourceKey<Level> dimension, UUID ownerId, Vec3 center,
                            long untilTick, long nextPulseTick, int tier) {
            this.dimension = dimension;
            this.ownerId = ownerId;
            this.center = center;
            this.untilTick = untilTick;
            this.nextPulseTick = nextPulseTick;
            this.tier = tier;
        }
    }

    private static final class PestilenceMark {
        private final boolean catalyzed = RitualCatalysts.enhanced();
        private final ResourceKey<Level> dimension;
        private final UUID ownerId;
        private final BlockPos center;
        private final long untilTick;
        private final int tier;
        private long nextPulseTick;

        private PestilenceMark(ResourceKey<Level> dimension, UUID ownerId,
                               BlockPos center, long untilTick, int tier, long nextPulseTick) {
            this.dimension = dimension;
            this.ownerId = ownerId;
            this.center = center;
            this.untilTick = untilTick;
            this.tier = tier;
            this.nextPulseTick = nextPulseTick;
        }
    }

}
