package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.entity.ElementalRelations;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WalkNodeEvaluator.class)
abstract class CreatureDoorPathMixin extends NodeEvaluator {
    @Inject(method = "getBlockPathType(Lnet/minecraft/world/level/BlockGetter;III)Lnet/minecraft/world/level/pathfinder/BlockPathTypes;",
            at = @At("RETURN"), cancellable = true)
    private void espiral$doorwayPath(BlockGetter level, int x, int y, int z,
                                     CallbackInfoReturnable<BlockPathTypes> callback) {
        if (!(mob instanceof Monster) || !ElementalRelations.isModCreature(mob)) return;
        BlockPos pos = new BlockPos(x, y, z);
        var block = level.getBlockState(pos).getBlock();
        if (!(block instanceof DoorBlock) && !(block instanceof TrapDoorBlock)) return;
        var below = pos.below();
        callback.setReturnValue(level.getBlockState(below).getCollisionShape(level, below).isEmpty()
                ? BlockPathTypes.OPEN : BlockPathTypes.WALKABLE);
    }
}
