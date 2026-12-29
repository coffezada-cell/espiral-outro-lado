package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.client.EquipmentIcons;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsMixin {
    // The GUI picks its depth and lighting before calling ItemRenderer.render.
    // Use the sprite at that point so vanilla also restores lighting after the slot.
    @ModifyVariable(method = "renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;IIII)V",
            at = @At("STORE"), ordinal = 0)
    private BakedModel espiral$useIconBeforeLighting(BakedModel model, LivingEntity entity, Level level,
                                                     ItemStack stack, int x, int y, int seed, int depth) {
        return EquipmentIcons.guiModel(stack, model);
    }
}
