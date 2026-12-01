package dev.espiral.arsenal.client;

public final class RitualWheelLayoutRegression {
    public static void main(String[] args) {
        for (int count = 1; count <= 13; count++) {
            var slots = RitualWheelLayout.slots(count);
            require(slots.size() == count, "slot count");
            require(RitualWheelLayout.hoveredIndex(count, 0, 0) == -1, "center deadzone");
            for (int[] viewport : new int[][]{{854, 480}, {640, 360}, {427, 240}, {320, 240}}) {
                var geometry = RitualWheelLayout.geometry(viewport[0], viewport[1]);
                require(geometry.centerY() + geometry.size() / 2 + 16 < viewport[1] - 22, "footer must clear hotbar");
                for (int index = 0; index < count; index++) {
                    var slot = slots.get(index);
                    require(RitualWheelLayout.hoveredIndex(count, geometry.slotX(slot) - geometry.centerX(),
                            geometry.slotY(slot) - geometry.centerY()) == index, "scaled frame/hover positions");
                }
            }
            for (int index = 0; index < count; index++) {
                var slot = slots.get(index);
                require(Math.abs(Math.hypot(slot.x() - 128, slot.y() - 128) - RitualWheelLayout.RADIUS) < .00002,
                        "all icons must share the same circular baseline without integer rounding drift");
                require(slot.x() >= 16 && slot.x() <= 240 && slot.y() >= 16 && slot.y() <= 240, "frame bounds");
                for (double scale : new double[]{1, .71875, .5})
                    require(RitualWheelLayout.hoveredIndex(count, (slot.x() - 128) * scale,
                            (slot.y() - 128) * scale) == index, "mouse/frame alignment at GUI scales");
                for (int other = index + 1; other < count; other++) {
                    var b = slots.get(other);
                    require(Math.hypot(slot.x() - b.x(), slot.y() - b.y()) > RitualWheelLayout.FRAME_SIZE + 2, "frames overlap");
                }
            }
        }
        // Both diamond textures extend up to 17 source pixels from their center.
        double reach = 17.0 * RitualWheelLayout.FRAME_SIZE / 32;
        require(RitualWheelLayout.RADIUS - reach >= 78 && RitualWheelLayout.RADIUS + reach <= 111,
                "highlighted diamond tips must stay within the painted ring outlines");
        require(RitualWheelLayout.slots(0).isEmpty() && RitualWheelLayout.hoveredIndex(0, 100, 0) == -1, "empty loadout");
        require(!RitualWheelLayout.frame(false).equals(RitualWheelLayout.frame(true)), "separate frame textures");
        require(RitualWheelLayout.ICON_SIZE <= RitualWheelLayout.FRAME_SIZE / 2 - 1,
                "square icon corners must stay inside the diamond opening with padding");
        System.out.println("PASS: 1..13 centered rituals, diamond padding, exact circular baseline, no overlap and shared scaled hit testing");
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
