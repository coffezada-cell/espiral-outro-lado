package dev.espiral.arsenal.tests;

import dev.espiral.arsenal.client.firearm.BlockbenchRig;
import java.lang.reflect.Method;
import java.util.List;

/** Decode every replaced clip and validate the same bindings used by the firearm renderer. */
public final class AnimationCorrections13Probe {
    public static void main(String[] args) throws Exception {
        int clips = 0, samples = 0;
        for (var entry : List.of("third/1911", "first/arcabuz", "first/espingarda_serrada",
                "third/espingarda_serrada", "third/pistoladara", "third/pistola",
                "third/revolver", "first/rifle", "third/uzi")) {
            String[] spec = entry.split("/");
            var rig = BlockbenchRig.load(spec[0], spec[1]);
            if (spec[0].equals("third")) {
                for (String node : List.of("body", "weapon_right", "right_arm", "left_arm"))
                    require(rig.named(node) != null, entry + " missing attachment " + node);
                for (String name : List.of("segurando", "andando", "correndo", "mirando"))
                    require(rig.clips().containsKey(name), entry + " missing pose " + name);
            }
            for (var clip : rig.clips().values()) {
                clips++;
                for (String bone : clip.bones()) for (String channel : List.of("position", "rotation", "scale")) {
                    for (int frame = 0; frame <= Math.ceil(clip.length() * 60); frame++) {
                        var v = clip.sample(bone, channel, frame / 60F);
                        require(Float.isFinite(v.x + v.y + v.z), entry + " nonfinite keyframe");
                        samples++;
                    }
                }
            }
        }
        Class<?> type = Class.forName("dev.espiral.arsenal.client.firearm.FirearmAnimations$Weapon");
        Method load = type.getDeclaredMethod("load", String.class); load.setAccessible(true);
        for (String key : List.of("1911", "pistola", "pistoladara", "revolver", "fuzil", "ak47", "uzi",
                "rifle", "sniper", "sniper_cobra", "kemi", "espingarda", "espingarda_cano_duplo",
                "espingarda_serrada", "arcabuz", "doze_alheia", "doze_boris", "doze_sangue", "bate_bucha", "sinalizador")) {
            Object weapon = load.invoke(null, key);
            for (String name : List.of("hip", "thirdShot", "aimedShot", "sight"))
                require(get(type, weapon, name) != null, key + " missing " + name);
            if (key.equals("rifle")) {
                var clip = (dev.espiral.arsenal.client.firearm.AnimationClip) get(type, weapon, "reload");
                require(clip != null && clip.length() == .5F, "rifle corrected reload duration");
            }
            if (key.equals("arcabuz") || key.equals("espingarda_serrada"))
                require(get(type, weapon, "idle") != null, key + " new idle clip not bound");
            if (key.equals("espingarda_serrada")) {
                var clip = (dev.espiral.arsenal.client.firearm.AnimationClip) get(type, weapon, "reload");
                require(clip != null && clip.name().equals("reccaregando"), "sawed-off renamed reload not bound");
            }
            if (!key.equals("arcabuz") && !key.startsWith("doze_") && !key.equals("bate_bucha"))
                require(get(type, weapon, "reload") != null && get(type, weapon, "thirdReload") != null, key + " missing reload");
        }
        System.out.println("PASS: nine corrected rigs, " + clips + " clips and " + samples
                + " finite samples; twenty firearm bindings; corrected idle/reload tracks and third-person attachments.");
    }
    private static Object get(Class<?> type, Object target, String name) throws Exception {
        Method m = type.getDeclaredMethod(name); m.setAccessible(true); return m.invoke(target);
    }
    private static void require(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
}
