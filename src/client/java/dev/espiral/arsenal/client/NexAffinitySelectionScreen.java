package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.system.ElementType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import java.util.LinkedHashMap;
import java.util.Map;


public final class NexAffinitySelectionScreen extends FullscreenTranscendScreen {
    private static final int DESIGN_HEIGHT = 180;
    private final ElementType selected;
    private final Map<NexTranscendScreen.IconButton, ElementType> affinityButtons = new LinkedHashMap<>();

    public NexAffinitySelectionScreen() { this(null); }

    private NexAffinitySelectionScreen(ElementType selected) {
        super(Component.translatable("screen.espiral_arsenal.nex_choose_affinity"));
        this.selected = selected;
    }

    private static ResourceLocation texture(String name) {
        return EspiralArsenal.id("textures/gui/transcender/" + name + ".png");
    }

    @Override protected void init() {
        affinityButtons.clear();
        int left = 0;
        int top = 0;
        ElementType[] elements = {ElementType.BLOOD, ElementType.DEATH,
                ElementType.ENERGY, ElementType.KNOWLEDGE};
        for (int index = 0; index < elements.length; index++) {
            ElementType choice = elements[index];
            // Keep every control inside the clear center of all four elemental backgrounds.
            var icon = new NexTranscendScreen.IconButton(left + 72 + index * 48, top + 66,
                    "icone_" + choice.id(), () -> selected == choice, false,
                    Component.translatable(choice.translationKey()),
                    button -> minecraft.setScreen(new NexAffinitySelectionScreen(choice)));
            icon.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable(choice.translationKey())));
            addRenderableWidget(icon);
            affinityButtons.put(icon, choice);
        }
        if (selected != null) {
            // The lettering is baked into these textures; scale the whole artwork proportionally.
            addRenderableWidget(new ClassArtButton(left + 82, top + 101, 96, 13, "confirm_bar", Component.translatable("screen.espiral_arsenal.nex_confirm_affinity"),
                    button -> {
                        FriendlyByteBuf buffer = PacketByteBufs.create();
                        buffer.writeUtf(selected.id(), 24);
                        ClientPlayNetworking.send(ModNetworking.CHOOSE_NEX_AFFINITY, buffer);
                        onClose();
                    }));
            addRenderableWidget(new ClassArtButton(left + 198, top + 100, 40, 15, "back_bar", Component.translatable("screen.espiral_arsenal.nex_back"),
                    button -> minecraft.setScreen(new NexAffinitySelectionScreen())));
        }
        fitControls(DESIGN_HEIGHT);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawBackdrop(graphics, selected == null ? null : texture("transcender_" + selected.id()));
        centeredText(graphics, title, 43, 0xFFE5C9DC);
        ElementType preview = previewElement(mouseX, mouseY);
        if (selected != null)
            centeredText(graphics, Component.translatable(selected.translationKey()), 55, selected.rgb());
        if (preview == null) {
            centeredText(graphics, Component.translatable("screen.espiral_arsenal.nex_affinity_subtitle"),
                    121, 0xFFB7ACBC);
        } else {
            benefitLine(graphics, Component.translatable("screen.espiral_arsenal.nex_affinity_ritual_benefit",
                    Component.translatable(preview.translationKey())), 120);
            benefitLine(graphics, Component.translatable("screen.espiral_arsenal.nex_affinity_power_benefit"), 127);
        }
        super.render(graphics, mouseX, mouseY, partialTick);

    }

    private void benefitLine(GuiGraphics graphics, Component text, int designY) {
        float textScale = Math.min(0.70F, 224.0F / Math.max(1, font.width(text)));
        centeredText(graphics, text, designY, 0xFFCFB8C7, textScale);
    }

    private ElementType previewElement(int mouseX, int mouseY) {
        for (var entry : affinityButtons.entrySet())
            if (entry.getKey().isMouseOver(mouseX, mouseY)) return entry.getValue();
        if (minecraft.getLastInputType().isKeyboard())
            for (var entry : affinityButtons.entrySet())
                if (entry.getKey().isFocused()) return entry.getValue();
        return selected;
    }

    private static final class ClassArtButton extends LayoutButton {
        private final ResourceLocation normal;
        private final ResourceLocation hovered;

        ClassArtButton(int x, int y, int width, int height, String art, Component label, OnPress press) {
            super(x, y, width, height, label, press);
            normal = EspiralArsenal.id("textures/gui/class_selection/" + art + ".png");
            hovered = EspiralArsenal.id("textures/gui/class_selection/" + art + "_select.png");
        }

        @Override protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            var texture = active && isHoveredOrFocused() ? hovered : normal;
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1, 1, 1, active ? 1 : 0.45F);
            graphics.pose().pushPose();
            try {
                graphics.pose().translate(getX(), getY(), 0);
                graphics.pose().scale(getWidth(), getHeight(), 1);
                graphics.blit(texture, 0, 0, 0, 0, 1, 1, 1, 1);
            } finally {
                graphics.pose().popPose();
                com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1, 1, 1, 1);
                com.mojang.blaze3d.systems.RenderSystem.disableBlend();
            }
        }
    }

    @Override public boolean isPauseScreen() { return false; }
}
