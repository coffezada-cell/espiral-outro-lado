package dev.espiral.arsenal.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.espiral.arsenal.entity.AberradoEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.joml.Vector3f;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/** Bakes the real client model without a window and checks every cube's UVs and mirroring. */
public final class AberradoModelRegression {
    public static void main(String[] args) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var attributes = AberradoEntity.createAttributes().build();
        require(attributes.getBaseValue(Attributes.MAX_HEALTH) == 110, "health");
        require(attributes.getBaseValue(Attributes.ARMOR) == 20, "armor");
        ModelPart root = AberradoModel.createBodyLayer().bakeRoot();
        new AberradoModel(root);
        require(root.getChild("tronco").hasChild("cabeça"), "head attachment");
        Field field = AberradoModel.class.getDeclaredField("SOURCE");
        field.setAccessible(true);
        var source = (AnimatedBlockbenchModel.Source) field.get(null);
        List<JsonObject> elements = new ArrayList<>();
        for (JsonElement entry : source.data().getAsJsonArray("outliner")) collect(source, entry.getAsJsonObject(), elements);
        int[] checked = {0};
        root.visit(new com.mojang.blaze3d.vertex.PoseStack(), (pose, path, index, cube) -> {
            int number = Integer.parseInt(path.substring(path.lastIndexOf("cube_") + 5));
            JsonObject e = elements.get(number);
            float[] from = vector(e, "from"), to = vector(e, "to"), pivot = vector(e, "origin");
            int u = e.has("uv_offset") ? e.getAsJsonArray("uv_offset").get(0).getAsInt() : 0;
            int v = e.has("uv_offset") ? e.getAsJsonArray("uv_offset").get(1).getAsInt() : 0;
            ModelPart.Cube expected = new ModelPart.Cube(u, v,
                    from[0] - pivot[0], pivot[1] - to[1], from[2] - pivot[2],
                    to[0] - from[0], to[1] - from[1], to[2] - from[2], 0, 0, 0,
                    e.has("mirror_uv") && e.get("mirror_uv").getAsBoolean(), 64, 64,
                    EnumSet.allOf(Direction.class));
            require(signature(cube).equals(signature(expected)), "UV/geometry mismatch: " + number);
            checked[0]++;
        });
        require(checked[0] == 24, "cube count");
        for (String name : List.of("parado", "andando", "correndo", "atacando", "atacando2", "ritual"))
            require(source.animations().containsKey(name), "missing animation: " + name);
        System.out.println("PASS: 24 cubes, UVs/mirroring, head attachment, 6 animations, 110 health and 20 armor");
    }

    private static void collect(AnimatedBlockbenchModel.Source source, JsonObject node, List<JsonObject> result) {
        for (JsonElement child : node.getAsJsonArray("children")) {
            if (child.isJsonObject()) collect(source, child.getAsJsonObject(), result);
            else {
                JsonObject cube = source.elements().get(child.getAsString());
                if (cube != null && (!cube.has("export") || cube.get("export").getAsBoolean())) result.add(cube);
            }
        }
    }

    private static float[] vector(JsonObject cube, String name) {
        var values = cube.getAsJsonArray(name);
        return new float[]{values.get(0).getAsFloat(), values.get(1).getAsFloat(), values.get(2).getAsFloat()};
    }

    private static List<Float> signature(ModelPart.Cube cube) {
        try {
            List<Float> values = new ArrayList<>();
            for (Object polygon : (Object[]) read(cube, "polygons")) {
                Vector3f normal = (Vector3f) read(polygon, "normal");
                values.add(normal.x); values.add(normal.y); values.add(normal.z);
                for (Object vertex : (Object[]) read(polygon, "vertices")) {
                    Vector3f pos = (Vector3f) read(vertex, "pos");
                    values.add(pos.x); values.add(pos.y); values.add(pos.z);
                    values.add((float) read(vertex, "u")); values.add((float) read(vertex, "v"));
                }
            }
            return values;
        } catch (ReflectiveOperationException exception) { throw new AssertionError(exception); }
    }

    private static Object read(Object object, String name) throws ReflectiveOperationException {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    private static void require(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
