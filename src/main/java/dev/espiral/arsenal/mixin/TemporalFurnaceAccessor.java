package dev.espiral.arsenal.mixin;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractFurnaceBlockEntity.class)
public interface TemporalFurnaceAccessor {
    @Accessor("litTime") int espiral$litTime();
    @Accessor("items") NonNullList<ItemStack> espiral$items();
    @Accessor("quickCheck") RecipeManager.CachedCheck<Container, ? extends AbstractCookingRecipe> espiral$recipes();
    @Accessor("cookingProgress") void espiral$setCookingProgress(int value);

    @Invoker("burn")
    static boolean espiral$cookOne(RegistryAccess registry, Recipe<?> recipe, NonNullList<ItemStack> items, int maxStack) {
        throw new AssertionError("Mixin invoker");
    }
}
