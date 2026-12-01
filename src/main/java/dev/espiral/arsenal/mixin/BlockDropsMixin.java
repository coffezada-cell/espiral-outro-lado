package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.system.ModificationType;
import dev.espiral.arsenal.system.WeaponData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(Block.class)
public abstract class BlockDropsMixin {
    @Inject(method = "getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;",
            at = @At("RETURN"), cancellable = true)
    private static void espiral$smeltDrops(BlockState state, ServerLevel level, BlockPos pos,
                                           BlockEntity blockEntity, Entity breaker, ItemStack tool,
                                           CallbackInfoReturnable<List<ItemStack>> callback) {
        if (!WeaponData.has(tool, ModificationType.FURNACE)) return;
        List<ItemStack> cooked = new ArrayList<>();
        for (ItemStack drop : callback.getReturnValue()) {
            SimpleContainer input = new SimpleContainer(drop.copyWithCount(1));
            ItemStack result = level.getRecipeManager()
                    .getRecipeFor(RecipeType.SMELTING, input, level)
                    .map(recipe -> recipe.getResultItem(level.registryAccess()).copy())
                    .orElse(ItemStack.EMPTY);
            if (result.isEmpty()) {
                cooked.add(drop);
            } else {
                int remaining = result.getCount() * drop.getCount();
                while (remaining > 0) {
                    ItemStack part = result.copy();
                    part.setCount(Math.min(part.getMaxStackSize(), remaining));
                    cooked.add(part);
                    remaining -= part.getCount();
                }
            }
        }
        callback.setReturnValue(cooked);
    }
}
