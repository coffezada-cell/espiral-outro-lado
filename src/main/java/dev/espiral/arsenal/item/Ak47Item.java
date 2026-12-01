package dev.espiral.arsenal.item;

import net.minecraft.world.item.ItemStack;

public final class Ak47Item extends CommonFirearmItem {
    public Ak47Item(Properties properties) {
        super(9.0F, 26.0D, 6, 48, 30, CommonAmmoType.LONG,
                false, true, false, 1.7F, "tooltip.espiral_arsenal.ak47", properties);
    }

    @Override
    public float shotDamage(ItemStack stack, long now, boolean aiming) {
        return aiming ? 13.0F : super.shotDamage(stack, now, false);
    }

    @Override
    public int shotIntervalTicks(boolean aiming) {
        return aiming ? 16 : super.shotIntervalTicks(false);
    }
}
