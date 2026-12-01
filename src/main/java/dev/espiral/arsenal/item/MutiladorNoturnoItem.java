package dev.espiral.arsenal.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class MutiladorNoturnoItem extends ArmorItem {
    public MutiladorNoturnoItem(ArmorMaterial material, Type type, Properties properties) {
        super(material, type, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        TooltipText.addWrapped(tooltip, "tooltip.espiral_arsenal.mutilador_noturno", ChatFormatting.GRAY);
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
