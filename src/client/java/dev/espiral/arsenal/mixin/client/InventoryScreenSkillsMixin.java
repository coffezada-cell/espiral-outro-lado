package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.client.ClientSkillState;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.SkillDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenSkillsMixin {
    @Unique private static final int ESPIRAL_SLOT_SIZE = 18;
    @Unique private static final int ESPIRAL_BACKPACK_X = 76;
    @Unique private static final int ESPIRAL_BACKPACK_Y = 61 - ESPIRAL_SLOT_SIZE;
    @Unique private static final ResourceLocation ESPIRAL_INVENTORY = new ResourceLocation("minecraft", "textures/gui/container/inventory.png");
    @Unique private static final ResourceLocation ESPIRAL_BACKPACK = dev.espiral.arsenal.EspiralArsenal.id("textures/gui/mochilaicon.png");

    @Unique
    private static boolean espiral$overBackpack(ContainerScreenPositionAccessor pos, double x, double y) {
        int left = pos.espiral$getLeftPos() + ESPIRAL_BACKPACK_X;
        int top = pos.espiral$getTopPos() + ESPIRAL_BACKPACK_Y;
        return x >= left && x < left + ESPIRAL_SLOT_SIZE && y >= top && y < top + ESPIRAL_SLOT_SIZE;
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void espiral$backpack(double x, double y, int button,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> result) {
        InventoryScreen screen = (InventoryScreen)(Object)this;
        var pos = (ContainerScreenPositionAccessor)screen;
        if (button == 0 && !screen.getRecipeBookComponent().isVisible() && espiral$overBackpack(pos, x, y)) {
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                    dev.espiral.arsenal.EspiralArsenal.id("mochila"), net.fabricmc.fabric.api.networking.v1.PacketByteBufs.empty());
            result.setReturnValue(true);
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void espiral$renderActiveSkills(GuiGraphics graphics, int mouseX, int mouseY,
                                            float partialTick, CallbackInfo callback) {
        InventoryScreen screen = (InventoryScreen) (Object) this;
        // The recipe book occupies this same left-side area, including its narrow-screen overlay.
        if (screen.getRecipeBookComponent().isVisible()) return;
        ContainerScreenPositionAccessor position = (ContainerScreenPositionAccessor) screen;
        int bx = position.espiral$getLeftPos() + ESPIRAL_BACKPACK_X;
        int by = position.espiral$getTopPos() + ESPIRAL_BACKPACK_Y;
        boolean over = espiral$overBackpack(position, mouseX, mouseY);
        // Use the inventory's bevel so the seam above the offhand matches the armor column.
        graphics.blit(ESPIRAL_INVENTORY, bx, by, 7, 83, ESPIRAL_SLOT_SIZE, ESPIRAL_SLOT_SIZE);
        graphics.blit(ESPIRAL_BACKPACK, bx + 1, by + 1, 2, 2, 16, 16, 20, 20);
        if (over) {
            graphics.fill(bx + 1, by + 1, bx + 17, by + 17, 0x80FFFFFF);
            graphics.renderTooltip(Minecraft.getInstance().font, Component.literal("Mochila"), mouseX, mouseY);
        }
        List<String> ids = ClientSkillState.activeIds();
        int x = position.espiral$getLeftPos() - 56;
        int y = position.espiral$getTopPos() + 4;
        SkillDefinition hovered = null;

        for (int index = 0; index < ClientSkillState.unlockedSlots(); index++) {
            int columnX = x + index / 4 * 27;
            int rowY = y + index % 4 * 27;
            graphics.fill(columnX, rowY, columnX + 25, rowY + 25, 0xFF17151A);
            graphics.fill(columnX + 2, rowY + 2, columnX + 23, rowY + 23, 0xFF525052);
            graphics.fill(columnX + 3, rowY + 3, columnX + 22, rowY + 22, 0xFF28252B);
            if (index >= ids.size()) continue;
            SkillDefinition skill = SkillDefinition.byId(ids.get(index));
            if (skill == null) continue;
            ItemStack icon = new ItemStack(ModItems.skillPaper(skill));
            graphics.renderItem(icon, columnX + 4, rowY + 4);
            if (mouseX >= columnX && mouseX < columnX + 25 && mouseY >= rowY && mouseY < rowY + 25) {
                hovered = skill;
                graphics.fill(columnX + 2, rowY + 2, columnX + 23, rowY + 23, 0x50FFFFFF);
            }
        }

        if (hovered != null) {
            var font = Minecraft.getInstance().font;
            List<FormattedCharSequence> tooltip = new ArrayList<>();
            tooltip.add(Component.translatable(hovered.translationKey()).getVisualOrderText());
            tooltip.addAll(font.split(Component.translatable(
                    "skill.description.espiral_arsenal." + hovered.id()), 180));
            graphics.renderTooltip(font, tooltip, mouseX, mouseY);
        }
    }
}
