package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.item.AmmoModification;
import dev.espiral.arsenal.menu.UpgradeBenchMenu;
import dev.espiral.arsenal.system.CurseType;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.ModificationType;
import dev.espiral.arsenal.system.WeaponData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class UpgradeBenchScreen extends AbstractContainerScreen<UpgradeBenchMenu> {
    private static final ResourceLocation MODIFICATION_BACKGROUND =
            EspiralArsenal.id("textures/gui/modification_hud.png");
    private static final ResourceLocation CURSE_BACKGROUND =
            EspiralArsenal.id("textures/gui/curse_hud.png");
    private static final ResourceLocation MODIFICATION_BAR =
            EspiralArsenal.id("textures/gui/barra_mod.png");
    private static final ResourceLocation MODIFICATION_BAR_SELECTED =
            EspiralArsenal.id("textures/gui/barra_mod_select.png");
    private static final ResourceLocation MODIFICATION_PAPER_ICON =
            EspiralArsenal.id("textures/item/papeis_habilidade.png");
    private static final int TEXTURE_SIZE = 256;
    private static final int IMAGE_WIDTH = 176;
    private static final int IMAGE_HEIGHT = 166;

    private static final int MOD_LIST_X = 59;
    private static final int MOD_LIST_Y = 13;
    private static final int MOD_LIST_WIDTH = 104;
    private static final int MOD_ROW_HEIGHT = 19;
    private static final int VISIBLE_MODIFICATIONS = 3;
    private static final int SCROLL_X = 164;
    private static final int SCROLL_Y = 14;
    private static final int SCROLL_WIDTH = 7;
    private static final int SCROLL_HEIGHT = 56;
    private static final int SCROLL_THUMB_HEIGHT = 13;

    private static final int CURSE_LIST_X = 59;
    private static final int CURSE_LIST_Y = 13;
    private static final int CURSE_LIST_WIDTH = 104;
    private static final int CURSE_ROW_HEIGHT = 19;
    private static final int VISIBLE_CURSES = 3;

    private int modificationScroll;
    private int curseScroll;
    private boolean draggingModificationScroll;

    public UpgradeBenchScreen(UpgradeBenchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = IMAGE_WIDTH;
        imageHeight = IMAGE_HEIGHT;
        titleLabelY = 1000;
        inventoryLabelY = 1000;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        renderOptionTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        ResourceLocation texture = menu.isModificationBench()
                ? MODIFICATION_BACKGROUND : CURSE_BACKGROUND;
        graphics.blit(texture, leftPos, topPos, 0.0F, 0.0F,
                IMAGE_WIDTH, IMAGE_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);

        if (menu.isModificationBench()) {
            drawModificationOptions(graphics, mouseX, mouseY);
        } else drawCurseOptions(graphics, mouseX, mouseY);
    }

    private void drawModificationOptions(GuiGraphics graphics, int mouseX, int mouseY) {
        ItemStack weapon = menu.weapon();
        List<ModificationType> values = modificationOptions();
        modificationScroll = Math.min(modificationScroll, maximumModificationScroll());
        for (int row = 0; row < VISIBLE_MODIFICATIONS; row++) {
            int index = modificationScroll + row;
            if (index >= values.size()) break;
            ModificationType type = values.get(index);
            int y = MOD_LIST_Y + row * MOD_ROW_HEIGHT;
            boolean hovered = isHovering(MOD_LIST_X, y, MOD_LIST_WIDTH, MOD_ROW_HEIGHT, mouseX, mouseY);
            graphics.blit(hovered ? MODIFICATION_BAR_SELECTED : MODIFICATION_BAR,
                    leftPos + MOD_LIST_X, topPos + y,
                    0.0F, 0.0F, MOD_LIST_WIDTH, 19, MOD_LIST_WIDTH, 19);
            graphics.blit(MODIFICATION_PAPER_ICON,
                    leftPos + MOD_LIST_X + 2, topPos + y + 1,
                    0.0F, 0.0F, 16, 16, 16, 16);
            boolean available = !weapon.isEmpty() && WeaponData.canAddModification(weapon, type);
            int color = available ? 0xFFF7F0D8 : weapon.isEmpty() ? 0xFFC9BE9E : 0xFF777368;
            drawScaledString(graphics, Component.translatable(type.translationKey()),
                    MOD_LIST_X + 20, y + 5, 0.84F, color, MOD_LIST_WIDTH - 23);
        }

        int thumbTravel = SCROLL_HEIGHT - SCROLL_THUMB_HEIGHT;
        int thumbY = SCROLL_Y + (maximumModificationScroll() == 0 ? 0
                : Math.round(thumbTravel * modificationScroll / (float) maximumModificationScroll()));
        graphics.fill(leftPos + SCROLL_X + 1, topPos + thumbY,
                leftPos + SCROLL_X + SCROLL_WIDTH - 1, topPos + thumbY + SCROLL_THUMB_HEIGHT,
                0xFFD7D1C3);
        graphics.fill(leftPos + SCROLL_X + 2, topPos + thumbY + 1,
                leftPos + SCROLL_X + SCROLL_WIDTH - 2, topPos + thumbY + SCROLL_THUMB_HEIGHT - 1,
                0xFF777164);
    }

    private void drawCurseOptions(GuiGraphics graphics, int mouseX, int mouseY) {
        ElementType element = menu.selectedElement();
        if (element == null) {
            drawScaledString(graphics,
                    Component.translatable("menu.espiral_arsenal.insert_element_flask"),
                    8, 8, 0.75F, 0xFFB9A6C8, 160);
            return;
        }

        List<CurseType> curses = menu.availableCurses();
        curseScroll = Math.min(curseScroll, maximumCurseScroll(curses));
        for (int index = 0; index < VISIBLE_CURSES; index++) {
            int curseIndex = curseScroll + index;
            if (curseIndex >= curses.size()) break;
            int y = CURSE_LIST_Y + index * CURSE_ROW_HEIGHT;
            boolean hovered = isHovering(CURSE_LIST_X, y,
                    CURSE_LIST_WIDTH, CURSE_ROW_HEIGHT - 1, mouseX, mouseY);
            ResourceLocation bar = hovered ? MODIFICATION_BAR_SELECTED
                    : EspiralArsenal.id("textures/gui/barra_" + element.id() + ".png");
            graphics.blit(bar, leftPos + CURSE_LIST_X, topPos + y,
                    0.0F, 0.0F, CURSE_LIST_WIDTH, CURSE_ROW_HEIGHT, CURSE_LIST_WIDTH, CURSE_ROW_HEIGHT);
            CurseType type = curses.get(curseIndex);
            boolean available = !menu.weapon().isEmpty() && WeaponData.canAddCurse(menu.weapon(), type);
            int color = available ? 0xFF26132E : 0xFF3E2A48;
            drawCenteredScaledString(graphics, Component.translatable(type.translationKey()),
                    CURSE_LIST_X, y + 5, CURSE_LIST_WIDTH, 0.78F, color, CURSE_LIST_WIDTH - 8);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && menu.isModificationBench()) {
            if (isHovering(SCROLL_X, SCROLL_Y, SCROLL_WIDTH, SCROLL_HEIGHT, mouseX, mouseY)) {
                draggingModificationScroll = true;
                updateModificationScroll(mouseY);
                return true;
            }
            int row = rowAt(mouseX, mouseY, MOD_LIST_X, MOD_LIST_Y,
                    MOD_LIST_WIDTH, MOD_ROW_HEIGHT, VISIBLE_MODIFICATIONS);
            int index = row < 0 ? -1 : modificationScroll + row;
            List<ModificationType> options = modificationOptions();
            if (index >= 0 && index < options.size()) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                        options.get(index).ordinal());
                return true;
            }
        } else if (button == 0) {
            List<CurseType> curses = menu.availableCurses();
            int index = rowAt(mouseX, mouseY, CURSE_LIST_X, CURSE_LIST_Y,
                    CURSE_LIST_WIDTH, CURSE_ROW_HEIGHT, Math.min(VISIBLE_CURSES, curses.size()));
            int curseIndex = index < 0 ? -1 : curseScroll + index;
            if (curseIndex >= 0 && curseIndex < curses.size()) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                        curses.get(curseIndex).ordinal());
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (menu.isModificationBench() && amount != 0.0D
                && isHovering(MOD_LIST_X, MOD_LIST_Y, MOD_LIST_WIDTH + SCROLL_WIDTH + 1,
                MOD_ROW_HEIGHT * VISIBLE_MODIFICATIONS, mouseX, mouseY)) {
            modificationScroll = Math.max(0, Math.min(maximumModificationScroll(),
                    modificationScroll + (amount < 0.0D ? 1 : -1)));
            return true;
        }
        if (menu.kind() == UpgradeBenchMenu.Kind.CURSE && amount != 0.0D
                && isHovering(CURSE_LIST_X, CURSE_LIST_Y, CURSE_LIST_WIDTH,
                CURSE_ROW_HEIGHT * VISIBLE_CURSES, mouseX, mouseY)) {
            List<CurseType> curses = menu.availableCurses();
            curseScroll = Math.max(0, Math.min(maximumCurseScroll(curses),
                    curseScroll + (amount < 0.0D ? 1 : -1)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0 && draggingModificationScroll) {
            updateModificationScroll(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && draggingModificationScroll) {
            draggingModificationScroll = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void renderOptionTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (menu.isModificationBench()) {
            int row = rowAt(mouseX, mouseY, MOD_LIST_X, MOD_LIST_Y,
                    MOD_LIST_WIDTH, MOD_ROW_HEIGHT, VISIBLE_MODIFICATIONS);
            int index = row < 0 ? -1 : modificationScroll + row;
            List<ModificationType> options = modificationOptions();
            if (index < 0 || index >= options.size()) return;
            ModificationType type = options.get(index);
            renderWrappedTooltip(graphics, List.of(
                    Component.translatable(type.translationKey()),
                    Component.translatable("modification.description.espiral_arsenal." + type.id()),
                    Component.translatable(AmmoModification.isAmmo(menu.weapon())
                            ? "menu.espiral_arsenal.ammo_cost" : "menu.espiral_arsenal.modification_cost_short")
            ), mouseX, mouseY);
            return;
        }

        List<CurseType> curses = menu.availableCurses();
        int index = rowAt(mouseX, mouseY, CURSE_LIST_X, CURSE_LIST_Y,
                CURSE_LIST_WIDTH, CURSE_ROW_HEIGHT, Math.min(VISIBLE_CURSES, curses.size()));
        int curseIndex = index < 0 ? -1 : curseScroll + index;
        if (curseIndex < 0 || curseIndex >= curses.size()) return;
        CurseType type = curses.get(curseIndex);
        renderWrappedTooltip(graphics, List.of(
                Component.translatable(type.translationKey()),
                Component.translatable("curse.description.espiral_arsenal." + type.id()),
                Component.translatable("menu.espiral_arsenal.curse_cost_short")
        ), mouseX, mouseY);
    }

    private int maximumModificationScroll() {
        return Math.max(0, modificationOptions().size() - VISIBLE_MODIFICATIONS);
    }

    private int maximumCurseScroll(List<CurseType> curses) {
        return Math.max(0, curses.size() - VISIBLE_CURSES);
    }

    private boolean showModification(ItemStack weapon, ModificationType type) {
        if (menu.kind() == UpgradeBenchMenu.Kind.MELEE_MODIFICATION) {
            if (!weapon.isEmpty()) return WeaponData.isModificationTarget(weapon, type);
            return switch (type) {
                case DANGEROUS, BALANCED, PRECISE, LETHAL -> true;
                default -> false;
            };
        }
        if (AmmoModification.isAmmo(weapon) || type == ModificationType.SAW_BARREL)
            return WeaponData.isModificationTarget(weapon, type);
        return AmmoModification.from(type) == null;
    }

    private List<ModificationType> modificationOptions() {
        ItemStack weapon = menu.weapon();
        return java.util.Arrays.stream(ModificationType.values())
                .filter(type -> showModification(weapon, type))
                .sorted(Comparator.comparingInt((ModificationType type) ->
                                !weapon.isEmpty() && WeaponData.canAddModification(weapon, type) ? 0 : 1)
                        .thenComparing(type -> Component.translatable(type.translationKey())
                                .getString(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private void updateModificationScroll(double mouseY) {
        int maximum = maximumModificationScroll();
        if (maximum == 0) {
            modificationScroll = 0;
            return;
        }
        double localY = mouseY - topPos - SCROLL_Y - SCROLL_THUMB_HEIGHT / 2.0D;
        double range = SCROLL_HEIGHT - SCROLL_THUMB_HEIGHT;
        modificationScroll = Math.max(0, Math.min(maximum,
                (int) Math.round(localY / range * maximum)));
    }

    private int rowAt(double mouseX, double mouseY, int x, int y,
                      int width, int rowHeight, int count) {
        for (int index = 0; index < count; index++) {
            if (isHovering(x, y + index * rowHeight, width, rowHeight - 1, mouseX, mouseY)) {
                return index;
            }
        }
        return -1;
    }

    private void drawScaledString(GuiGraphics graphics, Component text,
                                  int x, int y, float scale, int color, int maxWidth) {
        String fitted = fit(text.getString(), Math.round(maxWidth / scale));
        graphics.pose().pushPose();
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, fitted,
                Math.round((leftPos + x) / scale), Math.round((topPos + y) / scale), color, false);
        graphics.pose().popPose();
    }

    private void drawCenteredScaledString(GuiGraphics graphics, Component text,
                                          int x, int y, int areaWidth, float scale,
                                          int color, int maxWidth) {
        String fitted = fit(text.getString(), Math.round(maxWidth / scale));
        int textX = x + Math.round((areaWidth - font.width(fitted) * scale) / 2.0F);
        drawScaledString(graphics, Component.literal(fitted), textX, y, scale, color, maxWidth);
    }

    private void renderWrappedTooltip(GuiGraphics graphics, List<Component> components,
                                      int mouseX, int mouseY) {
        int maximumWidth = Math.max(96, Math.min(220, width - 24));
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (Component component : components) {
            lines.addAll(font.split(component, maximumWidth));
        }
        graphics.renderTooltip(font, lines, mouseX, mouseY);
    }

    private String fit(String value, int maxWidth) {
        if (font.width(value) <= maxWidth) return value;
        while (!value.isEmpty() && font.width(value + "…") > maxWidth) {
            value = value.substring(0, value.length() - 1);
        }
        return value + "…";
    }
}
