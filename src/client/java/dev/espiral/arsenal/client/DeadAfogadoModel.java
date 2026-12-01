package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.DeadSludgeSkeletonEntity;
import net.minecraft.client.model.geom.ModelPart;

/** Reuses the supplied crawling pose, frozen, until the existing remains cycle revives it. */
public final class DeadAfogadoModel extends AnimatedBlockbenchModel<DeadSludgeSkeletonEntity> {
    public DeadAfogadoModel(ModelPart root) { super(root, AfogadoModel.source(true)); }

    @Override public void setupAnim(DeadSludgeSkeletonEntity entity, float limbSwing, float limbSwingAmount,
                                    float ageInTicks, float netHeadYaw, float headPitch) {
        reset();
        animate("parado]", 0, 1, false);
    }
}
