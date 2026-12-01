package dev.espiral.arsenal.client;

/*
 * Interface da bancada ritualística, com biblioteca e seleção de versões.
 * Use este arquivo para o layout e mantenha os desbloqueios e custos validados no servidor.
 */

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.item.RitualPaperItem;
import dev.espiral.arsenal.menu.RitualLibraryMenu;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.RitualDefinition;
import dev.espiral.arsenal.system.RitualVersion;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class RitualLibraryScreen extends AbstractContainerScreen<RitualLibraryMenu> {
    private static final ResourceLocation BACKGROUND = EspiralArsenal.id("textures/gui/ritual_hud.png");
    private static final ResourceLocation RITUAL_ROW = EspiralArsenal.id("textures/gui/barra_ritual.png");
    private static final ResourceLocation RITUAL_ROW_SELECTED = EspiralArsenal.id("textures/gui/barra_ritual_select.png");
    private static final int TEXTURE_WIDTH = 512;
    private static final int TEXTURE_HEIGHT = 256;
    private static final int MAIN_WIDTH = 375;
    private static final int MAIN_HEIGHT = 165;
    private static final int INFO_U = 360;
    private static final int INFO_V = 164;
    private static final int INFO_WIDTH = 152;
    private static final int INFO_HEIGHT = 92;
    private static final int INFO_X = 114;
    private static final int INFO_Y = -8;
    private static final int SORT_X = 122;
    private static final int SORT_Y = RitualLibraryMenu.BASE_Y + 146;
    private static final int SORT_WIDTH = 136;
    private static final int SORT_HEIGHT = 16;
    private static final int VERSION_PREV_X = INFO_X - 20;
    private static final int VERSION_NEXT_X = INFO_X + INFO_WIDTH + 5;
    private static final int VERSION_ARROW_Y = INFO_Y + 38;
    private static final int VERSION_ARROW_WIDTH = 16;
    private static final int VERSION_ARROW_HEIGHT = 20;
    private static final int ARROW_DISABLED_V = 208;
    private static final int ARROW_HOVERED_V = 224;
    private static final int ARROW_AVAILABLE_V = 240;
    private float interfaceScale = 1.0F;
    private int interfaceX;
    private int interfaceY;
    private int lastInactiveWarning;
    private long inactiveWarningUntil;
    private RitualDefinition inspectedRitual;
    private RitualVersion inspectedVersion = RitualVersion.PADRAO;

    public RitualLibraryScreen(RitualLibraryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = MAIN_WIDTH;
        imageHeight = RitualLibraryMenu.BASE_Y + MAIN_HEIGHT;
        inventoryLabelY = 1000;
        lastInactiveWarning = menu.inactiveWarning();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        updateInterfaceTransform();
        int virtualMouseX = virtualMouseX(mouseX);
        int virtualMouseY = virtualMouseY(mouseY);
        updateInspectedRitual(virtualMouseX, virtualMouseY);
        graphics.pose().pushPose();
        graphics.pose().translate(interfaceX - leftPos * interfaceScale,
                interfaceY - topPos * interfaceScale, 0.0F);
        graphics.pose().scale(interfaceScale, interfaceScale, 1.0F);
        super.render(graphics, virtualMouseX, virtualMouseY, partialTick);

        if (ritualAt(virtualMouseX, virtualMouseY) == null) {
            renderTooltip(graphics, virtualMouseX, virtualMouseY);
        }
        int hoveredArrow = versionArrowAt(virtualMouseX, virtualMouseY);
        if (hoveredArrow != 0 && hasAdjacentVersion(hoveredArrow)) {
            graphics.renderTooltip(font, versionTooltip(hoveredArrow), virtualMouseX, virtualMouseY);
        }
        graphics.pose().popPose();
        if (menu.inactiveWarning() != lastInactiveWarning) {
            lastInactiveWarning = menu.inactiveWarning();
            inactiveWarningUntil = System.nanoTime() + 3_000_000_000L;
        }
        if (System.nanoTime() < inactiveWarningUntil) {
            Component warning = Component.translatable("message.espiral_arsenal.ritual_bench_inactive");
            int halfWidth = font.width(warning) / 2 + 6;
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 400);
            graphics.fill(width / 2 - halfWidth, 4, width / 2 + halfWidth, 20, 0xE0201010);
            graphics.drawCenteredString(font, warning, width / 2, 8, 0xFFFF7777);
            graphics.pose().popPose();
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos + INFO_X, topPos + INFO_Y,
                INFO_U, INFO_V, INFO_WIDTH, INFO_HEIGHT, TEXTURE_WIDTH, TEXTURE_HEIGHT);

        graphics.blit(BACKGROUND, leftPos, topPos + RitualLibraryMenu.BASE_Y,
                0, 0, MAIN_WIDTH, MAIN_HEIGHT, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        for (int direction : new int[]{-1, 1}) {
            int x = leftPos + (direction < 0 ? VERSION_PREV_X : VERSION_NEXT_X);
            int y = topPos + VERSION_ARROW_Y;
            drawVersionArrow(graphics, x + 3, y + 2, direction,
                    canSelectVersion(direction),
                    isHovering(direction < 0 ? VERSION_PREV_X : VERSION_NEXT_X,
                            VERSION_ARROW_Y, VERSION_ARROW_WIDTH, VERSION_ARROW_HEIGHT, mouseX, mouseY));
        }
        for (int index = RitualLibraryMenu.LIBRARY_START;
             index < RitualLibraryMenu.ACTIVE_START; index++) {
            drawListRow(graphics, index, 95, 19, mouseX, mouseY);
        }
        for (int index = RitualLibraryMenu.ACTIVE_START;
             index < RitualLibraryMenu.PLAYER_START; index++) {
            drawListRow(graphics, index, 99, 19, mouseX, mouseY);
        }

        int arrowY = topPos + RitualLibraryMenu.BASE_Y + 149;
        drawPageArrow(graphics, leftPos + 10, arrowY, -1, menu.page() > 0,
                isHovering(8, RitualLibraryMenu.BASE_Y + 146, 14, 17, mouseX, mouseY));
        drawPageArrow(graphics, leftPos + 84, arrowY, 1, menu.page() + 1 < menu.pageCount(),
                isHovering(82, RitualLibraryMenu.BASE_Y + 146, 14, 17, mouseX, mouseY));
        drawPageArrow(graphics, leftPos + 281, arrowY, -1, menu.activePage() > 0,
                isHovering(279, RitualLibraryMenu.BASE_Y + 146, 14, 17, mouseX, mouseY));
        drawPageArrow(graphics, leftPos + 361, arrowY, 1,
                menu.activePage() + 1 < menu.activePageCount(),
                isHovering(359, RitualLibraryMenu.BASE_Y + 146, 14, 17, mouseX, mouseY));
        int sortX = leftPos + SORT_X;
        int sortY = topPos + SORT_Y;
        graphics.fill(sortX, sortY, sortX + SORT_WIDTH, sortY + SORT_HEIGHT, 0xE02A1735);
        graphics.fill(sortX, sortY, sortX + SORT_WIDTH, sortY + 1, 0xFF80549A);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        int baseY = RitualLibraryMenu.BASE_Y;
        graphics.drawString(font, Component.translatable("menu.espiral_arsenal.ritual_library"),
                29, baseY + 10, 0xE9D8FF, false);
        graphics.drawString(font, Component.translatable("menu.espiral_arsenal.active_rituals"),
                279, baseY + 10, 0xE9D8FF, false);
        graphics.drawString(font, Component.translatable("menu.espiral_arsenal.active_count",
                        menu.activeCount(), menu.unlockedCount()),
                287, baseY + 21, 0xBBA7C9, false);
        graphics.drawCenteredString(font, Component.translatable("menu.espiral_arsenal.library_page",
                        menu.page() + 1, menu.pageCount()),
                52, baseY + 150, 0xCDB9DC);
        graphics.drawCenteredString(font, Component.translatable("menu.espiral_arsenal.library_page",
                        menu.activePage() + 1, menu.activePageCount()),
                326, baseY + 150, 0xCDB9DC);
        graphics.drawCenteredString(font, Component.translatable(
                        "menu.espiral_arsenal.ritual_sort_" + menu.sortMode()),
                SORT_X + SORT_WIDTH / 2, SORT_Y + 4, 0xE9D8FF);

        for (int index = RitualLibraryMenu.LIBRARY_START;
             index < RitualLibraryMenu.ACTIVE_START; index++) {
            drawRitualName(graphics, index, 29, 66);
        }
        for (int index = RitualLibraryMenu.ACTIVE_START;
             index < RitualLibraryMenu.PLAYER_START; index++) {
            drawRitualName(graphics, index, 297, 71);
        }

        if (inspectedRitual != null) {
            graphics.drawCenteredString(font,
                    fit(Component.translatable("menu.espiral_arsenal.ritual_version_label",
                            Component.translatable(inspectedVersion.translationKey())), 150),
                    INFO_X + INFO_WIDTH / 2, INFO_Y - 11, 0xE9D8FF);
            drawRitualInformation(graphics, inspectedRitual, inspectedVersion);
        } else {
            Component hint = Component.translatable("menu.espiral_arsenal.ritual_inspect_hint");
            graphics.drawCenteredString(font, hint, INFO_X + INFO_WIDTH / 2,
                    INFO_Y + 38, 0x493421);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        mouseX = virtualMouseX(mouseX);
        mouseY = virtualMouseY(mouseY);
        int baseY = RitualLibraryMenu.BASE_Y;
        if (button == 0 && clickPageButton(mouseX, mouseY, 8, baseY + 146, 14, 17, 0)) return true;
        if (button == 0 && clickPageButton(mouseX, mouseY, 82, baseY + 146, 14, 17, 1)) return true;
        if (button == 0 && clickActivePageButton(mouseX, mouseY, 279, baseY + 146, 14, 17, 2)) return true;
        if (button == 0 && clickActivePageButton(mouseX, mouseY, 359, baseY + 146, 14, 17, 3)) return true;
        if (button == 0 && isHovering(SORT_X, SORT_Y, SORT_WIDTH, SORT_HEIGHT, mouseX, mouseY)) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 4);
            return true;
        }
        if (button == 0) {
            int direction = versionArrowAt(mouseX, mouseY);
            if (direction != 0) {
                if (canSelectVersion(direction)) {
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                            RitualLibraryMenu.versionButtonId(inspectedRitual, direction));
                }
                return true;
            }
        }

        int listSlot = listSlotAt(mouseX, mouseY);
        if (button == 0 && listSlot >= 0) {
            minecraft.gameMode.handleInventoryMouseClick(
                    menu.containerId, listSlot, 0, ClickType.PICKUP, minecraft.player);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        mouseX = virtualMouseX(mouseX);
        mouseY = virtualMouseY(mouseY);
        if (isHovering(2, RitualLibraryMenu.BASE_Y + 29, 101, 119, mouseX, mouseY) && amount != 0.0D) {
            int button = amount > 0.0D ? 0 : 1;
            if ((button == 0 && menu.page() > 0)
                    || (button == 1 && menu.page() + 1 < menu.pageCount())) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
            }
            return true;
        }
        if (isHovering(272, RitualLibraryMenu.BASE_Y + 29, 106, 128, mouseX, mouseY) && amount != 0.0D) {
            int button = amount > 0.0D ? 2 : 3;
            if ((button == 2 && menu.activePage() > 0)
                    || (button == 3 && menu.activePage() + 1 < menu.activePageCount())) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    private boolean clickActivePageButton(double mouseX, double mouseY,
                                          int x, int y, int width, int height, int button) {
        if (!isHovering(x, y, width, height, mouseX, mouseY)) return false;
        if ((button == 2 && menu.activePage() <= 0)
                || (button == 3 && menu.activePage() + 1 >= menu.activePageCount())) return true;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        return true;
    }

    private int versionArrowAt(double mouseX, double mouseY) {
        if (hasAdjacentVersion(-1) && isHovering(VERSION_PREV_X, VERSION_ARROW_Y,
                VERSION_ARROW_WIDTH, VERSION_ARROW_HEIGHT, mouseX, mouseY)) return -1;
        if (hasAdjacentVersion(1) && isHovering(VERSION_NEXT_X, VERSION_ARROW_Y,
                VERSION_ARROW_WIDTH, VERSION_ARROW_HEIGHT, mouseX, mouseY)) return 1;
        return 0;
    }

    private boolean hasAdjacentVersion(int direction) {
        return inspectedRitual != null && RitualVersion.documented(inspectedRitual)
                && inspectedVersion.ordinal() + direction >= 0
                && inspectedVersion.ordinal() + direction < RitualVersion.values().length;
    }

    private Component versionTooltip(int direction) {
        RitualVersion available = RitualVersion.nextAvailable(inspectedRitual, inspectedVersion,
                direction, inspectedPaperCount(), menu.availableCircle());
        RitualVersion target = available != null ? available
                : RitualVersion.byIndex(inspectedVersion.ordinal() + direction);
        if (available != null) return Component.translatable(target.translationKey());
        Component name = Component.translatable(target.translationKey());
        int missingPapers = Math.max(0, target.papers() - inspectedPaperCount());
        if (missingPapers > 0) {
            return Component.translatable("menu.espiral_arsenal.version_papers_missing",
                    name, missingPapers);
        }
        if (target.circle(inspectedRitual) > menu.availableCircle()) {
            return Component.translatable("menu.espiral_arsenal.version_circle_locked",
                    name, target.circle(inspectedRitual));
        }
        return name;
    }

    private int inspectedPaperCount() {
        for (int index = RitualLibraryMenu.LIBRARY_START;
             index < RitualLibraryMenu.PLAYER_START; index++) {
            ItemStack stack = menu.getSlot(index).getItem();
            if (stack.getItem() instanceof RitualPaperItem paper && paper.ritual() == inspectedRitual) {
                return stack.hasTag() ? stack.getTag().getInt("EspiralLibraryPapers") : 0;
            }
        }
        return 0;
    }

    private void drawVersionArrow(GuiGraphics graphics, int x, int y, int direction,
                                  boolean available, boolean hovered) {
        int v = !available ? ARROW_DISABLED_V : hovered ? ARROW_HOVERED_V : ARROW_AVAILABLE_V;
        graphics.blit(BACKGROUND, x, y, direction < 0 ? 19 : 3,
                v, 10, 16, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    private void drawPageArrow(GuiGraphics graphics, int x, int y, int direction,
                               boolean available, boolean hovered) {
        int v = !available ? ARROW_DISABLED_V : hovered ? ARROW_HOVERED_V : ARROW_AVAILABLE_V;
        graphics.blit(BACKGROUND, x, y, direction < 0 ? 51 : 35,
                v + 4, 10, 8, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    private boolean canSelectVersion(int direction) {
        if (inspectedRitual == null || !RitualVersion.documented(inspectedRitual)) return false;
        return RitualVersion.nextAvailable(inspectedRitual, inspectedVersion, direction,
                inspectedPaperCount(), menu.availableCircle()) != null;
    }

    private boolean clickPageButton(double mouseX, double mouseY,
                                    int x, int y, int width, int height, int button) {
        if (!isHovering(x, y, width, height, mouseX, mouseY)) return false;
        if ((button == 0 && menu.page() <= 0)
                || (button == 1 && menu.page() + 1 >= menu.pageCount())) return true;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        return true;
    }

    private void drawListRow(GuiGraphics graphics, int slotIndex, int width, int height,
                             int mouseX, int mouseY) {
        Slot slot = menu.getSlot(slotIndex);
        int x = leftPos + slot.x - 4;
        int y = topPos + slot.y - 2;
        boolean hovered = isHovering(slot.x - 4, slot.y - 2, width, height, mouseX, mouseY);
        ResourceLocation row = hovered && !slot.getItem().isEmpty()
                ? RITUAL_ROW_SELECTED : RITUAL_ROW;
        graphics.blit(row, x, y, width, height, 0, 0, 93, 19, 93, 19);
    }

    private void drawRitualName(GuiGraphics graphics, int slotIndex, int x, int maxWidth) {
        ItemStack stack = menu.getSlot(slotIndex).getItem();
        int y = menu.getSlot(slotIndex).y + 4;
        if (stack.getItem() instanceof RitualPaperItem paper) {
            Component name = Component.translatable(paper.ritual().translationKey());
            int circle = versionFor(stack).circle(paper.ritual());
            int color = circle > menu.availableCircle() ? 0x887991 : paper.ritual().element().rgb();
            graphics.drawString(font, fit(name, maxWidth), x, y, color, false);
        } else if (stack.is(ModItems.LOCKED_SLOT)) {
            graphics.drawString(font,
                    fit(Component.translatable("menu.espiral_arsenal.locked_slot_short"), maxWidth),
                    x, y, 0x75677D, false);
        }
    }

    private void drawRitualInformation(GuiGraphics graphics, RitualDefinition ritual,
                                       dev.espiral.arsenal.system.RitualVersion version) {
        int x = INFO_X;
        int y = INFO_Y;
        int contentY = y + 6;
        ResourceLocation elementIcon = EspiralArsenal.id(
                "textures/gui/ritual_icons/" + ritual.element().id() + ".png");
        graphics.pose().pushPose();
        graphics.pose().translate(x + 66.0F, contentY + 2.0F, 0.0F);
        graphics.pose().scale(0.625F, 0.625F, 1.0F);
        graphics.blit(elementIcon, 0, 0, 0.0F, 0.0F,
                32, 32, 32, 32);
        graphics.pose().popPose();

        String cost = ritual == RitualDefinition.DEFLAGRATION && version !=
                dev.espiral.arsenal.system.RitualVersion.VERDADEIRO
                ? version == dev.espiral.arsenal.system.RitualVersion.DISCENTE ? "2–6" : "1–4"
                : Integer.toString(version.effortCost(ritual));
        Component effort = Component.translatable("menu.espiral_arsenal.ritual_effort", cost);
        Component circle = Component.translatable("menu.espiral_arsenal.circle_value", version.circle(ritual));
        graphics.drawString(font, effort, x + 7, contentY + 2, 0x493421, false);
        graphics.drawString(font, circle, x + INFO_WIDTH - 7 - font.width(circle), contentY + 2,
                version.circle(ritual) > menu.availableCircle() ? 0xA33737 : 0x493421, false);

        Component name = Component.translatable(ritual.translationKey());
        graphics.drawCenteredString(font, fit(name, 136), x + INFO_WIDTH / 2, contentY + 24,
                0x60354F);

        String descriptionKey = "ritual.description.espiral_arsenal." + ritual.id();
        String variantKey = descriptionKey + "." + version.name().toLowerCase(java.util.Locale.ROOT);
        if (net.minecraft.client.resources.language.I18n.exists(variantKey)) descriptionKey = variantKey;
        Component description = Component.translatable(descriptionKey);
        float descriptionScale = 0.8F;
        List<FormattedCharSequence> lines = font.split(description, Math.round(136 / descriptionScale));
        int availableHeight = INFO_HEIGHT - 47;
        while (descriptionScale > 0.56F
                && lines.size() * 9.0F * descriptionScale > availableHeight) {
            descriptionScale -= 0.05F;
            lines = font.split(description, Math.round(136 / descriptionScale));
        }
        int shown = Math.min(lines.size(), Math.max(1,
                (int) Math.floor(availableHeight / (9.0F * descriptionScale))));
        graphics.pose().pushPose();
        graphics.pose().scale(descriptionScale, descriptionScale, 1.0F);
        int scaledX = Math.round((x + 8) / descriptionScale);
        int scaledY = Math.round((contentY + 36) / descriptionScale);
        for (int line = 0; line < shown; line++) {
            graphics.drawString(font, lines.get(line), scaledX, scaledY + line * 9, 0x493421, false);
        }
        graphics.pose().popPose();
    }

    private RitualDefinition ritualAt(double mouseX, double mouseY) {
        int slotIndex = listSlotAt(mouseX, mouseY);
        if (slotIndex < 0) return null;
        ItemStack stack = menu.getSlot(slotIndex).getItem();
        return stack.getItem() instanceof RitualPaperItem paper ? paper.ritual() : null;
    }

    private void updateInspectedRitual(double mouseX, double mouseY) {
        int hoveredSlot = listSlotAt(mouseX, mouseY);
        if (hoveredSlot >= 0) {
            ItemStack stack = menu.getSlot(hoveredSlot).getItem();
            if (stack.getItem() instanceof RitualPaperItem paper) {
                inspectedRitual = paper.ritual();
                inspectedVersion = versionFor(stack);
                return;
            }
        }
        if (inspectedRitual != null) {
            for (int slot = RitualLibraryMenu.LIBRARY_START; slot < RitualLibraryMenu.PLAYER_START; slot++) {
                ItemStack stack = menu.getSlot(slot).getItem();
                if (stack.getItem() instanceof RitualPaperItem paper && paper.ritual() == inspectedRitual) {
                    inspectedVersion = versionFor(stack);
                    return;
                }
            }
        }
        inspectedRitual = null;
        for (int slot = RitualLibraryMenu.LIBRARY_START; slot < RitualLibraryMenu.PLAYER_START; slot++) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (stack.getItem() instanceof RitualPaperItem paper) {
                inspectedRitual = paper.ritual();
                inspectedVersion = versionFor(stack);
                return;
            }
        }
    }

    private RitualVersion versionFor(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains("EspiralLibraryVersion")
                ? RitualVersion.byIndex(
                    stack.getTag().getInt("EspiralLibraryVersion"))
                : RitualVersion.PADRAO;
    }

    private int listSlotAt(double mouseX, double mouseY) {
        for (int index = RitualLibraryMenu.LIBRARY_START;
             index < RitualLibraryMenu.ACTIVE_START; index++) {
            Slot slot = menu.getSlot(index);
            if (isHovering(slot.x - 4, slot.y - 2, 95, 19, mouseX, mouseY)) return index;
        }
        for (int index = RitualLibraryMenu.ACTIVE_START;
             index < RitualLibraryMenu.PLAYER_START; index++) {
            Slot slot = menu.getSlot(index);
            if (isHovering(slot.x - 4, slot.y - 2, 99, 19, mouseX, mouseY)) return index;
        }
        return -1;
    }

    private String fit(Component text, int maxWidth) {
        String value = text.getString();
        if (font.width(value) <= maxWidth) return value;
        String suffix = "…";
        while (!value.isEmpty() && font.width(value + suffix) > maxWidth) {
            value = value.substring(0, value.length() - 1);
        }
        return value + suffix;
    }

    private void updateInterfaceTransform() {
        float horizontal = Math.max(0.25F, (width - 8.0F) / imageWidth);
        float vertical = Math.max(0.25F, (height - 8.0F) / (imageHeight + 20.0F));
        interfaceScale = Math.min(1.0F, Math.min(horizontal, vertical));
        interfaceX = Math.round((width - imageWidth * interfaceScale) * 0.5F);
        interfaceY = Math.round((height - (imageHeight + 20.0F) * interfaceScale) * 0.5F
                + 20.0F * interfaceScale);
    }

    private int virtualMouseX(double mouseX) {
        return Math.round(leftPos + ((float) mouseX - interfaceX) / interfaceScale);
    }

    private int virtualMouseY(double mouseY) {
        return Math.round(topPos + ((float) mouseY - interfaceY) / interfaceScale);
    }
}
