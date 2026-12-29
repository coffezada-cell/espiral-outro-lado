package dev.espiral.arsenal.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StructureTemplate.class)
public abstract class StructureTemplateMixin {
    @Inject(method = "method_17917", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/ServerLevelAccessor;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V"))
    private static void espiral$scaleMissionCreature(Rotation rotation, Mirror mirror,
            Vec3 position, boolean initializeMob, ServerLevelAccessor level, CompoundTag tag,
            Entity entity, CallbackInfo ci) {
        dev.espiral.arsenal.system.StructureMobScaling.applyMissionTemplateEntity(entity);
    }

    @ModifyArg(method = "placeEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;createEntityIgnoreException(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/nbt/CompoundTag;)Ljava/util/Optional;"),
            index = 1)
    private CompoundTag espiral$fixHangingEntityAnchor(CompoundTag tag, @Local(index = 10) BlockPos anchor) {
        String id = tag.getString("id");
        if (id.equals("minecraft:painting") || id.equals("minecraft:item_frame")
                || id.equals("minecraft:glow_item_frame")) {
            tag.putInt("TileX", anchor.getX());
            tag.putInt("TileY", anchor.getY());
            tag.putInt("TileZ", anchor.getZ());
        }
        return tag;
    }

    @Inject(method = "method_17917", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;moveTo(DDDFF)V", shift = At.Shift.AFTER))
    private static void espiral$restoreHangingAnchorAfterMove(Rotation rotation, Mirror mirror,
            Vec3 position, boolean initializeMob, ServerLevelAccessor level, CompoundTag tag,
            Entity entity, CallbackInfo ci) {
        // Vanilla moveTo() calls HangingEntity.setPos(), which replaces TileX/Y/Z with
        // floor(center). That is wrong for even-sized paintings and makes them drop.
        if (entity instanceof HangingEntity hanging && tag.contains("TileX", 3)
                && tag.contains("TileY", 3) && tag.contains("TileZ", 3)) {
            hanging.setPos(tag.getInt("TileX"), tag.getInt("TileY"), tag.getInt("TileZ"));
        }
    }
}
