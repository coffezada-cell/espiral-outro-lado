package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.SludgeSkeletonEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

import java.util.Map;
import java.util.WeakHashMap;

public final class SludgeSkeletonModel extends AnimatedBlockbenchModel<SludgeSkeletonEntity> {
    private static final Source SOURCE = load("esqueleto_de_lodo");
    private final Map<SludgeSkeletonEntity, MotionState> motionStates = new WeakHashMap<>();

    public SludgeSkeletonModel(ModelPart root) {
        super(root, SOURCE);
    }

    public static LayerDefinition createBodyLayer() { return layer(SOURCE); }

    @Override public void setupAnim(SludgeSkeletonEntity entity, float limbSwing, float limbSwingAmount,
                                    float ageInTicks, float netHeadYaw, float headPitch) {
        reset();
        double dx = entity.getX() - entity.xOld;
        double dz = entity.getZ() - entity.zOld;
        boolean movingNow = limbSwingAmount > 0.015F || dx * dx + dz * dz > 0.0001D
                || entity.getDeltaMovement().horizontalDistanceSqr() > 0.0001D;
        MotionState motion = motionStates.computeIfAbsent(entity,
                ignored -> new MotionState(movingNow ? 1.0F : 0.0F, ageInTicks));
        if (movingNow) motion.lastMovingAge = ageInTicks;
        float elapsed = Mth.clamp(ageInTicks - motion.lastAge, 0.0F, 1.0F);
        motion.lastAge = ageInTicks;
        boolean moving = ageInTicks - motion.lastMovingAge <= 3.0F;
        motion.blend = Mth.clamp(motion.blend + (moving ? elapsed : -elapsed) / 4.0F, 0.0F, 1.0F);
        String movement = entity.isRunning() ? "correndo" : "andando";
        if (entity.attackAnimationTicks() > 0) {
            String action = switch (entity.attackVariant()) {
                case 1 -> "atacando2";
                case 2 -> "atacando3";
                default -> "atacando";
            };
            float partial = Mth.clamp(ageInTicks - entity.tickCount, 0.0F, 1.0F);
            animate(action, (20 - entity.attackAnimationTicks() + partial) * 1.25F / 20.0F,
                    1.0F, false);
            animate(movement, ageInTicks / 20.0F, motion.blend, true);
        } else {
            animate("parado]", ageInTicks / 20.0F, 1.0F - motion.blend, false);
            animate(movement, ageInTicks / 20.0F, motion.blend, false);
        }
        ModelPart head = part("cabeça");
        if (head != null) {
            head.yRot += netHeadYaw * Mth.DEG_TO_RAD;
            head.xRot += headPitch * Mth.DEG_TO_RAD;
        }
    }

    private static final class MotionState {
        private float blend;
        private float lastAge;
        private float lastMovingAge;

        private MotionState(float blend, float lastAge) {
            this.blend = blend;
            this.lastAge = lastAge;
            this.lastMovingAge = lastAge;
        }
    }
}
