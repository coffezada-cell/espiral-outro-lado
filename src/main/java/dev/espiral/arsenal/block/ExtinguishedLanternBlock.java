package dev.espiral.arsenal.block;

import dev.espiral.arsenal.system.SamuelQuests;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class ExtinguishedLanternBlock extends LanternBlock {
    public ExtinguishedLanternBlock(Properties properties) { super(properties); }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                           Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        boolean flint = held.is(Items.FLINT_AND_STEEL);
        boolean charge = held.is(Items.FIRE_CHARGE);
        boolean fireAspect = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.FIRE_ASPECT, held) > 0;
        if (player.isSpectator() || !flint && !charge && !fireAspect) return InteractionResult.PASS;
        if (!level.isClientSide) {
            BlockState lit = Blocks.LANTERN.defaultBlockState()
                    .setValue(HANGING, state.getValue(HANGING))
                    .setValue(WATERLOGGED, state.getValue(WATERLOGGED));
            level.setBlock(pos, lit, 3);
            if (player instanceof ServerPlayer serverPlayer) SamuelQuests.recordLanternLit(serverPlayer);
            level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            if (!player.getAbilities().instabuild) {
                if (flint) held.hurtAndBreak(1, player, user -> user.broadcastBreakEvent(hand));
                else if (charge) held.shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
