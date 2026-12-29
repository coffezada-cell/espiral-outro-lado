package dev.espiral.arsenal.block;

import dev.espiral.arsenal.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class CurseBenchEntity extends BlockEntity {
    public final SimpleContainer items = new SimpleContainer(3);
    private boolean reading;
    public CurseBenchEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CURSE_BENCH,pos,state);
        items.addListener(ignored -> {
            if (reading || level == null || level.isClientSide) return;
            setChanged();
            level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
        });
    }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        for (int i=0;i<3;i++) if (!items.getItem(i).isEmpty())
            tag.put("Slot"+i,items.getItem(i).save(new CompoundTag()));
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag);
        reading=true;
        try {
            for (int i=0;i<3;i++) items.setItem(i, tag.contains("Slot"+i)
                    ? ItemStack.of(tag.getCompound("Slot"+i)) : ItemStack.EMPTY);
        } finally { reading=false; }
    }
    @Override public CompoundTag getUpdateTag() {
        // Vanilla drops empty tags from block entity packets. Keep the id so removing
        // the last stack still calls load() and clears the client's displayed items.
        return saveWithId();
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
