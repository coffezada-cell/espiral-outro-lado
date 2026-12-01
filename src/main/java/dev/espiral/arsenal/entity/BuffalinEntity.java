package dev.espiral.arsenal.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.level.Level;

/** Both variants use the Zoglin's attributes, targeting and attack behavior. */
public final class BuffalinEntity extends Zoglin {
    public BuffalinEntity(EntityType<? extends BuffalinEntity> type, Level level) {
        super(type, level);
        AggressiveBreakDoorGoal.install(this, goalSelector);
        setPersistenceRequired();
    }

    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override public boolean canAttack(LivingEntity target) {
        return !(target instanceof Zoglin) && super.canAttack(target);
    }
}
