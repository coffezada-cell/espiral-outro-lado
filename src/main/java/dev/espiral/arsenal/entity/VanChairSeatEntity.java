package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.block.VanChairBlock;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public final class VanChairSeatEntity extends Entity {
    public VanChairSeatEntity(EntityType<? extends VanChairSeatEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override protected void defineSynchedData() {}

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide && (!isVehicle() || !hasSeat())) {
            discard();
        }
    }

    private boolean hasSeat() {
        var block = level().getBlockState(blockPosition()).getBlock();
        return block instanceof VanChairBlock || block instanceof dev.espiral.arsenal.block.UniversalSeatBlock;
    }

    @Override public double getPassengersRidingOffset() { return 0.0D; }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }
}
