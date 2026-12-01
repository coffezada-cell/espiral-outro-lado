package dev.espiral.arsenal.system;

import net.minecraft.ChatFormatting;
import org.jetbrains.annotations.Nullable;

public enum ElementType {
    BLOOD("sangue", ChatFormatting.DARK_RED, 0xA30D18),
    DEATH("morte", ChatFormatting.DARK_GRAY, 0x3B3C45),
    ENERGY("energia", ChatFormatting.LIGHT_PURPLE, 0xB535F2),
    KNOWLEDGE("conhecimento", ChatFormatting.GOLD, 0xE9AE25),
    FEAR("medo", ChatFormatting.DARK_PURPLE, 0x512069);

    private final String id;
    private final ChatFormatting color;
    private final int rgb;

    ElementType(String id, ChatFormatting color, int rgb) {
        this.id = id;
        this.color = color;
        this.rgb = rgb;
    }

    public String id() { return id; }
    public ChatFormatting color() { return color; }
    public int rgb() { return rgb; }
    public String translationKey() { return "element.espiral_arsenal." + id; }

    public boolean conflictsWith(ElementType other) {
        if (other == null || this == FEAR || other == FEAR || this == other) return false;
        return (this == BLOOD && other == KNOWLEDGE) || (this == KNOWLEDGE && other == BLOOD)
                || (this == KNOWLEDGE && other == ENERGY) || (this == ENERGY && other == KNOWLEDGE)
                || (this == ENERGY && other == DEATH) || (this == DEATH && other == ENERGY)
                || (this == DEATH && other == BLOOD) || (this == BLOOD && other == DEATH);
    }

    public static ElementType byId(String id) {
        ElementType result = findById(id);
        return result == null ? KNOWLEDGE : result;
    }

    @Nullable
    public static ElementType findById(String id) {
        for (ElementType value : values()) if (value.id.equals(id)) return value;
        return null;
    }
}
