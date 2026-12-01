package dev.espiral.arsenal.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class TooltipText {
    private static final int MAX_LINE_LENGTH = 58;

    private TooltipText() {}

    public static void addWrapped(List<Component> tooltip, String translationKey, ChatFormatting style) {
        addWrapped(tooltip, Component.translatable(translationKey), style);
    }

    public static void addWrapped(List<Component> tooltip, Component text, ChatFormatting style) {
        String[] words = text.getString().trim().split("\\s+");
        StringBuilder line = new StringBuilder();
        for (String word : words) {
            if (line.length() > 0 && line.length() + 1 + word.length() > MAX_LINE_LENGTH) {
                tooltip.add(Component.literal(line.toString()).withStyle(style));
                line.setLength(0);
            }
            if (line.length() > 0) line.append(' ');
            line.append(word);
        }
        if (line.length() > 0) tooltip.add(Component.literal(line.toString()).withStyle(style));
    }
}
