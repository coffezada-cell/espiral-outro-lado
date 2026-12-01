package dev.espiral.arsenal.client;

import net.minecraft.world.entity.LivingEntity;

/** Uses the supplied three-cube model and its original looping "tiro" animation. */
final class AmmoProjectileModel extends AnimatedBlockbenchModel<LivingEntity> {
    private static final Source SOURCE = load("projetil");

    AmmoProjectileModel() {
        super(layer(SOURCE, true).bakeRoot(), SOURCE);
    }

    void animateFlight(float seconds) {
        reset();
        animate("tiro", seconds, 1.0F, false);
    }

    @Override
    public void setupAnim(LivingEntity entity, float limbSwing, float amount,
                          float age, float yaw, float pitch) {
        animateFlight(age / 20.0F);
    }
}
