package dev.espiral.arsenal.item;

import net.minecraft.world.item.Tier;

public final class BestialDescontroladaItem extends BaseWeaponItem {
    public BestialDescontroladaItem(Tier tier, int tierDamage, float attackSpeedModifier,
                                    Properties properties) {
        super(tier, tierDamage, attackSpeedModifier, properties,
                "tooltip.espiral_arsenal.bestial_descontrolada");
    }

}
