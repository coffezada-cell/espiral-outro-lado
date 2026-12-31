package dev.espiral.arsenal.system;

import dev.espiral.arsenal.item.WeaponAbility;
import dev.espiral.arsenal.item.Protection;
import dev.espiral.arsenal.entity.ElementalCreature;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.item.CasacoXItem;
import dev.espiral.arsenal.entity.DesovadaSpiderEntity;
import dev.espiral.arsenal.entity.ShadowCrawlerEntity;
import dev.espiral.arsenal.registry.ModEffects;
import net.minecraft.world.item.ItemStack;

import java.util.function.BooleanSupplier;

public final class DamageSystem {
    private static final ThreadLocal<DamageContext> CONTEXT = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> BYPASS = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Boolean> PROJECTILE_HIT = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<PendingHit> PENDING_HIT = new ThreadLocal<>();

    public static ElementType currentElement() {
        DamageContext context = CONTEXT.get();
        return context == null ? null : context.element();
    }

    private DamageSystem() {}

    public static double firearmKnockbackMultiplier(DamageSource source) {
        if (!ModDeathMessages.isFirearm(source)) return 1.0D;
        DamageContext context = CONTEXT.get();
        if (context == null || context.ritual()) return 1.0D;
        ItemStack weapon = context.weapon();
        if (weapon.is(ModItems.PISTOLA_DARA) || weapon.is(ModItems.UZI)
                || weapon.is(ModItems.ASSAULT_RIFLE) || weapon.is(ModItems.AK47)) return 0.10D;
        if (weapon.is(ModItems.SNIPER) || weapon.is(ModItems.SAWED_OFF_SHOTGUN)) return 1.30D;
        return 1.0D;
    }


    public static void onWeaponAttack(ServerPlayer player, ItemStack weapon) {
        if (!player.isShiftKeyDown() || !WeaponData.isWeapon(weapon)
                || !WeaponData.has(weapon, CurseType.SHADOWY)
                || EffortManager.getCurrent(player) <= 0) return;
        if (player.getRandom().nextFloat() < 0.50F) {
            EffortManager.set(player, EffortManager.getCurrent(player) - 1, EffortManager.getMax(player));
        }
    }

    public static boolean withRitual(ElementType element, BooleanSupplier action) {
        DamageContext previous = CONTEXT.get();
        CONTEXT.set(new DamageContext(element, true, ItemStack.EMPTY));
        try { return action.getAsBoolean(); }
        finally {
            if (previous == null) CONTEXT.remove(); else CONTEXT.set(previous);
        }
    }

    public static boolean isCurrentRitualAttack() {
        DamageContext context = CONTEXT.get();
        return context != null && context.ritual();
    }

    public static boolean withWeapon(ItemStack weapon, BooleanSupplier action) {
        DamageContext previous = CONTEXT.get();
        CONTEXT.set(new DamageContext(WeaponData.element(weapon), false, weapon.copy()));
        try { return action.getAsBoolean(); }
        finally {
            if (previous == null) CONTEXT.remove(); else CONTEXT.set(previous);
        }
    }

    public static boolean withProjectileWeapon(ItemStack weapon, BooleanSupplier action) {
        boolean previous = PROJECTILE_HIT.get();
        PROJECTILE_HIT.set(true);
        try { return withWeapon(weapon, action); }
        finally { PROJECTILE_HIT.set(previous); }
    }

    public static boolean isCurrentProjectileHit() { return PROJECTILE_HIT.get(); }

    public static boolean withoutAdjustments(BooleanSupplier action) {
        boolean previous = BYPASS.get();
        BYPASS.set(true);
        try { return action.getAsBoolean(); }
        finally { BYPASS.set(previous); }
    }

    public static boolean isCurrentEnergyAttack(DamageSource source) {
        DamageContext context = CONTEXT.get();
        if (context != null) {
            if (context.ritual()) return context.element() == ElementType.ENERGY;
            if (!context.weapon().isEmpty() && source.getEntity() instanceof LivingEntity attacker) {
                return WeaponData.effectiveElement(context.weapon(), attacker.level().getGameTime())
                        == ElementType.ENERGY;
            }
        }
        if (source.getEntity() instanceof ServerPlayer player) {
            return WeaponData.effectiveElement(player.getMainHandItem(), player.level().getGameTime())
                    == ElementType.ENERGY;
        }
        return false;
    }

