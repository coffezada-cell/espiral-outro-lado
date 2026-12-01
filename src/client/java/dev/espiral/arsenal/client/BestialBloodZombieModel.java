package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.BloodZombieEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

import java.util.Map;
import java.util.WeakHashMap;

public final class BestialBloodZombieModel extends AnimatedBlockbenchModel<BloodZombieEntity> {
    private static final Source SOURCE = load("zumbi_bestial");
    private final Map<BloodZombieEntity, MotionState> motionStates = new WeakHashMap<>();

    public BestialBloodZombieModel(ModelPart root) {
        super(root, SOURCE);
    }

    public static LayerDefinition createBodyLayer() { return layer(SOURCE); }

    @Override public void setupAnim(BloodZombieEntity entity, float limbSwing, float limbSwingAmount,
                                    float ageInTicks, float netHeadYaw, float headPitch) {
        reset();
        double dx = entity.getX() - entity.xOld;
        double dz = entity.getZ() - entity.zOld;
        boolean movingNow = limbSwingAmount > 0.015F || dx * dx + dz * dz > 0.0001D
                || entity.getDeltaMovement().horizontalDistanceSqr() > 0.0001D;
        MotionState motion = motionStates.computeIfAbsent(entity,
                ignored -> new MotionState(movingNow ? 1.0F : 0.0F, ageInTicks));
        if (movingNow) motion.lastMovingAge = ageInTicks;
        boolean moving = ageInTicks - motion.lastMovingAge <= 3.0F;
        float elapsed = Mth.clamp(ageInTicks - motion.lastAge, 0.0F, 1.0F);
        motion.lastAge = ageInTicks;
        motion.blend = Mth.clamp(motion.blend + (moving ? elapsed : -elapsed) / 4.0F, 0.0F, 1.0F);

        if (entity.attackAnimationTicks() > 0) {
            String attack = switch (entity.attackVariant()) {
                case 1 -> "ataque2";
                case 2 -> "corre_ataca";
                default -> "ataque";
            };
            int duration = entity.attackVariant() == 2 ? 24 : 16;
            float partial = Mth.clamp(ageInTicks - entity.tickCount, 0.0F, 1.0F);
            animate(attack, (duration - entity.attackAnimationTicks() + partial) / 20.0F,
                    1.0F, false);
        } else {
            animate("parado", ageInTicks / 20.0F, 1.0F - motion.blend, false);
            animate(entity.isAggressive() ? "correndo" : "andando",
                    ageInTicks / 20.0F, motion.blend, false);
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
