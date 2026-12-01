package dev.espiral.arsenal.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.system.NexClass;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.EnumMap;
import java.util.Map;

/** Reference layout in a 512 x 288 canvas; all interactive bounds use real screen coordinates. */
public final class NexClassSelectionScreen extends Screen {
    private static final ResourceLocation BACKGROUND = texture("background");
    private static final ResourceLocation TRAINING_TITLE = texture("training_title");
    private static final ResourceLocation SELECTION_DETAILS = texture("selection_details");
    private static final ResourceLocation SELECTED_DETAILS = texture("selected_details");
    private static final ResourceLocation CONFIRM = texture("confirm_bar");
    private static final ResourceLocation CONFIRM_HOVER = texture("confirm_bar_select");
    private static final ResourceLocation BACK = texture("back_bar");
    private static final ResourceLocation BACK_HOVER = texture("back_bar_select");
    private static final long TRANSITION_MS = 260;
    private static final int SEAL_SIZE = 74;
    private static final int[] SPLASH_SIZES = {66, 70, 74, 84};
    private static final Map<NexClass, Art> ART = new EnumMap<>(NexClass.class);
    static {
        ART.put(NexClass.COMBATENTE, new Art(NexClass.COMBATENTE, 142, 152, 173));
        ART.put(NexClass.ESPECIALISTA, new Art(NexClass.ESPECIALISTA, 294, 152, 184));
        ART.put(NexClass.OCULTISTA, new Art(NexClass.OCULTISTA, 219, 97, 144));
    }

    private NexClass selected;
    private long selectedAt;
    private boolean submitted;
    private NexClass hoveredChoice;
    private float scale = 1, originX, originY;
    private Button confirmButton, backButton;

    public NexClassSelectionScreen() { this(null); }

    private NexClassSelectionScreen(NexClass selected) {
        super(Component.translatable("screen.espiral_arsenal.nex_choose_class"));
        this.selected = selected;
        selectedAt = Util.getMillis();
    }

    private static ResourceLocation texture(String name) {
        return EspiralArsenal.id("textures/gui/class_selection/" + name + ".png");
    }

    @Override protected void init() {
        scale = Math.min(width / 512F, height / 288F);
        originX = (width - 512 * scale) / 2;
        originY = (height - 288 * scale) / 2;
        confirmButton = backButton = null;
        if (selected == null) {
            for (NexClass choice : NexClass.values()) addRenderableWidget(new SealButton(choice));
        } else {
            confirmButton = addRenderableWidget(new ArtButton(171, 250, 169, 23,
                    Component.translatable("screen.espiral_arsenal.nex_confirm"), CONFIRM, CONFIRM_HOVER,
                    button -> confirm()));
            backButton = addRenderableWidget(new ArtButton(116, 264, 52, 19,
                    Component.translatable("screen.espiral_arsenal.nex_back"), BACK, BACK_HOVER,
                    button -> back()));
            updateButtons();
        }
    }

    private int x(float value) { return Math.round(originX + value * scale); }
    private int y(float value) { return Math.round(originY + value * scale); }
    private int w(float left, float width) { return Math.max(1, x(left + width) - x(left)); }
    private int h(float top, float height) { return Math.max(1, y(top + height) - y(top)); }

    private void choose(NexClass choice) {
        minecraft.setScreen(new NexClassSelectionScreen(choice));
    }

    private void back() {
        minecraft.setScreen(new NexClassSelectionScreen());
    }

    private void confirm() {
        if (selected == null || submitted || transition() < 1) return;
        submitted = true;
        updateButtons();
        var buffer = PacketByteBufs.create();
        buffer.writeUtf(selected.id(), 24);
        ClientPlayNetworking.send(ModNetworking.CHOOSE_NEX_CLASS, buffer);
        onClose();
    }

    private float transition() {
        return Mth.clamp((Util.getMillis() - selectedAt) / (float) TRANSITION_MS, 0, 1);
    }

    private void updateButtons() {
        boolean ready = !submitted && transition() >= 1;
        if (confirmButton != null) confirmButton.active = ready;
        if (backButton != null) backButton.active = ready;
    }

