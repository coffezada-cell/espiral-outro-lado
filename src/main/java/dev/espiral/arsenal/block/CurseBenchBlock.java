package dev.espiral.arsenal.block;

import dev.espiral.arsenal.menu.PlayerLinkedContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class CurseBenchBlock extends PlayerLinkedBenchBlock implements EntityBlock {
    public CurseBenchBlock(PlayerLinkedContainer.Type type, Properties props) { super(type,props); }
    @Override public CurseBenchEntity newBlockEntity(BlockPos pos,BlockState state) { return new CurseBenchEntity(pos,state); }
    @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof CurseBenchEntity bench) {
            Containers.dropContents(level,pos,bench.items);
            bench.items.clearContent();
        }
        super.onRemove(state,level,pos,next,moving);
    }
}
