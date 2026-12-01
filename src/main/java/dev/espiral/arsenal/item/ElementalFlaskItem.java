package dev.espiral.arsenal.item;

import dev.espiral.arsenal.system.ElementType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class ElementalFlaskItem extends Item {
    private final ElementType element;
    public ElementalFlaskItem(ElementType element, Properties properties) { super(properties); this.element = element; }
    public ElementType element() { return element; }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.espiral_arsenal.elemental_flask",
                Component.translatable(element.translationKey()).withStyle(element.color())).withStyle(ChatFormatting.GRAY));
    }
}
