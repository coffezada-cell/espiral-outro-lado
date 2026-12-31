package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.item.Protection;
import dev.espiral.arsenal.registry.ModItems;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import java.util.EnumMap;

final class ProtectionModels {
    private ProtectionModels() {}

    static void register() {
        var helmets = new EnumMap<Protection, ResourceLocation>(Protection.class);
        for (var piece : new Protection[]{Protection.CAPACETE_DAS_MIL_JARDAS, Protection.CAPACETE_DE_GUERRA,
                Protection.CAPACETE_HELLHUNTER, Protection.CAPACETE_TATICO, Protection.CAPACETE_ROMANO,
                Protection.TROPA_DE_CHOQUE}) {
            helmets.put(piece, EspiralArsenal.id("item/head/" + piece.id()));
        }
        var jenestor = EspiralArsenal.id("item/head/mascara_do_jenestor");
        ModelLoadingPlugin.register(context -> {
            helmets.values().forEach(context::addModels);
            context.addModels(jenestor);
        });
        ItemProperties.register(Protection.MASCARA_DE_GAS.item(), EspiralArsenal.id("jenestor"),
                (stack, level, entity, seed) -> Protection.isJenestor(stack) ? 1F : 0F);
        ColorProviderRegistry.ITEM.register((stack, index) -> AaronOutfitRenderer.clothingColor(stack),
                Protection.CALCA_CARGO.item(), Protection.SOBRETUDO.item());

        ModItems.PROTECTIONS.forEach((piece, item) -> {
            var helmet = helmets.get(piece);
            if (helmet == null && piece != Protection.MASCARA_DE_GAS) {
                ArmorRenderer.register(new AaronOutfitRenderer(piece.id()), item);
                return;
            }
            var gasMask = piece == Protection.MASCARA_DE_GAS ? new AaronOutfitRenderer(piece.id()) : null;
            ArmorRenderer.register((pose, buffers, stack, entity, slot, light, model) -> {
                if (slot != EquipmentSlot.HEAD) return;
                if (gasMask != null && !Protection.isJenestor(stack)) {
                    gasMask.render(pose, buffers, stack, entity, slot, light, model);
                    return;
                }
                var client = Minecraft.getInstance();
                var baked = client.getModelManager().getModel(gasMask != null ? jenestor : helmet);
                pose.pushPose();
                model.head.translateAndRotate(pose);
                CustomHeadLayer.translateToHead(pose, false);
                client.getItemRenderer().render(stack, ItemDisplayContext.HEAD, false, pose, buffers, light,
                        OverlayTexture.NO_OVERLAY, baked);
                pose.popPose();
            }, item);
        });
    }
}
