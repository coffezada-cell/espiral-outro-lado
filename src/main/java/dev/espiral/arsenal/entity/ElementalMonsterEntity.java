package dev.espiral.arsenal.entity;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public abstract class ElementalMonsterEntity extends Monster implements ElementalCreature {
    protected ElementalMonsterEntity(EntityType<? extends ElementalMonsterEntity> type, Level level) {
        super(type, level);
        AggressiveBreakDoorGoal.install(this, goalSelector);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target != null && !ElementalRelations.mayAttack(this, target)) return;
        super.setTarget(target);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return ElementalRelations.mayAttack(this, target) && super.canAttack(target);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !ElementalRelations.isFriendlyDamage(this, source.getEntity()) && super.hurt(source, amount);
    }

    protected float scaledCreatureDamage(float damage) {
        return this instanceof CorruptedVillager ? damage * 0.5F : damage;
    }

    /** Custom melee attacks bypass vanilla's attribute calculation, so apply potion modifiers here. */
    protected float effectAdjustedMeleeDamage(float baseDamage) {
        MobEffectInstance strength = getEffect(MobEffects.DAMAGE_BOOST);
        MobEffectInstance weakness = getEffect(MobEffects.WEAKNESS);
        if (strength != null) baseDamage += 3.0F * (strength.getAmplifier() + 1);
        if (weakness != null) baseDamage -= 4.0F * (weakness.getAmplifier() + 1);
        return Math.max(0.0F, baseDamage);
    }
}
