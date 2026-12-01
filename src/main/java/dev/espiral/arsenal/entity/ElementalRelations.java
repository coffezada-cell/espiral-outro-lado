package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.EspiralArsenal;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;

public final class ElementalRelations {
    private ElementalRelations() {}

    public static boolean isEnemy(LivingEntity attacker, LivingEntity target) {
        return attacker != target && attacker instanceof ElementalCreature source
                && target instanceof ElementalCreature victim
                && source.element().conflictsWith(victim.element());
    }

    public static boolean isModCreature(Entity entity) {
        return entity instanceof LivingEntity && EspiralArsenal.MOD_ID.equals(
                BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace());
    }

    public static boolean mayAttack(LivingEntity attacker, LivingEntity target) {
        return target instanceof BuffalinEntity || !isModCreature(target) || isEnemy(attacker, target);
    }

    public static boolean isFriendlyDamage(LivingEntity victim, Entity attacker) {
        return attacker instanceof LivingEntity living && attacker instanceof ElementalCreature
                && victim instanceof ElementalCreature && !isEnemy(victim, living);
    }

    public static NearestAttackableTargetGoal<Mob> enemyGoal(Mob mob) {
        return new NearestAttackableTargetGoal<>(mob, Mob.class, 10, true, false,
                target -> isEnemy(mob, target));
    }
}
