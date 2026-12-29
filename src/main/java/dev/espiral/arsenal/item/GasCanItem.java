package dev.espiral.arsenal.item;

import dev.espiral.arsenal.block.Gasoline;
import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.HitResult;
import net.minecraft.sounds.*;

public final class GasCanItem extends Item {
    private final boolean full;
    public GasCanItem(boolean full){ super(new Properties().stacksTo(1));this.full=full; }
    @Override public InteractionResultHolder<ItemStack> use(Level world,Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        boolean place=player.isShiftKeyDown();
        var hit=getPlayerPOVHitResult(world,player,full || place ? ClipContext.Fluid.NONE : ClipContext.Fluid.SOURCE_ONLY);
        if(hit.getType()!=HitResult.Type.BLOCK) return InteractionResultHolder.pass(stack);
        var clicked=hit.getBlockPos();
        var pos=place||full ? clicked.relative(hit.getDirection()) : clicked;
        if (!world.mayInteract(player,pos) || !player.mayUseItemAt(pos,hit.getDirection(),stack))
            return InteractionResultHolder.fail(stack);
        if(place||full) {
            if(!world.isEmptyBlock(pos))return InteractionResultHolder.fail(stack);
            var block=place?(full?Gasoline.FULL:Gasoline.EMPTY):Gasoline.POOL;
            if(!world.isClientSide && !world.setBlockAndUpdate(pos,block.defaultBlockState()))
                return InteractionResultHolder.fail(stack);
        } else {
            if (!world.getBlockState(pos).is(Gasoline.POOL) || !world.getFluidState(pos).isSource())
                return InteractionResultHolder.pass(stack);
            // removeBlock would restore the fluid occupying this source.
            if (!world.isClientSide && !world.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()))
                return InteractionResultHolder.fail(stack);
        }
        world.playSound(player,pos,place?SoundEvents.METAL_PLACE:full?SoundEvents.BUCKET_EMPTY:SoundEvents.BUCKET_FILL,
                SoundSource.BLOCKS,1,1);
        var result=place?ItemStack.EMPTY:new ItemStack(full?ModItems.EMPTY_CAN:ModItems.GAS_CAN);
        return InteractionResultHolder.sidedSuccess(player.getAbilities().instabuild?stack:result,world.isClientSide);
    }
}
