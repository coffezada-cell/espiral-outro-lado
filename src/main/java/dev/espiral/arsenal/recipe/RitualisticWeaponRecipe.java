package dev.espiral.arsenal.recipe;

import dev.espiral.arsenal.item.RitualPaperItem;
import dev.espiral.arsenal.registry.ModRecipes;
import dev.espiral.arsenal.system.CurseType;
import dev.espiral.arsenal.system.WeaponData;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public final class RitualisticWeaponRecipe extends CustomRecipe {
    public RitualisticWeaponRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        return ingredients(container) != null;
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registries) {
        Ingredients ingredients = ingredients(container);
        if (ingredients == null) return ItemStack.EMPTY;
        ItemStack result = ingredients.weapon.copy();
        result.setCount(1);
        WeaponData.setItemRitual(result, ingredients.paper.ritual());
        return result;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.RITUALISTIC_WEAPON;
    }

    private static Ingredients ingredients(CraftingContainer container) {
        ItemStack weapon = ItemStack.EMPTY;
        RitualPaperItem paper = null;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty()) continue;
            if (stack.getItem() instanceof RitualPaperItem ritualPaper && paper == null) {
                paper = ritualPaper;
            } else if ((stack.is(dev.espiral.arsenal.registry.ModItems.SEVERED_FINGER)
                    || WeaponData.isWeapon(stack) && WeaponData.has(stack, CurseType.RITUALISTIC))
                    && weapon.isEmpty()) {
                weapon = stack;
            } else {
                return null;
            }
        }
        return weapon.isEmpty() || paper == null ? null : new Ingredients(weapon, paper);
    }

    private record Ingredients(ItemStack weapon, RitualPaperItem paper) {}
}
