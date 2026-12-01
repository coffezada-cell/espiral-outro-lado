package dev.espiral.arsenal.item;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

public final class MissionDocumentItem extends BlockItem {
    public MissionDocumentItem(Block block, Properties properties) { super(block, properties); }

    public static ItemStack numbered(Item item, int index) {
        ItemStack stack = new ItemStack(item);
        stack.getOrCreateTag().putInt("EspiralDocumentIndex", index);
        return stack;
    }

    public static int index(ItemStack stack) {
        int value = stack.hasTag() ? stack.getTag().getInt("EspiralDocumentIndex") : 0;
        return Math.max(0, Math.min(4, value));
    }
}
