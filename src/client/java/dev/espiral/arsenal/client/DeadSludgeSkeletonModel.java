package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.DeadSludgeSkeletonEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

public final class DeadSludgeSkeletonModel extends AnimatedBlockbenchModel<DeadSludgeSkeletonEntity> {
    private static final Source SOURCE = load("esqueleto_de_lodo_morto");

    public DeadSludgeSkeletonModel(ModelPart root) {
        super(root, SOURCE);
    }

    public static LayerDefinition createBodyLayer() { return layer(SOURCE); }

    @Override public void setupAnim(DeadSludgeSkeletonEntity entity, float limbSwing, float limbSwingAmount,
                                    float ageInTicks, float netHeadYaw, float headPitch) {
        reset();
        float partial = Mth.clamp(ageInTicks - entity.tickCount, 0.0F, 1.0F);
        animate("estagio " + entity.stage(), (entity.stageAnimationTicks() + partial) / 20.0F,
                1.0F, false);
    }
}
