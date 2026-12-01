package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.CarnicalEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

public final class CarnicalModel extends AnimatedBlockbenchModel<CarnicalEntity> {
    private static final Source SOURCE = load("carnical");

    public CarnicalModel(ModelPart root) { super(root, SOURCE); }
    public static LayerDefinition createBodyLayer() { return layer(SOURCE); }

    @Override public void setupAnim(CarnicalEntity entity, float limbSwing, float limbSwingAmount,
                                    float ageInTicks, float netHeadYaw, float headPitch) {
        reset();
        float partial = Mth.clamp(ageInTicks - entity.tickCount, 0.0F, 1.0F);
        if (entity.ritualAnimationTicks() > 0) {
            animate("ritual", (45 - entity.ritualAnimationTicks() + partial) / 20.0F, 1.0F, false);
        } else if (entity.attackAnimationTicks() > 0) {
            animate(entity.attackVariant() == 0 ? "atacando1" : "atacando2",
                    (20 - entity.attackAnimationTicks() + partial) / 20.0F, 1.0F, false);
        } else {
            String idle = entity.enraged() ? "parado meiado" : "parado";
            float moving = Mth.clamp(limbSwingAmount * 3.0F, 0.0F, 1.0F);
            animate(idle, ageInTicks / 20.0F, 1.0F - moving, false);
            animate("andando", ageInTicks / 20.0F, moving, false);
        }
        ModelPart head = part("cabeca");
        if (head != null) {
            head.yRot += netHeadYaw * Mth.DEG_TO_RAD;
            head.xRot += headPitch * Mth.DEG_TO_RAD;
        }
    }
}
