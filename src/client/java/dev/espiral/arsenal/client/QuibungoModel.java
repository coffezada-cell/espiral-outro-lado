package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.QuibungoEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;

public final class QuibungoModel extends AnimatedBlockbenchModel<QuibungoEntity> {
    private static final Source SOURCE = load("quibungo");

    public QuibungoModel(ModelPart root) {
        super(root, SOURCE);
    }

    public static LayerDefinition createBodyLayer() { return layer(SOURCE); }

    @Override public void setupAnim(QuibungoEntity entity, float limbSwing, float limbSwingAmount,
                                    float ageInTicks, float netHeadYaw, float headPitch) {
        reset();
        animate("parado", ageInTicks / 20.0F, 1.0F, false);
    }
}
