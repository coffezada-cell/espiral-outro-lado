package dev.espiral.arsenal.registry;

import dev.espiral.arsenal.EspiralArsenal;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds {
    public static final SoundEvent BLOOD_ZOMBIE_AMBIENT = register("entity.blood_zombie.ambient");
    public static final SoundEvent BLOOD_ZOMBIE_ATTACK = register("entity.blood_zombie.attack");
    public static final SoundEvent BLOOD_ZOMBIE_HURT = register("entity.blood_zombie.hurt");
    public static final SoundEvent BLOOD_ZOMBIE_DEATH = register("entity.blood_zombie.death");
    public static final SoundEvent BLOOD_VARIANT_AMBIENT = register("entity.blood_variant.ambient");
    public static final SoundEvent BLOOD_VARIANT_ATTACK = register("entity.blood_variant.attack");
    public static final SoundEvent ANARCHIC_AMBIENT = register("entity.anarchic.ambient");
    public static final SoundEvent ANARCHIC_ATTACK = register("entity.anarchic.attack");
    public static final SoundEvent SLUDGE_SKELETON_AMBIENT = register("entity.sludge_skeleton.ambient");
    public static final SoundEvent SLUDGE_SKELETON_ATTACK = register("entity.sludge_skeleton.attack");
    public static final SoundEvent EXISTIDO_AMBIENT = register("entity.existido.ambient");

    private ModSounds() {}

    private static SoundEvent register(String path) {
        var id = EspiralArsenal.id(path);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void register() {}
}
