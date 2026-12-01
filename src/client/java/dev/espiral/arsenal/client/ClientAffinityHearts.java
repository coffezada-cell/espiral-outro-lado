package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.system.ElementType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** Local player's server-confirmed affinity. Textures are allocated once, never per heart/frame. */
public final class ClientAffinityHearts {
    private static final Map<ElementType, ResourceLocation[]> TEXTURES = new EnumMap<>(ElementType.class);
    private static ElementType affinity;

    static {
        for (ElementType element : ElementType.values()) {
            if (element == ElementType.FEAR) continue;
            TEXTURES.put(element, new ResourceLocation[]{
                    EspiralArsenal.id("textures/gui/hearts/" + element.id() + "_full.png"),
                    EspiralArsenal.id("textures/gui/hearts/" + element.id() + "_half.png")});
        }
    }

    private ClientAffinityHearts() {}

    public static void update(@Nullable ElementType element) {
        affinity = element == ElementType.FEAR ? null : element;
    }

    @Nullable public static ElementType affinity() { return affinity; }

    @Nullable public static ResourceLocation texture(boolean half) {
        ResourceLocation[] textures = affinity == null ? null : TEXTURES.get(affinity);
        return textures == null ? null : textures[half ? 1 : 0];
    }
}
