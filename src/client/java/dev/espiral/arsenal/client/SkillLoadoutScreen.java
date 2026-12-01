package dev.espiral.arsenal.client;

import dev.espiral.arsenal.item.SkillPaperItem;
import dev.espiral.arsenal.menu.PlayerLinkedMenu;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.SkillDefinition;
import dev.espiral.arsenal.system.SkillManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class SkillLoadoutScreen extends AbstractContainerScreen<PlayerLinkedMenu> {
    private static final ResourceLocation BACKGROUND =
            new ResourceLocation("espiral_arsenal", "textures/gui/skill_hud_slot6.png");
    private static final ResourceLocation BACKGROUND_7 =
            new ResourceLocation("espiral_arsenal", "textures/gui/skill_hud_slot7.png");
    private static final ResourceLocation BACKGROUND_8 =
            new ResourceLocation("espiral_arsenal", "textures/gui/skill_hud_slot8.png");
    private static final int TEXTURE_SIZE = 256;
    private static final int STORAGE_WIDTH = 176;
    private static final int STORAGE_HEIGHT = 130;
    private static final int PANEL_X = 180;
    private static final int PANEL_WIDTH = 116;
    private static final int PRESET_SIZE = 32;
    private static final int PRESET_X = -28;
    private static final int PRESET_Y = 1;
    private final Button[] presets = new Button[SkillManager.PRESET_COUNT];

    public SkillLoadoutScreen(PlayerLinkedMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 300;
        imageHeight = STORAGE_HEIGHT;
        titleLabelX = 8;
        titleLabelY = -12;
        inventoryLabelX = 8;
        inventoryLabelY = 1000;
    }

    @Override
    protected void init() {
        super.init();
        for (int index = 0; index < presets.length; index++) {
            final int selected = index;
            presets[index] = addRenderableWidget(new Button(leftPos + PRESET_X,
                    topPos + PRESET_Y + index * PRESET_SIZE, PRESET_SIZE, PRESET_SIZE,
                    Component.empty(), button -> {
                        if (minecraft != null && minecraft.gameMode != null)
                            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, selected);
                    }, supplier -> supplier.get()) {
                @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
                    // The atlas dice are rendered once by renderPresetDice.
                }
            });
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        for (int index = 0; index < presets.length; index++)
            if (presets[index] != null) presets[index].active = index != menu.activePreset();
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderPresetDice(graphics, mouseX, mouseY);
        if (hoveredSlot == null
                || (!(hoveredSlot.getItem().getItem() instanceof SkillPaperItem)
                && !hoveredSlot.getItem().is(ModItems.LOCKED_SLOT))) {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    private void renderPresetDice(GuiGraphics graphics, int mouseX, int mouseY) {
        for (int index = 0; index < presets.length; index++) {
            int x = leftPos + PRESET_X;
            int y = topPos + PRESET_Y + index * PRESET_SIZE;
            graphics.blit(BACKGROUND, x, y, index * PRESET_SIZE,
                    index == menu.activePreset() ? 144 : 176,
                    PRESET_SIZE, PRESET_SIZE, TEXTURE_SIZE, TEXTURE_SIZE);
            if (mouseX >= x && mouseX < x + PRESET_SIZE
                    && mouseY >= y && mouseY < y + PRESET_SIZE)
                graphics.renderTooltip(font, Component.translatable(
                        "menu.espiral_arsenal.skill_preset", index + 1), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        ResourceLocation background = menu.unlockedSlots() >= 8 ? BACKGROUND_8
                : menu.unlockedSlots() >= 7 ? BACKGROUND_7 : BACKGROUND;
        graphics.blit(background, leftPos, topPos, 0, 0,
                STORAGE_WIDTH, STORAGE_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
        // Draw the lock from the HUD atlas so it stays visible even before the
        // server's placeholder item reaches the client.
        for (int slotIndex = menu.unlockedSlots(); slotIndex < Math.max(6, menu.unlockedSlots()); slotIndex++) {
            var slot = menu.getSlot(slotIndex);
            graphics.blit(BACKGROUND, leftPos + slot.x, topPos + slot.y,
                    240, 0, 16, 16, TEXTURE_SIZE, TEXTURE_SIZE);
        }

        int x = leftPos + PANEL_X;
        int y = topPos;
        graphics.fill(x, y, x + PANEL_WIDTH, y + imageHeight, 0xEC17131B);
        graphics.fill(x, y, x + PANEL_WIDTH, y + 1, 0xFF8B744E);
        graphics.fill(x, y + imageHeight - 1, x + PANEL_WIDTH, y + imageHeight, 0xFF43351F);
        graphics.fill(x, y, x + 1, y + imageHeight, 0xFF8B744E);
        graphics.fill(x + PANEL_WIDTH - 1, y, x + PANEL_WIDTH, y + imageHeight, 0xFF43351F);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, Component.translatable("menu.espiral_arsenal.skill_slots",
                activeSkillCount(), menu.unlockedSlots()), 8, -12, 0xE8D9AC, true);

        SkillDefinition skill = displayedSkill();
        int x = PANEL_X + 7;
        if (isLockedSkillSlotHovered()) {
            drawWrapped(graphics,
                    Component.translatable("tooltip.espiral_arsenal.training_bench_slot"),
                    x, 10, PANEL_WIDTH - 14, 0.78F, 0xE8D9AC, 12);
            return;
        }
        if (skill == null) {
            drawWrapped(graphics,
                    Component.translatable("menu.espiral_arsenal.skill_help"),
                    x, 10, PANEL_WIDTH - 14, 0.78F, 0xBFB7C7, 12);
            return;
        }

        Component name = Component.translatable(skill.translationKey());
        graphics.drawString(font, fit(name, PANEL_WIDTH - 14), x, 8, 0xE8D9AC, false);
        graphics.fill(x, 20, x + PANEL_WIDTH - 14, 21, 0xFF66563A);
        drawWrapped(graphics,
                Component.translatable("skill.description.espiral_arsenal." + skill.id()),
                x, 27, PANEL_WIDTH - 14, 0.75F, 0xD8D2DF, 12);
    }

    private SkillDefinition displayedSkill() {
        if (hoveredSlot != null) {
            ItemStack hovered = hoveredSlot.getItem();
            if (hovered.getItem() instanceof SkillPaperItem paper) return paper.skill();
        }
        for (int slot = 0; slot < menu.unlockedSlots(); slot++) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (stack.getItem() instanceof SkillPaperItem paper) return paper.skill();
        }
        return null;
    }

    private boolean isLockedSkillSlotHovered() {
        if (hoveredSlot == null) return false;
        for (int slotIndex = menu.unlockedSlots(); slotIndex < Math.max(6, menu.unlockedSlots()); slotIndex++) {
            if (hoveredSlot == menu.getSlot(slotIndex)) return true;
        }
        return false;
    }

    private int activeSkillCount() {
        int count = 0;
        for (int slot = 0; slot < menu.unlockedSlots(); slot++) {
            if (menu.getSlot(slot).getItem().getItem() instanceof SkillPaperItem) count++;
        }
        return count;
    }

    private void drawWrapped(GuiGraphics graphics, Component text, int x, int y,
                             int width, float scale, int color, int maxLines) {
        List<FormattedCharSequence> lines = font.split(text, Math.round(width / scale));
        graphics.pose().pushPose();
        graphics.pose().scale(scale, scale, 1.0F);
        int scaledX = Math.round(x / scale);
        int scaledY = Math.round(y / scale);
        for (int line = 0; line < Math.min(maxLines, lines.size()); line++) {
            graphics.drawString(font, lines.get(line), scaledX, scaledY + line * 10, color, false);
        }
        graphics.pose().popPose();
    }

    private String fit(Component text, int maxWidth) {
        String value = text.getString();
        if (font.width(value) <= maxWidth) return value;
        while (!value.isEmpty() && font.width(value + "…") > maxWidth) {
            value = value.substring(0, value.length() - 1);
        }
        return value + "…";
    }
}
