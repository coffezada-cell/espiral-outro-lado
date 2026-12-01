import dev.espiral.arsenal.combat.CarnicalCombatGeometry;
import dev.espiral.arsenal.combat.ContinuousGazeTracker;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.Set;
import java.util.UUID;

public final class CarnicalCombatRegression {
    public static void main(String[] args) {
        AABB torso = new AABB(-0.405, 0, -0.405, 0.405, CarnicalCombatGeometry.TORSO_HEIGHT, 0.405);
        AABB head = CarnicalCombatGeometry.headBounds(torso);
        check(Math.abs(head.minY - torso.maxY) < 0.00001, "Head must start above the torso");
        check(head.maxY > 2.3, "Head covers the top of the supplied model");
        Vec3 start = new Vec3(0, 2.25, -8);
        var highHit = CarnicalCombatGeometry.clip(torso, start, new Vec3(0, 2.25, 8)).orElseThrow();
        check(highHit.head(), "Shots above the old body box hit the head");
        check(CarnicalCombatGeometry.clip(torso, start, highHit.position()).orElseThrow().head(),
                "Shotgun rays ending exactly on the head remain headshots");
        check(!CarnicalCombatGeometry.clip(torso, new Vec3(0, 1.3, -8), new Vec3(0, 1.3, 8))
                .orElseThrow().head(), "Torso shots do not become headshots");
        check(!CarnicalCombatGeometry.clip(torso, new Vec3(0, 1, -8), new Vec3(0, 2.2, 8))
                .orElseThrow().head(), "A shot through the torso first cannot hit the head behind it");
        check(CarnicalCombatGeometry.clip(torso, start, new Vec3(0, 2.25, -1)).isEmpty(),
                "A ray stopped by a wall before the boss misses");
        check(CarnicalCombatGeometry.clip(torso, new Vec3(0, 2.6, -8), new Vec3(0, 2.6, 8)).isEmpty(),
                "Shots above the head miss");
        var gaze = new ContinuousGazeTracker(40, 20);
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        for (int tick = 1; tick < 40; tick++) check(!gaze.observe(first), "No PE loss before 2 seconds");
        check(gaze.observe(first), "PE drain begins at 2 seconds");
        for (int tick = 1; tick < 20; tick++) check(!gaze.observe(first), "No more than one drain per second");
        check(gaze.observe(first), "Drain repeats after one second");
        check(!gaze.observe(second), "Each viewer has their own delay");
        gaze.retainViewers(Set.of(second));
        for (int tick = 1; tick < 40; tick++) check(!gaze.observe(first), "Looking away resets the delay");
        check(gaze.observe(first), "New continuous gaze reaches the delay again");
        var longGaze = new ContinuousGazeTracker(40, 20);
        int drains = 0;
        for (int tick = 0; tick < 10000; tick++) if (longGaze.observe(first)) drains++;
        check(drains == 499, "Long gazes keep the same drain rate");
        System.out.println("PASS: high headshots, torso immunity, shotgun endpoint, wall clipping and independent 2-second gaze timers");
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
