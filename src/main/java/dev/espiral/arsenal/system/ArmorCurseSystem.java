package dev.espiral.arsenal.system;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-side behavior shared by all armor curses. */
public final class ArmorCurseSystem {
    private static final Map<UUID, Integer> FALL_TICKS = new HashMap<>();
    private static final Map<UUID, Boolean> LAST_GROUNDED = new HashMap<>();
    private static final Map<UUID, Integer> LAST_EFFORT_BONUS = new HashMap<>();

    private ArmorCurseSystem() {}

    public static int count(Player player, CurseType curse) {
        if (!curse.armor()) return 0;
        int pieces = 0;
        for (ItemStack stack : player.getArmorSlots()) {
            if (WeaponData.has(stack, curse)) pieces++;
        }
        return pieces;
    }

    public static void tick(ServerPlayer player) {
        int effortPieces = count(player, CurseType.ADDITIONAL_EFFORT);
        int effortBonus = effortPieces == 0 ? 0 : 4 + (effortPieces - 1) * 3;
        effortBonus += EquipmentBonuses.extraEffort(player);
        if (player.hasEffect(dev.espiral.arsenal.registry.ModEffects.BROKEN)) effortBonus -= 100;
        Integer previousBonus = LAST_EFFORT_BONUS.put(player.getUUID(), effortBonus);
        if (previousBonus == null || previousBonus != effortBonus) {
            EffortManager.set(player, EffortManager.getCurrent(player), EffortManager.getMax(player));
        }

        int regenerative = count(player, CurseType.REGENERATIVE);
        if (regenerative > 0 && player.isShiftKeyDown()
                && player.tickCount % (40 >> (regenerative - 1)) == 0
                && player.getHealth() < Math.min(19.0F, player.getMaxHealth())) {
            if (EffortManager.getCurrent(player) >= EffortManager.effectiveCost(player, 1)
                    && EffortManager.consume(player, 1)) {
                player.heal(Math.min(1.0F, 19.0F - player.getHealth()));
            }
        }

        if (player.tickCount % 20 == 0) {
            int speed = count(player, CurseType.IMMORTAL_SPEED);
            if (speed > 0) player.addEffect(new MobEffectInstance(
                    MobEffects.MOVEMENT_SPEED, 45, speed - 1, true, false, false));
            int haste = count(player, CurseType.MORTAL_HASTE);
            if (haste > 0) player.addEffect(new MobEffectInstance(
                    MobEffects.DIG_SPEED, 45, haste == 4 ? 1 : 0, true, false, false));
            if (count(player, CurseType.VISIONARY) > 0)
                player.addEffect(new MobEffectInstance(
                        MobEffects.NIGHT_VISION, 240, 0, true, false, false));
        }

        int astronautical = count(player, CurseType.ASTRONAUTICAL);
        boolean grounded = player.onGround();
        boolean wasGrounded = LAST_GROUNDED.put(player.getUUID(), grounded) == Boolean.TRUE;
        if (astronautical >= 4 && wasGrounded && !grounded && player.getDeltaMovement().y > 0.0D) {
            player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 20, 9,
                    true, false, false));
        }
        if (astronautical > 0 && !grounded
                && (player.fallDistance > 0.0F || FALL_TICKS.containsKey(player.getUUID()))) {
            int fallTicks = FALL_TICKS.merge(player.getUUID(), 1, Integer::sum);
            int threshold = astronautical == 1 ? 40 : astronautical == 2 ? 20 : 10;
            if (fallTicks >= threshold && (player.tickCount % 10 == 0
                    || !player.hasEffect(MobEffects.SLOW_FALLING))) {
                player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0,
                        true, false, false));
            }
        } else FALL_TICKS.remove(player.getUUID());

        if (count(player, CurseType.HATRED) > 0 && player.tickCount % 10 == 0
                && !player.isCreative() && !player.isSpectator()) {
            for (Mob mob : player.level().getEntitiesOfClass(Mob.class,
                    player.getBoundingBox().inflate(12.0D),
                    mob -> mob.isAlive() && (mob instanceof Enemy || mob.getTarget() != null))) {
                if (mob.getTarget() != player && mob.canAttack(player)) mob.setTarget(player);
            }
        }
    }

    public static float adjustIncoming(ServerPlayer defender, DamageSource source, float amount,
                                       boolean ritual) {
        ElementType incoming = DamageSystem.currentElement();
        if (incoming == null && source.getEntity() instanceof dev.espiral.arsenal.entity.ElementalCreature creature)
            incoming = creature.element();
        if (incoming != null) amount *= elementalMultiplier(defender, incoming);
        if (count(defender, CurseType.PYROMANIAC) > 0) {
            if (source.is(DamageTypeTags.IS_FIRE)) return 0.0F;
            if (defender.isInWaterRainOrBubble()) amount *= 2.0F;
        }
        int reflecting = count(defender, CurseType.REFLECT_RITUAL);
        if (ritual && reflecting > 0 && source.getEntity() instanceof LivingEntity caster
                && caster != defender) {
            float roll = defender.getRandom().nextFloat();
            if (roll < reflecting * 0.01F) {
                float reflected = amount;
                DamageSystem.withoutAdjustments(() -> caster.hurt(source, reflected));
                return 0.0F;
            }
            if (roll < reflecting * 0.05F) return 0.0F;
        }
        return amount;
    }

    public static float elementalMultiplier(Player player, ElementType incoming) {
        int resistance = 0;
        int vulnerability = 0;
        for (CurseType curse : CurseType.values()) {
            if (!curse.unhaunted()) continue;
            int pieces = count(player, curse) > 0 ? 1 : 0;
            if (curse.element() == incoming) resistance += pieces;
            boolean oppressor = switch (curse.element()) {
                case BLOOD -> incoming == ElementType.DEATH;
                case DEATH -> incoming == ElementType.ENERGY;
                case ENERGY -> incoming == ElementType.KNOWLEDGE;
                case KNOWLEDGE -> incoming == ElementType.BLOOD;
                case FEAR -> false;
            };
            if (oppressor) vulnerability += pieces;
        }
        return Math.max(0.0F, 1.0F - 0.25F * resistance) * (1.0F + 0.20F * vulnerability);
    }

    /** Persist quarter-points so four one-point orbs yield exactly one extra XP per piece. */
    public static int experienceGain(ServerPlayer player, int amount) {
        int pieces = count(player, CurseType.INTELLECTUAL);
        if (amount <= 0 || pieces == 0) return amount;
        var data = (net.fabricmc.fabric.api.attachment.v1.AttachmentTarget) player;
        var remainder = dev.espiral.arsenal.data.ModAttachments.INTELLECTUAL_XP_REMAINDER;
        long quarters = (long) amount * pieces + Math.floorMod(data.getAttachedOrCreate(remainder), 4);
        data.setAttached(remainder, (int) (quarters % 4));
        return (int) Math.min(Integer.MAX_VALUE, amount + quarters / 4);
    }

    /** Applies the same deflection odds to rituals that only inflict a status effect. */
    public static LivingEntity ritualEffectTarget(ServerPlayer caster, LivingEntity target) {
        if (!(target instanceof ServerPlayer defender) || defender == caster) return target;
        int pieces = count(defender, CurseType.REFLECT_RITUAL);
        if (pieces == 0) return target;
        float roll = defender.getRandom().nextFloat();
        if (roll < pieces * 0.01F) return caster;
        return roll < pieces * 0.05F ? null : target;
    }

    public static boolean isVanillaCritical(Player attacker, DamageSource source) {
        return source.is(DamageTypes.PLAYER_ATTACK) && attacker.fallDistance > 0.0F
                && !attacker.onGround() && !attacker.onClimbable()
                && !attacker.isInWater() && !attacker.hasEffect(MobEffects.BLINDNESS)
                && !attacker.isPassenger() && !attacker.isSprinting();
    }

    public static boolean ignoresCritical(ServerPlayer defender) {
        int pieces = count(defender, CurseType.LETHARGIC);
        return pieces > 0 && defender.getRandom().nextFloat()
                < 0.25F + (pieces - 1) * 0.20F;
    }

    public static void afterHurt(ServerPlayer victim) {
        int pieces = count(victim, CurseType.TELEPORTER);
        if (pieces == 0 || victim.getRandom().nextFloat() >= 0.20F * pieces) return;
        ServerLevel level = victim.serverLevel();
        int radius = 2 + pieces;
        for (int attempt = 0; attempt < 16; attempt++) {
            int dx = victim.getRandom().nextInt(radius * 2 + 1) - radius;
            int dz = victim.getRandom().nextInt(radius * 2 + 1) - radius;
            if (dx * dx + dz * dz > radius * radius || dx * dx + dz * dz == 0) continue;
            int dy = victim.getRandom().nextInt(3) - 1;
            double x = victim.getX() + dx;
            double y = Math.floor(victim.getY()) + dy;
            double z = victim.getZ() + dz;
            BlockPos feet = BlockPos.containing(x, y, z);
            BlockPos below = feet.below();
            if (!level.hasChunk(feet.getX() >> 4, feet.getZ() >> 4)
                    || !level.getWorldBorder().isWithinBounds(feet)
                    || !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                    || !level.getFluidState(feet).isEmpty()) continue;
            AABB destination = victim.getBoundingBox().move(
                    x - victim.getX(), y - victim.getY(), z - victim.getZ());
            if (!level.noCollision(victim, destination)) continue;
            victim.teleportTo(x, y, z);
            return;
        }
    }

    public static void afterAttack(ServerPlayer attacker, LivingEntity victim, DamageSource source) {
        int pieces = count(attacker, CurseType.LIGHTNING_ROD);
        if (pieces == 0 || !source.is(DamageTypes.PLAYER_ATTACK)) return;
        ServerLevel level = attacker.serverLevel();
        boolean thunder = level.isThundering();
        if (attacker.getRandom().nextFloat() < pieces * (thunder ? 0.02F : 0.01F)) {
            strike(level, victim, attacker);
        }
        if (thunder && attacker.getRandom().nextFloat() < 0.01F) strike(level, attacker, attacker);
    }

    private static void strike(ServerLevel level, LivingEntity target, ServerPlayer cause) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(target.position());
        bolt.setCause(cause);
        level.addFreshEntity(bolt);
    }

    public static void clear(ServerPlayer player) {
        FALL_TICKS.remove(player.getUUID());
        LAST_GROUNDED.remove(player.getUUID());
        LAST_EFFORT_BONUS.remove(player.getUUID());
    }

    public static void clearAll() {
        FALL_TICKS.clear();
        LAST_GROUNDED.clear();
        LAST_EFFORT_BONUS.clear();
    }
}
