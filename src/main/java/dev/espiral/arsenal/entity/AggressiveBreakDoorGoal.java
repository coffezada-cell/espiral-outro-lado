package dev.espiral.arsenal.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.GameRules;

/** Instant door breaking, gated by a live combat target in every phase. */
public final class AggressiveBreakDoorGoal extends Goal {
    private final Mob mob;
    private BlockPos door;
    private AggressiveBreakDoorGoal(Mob mob) {
        this.mob = mob;
    }

    public static void install(Mob mob, GoalSelector goals) {
        if (!(mob.getNavigation() instanceof GroundPathNavigation navigation)) return;
        navigation.setCanOpenDoors(false);
        navigation.setCanPassDoors(true);
        goals.removeAllGoals(goal -> goal instanceof OpenDoorGoal);
        goals.addGoal(2, new AggressiveBreakDoorGoal(mob));
    }

    private boolean pursuingTarget() {
        LivingEntity target = mob.getTarget();
        if (target == null && mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET))
            target = mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        return mob.isAlive() && target != null && target.isAlive() && !target.isSpectator();
    }

    private boolean updateNavigation() {
        boolean pursuing = pursuingTarget();
        if (mob.getNavigation() instanceof GroundPathNavigation navigation) {
            // This flag permits routes through closed doors; only the breaking goal
            // operates the door. Idle wandering must route around closed doors.
            navigation.setCanOpenDoors(pursuing);
        }
        return pursuing && mob.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    @Override public boolean canUse() {
        if (!updateNavigation()) return false;
        AABB reach = mob.getBoundingBox().inflate(0.4D, 0.0D, 0.4D);
        LivingEntity target = mob.getTarget();
        if (target == null) target = mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        if (target == null) return false;
        // Look only at doors touching the creature's route toward its combat target.
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(reach.minX), Mth.floor(reach.minY),
                Mth.floor(reach.minZ), Mth.floor(reach.maxX), Mth.floor(reach.maxY), Mth.floor(reach.maxZ))) {
            var state = mob.level().getBlockState(pos);
            if (state.getBlock() instanceof DoorBlock && !state.getValue(DoorBlock.OPEN)
                    && new AABB(pos).clip(mob.position().add(0, Math.min(0.9D, mob.getBbHeight() * 0.5D), 0),
                            target.position().add(0, Math.min(0.9D, target.getBbHeight() * 0.5D), 0)).isPresent()) {
                door = pos.immutable();
                return true;
            }
        }
        return false;
    }

    @Override public boolean canContinueToUse() { return false; }

    @Override public void start() {
        if (door == null || !updateNavigation()) return;
        var state = mob.level().getBlockState(door);
        if (state.getBlock() instanceof DoorBlock && !state.getValue(DoorBlock.OPEN)) {
            mob.level().destroyBlock(door, true, mob);
        }
    }

    @Override public void stop() {
        door = null;
        updateNavigation();
    }
}
