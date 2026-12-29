package dev.espiral.arsenal.tests;
import dev.espiral.arsenal.client.firearm.BlockbenchRig;
import java.lang.reflect.*;
import java.util.*;
/** Loads all new tracks and evaluates every bone/channel at 60 samples per second. */
public final class Weapons13RigProbe {
    public static void main(String[] args) throws Exception {
        int clips=0, samples=0;
        for(String key:List.of("bate_bucha","sinalizador")) {
            for(String view:List.of("first","third")) {
                var rig=BlockbenchRig.load(view,key);
                if(view.equals("third")&&(rig.named("weapon_right")==null||rig.named("body")==null)) throw new AssertionError("missing attachment nodes");
                for(var clip:rig.clips().values()) {
                    clips++;
                    for(String bone:clip.bones()) for(String channel:List.of("position","rotation","scale"))
                        for(int f=0;f<=Math.ceil(clip.length()*60);f++) {
                            var v=clip.sample(bone,channel,f/60F);
                            if(!Float.isFinite(v.x+v.y+v.z)) throw new AssertionError("nonfinite animation");
                            samples++;
                        }
                }
            }
            Class<?> type=Class.forName("dev.espiral.arsenal.client.firearm.FirearmAnimations$Weapon");
            Method load=type.getDeclaredMethod("load",String.class);load.setAccessible(true);
            Object weapon=load.invoke(null,key);
            for(String field:List.of("hip","reload","thirdShot","aimedShot","sight")) {
                Method getter=type.getDeclaredMethod(field);getter.setAccessible(true);
                if(getter.invoke(weapon)==null)throw new AssertionError("missing "+key+" "+field);
            }
        }
        System.out.println("PASS: four rigs, "+clips+" clips, "+samples+" samples; shot/reload/aim bindings and third-person attachment nodes.");
    }
}
