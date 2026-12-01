package dev.espiral.arsenal.block;

import dev.espiral.arsenal.registry.ModBlocks;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Allows Adventure-mode players to build only the redstone ring used by a ritual bench. */
public final class RitualRedstonePlacement {
    private RitualRedstonePlacement() {}

    public static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            ItemStack held = player.getItemInHand(hand);
            if (player.isSpectator() || player.getAbilities().mayBuild || !held.is(Items.REDSTONE)) {
                return InteractionResult.PASS;
            }

            BlockPlaceContext context = new BlockPlaceContext(player, hand, held, hit);
            BlockPos target = context.getClickedPos();
            if (!isRitualRing(level, target) || !context.canPlace()
                    || !level.mayInteract(player, target)
                    || !level.getWorldBorder().isWithinBounds(target)) {
                return InteractionResult.PASS;
            }
            BlockState wire = Blocks.REDSTONE_WIRE.getStateForPlacement(context);
            if (wire == null || !wire.canSurvive(level, target)) return InteractionResult.PASS;

            if (!level.isClientSide && level.setBlock(target, wire, Block.UPDATE_ALL)) {
                held.shrink(1);
                level.playSound(null, target, Blocks.REDSTONE_WIRE.getSoundType(wire).getPlaceSound(),
                        SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        });
    }

    private static boolean isRitualRing(net.minecraft.world.level.Level level, BlockPos target) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == 0) continue;
                BlockPos bench = target.offset(x, 0, z);
                if (level.hasChunkAt(bench) && level.getBlockState(bench).is(ModBlocks.RITUAL_BENCH)) {
                    return true;
                }
            }
        }
        return false;
    }
}
