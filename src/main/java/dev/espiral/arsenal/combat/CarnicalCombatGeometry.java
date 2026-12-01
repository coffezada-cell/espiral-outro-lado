package dev.espiral.arsenal.combat;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.Optional;

/** Matches the model's torso ending at pixel 28, with a separate, slightly taller head. */
public final class CarnicalCombatGeometry {
    public static final float TORSO_HEIGHT = 1.75F;
    public static final float HEAD_HEIGHT = 0.65F;
    private static final double EDGE_TOLERANCE = 0.00001D;

    private CarnicalCombatGeometry() {}

    public static AABB headBounds(AABB torso) {
        return new AABB(torso.minX - 0.08D, torso.maxY, torso.minZ - 0.08D,
                torso.maxX + 0.08D, torso.maxY + HEAD_HEIGHT, torso.maxZ + 0.08D);
    }

    public static Optional<Hit> clip(AABB torso, Vec3 start, Vec3 end) {
        Optional<Vec3> head = clipBox(headBounds(torso), start, end);
        Optional<Vec3> body = clipBox(torso, start, end);
        if (head.isPresent() && (body.isEmpty()
                || start.distanceToSqr(head.get()) <= start.distanceToSqr(body.get())))
            return Optional.of(new Hit(head.get(), true));
        return body.map(point -> new Hit(point, false));
    }

    private static Optional<Vec3> clipBox(AABB bounds, Vec3 start, Vec3 end) {
        if (bounds.contains(start)) return Optional.of(start);
        Optional<Vec3> hit = bounds.clip(start, end);
        // AABB.clip excludes a hit exactly at the ray's endpoint. Shotguns stop
        // their rays there, so the follow-up head check must include that edge.
        return hit.isPresent() ? hit : bounds.inflate(EDGE_TOLERANCE).contains(end)
                ? Optional.of(end) : Optional.empty();
    }

    public record Hit(Vec3 position, boolean head) {}
}
