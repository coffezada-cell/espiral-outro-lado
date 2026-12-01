package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.system.StructureMobEntries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
public abstract class CryingObsidianPlacementMixin {
    @Inject(method = "place", at = @At("RETURN"))
    private void espiral$suppressStructureMobs(BlockPlaceContext context,
                                                CallbackInfoReturnable<InteractionResult> callback) {
        if (((BlockItem) (Object) this).getBlock() != Blocks.CRYING_OBSIDIAN
                || !callback.getReturnValue().consumesAction()
                || !(context.getLevel() instanceof ServerLevel level)) return;
        var pos = context.getClickedPos();
        if (level.getBlockState(pos).is(Blocks.CRYING_OBSIDIAN))
            StructureMobEntries.suppressAt(level, pos);
    }
}
