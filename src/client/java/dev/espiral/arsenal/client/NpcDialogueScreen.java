package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.OrderNpcKind;
import dev.espiral.arsenal.menu.NpcDialogueMenu;
import dev.espiral.arsenal.system.NpcDialogueData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

public final class NpcDialogueScreen extends AbstractContainerScreen<NpcDialogueMenu> {
    // Coordinates are in the original 512 x 256 artwork, shared by every NPC.
    private static final int OPTION_X = 158, OPTION_Y = 164, OPTION_STEP = 28;
    private static final int OPTION_WIDTH = 180, OPTION_HEIGHT = 18, VISIBLE_OPTIONS = 3;
    private static final ResourceLocation SCROLL = EspiralArsenal.id("textures/gui/npc/barra_de_rolagem.png");
    private static final ResourceLocation CHOICES = EspiralArsenal.id("textures/gui/npc/choices.png");
    private static final int[] CHOICE_TEXTURE_Y = {158, 187, 217};
    private static final int[] CHOICE_TEXTURE_HEIGHT = {30, 25, 25};
    private record Choice(int action, Component label) {}
    private final List<Choice> choices = new ArrayList<>();
    private float scale;
    private boolean choiceSent;
    private boolean helpPage;
    private int offset;

    public NpcDialogueScreen(NpcDialogueMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override protected void init() {
        scale = Math.min(1.25F, Math.min((width - 16) / 512.0F, (height - 16) / 256.0F));
        imageWidth = Math.round(512 * scale);
        imageHeight = Math.round(256 * scale);
        super.init();
        topPos = height - imageHeight - 8;
        choiceSent = false;
        choices.clear();
        if (helpPage) {
            var labels = NpcDialogueData.helpLabels(menu.kind());
            for (int index = 0; index < labels.size(); index++)
                choices.add(new Choice(10 + index, Component.literal(labels.get(index))));
            choices.add(new Choice(4, Component.literal("Voltar")));
        } else if (!menu.introduced()) {
            choices.add(new Choice(2, talkLabel()));
        } else {
            Component first = Component.translatable("menu.espiral_arsenal.npc_" + menu.kind().id() + "_0");
            if (menu.kind() == OrderNpcKind.VERISSIMO) {
                if (menu.trainingAvailable()) first = Component.translatable("menu.espiral_arsenal.train_with_order")
                        .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD);
                else if (menu.missionAvailable()) first = first.copy().withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD);
            }
            if (menu.kind() == OrderNpcKind.AGATHA && menu.affinityAvailable())
                choices.add(new Choice(3, Component.translatable("menu.espiral_arsenal.transcend_with_order")
                        .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)));
            choices.add(new Choice(0, first));
            if (menu.kind() == OrderNpcKind.VERISSIMO)
                choices.add(new Choice(3, Component.translatable("menu.espiral_arsenal.daily_quests")));
            if (menu.kind() != OrderNpcKind.IVETE_BARISTA) {
                if (menu.kind() != OrderNpcKind.MARCELA)
                    choices.add(new Choice(1, Component.translatable("menu.espiral_arsenal.npc_" + menu.kind().id() + "_1")));
                choices.add(new Choice(2, talkLabel()));
            }
            if (!NpcDialogueData.helpLabels(menu.kind()).isEmpty())
                choices.add(new Choice(4, Component.literal("Informações")));
            if (menu.kind() == OrderNpcKind.AGATHA && !menu.affinityAvailable())
                choices.add(new Choice(3,
                        Component.translatable("menu.espiral_arsenal.transcend_with_order")));
        }
        rebuildOptions();
    }

    private Component talkLabel() {
        return Component.translatable("menu.espiral_arsenal.npc_talk", menu.kind().displayName());
    }

    private void rebuildOptions() {
        clearWidgets();
        offset = Math.max(0, Math.min(offset, Math.max(0, choices.size() - VISIBLE_OPTIONS)));
        for (int row = 0; row < VISIBLE_OPTIONS && offset + row < choices.size(); row++) {
            Choice choice = choices.get(offset + row);
            DialogueButton button = new DialogueButton(row, choice);
            if (choice.action() == 3 && menu.kind() == OrderNpcKind.AGATHA
                    && !menu.affinityAvailable()) button.active = false;
            addRenderableWidget(button);
        }
    }

    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0);
        graphics.pose().scale(scale, scale, 1);
        String layout = menu.kind() == OrderNpcKind.IVETE_BARISTA ? "ivete" : menu.kind().id();
        graphics.blit(EspiralArsenal.id("textures/gui/npc/" + layout + "_dialogue.png"),
                0, 0, 0, 0, 512, 256, 512, 256);
        graphics.drawCenteredString(font, menu.kind().displayName(), 288, 145, 0xFFFFFF);
        if (choices.size() > VISIBLE_OPTIONS) {
            int thumbY = 160 + offset * 70 / (choices.size() - VISIBLE_OPTIONS);
            graphics.blit(SCROLL, 144, thumbY, 0, 0, 7, 7, 7, 7);
        }
        graphics.pose().popPose();
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (choices.size() <= VISIBLE_OPTIONS || delta == 0) return super.mouseScrolled(mouseX, mouseY, delta);
        offset += delta < 0 ? 1 : -1;
        rebuildOptions();
        return true;
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double x = (mouseX - leftPos) / scale, y = (mouseY - topPos) / scale;
        if (button == 0 && choices.size() > VISIBLE_OPTIONS && x >= 142 && x <= 154 && y >= 155 && y <= 242) {
            offset = (int) Math.round((y - 155) / 87 * (choices.size() - VISIBLE_OPTIONS));
            rebuildOptions();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if ((key == 266 || key == 267) && choices.size() > VISIBLE_OPTIONS) {
            offset += key == 267 ? VISIBLE_OPTIONS : -VISIBLE_OPTIONS;
            rebuildOptions();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    private final class DialogueButton extends AbstractButton {
        private final int row;
        private final Choice choice;

        DialogueButton(int row, Choice choice) {
            super(leftPos + Math.round(OPTION_X * scale),
                    topPos + Math.round(CHOICE_TEXTURE_Y[row] * scale),
                    Math.round(185 * scale),
                    Math.round((row < VISIBLE_OPTIONS - 1
                            ? CHOICE_TEXTURE_Y[row + 1] - CHOICE_TEXTURE_Y[row]
                            : CHOICE_TEXTURE_HEIGHT[row]) * scale), choice.label());
            this.row = row;
            this.choice = choice;
        }

        @Override public void onPress() {
            if (choice.action() == 4) {
                helpPage = !helpPage;
                offset = 0;
                init();
                return;
            }
            if (choiceSent || minecraft == null || minecraft.gameMode == null) return;
            choiceSent = true;
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, choice.action());
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput narration) {
            defaultButtonNarrationText(narration);
        }

        @Override public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.pose().pushPose();
            graphics.pose().translate(leftPos, topPos, 0);
            graphics.pose().scale(scale, scale, 1);
            if (active && isHoveredOrFocused()) {
                // The highlight atlas shares the dialogue artwork's coordinates.
                // Draw only this option, before its text, so other choices stay dark.
                int textureY = CHOICE_TEXTURE_Y[row];
                graphics.blit(CHOICES, OPTION_X, textureY, OPTION_X, textureY,
                        185, CHOICE_TEXTURE_HEIGHT[row], 512, 256);
            }
            int y = OPTION_Y + row * OPTION_STEP;
            float textScale = Math.min(1F, 172F / Math.max(1, font.width(getMessage())));
            graphics.pose().translate(OPTION_X + OPTION_WIDTH / 2F, y + (OPTION_HEIGHT - 9 * textScale) / 2F, 0);
            graphics.pose().scale(textScale, textScale, 1);
            graphics.drawCenteredString(font, getMessage(), 0, 0, isHoveredOrFocused() ? 0xFFFFFF : 0xDADADA);
            graphics.pose().popPose();
        }
    }
}
