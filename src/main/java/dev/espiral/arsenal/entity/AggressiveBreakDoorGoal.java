package dev.espiral.arsenal.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.GameRules;

/** Progressive door-breaking attempts only while pursuing a player. */
public final class AggressiveBreakDoorGoal extends Goal {
    private static final int ATTEMPT_INTERVAL_TICKS = 20;
    private final Mob mob;
    private BlockPos attemptedDoor;
    private Block attemptedBlock;
    private int failedAttempts;
    private long nextAttemptTick;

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

    private LivingEntity combatTarget() {
        LivingEntity target = mob.getTarget();
        if (target == null && mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET))
            target = mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        return mob.isAlive() && target instanceof Player player && player.isAlive()
                && !player.isCreative() && !player.isSpectator() ? player : null;
    }

    // No MOVE flag: this must run alongside the pursuit goal, including on reduced AI ticks.
    @Override public boolean canUse() { return true; }
    @Override public boolean canContinueToUse() { return true; }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override public void tick() {
        LivingEntity target = combatTarget();
        boolean canBreak = target != null && mob.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        if (mob.getNavigation() instanceof GroundPathNavigation navigation)
            navigation.setCanOpenDoors(canBreak);
        if (!canBreak) {
            resetAttempts();
            return;
        }

        var path = mob.getNavigation().getPath();
        var next = path == null || path.isDone() ? null : path.getNextEntityPos(mob);
        var origin = mob.position().add(0, Math.min(0.9D, mob.getBbHeight() * 0.5D), 0);
        var reach = mob.getBoundingBox().inflate(0.45D, 0, 0.45D);
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(reach.minX), Mth.floor(reach.minY),
                Mth.floor(reach.minZ), Mth.floor(reach.maxX), Mth.floor(reach.maxY), Mth.floor(reach.maxZ))) {
            var state = mob.level().getBlockState(pos);
            boolean door = state.getBlock() instanceof DoorBlock;
            boolean trapdoor = state.getBlock() instanceof TrapDoorBlock;
            if (!door && !trapdoor || door && state.getValue(DoorBlock.OPEN)
                    || trapdoor && state.getValue(TrapDoorBlock.OPEN)) continue;
            // Include the creature's width when approaching a door off-center or around a corner.
            var doorway = new AABB(pos).inflate(mob.getBbWidth() * 0.5, 0.01D, mob.getBbWidth() * 0.5);
            if (doorway.contains(origin) || doorway.clip(origin, target.position().add(0, 0.5, 0)).isPresent()
                    || next != null && doorway.clip(origin, next.add(0, 0.5, 0)).isPresent()) {
                BlockPos bottom = door && state.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER
                        ? pos.below() : pos;
                attemptBreak(bottom);
                return;
            }
        }
        resetAttempts();
    }

    private void attemptBreak(BlockPos pos) {
        Block block = mob.level().getBlockState(pos).getBlock();
        if (!pos.equals(attemptedDoor) || block != attemptedBlock) {
            resetAttempts();
            attemptedDoor = pos.immutable();
            attemptedBlock = block;
        }
        long now = mob.level().getGameTime();
        if (now < nextAttemptTick) return;
        nextAttemptTick = now + ATTEMPT_INTERVAL_TICKS;
        boolean iron = block == Blocks.IRON_DOOR || block == Blocks.IRON_TRAPDOOR;
        int chance = Math.min(1000, (iron ? 20 : 100) + failedAttempts * (iron ? 5 : 50));
        if (mob.getRandom().nextInt(1000) < chance) {
            if (mob.level().destroyBlock(pos, true, mob)) resetAttempts();
        } else {
            failedAttempts = Math.min(196, failedAttempts + 1);
            mob.level().playSound(null, pos, SoundEvents.ITEM_BREAK, SoundSource.HOSTILE, 1.0F, 1.0F);
        }
    }

    private void resetAttempts() {
        attemptedDoor = null;
        attemptedBlock = null;
        failedAttempts = 0;
        // Switching doors or briefly losing aggro must not bypass the one-second cooldown.
    }
}
