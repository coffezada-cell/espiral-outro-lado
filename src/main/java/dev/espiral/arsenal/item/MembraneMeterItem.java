package dev.espiral.arsenal.item;

import dev.espiral.arsenal.system.MembraneManager;
import dev.espiral.arsenal.system.SamuelQuests;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class MembraneMeterItem extends Item {
    private static final String ACTIVE_UNTIL = "EspiralMeterActiveUntil";
    private static final int OFF_MODEL = 6;
    private static final int ACTIVE_TICKS = 10 * 20;

    public MembraneMeterItem(Properties properties) {
        super(properties.durability(30));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            int stage = MembraneManager.stageAt(serverPlayer.serverLevel(), player.position());
            SamuelQuests.recordMembraneScan(serverPlayer, stage);
            stack.getOrCreateTag().putLong(ACTIVE_UNTIL, level.getGameTime() + ACTIVE_TICKS);
            stack.getTag().putInt("CustomModelData", stage);
            serverPlayer.displayClientMessage(
                    Component.translatable("message.espiral_arsenal.membrane_stage", stage), true);
            if (!serverPlayer.getAbilities().instabuild) {
                stack.hurtAndBreak(1, serverPlayer, user -> user.broadcastBreakEvent(hand));
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(entity instanceof ServerPlayer player)) return;
        CompoundTag tag = stack.getOrCreateTag();
        long activeUntil = tag.getLong(ACTIVE_UNTIL);
        boolean active = activeUntil > level.getGameTime();
        if (!active && activeUntil != 0L) tag.remove(ACTIVE_UNTIL);
        int display = active ? MembraneManager.stageAt(player.serverLevel(), player.position()) : OFF_MODEL;
        if (tag.getInt("CustomModelData") == display && tag.contains("CustomModelData")) return;
        tag.putInt("CustomModelData", display);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        if (player.containerMenu != player.inventoryMenu) player.containerMenu.broadcastChanges();
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.espiral_arsenal.medidor_de_membrana"));
    }
}
