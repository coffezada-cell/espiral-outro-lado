package dev.espiral.arsenal.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.espiral.arsenal.client.ElementalMapMarkerRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.gui.MapRenderer$MapInstance")
public abstract class MapRendererMapInstanceMixin {
    @Shadow @Final private MapItemSavedData data;

    @Inject(method = "draw", at = @At("TAIL"))
    private void espiral$renderElementalMarker(PoseStack pose, MultiBufferSource buffers,
                                               boolean inFrame, int packedLight, CallbackInfo callback) {
        ElementalMapMarkerRenderer.render(pose, buffers, data, inFrame, packedLight);
    }
}
