package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.stream.IntStream;

/** Shared rendering/hit-test geometry, starting at the top and moving clockwise. */
final class RitualWheelLayout {
    static final int SIZE = 256;
    static final int CENTER = SIZE / 2;
    // The clear band of the 256px artwork spans radii 80 to 109.
    static final float RADIUS = 94.5F;
    static final int FRAME_SIZE = 30;
    static final int ICON_SIZE = 14;
    private static final ResourceLocation WHEEL = EspiralArsenal.id("textures/gui/ritual_wheel/ritual_wheel.png");
    private static final ResourceLocation OPTION = EspiralArsenal.id("textures/gui/ritual_wheel/ritual_wheel_option.png");
    private static final ResourceLocation SELECTED = EspiralArsenal.id("textures/gui/ritual_wheel/ritual_wheel_select.png");
    // All valid loadouts fit within thirteen slots. Cache a bounded range for compatibility.
    private static final List<List<Slot>> SLOTS = IntStream.rangeClosed(0, 64)
            .mapToObj(count -> IntStream.range(0, count).mapToObj(index -> {
                double angle = -Math.PI / 2 + index * Math.PI * 2 / count;
                return new Slot(CENTER + (float) (Math.cos(angle) * RADIUS),
                        CENTER + (float) (Math.sin(angle) * RADIUS));
            }).toList()).toList();

    private RitualWheelLayout() {}

    static List<Slot> slots(int count) {
        return count > 0 && count < SLOTS.size() ? SLOTS.get(count) : List.of();
    }

    static int hoveredIndex(int count, double dx, double dy) {
        if (dx * dx + dy * dy < 18 * 18) return -1;
        var slots = slots(count);
        int hovered = -1;
        double bestDirection = -Double.MAX_VALUE;
        for (int index = 0; index < slots.size(); index++) {
            Slot slot = slots.get(index);
            double slotX = slot.x() - CENTER;
            double slotY = slot.y() - CENTER;
            double direction = (dx * slotX + dy * slotY) / Math.hypot(slotX, slotY);
            if (direction > bestDirection) { bestDirection = direction; hovered = index; }
        }
        return hovered;
    }

    static ResourceLocation texture() { return WHEEL; }
    static ResourceLocation frame(boolean selected) { return selected ? SELECTED : OPTION; }

    static Geometry geometry(int width, int height) {
        float scale = Math.max(0.1F, Math.min(1.0F, Math.min((width - 24.0F) / SIZE, (height - 80.0F) / SIZE)));
        int size = Math.round(SIZE * scale);
        return new Geometry(width / 2, height / 2 - 12, size, size / (float) SIZE);
    }

    record Geometry(int centerX, int centerY, int size, float scale) {
        double slotX(Slot slot) { return centerX + (slot.x - CENTER) * scale; }
        double slotY(Slot slot) { return centerY + (slot.y - CENTER) * scale; }
    }
    record Slot(float x, float y) {}
}
