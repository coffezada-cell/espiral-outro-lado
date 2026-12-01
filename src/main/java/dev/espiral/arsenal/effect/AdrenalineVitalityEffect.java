package dev.espiral.arsenal.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class AdrenalineVitalityEffect extends MobEffect {
    private static final String HEALTH_MODIFIER_ID = "918b0b5c-cc95-4f52-8a58-45ce84552069";

    public AdrenalineVitalityEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xCB384F);
        addAttributeModifier(Attributes.MAX_HEALTH, HEALTH_MODIFIER_ID, 6.0D,
                AttributeModifier.Operation.ADDITION);
    }
}
