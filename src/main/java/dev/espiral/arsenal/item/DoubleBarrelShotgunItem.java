package dev.espiral.arsenal.item;

import net.minecraft.world.item.ItemStack;

public final class DoubleBarrelShotgunItem extends CommonFirearmItem {
    private final float aimedPelletDamage;

    public DoubleBarrelShotgunItem(float pelletDamage, float aimedPelletDamage, double range,
                                   String descriptionKey, Properties properties) {
        super(pelletDamage, range, 8, 20, 2, CommonAmmoType.SHELL,
                true, false, false, 5.0F, descriptionKey, properties);
        this.aimedPelletDamage = aimedPelletDamage;
    }

    @Override
    public int roundsPerShot(ItemStack stack, long now, boolean aiming) {
        return !aiming && getLoadedAmmo(stack) >= 2 ? 2 : 1;
    }

    @Override
    public int pelletCount(ItemStack stack, boolean aiming) {
        return roundsPerShot(stack, 0, aiming) * 8;
    }

    @Override
    public float shotDamage(ItemStack stack, long now, boolean aiming) {
        return roundsPerShot(stack, 0, aiming) == 1 ? aimedPelletDamage : super.shotDamage(stack, now, false);
    }
}
