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


public final class NexAffinitySelectionScreen extends FullscreenTranscendScreen {
    private final ElementType selected;

    public NexAffinitySelectionScreen() { this(null); }

    private NexAffinitySelectionScreen(ElementType selected) {
        super(Component.translatable("screen.espiral_arsenal.nex_choose_affinity"));
        this.selected = selected;
    }

    private static ResourceLocation texture(String name) {
        return EspiralArsenal.id("textures/gui/transcender/" + name + ".png");
    }

    @Override protected void init() {
        int left = 0;
        int top = 0;
        ElementType[] elements = {ElementType.BLOOD, ElementType.DEATH,
                ElementType.ENERGY, ElementType.KNOWLEDGE};
        for (int index = 0; index < elements.length; index++) {
            ElementType choice = elements[index];
            var icon = new NexTranscendScreen.IconButton(left + new int[]{65, 144, 223, 144}[index], top + new int[]{70, 35, 70, 105}[index],
                    "icone_" + choice.id(), () -> selected == choice, false,
                    Component.translatable(choice.translationKey()),
                    button -> minecraft.setScreen(new NexAffinitySelectionScreen(choice)));
            icon.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable(choice.translationKey())));
            addRenderableWidget(icon);
        }
        if (selected != null) {
            addRenderableWidget(new LayoutButton(left + 25, top + 143, 132, 20, Component.translatable("screen.espiral_arsenal.nex_confirm_affinity"),
                    button -> {
                        FriendlyByteBuf buffer = PacketByteBufs.create();
                        buffer.writeUtf(selected.id(), 24);
                        ClientPlayNetworking.send(ModNetworking.CHOOSE_NEX_AFFINITY, buffer);
                        onClose();
                    }));
            addRenderableWidget(new LayoutButton(left + 163, top + 143, 132, 20, Component.translatable("screen.espiral_arsenal.nex_back"),
                    button -> minecraft.setScreen(new NexAffinitySelectionScreen())));
        }
        fitControls(180);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawBackdrop(graphics, selected == null ? null : texture("transcender_" + selected.id()));
        centeredText(graphics, title, 7, 0xFFE5C9DC);
        if (selected == null) {
            centeredText(graphics, Component.translatable("screen.espiral_arsenal.nex_affinity_subtitle"),
                    164, 0xFFB7ACBC);
        } else {
            centeredText(graphics, Component.translatable(selected.translationKey()), 19, selected.rgb());
            centeredText(graphics, Component.translatable("screen.espiral_arsenal.nex_permanent"),
                    164, 0xFFCFB8C7);
        }
        super.render(graphics, mouseX, mouseY, partialTick);

    }

    @Override public boolean isPauseScreen() { return false; }
}
