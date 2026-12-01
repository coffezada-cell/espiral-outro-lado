package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.BuffalinEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

public final class BuffalinModel extends AnimatedBlockbenchModel<BuffalinEntity> {
    private static final Source BUFFALIN = load("buffalin");
    private static final Source EWELIN = load("ewelin");

    public BuffalinModel(ModelPart root, boolean ewelin) {
        super(root, ewelin ? EWELIN : BUFFALIN);
    }

    public static LayerDefinition createBuffalinLayer() { return layer(BUFFALIN); }
    public static LayerDefinition createEwelinLayer() { return layer(EWELIN); }

    @Override public void setupAnim(BuffalinEntity entity, float limbSwing, float limbSwingAmount,
                                    float ageInTicks, float netHeadYaw, float headPitch) {
        reset();
        float earSwing = limbSwingAmount * Mth.sin(limbSwing);
        part("right_ear_rotation2").zRot -= earSwing;
        part("left_ear_rotation2").zRot += earSwing;

        ModelPart head = part("head");
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        ModelPart headRotation = part("head_rotation");
        int attackTicks = entity.getAttackAnimationRemainingTicks();
        float attack = 1.0F - Mth.abs(10 - attackTicks * 2) / 10.0F;
        headRotation.xRot = Mth.lerp(attack, headRotation.xRot, -0.34906584F);
        if (entity.isBaby()) {
            head.y += Mth.lerp(attack, 0.0F, 3.0F);
            part("mane").z += 4.0F;
        }

        float frontRight = Mth.cos(limbSwing) * 1.2F * limbSwingAmount;
        float frontLeft = Mth.cos(limbSwing + Mth.PI) * 1.2F * limbSwingAmount;
        part("front_right_leg").xRot = frontRight;
        part("front_left_leg").xRot = frontLeft;
        part("back_right_leg").xRot = frontLeft;
        part("back_left_leg").xRot = frontRight;
    }
}
