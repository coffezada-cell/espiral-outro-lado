package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.item.ElementalStructureMapItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(MapItemSavedData.class)
public abstract class MapItemSavedDataMixin {
    @Shadow @Final private Map<String, MapDecoration> decorations;
    @Shadow private void setDecorationsDirty() {}

    @Inject(method = "tickCarriedBy", at = @At("TAIL"))
    private void espiral$labelElementalDestination(Player player, ItemStack stack, CallbackInfo callback) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return;
        String element = tag.getString(ElementalStructureMapItem.ELEMENT_TAG);
        if (!ElementalStructureMapItem.isElement(element)) return;

        MapDecoration decoration = decorations.get(ElementalStructureMapItem.TARGET_ID);
        if (decoration == null || decoration.getName() != null) return;
        decorations.put(ElementalStructureMapItem.TARGET_ID,
                new MapDecoration(decoration.getType(), decoration.getX(), decoration.getY(), decoration.getRot(),
                        Component.translatable("map.espiral_arsenal.marker." + element)));
        setDecorationsDirty();
    }
}
