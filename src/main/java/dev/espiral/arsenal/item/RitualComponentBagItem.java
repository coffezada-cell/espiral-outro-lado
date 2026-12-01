package dev.espiral.arsenal.item;

import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.RitualDefinition;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class RitualComponentBagItem extends Item {
    public static final int MAX_DURABILITY = 65;
    private final ElementType element;

    public RitualComponentBagItem(ElementType element, Properties properties) {
        super(properties.durability(MAX_DURABILITY));
        if (element == ElementType.FEAR) throw new IllegalArgumentException("Fear rituals do not use component bags");
        this.element = element;
    }

    public ElementType element() { return element; }

    public boolean isDepleted(ItemStack stack) {
        return stack.is(this) && stack.getDamageValue() >= stack.getMaxDamage();
    }

    public boolean supports(RitualDefinition ritual) { return ritual.element() == element; }

    public boolean canSupply(ItemStack stack, RitualDefinition ritual) {
        return stack.is(this) && supports(ritual) && stack.getMaxDamage() - stack.getDamageValue() > 0;
    }

    public void consumeForRitual(ItemStack stack) {
        if (stack.is(this) && stack.getMaxDamage() - stack.getDamageValue() > 0) {
            stack.setDamageValue(stack.getDamageValue() + 1);
        }
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack bag, ItemStack components, Slot slot,
                                           ClickAction action, Player player, SlotAccess cursor) {
        if (!slot.allowModification(player) || !accepts(components)) return false;
        refill(bag, components, action);
        slot.setChanged();
        return true;
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack bag, Slot slot, ClickAction action, Player player) {
        ItemStack components = slot.getItem();
        if (!slot.allowModification(player) || !accepts(components)) return false;
        refill(bag, components, action);
        slot.setChanged();
        return true;
    }

    private boolean accepts(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof RitualComponentItem component
                && component.element() == element;
    }

    private void refill(ItemStack bag, ItemStack components, ClickAction action) {
        int missing = bag.getDamageValue();
        if (missing <= 0) return;
        int perComponent = RitualComponentItem.RESTORED_DURABILITY;
        int needed = (missing + perComponent - 1) / perComponent;
        int consumed = Math.min(components.getCount(),
                action == ClickAction.SECONDARY ? 1 : needed);
        bag.setDamageValue(Math.max(0, missing - consumed * perComponent));
        components.shrink(consumed);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.espiral_arsenal.ritual_component_bag",
                Component.translatable(element.translationKey()).withStyle(element.color()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.espiral_arsenal.ritual_bag_durability",
                Math.max(0, stack.getMaxDamage() - stack.getDamageValue()), stack.getMaxDamage())
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.espiral_arsenal.ritual_bag_refill")
                .withStyle(ChatFormatting.GRAY));
    }
}
