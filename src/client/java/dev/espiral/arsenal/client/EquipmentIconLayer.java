package dev.espiral.arsenal.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;

/** Sample the GUI sprite directly, without the entity shader's directional light or lightmap. */
public final class EquipmentIconLayer extends RenderType {
    // Keep the item vertex layout for vanilla's quad writer and its enchantment pass.
    // The GUI shader reads only position, color and UV0 from that layout.
    public static final RenderType ICON = create("espiral_equipment_icon",
            DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, false,
            CompositeState.builder()
                    .setShaderState(new ShaderStateShard(GameRenderer::getPositionColorTexShader))
                    .setTextureState(BLOCK_SHEET)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .createCompositeState(false));

    private EquipmentIconLayer() {
        super("espiral_equipment_icon", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                256, false, false, () -> {}, () -> {});
    }
}
