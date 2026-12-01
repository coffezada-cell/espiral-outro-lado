package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.AracnasitaEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;

public final class AracnasitaModel extends AnimatedBlockbenchModel<AracnasitaEntity> {
    private static final Source SOURCE = load("aracnasita");
    public AracnasitaModel(ModelPart root) { super(root, SOURCE); }
    public static LayerDefinition createBodyLayer() { return layer(SOURCE); }

    @Override public void setupAnim(AracnasitaEntity entity, float limbSwing, float limbSwingAmount,
                                    float ageInTicks, float netHeadYaw, float headPitch) {
        reset();
        if (entity.ritualAnimationTicks() > 0) animate("ritual", (24 - entity.ritualAnimationTicks()) / 20.0F, 1, false);
        else if (entity.attackAnimationTicks() > 0)
            animate("ataque " + (entity.attackVariant() + 1),
                    (22 - entity.attackAnimationTicks()) / 20.0F, 1, false);
        else animate(limbSwingAmount > .1F ? "andando" : "parado", ageInTicks / 20.0F, 1, false);
    }
}
