package dev.espiral.arsenal.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.espiral.arsenal.client.RitualWeaponOverlay;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {
    @Shadow
    protected abstract void renderModelLists(BakedModel model, ItemStack stack, int light,
                                            int overlay, PoseStack poses, VertexConsumer vertices);

    @Inject(method = "render", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderModelLists(Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/item/ItemStack;IILcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;)V"))
    private void espiral$renderRitualOverlay(ItemStack stack, ItemDisplayContext context,
                                           boolean leftHand, PoseStack poses, MultiBufferSource buffers,
                                           int light, int overlay, BakedModel model, CallbackInfo callback) {
        RitualWeaponOverlay.render(stack, poses, buffers,
                vertices -> renderModelLists(model, stack, light, overlay, poses, vertices));
    }
}
