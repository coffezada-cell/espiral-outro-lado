package dev.espiral.arsenal.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class PurgatoryBoundEffect extends MobEffect {
    private static final String KNOCKBACK_RESISTANCE_ID = "b16e71c4-65da-4af0-aeb0-604b7d31bac3";

    public PurgatoryBoundEffect() {
        super(MobEffectCategory.HARMFUL, 0x781018);
        addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_RESISTANCE_ID,
                1.0D, AttributeModifier.Operation.ADDITION);
    }
}