    /** Element attached to the lethal attack, never inferred from an unrelated TNT or mob hit. */
    public static ElementType currentAttackElement(ServerPlayer player, DamageSource source) {
        if (source.getEntity() != player) return null;
        DamageContext context = CONTEXT.get();
        if (context != null) {
            if (context.ritual()) return context.element();
            if (!context.weapon().isEmpty())
                return WeaponData.effectiveElement(context.weapon(), player.level().getGameTime());
        }
        return source.getDirectEntity() == player
                ? WeaponData.effectiveElement(player.getMainHandItem(), player.level().getGameTime()) : null;
    }

    public static float adjust(LivingEntity victim, DamageSource source, float original) {
        PENDING_HIT.remove();
        if (original <= 0.0F) return original;

        Entity causing = source.getEntity();
        if (causing instanceof LivingEntity livingAttacker
                && livingAttacker.hasEffect(ModEffects.FRIGHTENED)) return 0.0F;
        if (victim.hasEffect(ModEffects.DEBILITATED)) original *= 2.0F;
        if (victim instanceof dev.espiral.arsenal.entity.CarnicalEntity
                && source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) original *= 5.0F;
        if (BYPASS.get()) return original;
        if (causing instanceof net.minecraft.world.entity.Mob mob) {
            original *= (float) StructureMobScaling.damageMultiplier(mob);
        }

        DamageContext currentContext = CONTEXT.get();
        if (currentContext != null && currentContext.ritual() && causing instanceof LivingEntity caster) {
            original += MembraneManager.ritualBonus(caster);
        }

        if (victim instanceof ServerPlayer defendingPlayer) {
            if (causing instanceof ElementalCreature creature && creature.element() == ElementType.BLOOD
                    && Protection.CAPACETE_ROMANO.worn(defendingPlayer)) original *= 0.5F;
            original = ArmorCurseSystem.adjustIncoming(defendingPlayer, source, original,
                    currentContext != null && currentContext.ritual());
            if (original <= 0.0F) return 0.0F;
            float defended = defend(defendingPlayer, original);
            if (defended <= 0.0F) return 0.0F;
            original = defended;
        }

        if (!(causing instanceof ServerPlayer attacker) || attacker == victim) return original;

        DamageContext context = CONTEXT.get();
        ItemStack weapon = context != null && !context.weapon().isEmpty()
                ? context.weapon() : attacker.getMainHandItem();
        boolean ritual = context != null && context.ritual();
        boolean validWeapon = !ritual && WeaponData.isWeapon(weapon);
        long gameTick = attacker.level().getGameTime();
        ElementType element = ritual ? context.element()
                : validWeapon ? WeaponData.effectiveElement(weapon, gameTick) : null;
        boolean ranged = ritual || WeaponData.isRangedWeapon(weapon)
                || (source.getDirectEntity() != null && source.getDirectEntity() != causing);
        boolean chaosBreaths = !ranged && source.getDirectEntity() == attacker
                && RitualManager.isChaosBreathsActive(attacker);
        int chaosTier = chaosBreaths ? RitualManager.chaosBreathsTier(attacker) : -1;

        boolean explicitMeleeDamage = context != null && !ritual && !ranged;
        DamageCalculator.Bonus calculatedBonus = DamageCalculator.bonuses(
                attacker, victim, weapon, ranged, ritual, element, gameTick,
                skill -> SkillManager.has(attacker, skill), RitualManager.isHatredActive(attacker),
                explicitMeleeDamage, explicitMeleeDamage);
        float damage = original + calculatedBonus.rollBeforeMultipliers(attacker.getRandom())
                + NexSystem.attackBonus(attacker, ritual)
                + ParanormalPowers.attackBonus(attacker, ritual, ranged);
        if (RitualManager.isHatredActive(attacker)) {
            damage += RitualManager.hatredTier(attacker) >= 2 ? 2.0F
                    : RitualManager.hatredTier(attacker) == 0 ? -1.0F : 0.0F;
        }
        int otherSideTier = ritual ? RitualManager.otherSideStrengthTier(attacker) : -1;
        damage += EquipmentBonuses.terrain(attacker);
        if (!ranged && weapon.isEmpty() && (dev.espiral.arsenal.item.Protection.CANELEIRAS.worn(attacker)
                || dev.espiral.arsenal.item.Protection.CANELEIRA_DOS_5.worn(attacker))) damage++;
        if (ModDeathMessages.isFirearm(source) && dev.espiral.arsenal.item.FirearmController.isAiming(attacker))
            damage += EquipmentBonuses.aim(attacker);
        if (otherSideTier >= 1) damage += 2.0F;
        if (!ritual) {
            damage += ArmorCurseSystem.count(attacker, CurseType.FORTITUDE);
        }
        if (!validWeapon && !ritual && weapon.isEmpty() && SkillManager.has(attacker, SkillDefinition.MARTIAL_ARTIST)) {
            damage = Math.max(damage, 5.0F);
        }

        if (!ranged && !ritual && weapon.is(ModItems.BRASS_KNUCKLES)
                && SkillManager.has(attacker, SkillDefinition.MARTIAL_ARTIST)) damage += 2.0F;

        boolean counterAttack = SkillManager.isCounterAttackReady(attacker);
        DefensiveSkillBonuses counterBonuses = DefensiveSkillBonuses.forWarTank(counterAttack
                && SkillManager.has(attacker, SkillDefinition.WAR_TANK_DEFENSE));
        float criticalChance = (validWeapon && !ranged ? WeaponData.baseCriticalPercent(weapon) : 5) / 100.0F + ParanormalPowers.criticalChance(attacker)
                + (NexSystem.playerClass(attacker) == NexClass.ESPECIALISTA
                    ? (NexSystem.nex(attacker) / 9) * 0.01F : 0.0F);
        if (ModDeathMessages.isFirearm(source) && context != null) {
            criticalChance += WeaponAbility.SNIPER.stacks(weapon, gameTick) * 0.15F
                    + WeaponAbility.PISTOL_1911.stacks(weapon, gameTick) * 0.05F;
        }
        if (counterAttack) criticalChance += counterBonuses.counterCriticalChance();
        if (ritual && SkillManager.hasAntenna(attacker)) criticalChance += 0.05F;
        if (ritual && SkillManager.hasLabirinto(attacker)) criticalChance += 0.15F;
        if (otherSideTier >= 1) criticalChance += otherSideTier >= 2 ? 0.20F : 0.10F;
        if (validWeapon && weapon.is(ModItems.DOZE_SANGUE)) criticalChance += 0.10F;
        if (validWeapon && weapon.is(ModItems.KEMI)) criticalChance += 0.15F;
        if (validWeapon && weapon.is(ModItems.PUNHAL_X)) criticalChance += 0.05F;
        if (CasacoXItem.isActive(attacker.getItemBySlot(EquipmentSlot.CHEST))) criticalChance += 0.10F;
        if (attacker.isInvisible() || attacker.hasEffect(MobEffects.INVISIBILITY)) criticalChance += 0.25F;
        if (validWeapon && WeaponData.has(weapon, ModificationType.PRECISE)) criticalChance += 0.10F;
        if (validWeapon && WeaponData.has(weapon, CurseType.DEVOURING)) criticalChance += 0.15F;
        if (validWeapon && (weapon.is(ModItems.BESTIAL_DESCONTROLADA)
                || WeaponData.atrociousTier(weapon, gameTick) >= 0)) {
            int tier = WeaponData.atrociousTier(weapon, gameTick);
            criticalChance += tier >= 2 ? 0.15F : tier == 1 ? 0.10F : 0.05F;
        }
        int desolatingTier = validWeapon ? WeaponData.desolatingTier(weapon, gameTick) : -1;
        if (desolatingTier >= 1) criticalChance += desolatingTier >= 2 ? 0.20F : 0.10F;
        int whisperZoneTier = RitualManager.whisperZoneTier(attacker);
        if (whisperZoneTier == 0) criticalChance += 0.12F;
        else if (whisperZoneTier >= 1) criticalChance *= 2.0F;
        boolean critical = attacker.getRandom().nextFloat() < criticalChance;
        if (victim instanceof ServerPlayer defender
                && (critical || ArmorCurseSystem.isVanillaCritical(attacker, source))
                && ArmorCurseSystem.ignoresCritical(defender)) return 0.0F;
        boolean paralyzingHit = validWeapon && WeaponData.has(weapon, CurseType.PARALYZING)
                && attacker.getRandom().nextFloat() < 0.20F;
        boolean vitalCritical = false;
        if (critical) {
            float multiplier = validWeapon && WeaponData.has(weapon, ModificationType.DANGEROUS)
                    ? 2.0F : 1.5F;
            if (validWeapon && (weapon.is(ModItems.BESTIAL_DESCONTROLADA)
                    || WeaponData.atrociousTier(weapon, gameTick) >= 0)) {
                int tier = WeaponData.atrociousTier(weapon, gameTick);
                multiplier += tier >= 2 ? 1.0F : tier == 1 ? 0.5F
                        : tier < 0 && weapon.is(ModItems.BESTIAL_DESCONTROLADA) ? 0.5F : 0.0F;
            }
            if (whisperZoneTier >= 2) multiplier += 1.0F;
            if (attacker.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.FAIXAS_FANTASMA)) multiplier += 0.5F;
            if (validWeapon && WeaponData.has(weapon, CurseType.LUCKY_STRIKE)) multiplier += 0.5F;
            if (counterAttack) multiplier += counterBonuses.counterCriticalMultiplier();
            multiplier += ParanormalPowers.criticalMultiplier(attacker);
            if (otherSideTier >= 2) multiplier += 1.0F;
            if (ModDeathMessages.isFirearm(source)
                    && dev.espiral.arsenal.combat.AmmoShotEffects.is(dev.espiral.arsenal.item.AmmoModification.HOLLOW_POINT))
                multiplier += 1;
            damage *= multiplier;
            vitalCritical = validWeapon && WeaponData.has(weapon, CurseType.VITAL);
        }

