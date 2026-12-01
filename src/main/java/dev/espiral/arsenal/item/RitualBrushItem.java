package dev.espiral.arsenal.item;

import dev.espiral.arsenal.block.RitualCatalystBlock;
import dev.espiral.arsenal.block.RitualCatalystBlockEntity;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.system.ElementType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class RitualBrushItem extends Item {
    private final ElementType element;

    public RitualBrushItem(ElementType element, Properties properties) {
        super(properties.durability(4));
        this.element = element;
    }

    public ElementType element() { return element; }

    @Override public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || context.getClickedFace() == Direction.DOWN) return InteractionResult.FAIL;
        var placement = new BlockPlaceContext(context);
        var level = context.getLevel();
        var pos = placement.getClickedPos();
        if (!placement.canPlace() || !level.getWorldBorder().isWithinBounds(pos)
                || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) return InteractionResult.FAIL;
        boolean wall = context.getClickedFace().getAxis().isHorizontal();
        var block = (wall ? ModBlocks.RITUAL_CATALYST_WALLS : ModBlocks.RITUAL_CATALYST_FLOORS).get(element);
        Direction facing = wall ? context.getClickedFace() : player.getDirection().getOpposite();
        var state = block.defaultBlockState().setValue(RitualCatalystBlock.FACING, facing);
        if (!state.canSurvive(level, pos)) return InteractionResult.FAIL;
        if (!level.isClientSide) {
            if (!level.setBlock(pos, state, 3)) return InteractionResult.FAIL;
            if (level.getBlockEntity(pos) instanceof RitualCatalystBlockEntity symbol) symbol.initialize(level.getGameTime());
            context.getItemInHand().hurtAndBreak(1, player, user -> user.broadcastBreakEvent(context.getHand()));
            level.playSound(null, pos, SoundEvents.BRUSH_GENERIC, SoundSource.BLOCKS, 0.7F, 1.0F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        TooltipText.addWrapped(tooltip, Component.translatable("tooltip.espiral_arsenal.ritual_brush",
                Component.translatable(element.translationKey())), ChatFormatting.GRAY);
    }
}
