package dev.espiral.arsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.espiral.arsenal.EspiralArsenal;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.joml.Matrix4f;

import java.util.Map;

public final class ElementalMapMarkerRenderer {
    private static final Map<String, ResourceLocation> ICONS = Map.of(
            "conhecimento", EspiralArsenal.id("textures/map/marker_conhecimento.png"),
            "energia", EspiralArsenal.id("textures/map/marker_energia.png"),
            "morte", EspiralArsenal.id("textures/map/marker_morte.png"),
            "sangue", EspiralArsenal.id("textures/map/marker_sangue.png"));

    private ElementalMapMarkerRenderer() {}

    public static void render(PoseStack pose, MultiBufferSource buffers, MapItemSavedData map,
                              boolean inFrame, int packedLight) {
        for (MapDecoration decoration : map.getDecorations()) {
            if (inFrame && !decoration.renderOnFrame()) continue;
            String element = elementOf(decoration.getName());
            ResourceLocation texture = ICONS.get(element);
            if (texture == null) continue;

            float centerX = 64.0F + decoration.getX() / 2.0F;
            float centerY = 64.0F + decoration.getY() / 2.0F;
            float halfSize = element.equals("energia") ? 5.0F : 4.0F;
            float left = centerX - halfSize;
            float top = centerY - halfSize;
            float right = centerX + halfSize;
            float bottom = centerY + halfSize;
            Matrix4f matrix = pose.last().pose();
            VertexConsumer vertices = buffers.getBuffer(RenderType.textSeeThrough(texture));
            vertex(vertices, matrix, left, bottom, 0.0F, 1.0F, packedLight);
            vertex(vertices, matrix, right, bottom, 1.0F, 1.0F, packedLight);
            vertex(vertices, matrix, right, top, 1.0F, 0.0F, packedLight);
            vertex(vertices, matrix, left, top, 0.0F, 0.0F, packedLight);
        }
    }

    private static String elementOf(Component name) {
        if (name != null && name.getContents() instanceof TranslatableContents translated) {
            String prefix = "map.espiral_arsenal.marker.";
            if (translated.getKey().startsWith(prefix)) {
                return translated.getKey().substring(prefix.length());
            }
        }
        return "";
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, float x, float y,
                               float u, float v, int packedLight) {
        consumer.vertex(matrix, x, y, -0.05F).color(255, 255, 255, 255)
                .uv(u, v).uv2(packedLight).endVertex();
    }
}
