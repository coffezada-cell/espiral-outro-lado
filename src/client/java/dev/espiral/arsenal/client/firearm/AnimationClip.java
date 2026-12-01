package dev.espiral.arsenal.client.firearm;

import com.google.gson.*;
import org.joml.Vector3f;
import java.util.*;

/** Immutable Blockbench keyframes. No entity/world references are retained. */
public final class AnimationClip {
    public record Key(float time, Vector3f value, String interpolation, Vector3f leftTime,
                      Vector3f rightTime, Vector3f leftValue, Vector3f rightValue) {}
    private final String name;
    private final float length;
    private final boolean loop;
    private final Map<String, Map<String, List<Key>>> bones;

    private AnimationClip(String name, float length, boolean loop, Map<String, Map<String, List<Key>>> bones) {
        this.name = name; this.length = Math.max(.001F, length); this.loop = loop; this.bones = Map.copyOf(bones);
    }
    public String name() { return name; }
    public float length() { return length; }
    public Set<String> bones() { return bones.keySet(); }
    public boolean hasChannel(String bone, String channel) { return bones.getOrDefault(bone, Map.of()).containsKey(channel); }
    public static AnimationClip parse(JsonObject json) {
        Map<String, Map<String, List<Key>>> bones = new HashMap<>();
        var animators = json.getAsJsonObject("animators");
        if (animators != null) for (var entry : animators.entrySet()) {
            var animator = entry.getValue().getAsJsonObject();
            if (!animator.has("keyframes")) continue;
            Map<String, List<Key>> channels = new HashMap<>();
            for (JsonElement element : animator.getAsJsonArray("keyframes")) {
                JsonObject frame = element.getAsJsonObject();
                String channel = frame.get("channel").getAsString();
                if (!Set.of("position", "rotation", "scale").contains(channel)) continue;
                var points = frame.getAsJsonArray("data_points");
                if (points == null || points.isEmpty()) continue;
                channels.computeIfAbsent(channel, ignored -> new ArrayList<>()).add(new Key(number(frame.get("time"), 0),
                        vector(points.get(0).getAsJsonObject(), channel.equals("scale") ? 1 : 0),
                        frame.has("interpolation") ? frame.get("interpolation").getAsString() : "linear",
                        vector(frame.getAsJsonArray("bezier_left_time"), -.1F),
                        vector(frame.getAsJsonArray("bezier_right_time"), .1F),
                        vector(frame.getAsJsonArray("bezier_left_value"), 0),
                        vector(frame.getAsJsonArray("bezier_right_value"), 0)));
            }
            channels.replaceAll((key, values) -> values.stream().sorted(Comparator.comparingDouble(Key::time)).toList());
            bones.put(entry.getKey(), Map.copyOf(channels));
        }
        return new AnimationClip(json.get("name").getAsString(), number(json.get("length"), 1),
                json.has("loop") && json.get("loop").getAsString().equals("loop"), bones);
    }
    public Vector3f sample(String bone, String channel, float seconds) {
        float fallback = channel.equals("scale") ? 1 : 0;
        List<Key> frames = bones.getOrDefault(bone, Map.of()).get(channel);
        if (frames == null || frames.isEmpty()) return new Vector3f(fallback);
        float time = loop && seconds > length ? seconds % length : Math.max(0, Math.min(length, seconds));
        if (time <= frames.get(0).time) return new Vector3f(frames.get(0).value);
        for (int index = 1; index < frames.size(); index++) {
            Key b = frames.get(index), a = frames.get(index - 1);
            if (time > b.time) continue;
            float span = b.time - a.time;
            if (span < .00001F) return new Vector3f(b.value);
            float t = Math.max(0, Math.min(1, (time - a.time) / span));
            if (a.interpolation.equals("step") && t < 1) return new Vector3f(a.value);
            Vector3f out = new Vector3f();
            for (int axis = 0; axis < 3; axis++) {
                float av = a.value.get(axis), bv = b.value.get(axis), value;
                if (a.interpolation.equals("bezier") || b.interpolation.equals("bezier")) {
                    float p1t = Math.max(0, Math.min(1, a.rightTime.get(axis) / span));
                    float p2t = Math.max(0, Math.min(1, 1 + b.leftTime.get(axis) / span));
                    float low = 0, high = 1;
                    for (int step = 0; step < 18; step++) {
                        float middle = (low + high) * .5F;
                        if (cubic(0, p1t, p2t, 1, middle) < t) low = middle; else high = middle;
                    }
                    value = cubic(av, av + a.rightValue.get(axis), bv + b.leftValue.get(axis), bv, (low + high) * .5F);
                } else if (a.interpolation.equals("catmullrom") || b.interpolation.equals("catmullrom")) {
                    float before = frames.get(Math.max(0, index - 2)).value.get(axis);
                    float after = frames.get(Math.min(frames.size() - 1, index + 1)).value.get(axis);
                    value = .5F * ((2 * av) + (bv - before) * t
                            + (2 * before - 5 * av + 4 * bv - after) * t * t
                            + (-before + 3 * av - 3 * bv + after) * t * t * t);
                } else value = av + (bv - av) * t;
                out.setComponent(axis, Float.isFinite(value) ? value : fallback);
            }
            return out;
        }
        return new Vector3f(frames.get(frames.size() - 1).value);
    }
    private static float cubic(float a, float b, float c, float d, float t) {
        float u = 1 - t; return a * u * u * u + 3 * b * u * u * t + 3 * c * u * t * t + d * t * t * t;
    }
    public static float number(JsonElement element, float fallback) {
        if (element == null || element.isJsonNull()) return fallback;
        String text = element.getAsString().trim();
        if (text.isEmpty()) return fallback;
        try { float value = Float.parseFloat(text); return Float.isFinite(value) ? value : fallback; }
        catch (NumberFormatException exception) { throw new IllegalArgumentException("Unsupported animation expression: " + text, exception); }
    }
    public static Vector3f vector(JsonObject object, float fallback) {
        if (object == null) return new Vector3f(fallback);
        return new Vector3f(number(object.get("x"), fallback), number(object.get("y"), fallback), number(object.get("z"), fallback));
    }
    public static Vector3f vector(JsonArray array, float fallback) {
        if (array == null) return new Vector3f(fallback);
        return new Vector3f(number(array.size() > 0 ? array.get(0) : null, fallback),
                number(array.size() > 1 ? array.get(1) : null, fallback), number(array.size() > 2 ? array.get(2) : null, fallback));
    }
}
