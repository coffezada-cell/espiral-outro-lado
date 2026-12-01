package dev.espiral.arsenal.block;

import dev.espiral.arsenal.registry.ModBlocks;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;

public final class LanternInteractions {
    private LanternInteractions() {}

    public static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            var pos = hit.getBlockPos();
            var state = level.getBlockState(pos);
            if (player.isSpectator() || !state.is(Blocks.LANTERN)
                    || !player.getItemInHand(hand).is(ItemTags.SHOVELS)) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide) {
                var unlit = ModBlocks.EXTINGUISHED_LANTERN.defaultBlockState()
                        .setValue(LanternBlock.HANGING, state.getValue(LanternBlock.HANGING))
                        .setValue(LanternBlock.WATERLOGGED, state.getValue(LanternBlock.WATERLOGGED));
                level.setBlock(pos, unlit, 3);
                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.0F);
                if (!player.getAbilities().instabuild) {
                    player.getItemInHand(hand).hurtAndBreak(1, player,
                            user -> user.broadcastBreakEvent(hand));
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        });
    }
}
