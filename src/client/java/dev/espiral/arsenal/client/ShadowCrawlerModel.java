package dev.espiral.arsenal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.espiral.arsenal.entity.ShadowCrawlerEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;

public final class ShadowCrawlerModel extends AnimatedBlockbenchModel<ShadowCrawlerEntity> {
    private static final Source SOURCE = load("rastejador_sombrio");
    private final PlayerModel<ShadowCrawlerEntity> playerModel;
    private boolean disguised;

    public ShadowCrawlerModel(ModelPart root, PlayerModel<ShadowCrawlerEntity> playerModel) {
        super(root, SOURCE);
        this.playerModel = playerModel;
    }

    public static LayerDefinition createBodyLayer() { return layer(SOURCE); }
    public ModelPart playerHead() { return playerModel.head; }

    @Override public void setupAnim(ShadowCrawlerEntity entity, float limbSwing, float limbSwingAmount,
                                    float ageInTicks, float netHeadYaw, float headPitch) {
        disguised = !entity.isRevealed();
        if (disguised) {
            playerModel.attackTime = attackTime;
            playerModel.riding = riding;
            playerModel.young = young;
            playerModel.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            return;
        }
        reset();
        if (entity.attackAnimationTicks() > 0) {
            float partial = Math.max(0.0F, Math.min(1.0F, ageInTicks - entity.tickCount));
            animate(entity.attackVariant() == 0 ? "ataque" : "ataque2",
                    (15 - entity.attackAnimationTicks() + partial) / 20.0F, 1.0F, false);
        } else {
            animate(limbSwingAmount > 0.05F ? "correndo" : "parado", ageInTicks / 20.0F, 1.0F, false);
        }
        ModelPart head = part("Head");
        if (head != null) {
            head.yRot += netHeadYaw * ((float) Math.PI / 180.0F);
            head.xRot += headPitch * ((float) Math.PI / 180.0F);
        }
    }

    @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay,
                                         float red, float green, float blue, float alpha) {
        if (disguised) playerModel.renderToBuffer(pose, vertices, light, overlay, red, green, blue, alpha);
        else super.renderToBuffer(pose, vertices, light, overlay, red, green, blue, alpha);
    }
}
