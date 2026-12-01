package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.ExistidoEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

import java.util.Map;
import java.util.WeakHashMap;

public final class ExistidoModel extends AnimatedBlockbenchModel<ExistidoEntity> {
    private static final Source SOURCE = load("existido");
    private final Map<ExistidoEntity, MotionState> motionStates = new WeakHashMap<>();

    public ExistidoModel(ModelPart root) { super(root, SOURCE); }

    public static LayerDefinition createBodyLayer() { return layer(SOURCE); }

    @Override public void setupAnim(ExistidoEntity entity, float limbSwing, float limbSwingAmount,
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
        if (entity.actionAnimationTicks() > 0) {
            String action = switch (entity.actionVariant()) {
                case 1 -> "atacando2";
                case 2 -> "ritual";
                default -> "atacando";
            };
            float partial = Mth.clamp(ageInTicks - entity.tickCount, 0.0F, 1.0F);
            animate(action, (25 - entity.actionAnimationTicks() + partial) / 20.0F, 1.0F, false);
            if (entity.actionVariant() < 2) {
                animate(movement, ageInTicks / 20.0F, motion.blend, true);
            }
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
