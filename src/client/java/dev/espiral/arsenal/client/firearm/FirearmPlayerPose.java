package dev.espiral.arsenal.client.firearm;

/*
 * Aplica as poses das armas ao corpo do jogador em terceira pessoa.
 * A conversão de rotação precisa produzir a mesma matriz usada pela arma, para a mão acompanhar o cabo.
 */

import dev.espiral.arsenal.item.FirearmController;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class FirearmPlayerPose {
    private FirearmPlayerPose() {}

    public static boolean apply(PlayerModel<?> model, AbstractClientPlayer player, float age) {
        var frame = FirearmAnimations.third(player, Mth.clamp(age - player.tickCount, 0, 1));
        if (frame == null) return false;
        int mirror = player.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
        var body = frame.rig().named("body");
        var rootPosition = frame.clip().sample(body.id(), "position", frame.time());
        var rootRotation = rotation(frame.clip().sample(body.id(), "rotation", frame.time()), mirror);
        float crouch = player.isCrouching() ? 3.2F : 0;
        animate(model.head, "head", frame, mirror, rootPosition, rootRotation, crouch, true);
        animate(model.body, "torso", frame, mirror, rootPosition, rootRotation, crouch, false);
        animate(mirror == 1 ? model.rightArm : model.leftArm, "right_arm", frame, mirror, rootPosition, rootRotation, crouch, false);
        animate(mirror == 1 ? model.leftArm : model.rightArm, "left_arm", frame, mirror, rootPosition, rootRotation, crouch, false);
        if (FirearmController.isAiming(player)) {
            var aim = FirearmAnimations.aimRotation(player, Mth.clamp(age - player.tickCount, 0, 1));
            aimArm(model.rightArm, aim, crouch);
            aimArm(model.leftArm, aim, crouch);
        }
        if (!player.isPassenger() && player.onGround() && !player.isCrouching()) {
            animate(mirror == 1 ? model.rightLeg : model.leftLeg, "right_leg", frame, mirror, rootPosition, rootRotation, 0, false);
            animate(mirror == 1 ? model.leftLeg : model.rightLeg, "left_leg", frame, mirror, rootPosition, rootRotation, 0, false);
        }
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
        return true;
    }

    public static void applyRitual(PlayerModel<?> model, AbstractClientPlayer player,
                                   BlockbenchRig rig, AnimationClip clip, float time) {
        var frame = new FirearmAnimations.Frame(rig, clip, time);
        int mirror = player.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
        var rootPosition = clip.sample(rig.named("body").id(), "position", time);
        var rootRotation = rotation(clip.sample(rig.named("body").id(), "rotation", time), mirror);
        animate(model.head, "head", frame, mirror, rootPosition, rootRotation, 0, false);
        animate(model.body, "torso", frame, mirror, rootPosition, rootRotation, 0, false);
        animate(mirror == 1 ? model.rightArm : model.leftArm, "right_arm", frame, mirror, rootPosition, rootRotation, 0, false);
        animate(mirror == 1 ? model.leftArm : model.rightArm, "left_arm", frame, mirror, rootPosition, rootRotation, 0, false);
        if (!player.isPassenger()) {
            animate(mirror == 1 ? model.rightLeg : model.leftLeg, "right_leg", frame, mirror, rootPosition, rootRotation, 0, false);
            animate(mirror == 1 ? model.leftLeg : model.rightLeg, "left_leg", frame, mirror, rootPosition, rootRotation, 0, false);
        }
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    private static void aimArm(ModelPart arm, Quaternionf aim, float crouch) {
        var point = aim.transform(new Vector3f(arm.x, arm.y - 2 - crouch, arm.z));
        arm.setPos(point.x, point.y + 2 + crouch, point.z);
        setRotation(arm, new Quaternionf(aim).rotateZYX(arm.zRot, arm.yRot, arm.xRot));
    }

    private static void setRotation(ModelPart part, Quaternionf rotation) {
        // JOML 1.10.5 extracts the X angle with the wrong denominator in getEulerAnglesZYX.
        // ModelPart requires Z-Y-X Euler angles so its matrix matches the animated weapon.
        Quaternionf q = new Quaternionf(rotation).normalize();
        float sinY = Mth.clamp(2 * (q.w * q.y - q.z * q.x), -1, 1);
        float y = (float) Math.asin(sinY);
        float x;
        float z;
        if (Math.abs(sinY) > 0.999999F) {
            x = (float) Math.atan2(2 * (q.w * q.x - q.y * q.z),
                    1 - 2 * (q.x * q.x + q.z * q.z));
            z = 0;
        } else {
            x = (float) Math.atan2(2 * (q.w * q.x + q.y * q.z),
                    1 - 2 * (q.x * q.x + q.y * q.y));
            z = (float) Math.atan2(2 * (q.w * q.z + q.x * q.y),
                    1 - 2 * (q.y * q.y + q.z * q.z));
        }
        part.setRotation(x, y, z);
    }

    private static Quaternionf rotation(Vector3f angles, int mirror) {
        return new Quaternionf().rotationZYX(angles.z * mirror * Mth.DEG_TO_RAD,
                -angles.y * mirror * Mth.DEG_TO_RAD, -angles.x * Mth.DEG_TO_RAD);
    }

    private static void animate(ModelPart part, String bone, FirearmAnimations.Frame frame, int mirror,
                                Vector3f rootPosition, Quaternionf rootRotation, float crouch, boolean head) {
        var node = frame.rig().named(bone);
        var p = frame.clip().sample(node.id(), "position", frame.time());
        var q = rotation(frame.clip().sample(node.id(), "rotation", frame.time()), mirror);
        var pivot = new Vector3f(-node.origin().x * mirror, 24 - node.origin().y, node.origin().z);
        var base = part.getInitialPose();
        var point = new Vector3f(base.x, base.y, base.z).sub(pivot);
        q.transform(point).add(pivot).add(-p.x * mirror, -p.y - 24, p.z);
        rootRotation.transform(point).add(-rootPosition.x * mirror, 24 - rootPosition.y + crouch, rootPosition.z);
        part.setPos(point.x, point.y, point.z);
        float headPitch = head ? part.xRot : 0;
        float headYaw = head ? part.yRot : 0;
        setRotation(part, new Quaternionf(rootRotation).mul(q));
        part.xRot += headPitch;
        part.yRot += headYaw;
    }
}
