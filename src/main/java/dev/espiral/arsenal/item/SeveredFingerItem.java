package dev.espiral.arsenal.item;

import dev.espiral.arsenal.system.RitualDefinition;
import dev.espiral.arsenal.system.WeaponData;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class SeveredFingerItem extends Item {
    public SeveredFingerItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.espiral_arsenal.dedo_decepado"));
        RitualDefinition ritual = WeaponData.itemRitual(stack);
        if (ritual != null) lines.add(Component.translatable(ritual.translationKey()).withStyle(ritual.element().color()));
    }
}
