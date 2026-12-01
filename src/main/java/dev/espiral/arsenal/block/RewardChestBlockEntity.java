package dev.espiral.arsenal.block;

import dev.espiral.arsenal.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

public final class RewardChestBlockEntity extends BlockEntity {
    public static final int OPEN_DURATION_TICKS = 100;
    // Keep a fourth slot so rewards already rolled in older worlds are not lost on load.
    private final NonNullList<ItemStack> rewards = NonNullList.withSize(4, ItemStack.EMPTY);
    private long openedAt;

    public RewardChestBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.REWARD_CHEST, pos, state);
    }

    public void beginOpening(List<ItemStack> rolledRewards, long gameTime) {
        for (int index = 0; index < rewards.size(); index++) {
            rewards.set(index, index < rolledRewards.size() ? rolledRewards.get(index).copy() : ItemStack.EMPTY);
        }
        openedAt = gameTime;
        sync();
    }

    public ItemStack displayedReward(long gameTime) {
        int index = displayedRewardIndex(gameTime);
        return index < 0 ? ItemStack.EMPTY : rewards.get(index);
    }

    public int displayedRewardIndex(long gameTime) {
        int count = (int) rewards.stream().filter(stack -> !stack.isEmpty()).count();
        if (count == 0) return -1;
        long elapsed = Math.max(0L, gameTime - openedAt);
        return (int) Math.min(count - 1, elapsed * count / OPEN_DURATION_TICKS);
    }

    public boolean hasRewards() {
        return rewards.stream().anyMatch(stack -> !stack.isEmpty());
    }

    public long openedAt() {
        return openedAt;
    }

    public List<ItemStack> takeRewards() {
        List<ItemStack> result = new ArrayList<>(rewards.size());
        for (int index = 0; index < rewards.size(); index++) {
            if (!rewards.get(index).isEmpty()) result.add(rewards.get(index).copy());
            rewards.set(index, ItemStack.EMPTY);
        }
        sync();
        return result;
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, rewards);
        tag.putLong("OpenedAt", openedAt);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        ContainerHelper.loadAllItems(tag, rewards);
        openedAt = tag.getLong("OpenedAt");
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
