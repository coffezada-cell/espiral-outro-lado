package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.ParanormalPower;
import dev.espiral.arsenal.system.SkillDefinition;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

/** Client presentation only. Purchases are validated by the server packet handler. */
public final class NexTranscendScreen extends FullscreenTranscendScreen {
    private record Choice(String kind, String id, Component name) {}
    private final int points;
    private final int nextPointNex;
    private final boolean affinityAvailable;
    private final Set<String> powers;
    private final Set<String> skills;
    private boolean showingSkills;
    private Choice selected;

    public NexTranscendScreen(int points, boolean affinityAvailable,
                              Set<String> powers, Set<String> skills, int nextPointNex) {
        super(Component.literal("Transcender"));
        this.points = points;
        this.nextPointNex = nextPointNex;
        this.affinityAvailable = affinityAvailable;
        this.powers = Set.copyOf(powers);
        this.skills = Set.copyOf(skills);
    }

    private static ResourceLocation texture(String name) {
        return EspiralArsenal.id("textures/gui/transcender/" + name + ".png");
    }


    private void choose(Choice choice) {
        selected = choice;
        rebuildWidgets();
    }

    @Override protected void init() {
        int left = 0;
        int top = 0;
        if (showingSkills) {
            SkillDefinition[] definitions = SkillDefinition.values();
            for (int i = 0; i < definitions.length; i++) {
                SkillDefinition skill = definitions[i];
                boolean owned = skills.contains(skill.id());
                Choice choice = new Choice("skill", skill.id(), Component.translatable(skill.translationKey()));
                IconButton button = new IconButton(left + 51 + (i % 7) * 32, top + 38 + (i / 7) * 32,
                        "option_habilidade", () -> owned || choice.equals(selected), true, choice.name,
                        pressed -> choose(choice));
                button.active = !owned && points > 0;
                button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(choice.name.copy()
                        .append(owned ? " — já adquirida" : " — habilidade permanente")));
                addRenderableWidget(button);
            }
            addRenderableWidget(new LayoutButton(left + 20, top + 183, 80, 20, Component.literal("Voltar"), button -> {
                showingSkills = false; selected = null; rebuildWidgets();
            }));
        } else {
            ElementType[] elements = {ElementType.KNOWLEDGE, ElementType.BLOOD,
                    ElementType.DEATH, ElementType.ENERGY};
            for (int side = 0; side < elements.length; side++) {
                ElementType element = elements[side];
                List<ParanormalPower> definitions = java.util.Arrays.stream(ParanormalPower.values())
                        .filter(power -> power.element() == element).toList();
                for (int i = 0; i < definitions.size(); i++) {
                    ParanormalPower power = definitions.get(i);
                    Choice choice = new Choice("power", power.id(), Component.literal(power.title()));
                    int x = side == 1 ? 20 : side == 2 ? 268 : 88 + i * 36;
                    int y = side == 0 ? 24 : side == 3 ? 168 : 42 + i * 32;
                    boolean owned = powers.contains(power.id());
                    IconButton button = new IconButton(left + x, top + y, "option_" + element.id(),
                            () -> owned || choice.equals(selected), true, choice.name, pressed -> choose(choice));
                    button.active = !owned && points > 0;
                    button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(choice.name.copy()
                            .append("\n" + power.description()).append(owned ? "\nJá adquirido" : "\nCusto: 1 ponto e -5 PE máximo")));
                    addRenderableWidget(button);
                }
            }
            IconButton skillsButton = new IconButton(left + 144, top + 118, "option_habilidade",
                    () -> false, true, Component.literal("Habilidades"), button -> {
                showingSkills = true; selected = null; rebuildWidgets();
            });
            skillsButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Escolher habilidade permanente")));
            addRenderableWidget(skillsButton);
            if (affinityAvailable) {
                LayoutButton affinity = new LayoutButton(left + 128, top + 60, 64, 58,
                        Component.literal("Escolher afinidade"), button -> minecraft.setScreen(new NexAffinitySelectionScreen())) {
                    @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
                        g.pose().pushPose();
                        g.pose().translate(getX(), getY(), 0);
                        g.pose().scale(getWidth() / 80F, getHeight() / 80F, 1);
                        g.blit(texture("icon_transcender"), 0, 0, 0, 0, 80, 80, 80, 80);
                        g.pose().popPose();
                    }
                };
                affinity.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Escolher afinidade")));
                addRenderableWidget(affinity);
            }
        }
        if (selected != null && points > 0) addRenderableWidget(new LayoutButton(left + 210, top + 183, 90, 20, Component.literal("Confirmar"), button -> {
            FriendlyByteBuf packet = PacketByteBufs.create();
            packet.writeUtf(selected.kind, 16);
            packet.writeUtf(selected.id, 64);
            ClientPlayNetworking.send(ModNetworking.CHOOSE_NEX_POWER, packet);
            onClose();
        }));
        fitControls(232);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawBackdrop(graphics, null);
        centeredText(graphics, showingSkills ? Component.literal("Habilidades") : title, 7, 0xFFE5C9DC);
        centeredText(graphics, Component.translatable(nextPointNex < 0
                ? "menu.espiral_arsenal.power_nex_complete" : "menu.espiral_arsenal.next_power_nex",
                nextPointNex), 207, 0xFFFFFFFF);
        centeredText(graphics, Component.literal("Pontos: " + points), 219, 0xFFE5C9DC);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override public boolean isPauseScreen() { return false; }

    static final class IconButton extends LayoutButton {
        private static final int TEXTURE_SIZE = 32;
        private static final int BUTTON_SIZE = 22;
        private static final int CELL_INSET = (TEXTURE_SIZE - BUTTON_SIZE) / 2;
        private final String icon;
        private final BooleanSupplier selected;
        private final boolean activeTexture;

        IconButton(int x, int y, String icon, BooleanSupplier selected, boolean activeTexture,
                   Component label, OnPress onPress) {
            super(x + CELL_INSET, y + CELL_INSET, BUTTON_SIZE, BUTTON_SIZE, label, onPress);
            this.icon = icon;
            this.selected = selected;
            this.activeTexture = activeTexture;
        }

        @Override protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            String suffix = selected.getAsBoolean() && activeTexture ? "_ativo"
                    : isHoveredOrFocused() || selected.getAsBoolean() ? "_select" : "";
            graphics.pose().pushPose();
            graphics.pose().translate(getX(), getY(), 0);
            graphics.pose().scale(getWidth() / (float) TEXTURE_SIZE, getHeight() / (float) TEXTURE_SIZE, 1);
            graphics.blit(texture(icon + suffix), 0, 0, 0, 0,
                    TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE);
            graphics.pose().popPose();
        }
    }
}
