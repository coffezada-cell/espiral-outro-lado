package dev.espiral.arsenal.client;

import dev.espiral.arsenal.network.AmmoProjectileVisuals;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Immutable geometry and cached orientations for one short-lived, purely visual bullet. */
final class AmmoProjectileFlight {
    final AmmoProjectileVisuals.Path path;
    final AmmoProjectileVisuals.Style style;
    final double started;
    final double duration;
    final double firstLength;
    final double length;
    private final Quaternionf firstRotation;
    private final Quaternionf lastRotation;

    AmmoProjectileFlight(AmmoProjectileVisuals.Path path, AmmoProjectileVisuals.Style style, double started) {
        this.path = path;
        this.style = style;
        this.started = started;
        Vec3 first = path.join().subtract(path.start());
        Vec3 last = path.end().subtract(path.join());
        firstLength = first.length();
        length = firstLength + last.length();
        duration = Mth.clamp(length / style.speed, 0.075D, 0.65D);
        Vec3 firstDirection = firstLength > 0.0001D ? first.normalize() : last.normalize();
        Vec3 lastDirection = last.lengthSqr() > 1.0E-8D ? last.normalize() : firstDirection;
        firstRotation = orientation(firstDirection);
        lastRotation = orientation(lastDirection);
    }

    Vec3 position(double age) {
        double distance = Mth.clamp(age / duration, 0.0D, 1.0D) * length;
        if (distance < firstLength && firstLength > 0.0001D)
            return path.start().lerp(path.join(), distance / firstLength);
        double remaining = length - firstLength;
        return remaining < 0.0001D ? path.end()
                : path.join().lerp(path.end(), Mth.clamp((distance - firstLength) / remaining, 0.0D, 1.0D));
    }

    Quaternionf rotation(double age, Quaternionf destination) {
        double distance = Mth.clamp(age / duration, 0.0D, 1.0D) * length;
        float blend = (float) Mth.clamp((distance - firstLength + 0.15D) / 0.3D, 0, 1);
        blend = blend * blend * (3.0F - 2.0F * blend);
        return destination.set(firstRotation).slerp(lastRotation, blend);
    }

    float alpha(double age) {
        double fadeIn = Mth.clamp(age / 0.012D, 0.0D, 1.0D);
        double fadeOut = Mth.clamp((duration - age) / 0.025D, 0.0D, 1.0D);
        return (float) (0.94D * fadeIn * fadeOut);
    }

    private static Quaternionf orientation(Vec3 direction) {
        if (direction.lengthSqr() < 1.0E-8D) return new Quaternionf();
        return new Quaternionf().rotationTo(0, 0, -1,
                (float) direction.x, (float) direction.y, (float) direction.z);
    }
}
