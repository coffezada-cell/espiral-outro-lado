package dev.espiral.arsenal.block;

import dev.espiral.arsenal.menu.PlayerLinkedContainer;
import dev.espiral.arsenal.menu.PlayerLinkedMenu;
import dev.espiral.arsenal.menu.RitualLibraryMenu;
import dev.espiral.arsenal.menu.UpgradeBenchMenu;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

public class PlayerLinkedBenchBlock extends HorizontalDirectionalBlock {
    private final PlayerLinkedContainer.Type type;
    public PlayerLinkedBenchBlock(PlayerLinkedContainer.Type type, Properties properties) {
        super(properties);
        this.type = type;
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public void appendHoverText(ItemStack stack, BlockGetter level, List<Component> tooltip,
                                TooltipFlag flag) {
        if (type == PlayerLinkedContainer.Type.SKILLS)
            tooltip.add(Component.translatable("tooltip.espiral_arsenal.training_bench_slot"));
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            Component title = Component.translatable(switch (type) {
                case SKILLS -> "menu.espiral_arsenal.training";
                case RITUALS -> "menu.espiral_arsenal.ritualistic";
                case MODIFICATIONS -> "menu.espiral_arsenal.modification";
                case MELEE_MODIFICATIONS -> "block.espiral_arsenal.bancada_modificadora_sb";
                case CURSES -> "menu.espiral_arsenal.curse";
            });
            if (type == PlayerLinkedContainer.Type.RITUALS) {
                serverPlayer.openMenu(new ExtendedScreenHandlerFactory() {
                    @Override
                    public void writeScreenOpeningData(ServerPlayer openingPlayer, FriendlyByteBuf buffer) {
                        buffer.writeBlockPos(pos);
                    }

                    @Override
                    public Component getDisplayName() {
                        return title;
                    }

                    @Override
                    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(
                            int id, net.minecraft.world.entity.player.Inventory inventory, Player openingPlayer) {
                        return new RitualLibraryMenu(id, inventory, serverPlayer, level, pos);
                    }
                });
            } else if (type == PlayerLinkedContainer.Type.SKILLS) {
                PlayerLinkedContainer container = new PlayerLinkedContainer(serverPlayer, type);
                serverPlayer.openMenu(new ExtendedScreenHandlerFactory() {
                    @Override
                    public void writeScreenOpeningData(ServerPlayer openingPlayer, FriendlyByteBuf buffer) {
                        buffer.writeBlockPos(pos);
                        buffer.writeVarInt(container.unlockedSlots());
                    }

                    @Override public Component getDisplayName() { return title; }

                    @Override
                    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(
                            int id, net.minecraft.world.entity.player.Inventory inventory, Player openingPlayer) {
                        return new PlayerLinkedMenu(id, inventory, container, level, pos);
                    }
                });
            } else {
                UpgradeBenchMenu.Kind kind = switch (type) {
                    case MODIFICATIONS -> UpgradeBenchMenu.Kind.MODIFICATION;
                    case MELEE_MODIFICATIONS -> UpgradeBenchMenu.Kind.MELEE_MODIFICATION;
                    case CURSES -> UpgradeBenchMenu.Kind.CURSE;
                    default -> throw new IllegalStateException("Unexpected upgrade bench: " + type);
                };
                serverPlayer.openMenu(new ExtendedScreenHandlerFactory() {
                    @Override
                    public void writeScreenOpeningData(ServerPlayer openingPlayer, FriendlyByteBuf buffer) {
                        buffer.writeBlockPos(pos);
                    }

                    @Override public Component getDisplayName() { return title; }

                    @Override
                    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(
                            int id, net.minecraft.world.entity.player.Inventory inventory, Player openingPlayer) {
                        return new UpgradeBenchMenu(id, inventory, kind, level, pos);
                    }
                });
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
