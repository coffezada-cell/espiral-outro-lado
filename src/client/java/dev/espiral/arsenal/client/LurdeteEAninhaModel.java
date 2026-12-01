package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.LurdeteEAninhaEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

public final class LurdeteEAninhaModel extends AnimatedBlockbenchModel<LurdeteEAninhaEntity> {
    private static final Source SOURCE = load("lurdete_e_aninha");

    public LurdeteEAninhaModel(ModelPart root) { super(root, SOURCE); }
    public static LayerDefinition createBodyLayer() { return layer(SOURCE); }

    @Override public void setupAnim(LurdeteEAninhaEntity entity, float limbSwing, float limbSwingAmount,
                                    float ageInTicks, float netHeadYaw, float headPitch) {
        reset();
        if (entity.shaken()) animate("abalado", ageInTicks / 20.0F, 1.0F, false);
        else {
            float moving = Mth.clamp(limbSwingAmount * 3.0F, 0.0F, 1.0F);
            animate("parado]", ageInTicks / 20.0F, 1.0F - moving, false);
            animate("andando", ageInTicks / 20.0F, moving, false);
        }
        ModelPart head = part("cabeça");
        if (head != null) {
            head.yRot += netHeadYaw * Mth.DEG_TO_RAD;
            head.xRot += headPitch * Mth.DEG_TO_RAD;
        }
    }
}
