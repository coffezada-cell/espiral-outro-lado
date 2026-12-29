package dev.espiral.arsenal.system;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.registry.ModEffects;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-owned passive powers. No client tick, loaded-chunk scan, or permanent entity cache. */
public final class ParanormalPowers {
    private static final UUID HEALTH_ID = UUID.fromString("1d264319-b1c5-4840-8f7d-a4a9a511ed01");
    private static final UUID ARMOR_ID = UUID.fromString("1d264319-b1c5-4840-8f7d-a4a9a511ed02");
    private static final long ESCAPE_REGEN_COOLDOWN_TICKS = 3L * 60L * 20L;
    private static final Map<UUID, MotionState> MOTION = new HashMap<>();
    private record MotionState(Vec3 position, int stillTicks, long armorUntil) {}

    private ParanormalPowers() {}

    public static void register() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> MOTION.remove(handler.player.getUUID()));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
                MOTION.remove(newPlayer.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> MOTION.clear());
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((target, source, amount) -> {
            if (!(target instanceof ServerPlayer player) || source.getEntity() == null) return true;
            if (has(player, ParanormalPower.PROTECTIVE_FIELD)
                    && player.getRandom().nextInt(10) == 0) {
                int amplifier = affinity(player, ParanormalPower.PROTECTIVE_FIELD) ? 2 : 1;
                int duration = amplifier == 2 ? 100 : 60;
                player.addEffect(new MobEffectInstance(ModEffects.NOISE_SCREEN, duration, amplifier));
            }
            if (has(player, ParanormalPower.SHOCKING)
                    && player.getRandom().nextFloat() < (affinity(player, ParanormalPower.SHOCKING) ? .14F : .05F)
                    && source.getEntity() instanceof LivingEntity attacker
                    && attacker.level() instanceof ServerLevel level) {
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                if (bolt != null) {
                    bolt.moveTo(attacker.position());
                    level.addFreshEntity(bolt);
                }
            }
            return true;
        });
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, damage) -> {
            if (!(entity instanceof ServerPlayer player)
                    || !has(player, ParanormalPower.ESCAPE_DEATH)
                    || !affinity(player, ParanormalPower.ESCAPE_DEATH)) return true;
            AttachmentTarget data = (AttachmentTarget) player;
            long now = player.server.overworld().getGameTime();
            if (data.getAttachedOrCreate(ModAttachments.ESCAPE_DEATH_COOLDOWN) > now) return true;
            data.setAttached(ModAttachments.ESCAPE_DEATH_COOLDOWN, now + 20L * 60L * 10L);
            player.setHealth(1.0F);
            player.removeAllEffects();
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 3));
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100));
            return false;
        });
    }

    public static boolean has(ServerPlayer player, ParanormalPower power) {
        return ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.PARANORMAL_POWERS)
                .contains(power.id());
    }

    public static boolean affinity(ServerPlayer player, ParanormalPower power) {
        return NexSystem.hasAffinity(player, power.element());
    }

    public static int effortPenalty(ServerPlayer player) {
        return 5 * ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.PARANORMAL_POWERS).size();
    }

    public static float attackBonus(ServerPlayer player, boolean ritual, boolean ranged) {
        float bonus = !ritual && !ranged && has(player, ParanormalPower.INSANE_ANATOMY) ? 2.0F : 0.0F;
        if (player.isCrouching() && has(player, ParanormalPower.HIDDEN_PERCEPTION)
                && affinity(player, ParanormalPower.HIDDEN_PERCEPTION)) bonus += 2.0F;
        return bonus;
    }

    public static float criticalChance(ServerPlayer player) {
        return (has(player, ParanormalPower.LUCKY_BLOW) ? .05F : 0.0F)
                + (player.isCrouching() && has(player, ParanormalPower.HIDDEN_PERCEPTION)
                    && affinity(player, ParanormalPower.HIDDEN_PERCEPTION) ? .05F : 0.0F);
    }

    public static float criticalMultiplier(ServerPlayer player) {
        return has(player, ParanormalPower.LUCKY_BLOW)
                && affinity(player, ParanormalPower.LUCKY_BLOW) ? 1.0F : 0.0F;
    }

    public static boolean skipRitualComponent(ServerPlayer player) {
        return has(player, ParanormalPower.FAITH_RITUAL)
                && (affinity(player, ParanormalPower.FAITH_RITUAL) || player.getRandom().nextFloat() < .30F);
    }

    public static float firearmCadenceMultiplier(ServerPlayer player) {
        if (!has(player, ParanormalPower.TEMPORAL_SURGE)) return 1.0F;
        return affinity(player, ParanormalPower.TEMPORAL_SURGE) ? .80F : .90F;
    }

    public static void tick(ServerPlayer player) {
        if (has(player, ParanormalPower.PRECOGNITION)) updatePrecognition(player);
        else MOTION.remove(player.getUUID());
        if (player.tickCount % 20 != 0) return;
        if (has(player, ParanormalPower.LIVING_BLOOD) && player.getHealth() < player.getMaxHealth() / 2)
            effect(player, MobEffects.REGENERATION, 40, affinity(player, ParanormalPower.LIVING_BLOOD) ? 3 : 1);
        if (has(player, ParanormalPower.BOILING_BLOOD) && player.getHealth() < player.getMaxHealth() / 2)
            effect(player, MobEffects.DAMAGE_BOOST, 40, affinity(player, ParanormalPower.BOILING_BLOOD) ? 1 : 0);
        if (has(player, ParanormalPower.INSANE_ANATOMY)) {
            player.removeEffect(MobEffects.POISON);
            if (affinity(player, ParanormalPower.INSANE_ANATOMY)) {
                player.removeEffect(ModEffects.BLEEDING);
                player.removeEffect(ModEffects.DEBILITATED);
                player.removeEffect(ModEffects.DESOLATED);
                player.removeEffect(MobEffects.WITHER);
            }
        }
        if (has(player, ParanormalPower.DEATH_WRAPPED)) player.removeEffect(MobEffects.WITHER);
        if (has(player, ParanormalPower.HIDDEN_PERCEPTION) && player.isCrouching()) {
            effect(player, MobEffects.NIGHT_VISION, 220, 0);
            for (LivingEntity target : player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                    new AABB(player.blockPosition()).inflate(20), target -> target != player))
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40));
        }
        if (has(player, ParanormalPower.ESCAPE_DEATH) && player.isAlive() && player.getHealth() <= 3.0F)
            tryEscapeRegeneration(player);
        if (has(player, ParanormalPower.TEMPORAL_SURGE)) {
            int amplifier = affinity(player, ParanormalPower.TEMPORAL_SURGE) ? 1 : 0;
            effect(player, MobEffects.MOVEMENT_SPEED, 40, amplifier);
            effect(player, MobEffects.DIG_SPEED, 40, amplifier);
        }
        if (has(player, ParanormalPower.FORTUNATE))
            effect(player, MobEffects.LUCK, 40, affinity(player, ParanormalPower.FORTUNATE) ? 9 : 4);
        if (player.tickCount % 200 == 0 && has(player, ParanormalPower.IMPROVED_POTENTIAL)
                && (affinity(player, ParanormalPower.IMPROVED_POTENTIAL)
                || EffortManager.getCurrent(player) < EffortManager.getMax(player) / 2))
            EffortManager.restore(player, 1);
    }

    /** The recovery is a single proc, not a constantly refreshed low-health effect. */
    private static void tryEscapeRegeneration(ServerPlayer player) {
        AttachmentTarget data = (AttachmentTarget) player;
        long now = player.server.overworld().getGameTime();
        if (data.getAttachedOrCreate(ModAttachments.ESCAPE_DEATH_REGEN_COOLDOWN) > now) return;
        MobEffectInstance current = player.getEffect(MobEffects.REGENERATION);
        if (current != null && current.getAmplifier() >= 3) return;
        data.setAttached(ModAttachments.ESCAPE_DEATH_REGEN_COOLDOWN, now + ESCAPE_REGEN_COOLDOWN_TICKS);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 3, true, false));
    }

    public static void updateAttributes(ServerPlayer player) {
        double iron = has(player, ParanormalPower.IRON_BLOOD) ? NexSystem.nex(player) / 10 : 0;
        if (iron > 0 && affinity(player, ParanormalPower.IRON_BLOOD)) iron *= 2;
        updateModifier(player.getAttribute(Attributes.MAX_HEALTH), HEALTH_ID, "Espiral Sangue de Ferro", iron);
        if (!has(player, ParanormalPower.PRECOGNITION))
            updateModifier(player.getAttribute(Attributes.ARMOR), ARMOR_ID, "Espiral Precognição", 0);
    }

    private static void updatePrecognition(ServerPlayer player) {
        long now = player.level().getGameTime();
        MotionState previous = MOTION.get(player.getUUID());
        Vec3 position = player.position();
        int still = previous != null && previous.position.distanceToSqr(position) < .0001D
                ? Math.min(100, previous.stillTicks + 1) : 0;
        int threshold = affinity(player, ParanormalPower.PRECOGNITION) ? 20 : 40;
        long until = still >= threshold ? now + 20 : previous == null ? -1 : previous.armorUntil;
        MOTION.put(player.getUUID(), new MotionState(position, still, until));
        double armor = until >= now ? (threshold == 20 ? 10 : 4) : 0;
        updateModifier(player.getAttribute(Attributes.ARMOR), ARMOR_ID, "Espiral Precognição", armor);
    }

    private static void updateModifier(AttributeInstance attribute, UUID id, String name, double value) {
        if (attribute == null) return;
        AttributeModifier current = attribute.getModifier(id);
        if (current != null && current.getAmount() == value) return;
        if (current != null) attribute.removeModifier(id);
        if (value != 0) attribute.addTransientModifier(new AttributeModifier(
                id, name, value, AttributeModifier.Operation.ADDITION));
    }

    private static void effect(ServerPlayer player, MobEffect effect, int ticks, int amplifier) {
        MobEffectInstance current = player.getEffect(effect);
        if (current == null || current.getAmplifier() < amplifier || current.getDuration() < 20)
            player.addEffect(new MobEffectInstance(effect, ticks, amplifier, true, false));
    }
}