    @Override public void tick() { updateButtons(); }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && selected != null && !submitted) { back(); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (minecraft.level == null) graphics.fill(0, 0, width, height, 0xFF151318);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.pose().pushPose();
        graphics.pose().translate(originX, originY, 0);
        graphics.pose().scale(scale, scale, 1);
        draw(graphics, BACKGROUND, 0, 0, 512, 288, .55F);
        if (selected == null) {
            draw(graphics, TRAINING_TITLE, 103, 12, 306, 92, 1);
            draw(graphics, SELECTION_DETAILS, 141, 145, 230, 84, 1);
            hoveredChoice = null;
            for (var child : children()) {
                if (child instanceof SealButton seal && (seal.isMouseOver(mouseX, mouseY) || seal.isFocused())) {
                    hoveredChoice = seal.choice;
                    if (seal.isMouseOver(mouseX, mouseY)) break;
                }
            }
            if (hoveredChoice != null) drawClassTitle(graphics, ART.get(hoveredChoice), 236, 1);
        } else {
            float linear = transition();
            float progress = 1 - (float) Math.pow(1 - linear, 3);
            Art art = ART.get(selected);
            draw(graphics, SELECTED_DETAILS, 210, 39, 92, 63, progress);
            float sealX = Mth.lerp(progress, art.x, 219);
            float sealY = Mth.lerp(progress, art.y, 12);
            draw(graphics, art.selected, sealX, sealY, SEAL_SIZE, SEAL_SIZE, 1);
            drawClassTitle(graphics, art, Mth.lerp(progress, 236, 109), 1);
            drawDescription(graphics, Math.max(0, (linear - .25F) / .75F));
        }
        graphics.pose().popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        super.render(graphics, mouseX, mouseY, partialTick);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    private void drawClassTitle(GuiGraphics graphics, Art art, float top, float alpha) {
        float width = art.titleWidth * 1.1F;
        draw(graphics, art.title, (512 - width) / 2, top, width, 24, alpha);
    }

    private void drawDescription(GuiGraphics graphics, float alpha) {
        if (alpha < .02F) return;
        graphics.pose().pushPose();
        graphics.pose().translate(123, 153, 0);
        graphics.pose().scale(1.1F, 1.1F, 1);
        int color = ((int) (255 * alpha) << 24) | 0xFFFFFF;
        int lineY = 0;
        for (int i = 1; i <= 5; i++) {
            Component line = Component.literal("• ").append(Component.translatable(
                    "class.detail.espiral_arsenal." + selected.id() + "." + i));
            for (var wrapped : font.split(line, 252)) {
                graphics.drawString(font, wrapped, 0, lineY, color, false);
                lineY += 12;
            }
        }
        graphics.pose().popPose();
    }

    /** Original bitmaps are never modified. Scale and opacity only affect this draw call. */
    private static void draw(GuiGraphics graphics, ResourceLocation texture, float x, float y,
                             float width, float height, float alpha) {
        if (alpha <= 0) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(width, height, 1);
        RenderSystem.setShaderColor(1, 1, 1, alpha);
        graphics.blit(texture, 0, 0, 0, 0, 1, 1, 1, 1);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        graphics.pose().popPose();
    }

    private final class SealButton extends Button {
        final NexClass choice;
        final Art art;
        private boolean wasHovered;
        private long hoverStarted;
        SealButton(NexClass choice) {
            super(x(ART.get(choice).x), y(ART.get(choice).y),
                    w(ART.get(choice).x, SEAL_SIZE), h(ART.get(choice).y, SEAL_SIZE),
                    Component.translatable("class.espiral_arsenal." + choice.id()),
                    button -> choose(choice), DEFAULT_NARRATION);
            this.choice = choice;
            art = ART.get(choice);
        }
        @Override public boolean isMouseOver(double mouseX, double mouseY) {
            double dx = (mouseX - getX() - width / 2D) / (width / 2D);
            double dy = (mouseY - getY() - height / 2D) / (height / 2D);
            return visible && dx * dx + dy * dy <= 1;
        }
        @Override protected boolean clicked(double mouseX, double mouseY) { return active && isMouseOver(mouseX, mouseY); }
        @Override protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean hovered = hoveredChoice == choice;
            if (hovered && !wasHovered) hoverStarted = Util.getMillis();
            wasHovered = hovered;
            long elapsed = Util.getMillis() - hoverStarted;
            ResourceLocation icon = hovered && elapsed < 280 ? art.pulse[Math.min(3, (int) (elapsed / 70))]
                    : hovered ? art.selected : art.normal;
            draw(graphics, icon, getX(), getY(), width, height, 1);
            if (hovered && elapsed < 280) {
                int frame = Math.min(3, (int) (elapsed / 70));
                float diameter = width * SPLASH_SIZES[frame] / 64F;
                draw(graphics, art.splash[frame], getX() + (width - diameter) / 2,
                        getY() + (height - diameter) / 2, diameter, diameter, 1 - elapsed / 280F);
            }
        }
    }

    private final class ArtButton extends Button {
        private final ResourceLocation normal, hover;
        ArtButton(int designX, int designY, int designW, int designH, Component label,
                  ResourceLocation normal, ResourceLocation hover, OnPress press) {
            super(x(designX), y(designY), w(designX, designW), h(designY, designH), label, press, DEFAULT_NARRATION);
            this.normal = normal; this.hover = hover;
        }
        @Override protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            draw(graphics, active && isHoveredOrFocused() ? hover : normal,
                    getX(), getY(), width, height, Math.max(.15F, transition()));
        }
    }

    private static final class Art {
        final int x, y, titleWidth;
        final ResourceLocation normal, selected, title;
        final ResourceLocation[] pulse = new ResourceLocation[4], splash = new ResourceLocation[4];
        Art(NexClass choice, int x, int y, int titleWidth) {
            this.x = x; this.y = y; this.titleWidth = titleWidth;
            normal = texture(choice.id() + "_selo");
            selected = texture(choice.id() + "_selo_select");
            title = texture(choice.id() + "_title");
            for (int i = 0; i < 4; i++) {
                pulse[i] = texture("seal_" + choice.id() + i);
                splash[i] = texture(choice.id() + "_splash" + i);
            }
        }
    }

    @Override public boolean isPauseScreen() { return false; }
}