        if ((ritual || validWeapon) && element != null && isVulnerable(victim, element)) {
            damage *= 2.0F;
        }
        damage += (float) calculatedBonus.afterMultipliers();
        if (!ritual && ArmorCurseSystem.isVanillaCritical(attacker, source))
            damage += 3.0F * ArmorCurseSystem.count(attacker, CurseType.IMPETUS);
        if (chaosBreaths && validWeapon && RitualCatalysts.buffEnhanced(attacker, RitualDefinition.CHAOS_BREATHS))
            damage += 2.0F;
        if (chaosTier == 1) {
            damage += isVulnerable(victim, ElementType.ENERGY) ? 4.0F : 2.0F;
        }
        boolean mutiladorNoturno = attacker.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.MUTILADOR_NOTURNO);
        if (mutiladorNoturno) damage += 5.0F;
        boolean desolating = false;
        boolean scorching = validWeapon && WeaponData.has(weapon, CurseType.SCORCHING);
        boolean erosive = validWeapon && WeaponData.has(weapon, CurseType.EROSIVE)
                && attacker.getRandom().nextFloat() < 0.40F;
        boolean bloodthirsty = validWeapon && WeaponData.has(weapon, CurseType.BLOODTHIRSTY)
                && attacker.getRandom().nextFloat() < 0.20F;
        ItemStack decayWeapon = validWeapon && WeaponData.temporaryEffect(weapon, gameTick, "decay_discente")
                ? weapon : ItemStack.EMPTY;
        if (validWeapon) {
            desolating = desolatingTier >= 2 || desolatingTier == 1
                    && attacker.getRandom().nextFloat() < 0.35F
                    || desolatingTier == 0 && attacker.getRandom().nextFloat() < 0.30F;
        }
        PENDING_HIT.set(new PendingHit(attacker, victim, counterAttack, critical,
                paralyzingHit, vitalCritical, desolating,
                scorching, erosive, bloodthirsty, mutiladorNoturno,
                calculatedBonus.gauntletEmpowered(), decayWeapon, chaosTier,
                RitualCatalysts.duration(desolatingTier == 1 ? 180 : 140,
                        WeaponData.temporaryEffectCatalyzed(weapon, gameTick, "desolating"))));
        if (victim instanceof dev.espiral.arsenal.entity.CarnicalEntity && ModDeathMessages.isFirearm(source))
            damage *= 2.0F;
        if (ModDeathMessages.isFirearm(source)
                && dev.espiral.arsenal.combat.AmmoShotEffects.is(dev.espiral.arsenal.item.AmmoModification.RUBBER))
            damage = Math.min(damage, Math.max(0, victim.getHealth() - 1));
        return damage;
    }

    public static void finishHit(LivingEntity victim, DamageSource source, boolean successful) {
        PendingHit pending = PENDING_HIT.get();
        PENDING_HIT.remove();
        if (!successful || pending == null || pending.victim != victim
                || source.getEntity() != pending.attacker) return;

        if (pending.counterAttack) {
            SkillManager.setCounterAttackReady(pending.attacker, false);
        }
        if (pending.critical) showCritical(pending.attacker, victim);
        if (pending.vitalCritical) pending.attacker.heal(3.0F);
        if (victim.isAlive() && pending.paralyzingHit) {
            victim.addEffect(new MobEffectInstance(ModEffects.PARALYZED, 60, 0, false, true));
        }
        if (victim.isAlive() && pending.desolating) {
            victim.addEffect(new MobEffectInstance(ModEffects.DESOLATED, pending.desolatingDuration, 0,
                    false, true, true));
        }
        if (!pending.decayWeapon.isEmpty()) {
            if (victim.isAlive()) {
                victim.addEffect(new MobEffectInstance(MobEffects.POISON, RitualCatalysts.duration(100, WeaponData.temporaryEffectCatalyzed(
                        pending.decayWeapon, pending.attacker.level().getGameTime(), "decay_discente")), 1,
                        false, true, true));
            }
            WeaponData.removeTemporaryEffect(pending.decayWeapon, "decay_discente");
        }
        if (pending.chaosTier >= 0 && victim.isAlive()) {
            double dx = victim.getX() - pending.attacker.getX();
            double dz = victim.getZ() - pending.attacker.getZ();
            double distance = Math.max(0.01D, Math.sqrt(dx * dx + dz * dz));
            double strength = pending.chaosTier >= 2 ? 2.1D : 1.5D;
            victim.push(dx / distance * strength, 0.18D, dz / distance * strength);
            if (pending.chaosTier >= 2 && pending.attacker.getRandom().nextFloat() < 0.25F) {
                victim.addEffect(new MobEffectInstance(MobEffects.LEVITATION, RitualCatalysts.duration(40,
                        RitualCatalysts.buffEnhanced(pending.attacker, RitualDefinition.CHAOS_BREATHS)), 14));
            }
        }
        if (victim.isAlive() && pending.scorching) victim.setSecondsOnFire(3);
        if (victim.isAlive() && pending.erosive) {
            victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0, false, true, true));
        }
        if (victim.isAlive() && pending.bloodthirsty) {
            victim.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 60, 0, false, true, true));
        }
        if (victim.isAlive() && pending.mutiladorNoturno) {
            victim.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 80, 0, false, true, true));
        }
        if (pending.gauntletImpact && victim.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    victim.getX(), victim.getY() + victim.getBbHeight() * 0.55D, victim.getZ(),
                    4, 0.16D, 0.18D, 0.16D, 0.035D);
        }
    }

    private static float defend(ServerPlayer player, float amount) {
        boolean defensiveStance = player.isShiftKeyDown() && player.attackAnim <= 0.01F
                && player.getAttackStrengthScale(0.5F) >= 0.99F;
        if (!defensiveStance) return amount;
        DefensiveSkillBonuses bonuses = DefensiveSkillBonuses.forWarTank(
                SkillManager.has(player, SkillDefinition.WAR_TANK_DEFENSE));
        if (SkillManager.has(player, SkillDefinition.DODGER) && player.getRandom().nextFloat() < bonuses.dodgeChance()) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.dodged"), true);
            return 0.0F;
        }
        if (SkillManager.has(player, SkillDefinition.BLOCKER)) amount = bonuses.block(amount);
        if (SkillManager.has(player, SkillDefinition.COUNTER_ATTACKER)) {
            SkillManager.setCounterAttackReady(player, true);
        }
        return amount;
    }

    private static boolean isVulnerable(LivingEntity target, ElementType element) {
        return (target instanceof DesovadaSpiderEntity && element == ElementType.ENERGY)
                || (target instanceof ShadowCrawlerEntity && element == ElementType.BLOOD)
                || target.getTags().contains("espiral_vulneravel_" + element.id());
    }

    private static void showCritical(ServerPlayer attacker, LivingEntity victim) {
        attacker.displayClientMessage(Component.translatable("message.espiral_arsenal.critical"), true);
        if (attacker.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + victim.getBbHeight() * 0.6D,
                    victim.getZ(), 6, 0.22D, 0.22D, 0.22D, 0.08D);
        }
    }

    private record DamageContext(ElementType element, boolean ritual, ItemStack weapon) {}

    private record PendingHit(ServerPlayer attacker, LivingEntity victim, boolean counterAttack,
                              boolean critical, boolean paralyzingHit, boolean vitalCritical,
                              boolean desolating,
                              boolean scorching, boolean erosive, boolean bloodthirsty,
                              boolean mutiladorNoturno,
                              boolean gauntletImpact, ItemStack decayWeapon, int chaosTier,
                              int desolatingDuration) {}
}
