package dev.espiral.arsenal.recipe;

import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.registry.ModRecipes;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public final class TetheredAguiarRecipe extends CustomRecipe {
    public TetheredAguiarRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        return findAxe(container) != null;
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registries) {
        ItemStack original = findAxe(container);
        if (original == null) return ItemStack.EMPTY;
        ItemStack result = new ItemStack(ModItems.AGUIAR_COM_CORDA);
        result.setTag(original.getTag() == null ? null : original.getTag().copy());
        return result;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.TETHERED_AGUIAR;
    }

    private static ItemStack findAxe(CraftingContainer container) {
        ItemStack axe = null;
        boolean rope = false;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty()) continue;
            if (stack.is(ModItems.AGUIAR) && axe == null) axe = stack;
            else if (stack.is(Items.LEAD) && !rope) rope = true;
            else return null;
        }
        return rope ? axe : null;
    }
}
