package dev.espiral.arsenal.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class BloodArmorEffect extends MobEffect {
    private static final String ARMOR_MODIFIER_ID = "a2d4ea4b-b375-47a1-92e6-8bfcbbca16e4";

    public BloodArmorEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x97151E);
        addAttributeModifier(Attributes.ARMOR, ARMOR_MODIFIER_ID, 4.0D,
                AttributeModifier.Operation.ADDITION);
    }

    @Override
    public double getAttributeModifierValue(int amplifier, AttributeModifier modifier) {
        return amplifier >= 2 ? 10.0D : amplifier == 1 ? 6.0D : 4.0D;
    }
}
