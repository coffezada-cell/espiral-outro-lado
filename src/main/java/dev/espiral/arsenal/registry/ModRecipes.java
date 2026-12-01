package dev.espiral.arsenal.registry;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.recipe.RitualisticWeaponRecipe;
import dev.espiral.arsenal.recipe.RitualBagRefillRecipe;
import dev.espiral.arsenal.recipe.RitualBagCraftingRecipe;
import dev.espiral.arsenal.recipe.TetheredAguiarRecipe;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;

public final class ModRecipes {
    public static final RecipeSerializer<RitualBagCraftingRecipe> RITUAL_BAG_CRAFTING =
            Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,
                    EspiralArsenal.id("ritual_bag_crafting"), new RitualBagCraftingRecipe.Serializer());
    public static final RecipeSerializer<RitualisticWeaponRecipe> RITUALISTIC_WEAPON =
            Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,
                    EspiralArsenal.id("ritualistic_weapon"),
                    new SimpleCraftingRecipeSerializer<>(RitualisticWeaponRecipe::new));

    public static final RecipeSerializer<RitualBagRefillRecipe> RITUAL_BAG_REFILL =
            Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,
                    EspiralArsenal.id("ritual_bag_refill"),
                    new SimpleCraftingRecipeSerializer<>(RitualBagRefillRecipe::new));

    public static final RecipeSerializer<TetheredAguiarRecipe> TETHERED_AGUIAR =
            Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,
                    EspiralArsenal.id("aguiar_com_corda"),
                    new SimpleCraftingRecipeSerializer<>(TetheredAguiarRecipe::new));

    private ModRecipes() {}

    public static void register() {}
}
