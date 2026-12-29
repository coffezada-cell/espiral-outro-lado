package dev.espiral.arsenal.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class ModifiedAmmoItem extends Item {
    public ModifiedAmmoItem(Properties properties) { super(properties); }

    @Override public Component getName(ItemStack stack) {
        var modification = AmmoModification.get(stack);
        return modification == null ? super.getName(stack)
                : Component.translatable("item.espiral_arsenal.modified_ammo",
                    super.getName(stack), Component.translatable(modification.type().translationKey()));
    }

    @Override public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        var modification = AmmoModification.get(stack);
        if (modification != null)
            lines.add(Component.translatable("modification.description.espiral_arsenal." + modification.type().id()));
    }
}
