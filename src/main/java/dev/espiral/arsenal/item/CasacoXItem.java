package dev.espiral.arsenal.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class CasacoXItem extends ArmorItem {
    private static final String ACTIVE_TAG = "CasacoXActive";

    public CasacoXItem(ArmorMaterial material, Type type, Properties properties) {
        super(material, type, properties);
    }

    public static boolean isActive(ItemStack stack) {
        return stack.getItem() instanceof CasacoXItem && stack.hasTag()
                && stack.getTag().getBoolean(ACTIVE_TAG);
    }

    public static void toggle(ServerPlayer player) {
        ItemStack coat = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!(coat.getItem() instanceof CasacoXItem)) return;
        boolean active = !isActive(coat);
        coat.getOrCreateTag().putBoolean(ACTIVE_TAG, active);
        player.displayClientMessage(Component.translatable(active
                ? "message.espiral_arsenal.casaco_x_on"
                : "message.espiral_arsenal.casaco_x_off"), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        TooltipText.addWrapped(tooltip, "tooltip.espiral_arsenal.casaco_x", ChatFormatting.GRAY);
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
