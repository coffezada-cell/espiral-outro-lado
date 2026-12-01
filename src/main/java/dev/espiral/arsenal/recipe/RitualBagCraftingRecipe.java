package dev.espiral.arsenal.recipe;

import com.google.gson.JsonObject;
import dev.espiral.arsenal.registry.ModRecipes;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** The original bag starts with one remaining use; refilling is a separate recipe. */
public final class RitualBagCraftingRecipe extends ShapedRecipe {
    private RitualBagCraftingRecipe(ShapedRecipe base) {
        super(base.getId(), base.getGroup(), base.category(), base.getWidth(), base.getHeight(),
                base.getIngredients(), oneUse(base.getResultItem(RegistryAccess.EMPTY)),
                base.showNotification());
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.RITUAL_BAG_CRAFTING;
    }

    private static ItemStack oneUse(ItemStack result) {
        ItemStack stack = result.copy();
        stack.setDamageValue(stack.getMaxDamage() - 1);
        return stack;
    }

    public static final class Serializer implements RecipeSerializer<RitualBagCraftingRecipe> {
        @Override
        public RitualBagCraftingRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new RitualBagCraftingRecipe(RecipeSerializer.SHAPED_RECIPE.fromJson(id, json));
        }

        @Override
        public RitualBagCraftingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            return new RitualBagCraftingRecipe(RecipeSerializer.SHAPED_RECIPE.fromNetwork(id, buffer));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, RitualBagCraftingRecipe recipe) {
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buffer, recipe);
        }
    }
}
