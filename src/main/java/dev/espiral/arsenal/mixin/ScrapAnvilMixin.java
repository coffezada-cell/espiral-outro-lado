package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** One scrap becomes one plate. Consume inputs when the result is actually taken. */
@Mixin(AnvilMenu.class)
public abstract class ScrapAnvilMixin extends ItemCombinerMenu {
    @Shadow @Final private DataSlot cost;

    protected ScrapAnvilMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access) {
        super(type, id, inventory, access);
    }

    @Unique
    private boolean espiral$isScrapRecipe() {
        return inputSlots.getItem(0).is(ModItems.SCRAP) && inputSlots.getItem(1).isEmpty();
    }

    @Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
    private void espiral$makePlate(CallbackInfo callback) {
        if (!espiral$isScrapRecipe()) return;
        resultSlots.setItem(0, new ItemStack(ModItems.METAL_PLATE));
        cost.set(0);
        broadcastChanges();
        callback.cancel();
    }

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void espiral$allowPlate(Player player, boolean hasResult, CallbackInfoReturnable<Boolean> callback) {
        if (espiral$isScrapRecipe()) callback.setReturnValue(hasResult);
    }

    @Inject(method = "onTake", at = @At("HEAD"), cancellable = true)
    private void espiral$consumeScrap(Player player, ItemStack result, CallbackInfo callback) {
        if (!espiral$isScrapRecipe()) return;
        resultSlots.setItem(0, ItemStack.EMPTY);
        cost.set(0);
        inputSlots.removeItem(0, 1);
        createResult();
        access.execute((level, pos) -> level.levelEvent(1030, pos, 0));
        callback.cancel();
    }
}
