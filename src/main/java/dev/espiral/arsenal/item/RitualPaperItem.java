package dev.espiral.arsenal.item;

import dev.espiral.arsenal.system.RitualDefinition;
import dev.espiral.arsenal.system.RitualVersion;
import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class RitualPaperItem extends Item {
    private final RitualDefinition ritual;
    public RitualPaperItem(RitualDefinition ritual, Properties properties) { super(properties); this.ritual = ritual; }
    public RitualDefinition ritual() { return ritual; }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(ritual.translationKey());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        boolean library = stack.hasTag() && stack.getTag().contains("EspiralLibraryVersion");
        RitualVersion version = library
                ? RitualVersion.byIndex(stack.getTag().getInt("EspiralLibraryVersion"))
                : RitualVersion.PADRAO;
        tooltip.add(Component.translatable("tooltip.espiral_arsenal.ritual_circle", version.circle(ritual))
                .withStyle(ChatFormatting.GOLD));
        if (ritual.element() == dev.espiral.arsenal.system.ElementType.FEAR) {
            int papers = library ? stack.getTag().getInt("EspiralLibraryPapers") : 0;
            tooltip.add(Component.translatable(RitualVersion.documented(ritual)
                            ? "tooltip.espiral_arsenal.ritual_fear_version_papers"
                            : "tooltip.espiral_arsenal.ritual_fear_papers",
                    papers).withStyle(ChatFormatting.DARK_PURPLE));
        }
        if (library && RitualVersion.documented(ritual)) {
            int copies = stack.getTag().getInt("EspiralLibraryPapers");
            String cost = ritual == RitualDefinition.DEFLAGRATION && version != RitualVersion.VERDADEIRO
                    ? version == RitualVersion.DISCENTE ? "2–6" : "1–4"
                    : Integer.toString(version.effortCost(ritual));
            tooltip.add(Component.translatable("tooltip.espiral_arsenal.ritual_version",
                    Component.translatable(version.translationKey()), copies,
                    cost).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("tooltip.espiral_arsenal.ritual_version_control")
                    .withStyle(ChatFormatting.GRAY));
        }
        RitualComponentBagItem bag = ModItems.ritualComponentBag(ritual);
        tooltip.add((bag == null
                ? Component.translatable("tooltip.espiral_arsenal.ritual_no_components")
                : Component.translatable("tooltip.espiral_arsenal.ritual_linked_bag", bag.getDescription()))
                .withStyle(ChatFormatting.GRAY));
    }
}
