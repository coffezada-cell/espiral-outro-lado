package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.AfogadoEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

import java.util.Map;
import java.util.WeakHashMap;

public final class AfogadoModel extends AnimatedBlockbenchModel<AfogadoEntity> {
    private static final Source STANDING = load("afogado");
    private static final Source CRAWLING = load("afogado_rastejante");
    private final boolean crawling;
    private final Map<AfogadoEntity, Motion> motions = new WeakHashMap<>();

    public AfogadoModel(ModelPart root, boolean crawling) {
        super(root, source(crawling));
        this.crawling = crawling;
    }

    static Source source(boolean crawling) { return crawling ? CRAWLING : STANDING; }
    public static LayerDefinition createBodyLayer(boolean crawling) { return layer(source(crawling), true); }

    @Override public void setupAnim(AfogadoEntity entity, float limbSwing, float limbSwingAmount,
                                    float ageInTicks, float netHeadYaw, float headPitch) {
        reset();
        boolean moving = limbSwingAmount > 0.015F
                || entity.getDeltaMovement().horizontalDistanceSqr() > 0.0001D
                || Mth.square(entity.getX() - entity.xOld) + Mth.square(entity.getZ() - entity.zOld) > 0.0001D;
        Motion motion = motions.computeIfAbsent(entity, ignored -> new Motion(ageInTicks));
        if (moving) motion.lastMoving = ageInTicks;
        float elapsed = Mth.clamp(ageInTicks - motion.lastAge, 0.0F, 1.0F);
        motion.lastAge = ageInTicks;
        motion.blend = Mth.clamp(motion.blend + (ageInTicks - motion.lastMoving <= 3 ? elapsed : -elapsed) / 4,
                0, 1);
        if (entity.attackAnimationTicks() > 0) {
            String action = crawling ? (entity.attackVariant() == 0 ? "ataque" : "ataque2")
                    : switch (entity.attackVariant()) {
                        case 1 -> "atacando2";
                        case 2 -> "atacando3";
                        default -> "atacando";
                    };
            float partial = Mth.clamp(ageInTicks - entity.tickCount, 0.0F, 1.0F);
            animate(action, (entity.attackAnimationDuration() - entity.attackAnimationTicks() + partial) / 20,
                    1, false);
        } else {
            animate("parado]", ageInTicks / 20, 1 - motion.blend, false);
            animate(!crawling && entity.isRunning() ? "correndo" : "andando",
                    ageInTicks / 20, motion.blend, false);
        }
        ModelPart head = part("cabeça");
        if (head != null) {
            head.yRot += Mth.clamp(netHeadYaw, -45, 45) * Mth.DEG_TO_RAD;
            head.xRot += Mth.clamp(headPitch, -30, 30) * Mth.DEG_TO_RAD;
        }
    }

    private static final class Motion {
        private float blend;
        private float lastAge;
        private float lastMoving = Float.NEGATIVE_INFINITY;
        private Motion(float age) { lastAge = age; }
    }
}
