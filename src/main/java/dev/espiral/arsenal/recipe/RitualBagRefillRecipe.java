package dev.espiral.arsenal.recipe;

import dev.espiral.arsenal.item.RitualComponentBagItem;
import dev.espiral.arsenal.item.RitualComponentItem;
import dev.espiral.arsenal.registry.ModRecipes;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public final class RitualBagRefillRecipe extends CustomRecipe {
    public RitualBagRefillRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        return !refillableBag(container).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registries) {
        ItemStack bag = refillableBag(container);
        if (bag.isEmpty()) return ItemStack.EMPTY;
        ItemStack result = bag.copy();
        result.setCount(1);
        result.setDamageValue(Math.max(0, bag.getDamageValue() - RitualComponentItem.RESTORED_DURABILITY));
        return result;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.RITUAL_BAG_REFILL;
    }

    private static ItemStack refillableBag(CraftingContainer container) {
        ItemStack bag = ItemStack.EMPTY;
        RitualComponentItem component = null;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty()) continue;
            if (stack.getItem() instanceof RitualComponentBagItem && bag.isEmpty()) {
                bag = stack;
            } else if (stack.getItem() instanceof RitualComponentItem ritualComponent && component == null) {
                component = ritualComponent;
            } else {
                return ItemStack.EMPTY;
            }
        }
        if (bag.isEmpty() || component == null || bag.getDamageValue() <= 0
                || ((RitualComponentBagItem) bag.getItem()).element() != component.element()) {
            return ItemStack.EMPTY;
        }
        return bag;
    }
}
