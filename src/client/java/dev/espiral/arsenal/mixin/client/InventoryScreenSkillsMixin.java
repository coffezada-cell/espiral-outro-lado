package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.client.ClientSkillState;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.SkillDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenSkillsMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void espiral$renderActiveSkills(GuiGraphics graphics, int mouseX, int mouseY,
                                            float partialTick, CallbackInfo callback) {
        InventoryScreen screen = (InventoryScreen) (Object) this;
        ContainerScreenPositionAccessor position = (ContainerScreenPositionAccessor) screen;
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
