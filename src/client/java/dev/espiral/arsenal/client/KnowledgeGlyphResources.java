package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import net.minecraft.resources.ResourceLocation;

/** Resource identifiers only; no ritual or particle behavior is implied by the art. */
public final class KnowledgeGlyphResources {
    public static final int GLYPH_COUNT = 26;
    public static final ResourceLocation ALPHABET = EspiralArsenal.id(
            "textures/gui/knowledge/alfabeto_de_conhecimento.png");

    private KnowledgeGlyphResources() {}

    public static ResourceLocation sigil(int index) {
        if (index < 0 || index >= GLYPH_COUNT)
            throw new IllegalArgumentException("Sigil index must be between 0 and 25: " + index);
        return EspiralArsenal.id("textures/particle/knowledge_sigils/sigil_" + index + ".png");
    }
}
