package dev.espiral.arsenal.client.firearm;

/*
 * Calibração de mira por modelo em primeira pessoa. Os pontos de mira
 * determinam o encaixe no centro da câmera e devem ser conferidos em partida após mudar o modelo.
 */

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/** Rest-pose sight line in Blockbench pixels, viewed from positive Z toward negative Z. */
record FirstPersonSight(float x, float eyeY, float eyeZ, float pitch) {
    private static FirstPersonSight line(float x, float frontZ, float frontY, float rearZ, float rearY, float eyeZ) {
        float slope = (rearY - frontY) / (rearZ - frontZ);
        return new FirstPersonSight(x, rearY + slope * (eyeZ - rearZ), eyeZ,
                (float) Math.toDegrees(Math.atan(slope)));
    }

    static FirstPersonSight forRig(String rig) {
        return switch (rig) {
            case "1911" -> line(3.61F, -4.5F, 3.56F, 1.25F, 3.65F, 14);
            case "pistola" -> line(3.75F, -5, 4.01F, 2.5F, 4.11F, 16);
            case "pistoladara" -> line(2.8F, -10, 4.46F, -2, 5.05F, 10);
            case "revolver" -> line(2.65F, -12.5F, 3.54F, -5, 3.48F, 9);
            case "ak47" -> line(2.25F, -21.25F, 3.99F, -8, 3.64F, 7);
            case "fuzil" -> line(2.25F, -18.25F, 5.26F, -2, 4.99F, 10);
            case "uzi" -> line(3.7F, -6.25F, 5.50F, -2.5F, 5.70F, 15);
            case "rifle" -> line(2.65F, -29.5F, 3.49F, -4, 3.60F, 9);
            case "bate_bucha" -> line(2.65F, -29.5F, 3.49F, -4, 3.60F, 9);
            case "sinalizador" -> line(5.70F, -12, 4.15F, -2, 4.18F, 11);
            case "arcabuz" -> line(2.65F, -30, 3.26F, -12, 3.00F, 6);
            case "espingarda" -> line(2.65F, -27.75F, 4.61F, -3, 4.20F, 10);
            case "espingarda_cano_duplo" -> line(2.25F, -22, 4.11F, -4, 4.34F, 9);
            case "espingarda_serrada" -> line(5.70F, -12, 4.15F, -2, 4.18F, 11);
            case "doze_alheia" -> line(2.65F, -28, 4.59F, -8, 6.00F, 7);
            case "doze_boris" -> line(2.65F, -28.25F, 5.18F, -6, 5.16F, 8);
            case "doze_sangue" -> line(2.65F, -24, 4.00F, -7, 5.50F, 9);
            case "sniper" -> line(2.65F, -14, 4.7F, -4, 4.7F, 11);
            case "sniper_cobra" -> line(2.65F, -11, 5.1F, 1, 5.1F, 13);
            case "kemi" -> line(2.65F, -14, 4.6F, -4, 4.6F, 11);
            default -> throw new IllegalArgumentException("Missing first-person sight for " + rig);
        };
    }

    void apply(PoseStack pose, boolean left, float progress, float hipY, float hipZ) {
        if (progress > 0) {
            var matrix = pose.last().pose();
            float sway = 1 - progress;
            matrix.setTranslation(matrix.m30() * sway, matrix.m31() * sway, matrix.m32() * sway);
            var inverseSway = matrix.getNormalizedRotation(new Quaternionf()).conjugate();
            pose.mulPose(new Quaternionf().slerp(inverseSway, progress));
        }
        if (left) pose.scale(-1, 1, 1);
        pose.mulPose(Axis.XP.rotationDegrees(pitch * progress));
        pose.translate(-x * progress / 16, Mth.lerp(progress, hipY, -eyeY / 16),
                Mth.lerp(progress, hipZ, -eyeZ / 16));
    }
}
