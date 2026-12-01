package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class CorruptedVillagerModel<T extends Mob & CorruptedVillager> extends AnimatedBlockbenchModel<T> {
    private static final Map<CorruptedVillagerRenderer.Kind, Source> SOURCES = new EnumMap<>(CorruptedVillagerRenderer.Kind.class);
    static { for (var kind : CorruptedVillagerRenderer.Kind.values()) SOURCES.put(kind, load(kind.id)); }
    private final Map<T, Motion> motions = new WeakHashMap<>();

    public CorruptedVillagerModel(ModelPart root, CorruptedVillagerRenderer.Kind kind) { super(root, SOURCES.get(kind)); }
    public static LayerDefinition createLayer(CorruptedVillagerRenderer.Kind kind) { return layer(SOURCES.get(kind), true); }

    @Override public void setupAnim(T entity, float limbSwing, float amount, float age, float yaw, float pitch) {
        reset();
        Motion motion = motions.computeIfAbsent(entity, ignored -> new Motion(age));
        boolean moving = amount > 0.015F || entity.getDeltaMovement().horizontalDistanceSqr() > 0.0001D
                || Mth.square(entity.getX() - entity.xOld) + Mth.square(entity.getZ() - entity.zOld) > 0.0001D;
        if (moving) motion.lastMoving = age;
        float elapsed = Mth.clamp(age - motion.lastAge, 0, 1); motion.lastAge = age;
        motion.blend = Mth.clamp(motion.blend + (age - motion.lastMoving <= 3 ? elapsed : -elapsed) / 4, 0, 1);
        int attackTicks = 0, variant = 0, duration = 25;
        boolean running = entity.isAggressive();
        String action = null;
        if (entity instanceof BloodZombieEntity zombie) {
            attackTicks = zombie.attackAnimationTicks(); variant = zombie.attackVariant(); duration = 17;
            if (attackTicks == 0 && zombie.sniffTicks() > 0) {
                animate("percebendo", (40 - zombie.sniffTicks()) / 20F, 1, false); look(yaw, pitch); return;
            }
        } else if (entity instanceof SludgeSkeletonEntity skeleton) {
            attackTicks = skeleton.attackAnimationTicks(); variant = skeleton.attackVariant(); running = skeleton.isRunning();
        } else if (entity instanceof AnarchicEntity anarchic) {
            attackTicks = anarchic.actionAnimationTicks(); variant = anarchic.actionVariant(); running = anarchic.isRunning();
            if (variant >= 2) action = variant == 2 ? "Deflagração" : "Onda de choque";
        } else if (entity instanceof ExistidoEntity observer) {
            attackTicks = observer.actionAnimationTicks(); variant = observer.actionVariant(); running = observer.isRunning();
            if (variant == 2) action = "ritual";
        }
        String movement = running ? "correndo" : "andando";
        if (attackTicks > 0) {
            if (action == null) action = variant == 0 ? "atacando" : "atacando" + (variant + 1);
            animate(action, (duration - attackTicks + Mth.clamp(age - entity.tickCount, 0, 1)) / 20F, 1, false);
            if (variant < 2) animate(movement, age / 20, motion.blend, true);
        } else {
            animate("parado]", age / 20, 1 - motion.blend, false);
            animate(movement, age / 20, motion.blend, false);
        }
        look(yaw, pitch);
    }
    private void look(float yaw, float pitch) {
        ModelPart head = part("cabeça");
        if (head != null) { head.yRot += Mth.clamp(yaw, -60, 60) * Mth.DEG_TO_RAD; head.xRot += Mth.clamp(pitch, -35, 35) * Mth.DEG_TO_RAD; }
    }
    private static final class Motion {
        float blend, lastAge, lastMoving = Float.NEGATIVE_INFINITY;
        Motion(float age) { lastAge = age; }
    }
}
