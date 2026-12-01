package dev.espiral.arsenal.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class NoiseScreenEffect extends MobEffect {
    private static final String ARMOR_ID = "efb036c2-8c1d-483f-84a4-60a7d207239a";

    public NoiseScreenEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xB535F2);
        addAttributeModifier(Attributes.ARMOR, ARMOR_ID, 7.0D,
                AttributeModifier.Operation.ADDITION);
    }
}
