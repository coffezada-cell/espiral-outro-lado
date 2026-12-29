package dev.espiral.arsenal.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.UUID;

public final class BloodArmorEffect extends MobEffect {
    public interface Visibility {
        boolean espiral$bloodArmorVisible();
    }

    private static final UUID ARMOR_MODIFIER_ID = UUID.fromString("a2d4ea4b-b375-47a1-92e6-8bfcbbca16e4");

    public BloodArmorEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x97151E);
        addAttributeModifier(Attributes.ARMOR, ARMOR_MODIFIER_ID.toString(), 4.0D,
                AttributeModifier.Operation.ADDITION);
    }

    // Tracking clients receive armor modifiers even when they lack the player's effect list.
    public static boolean hasSyncedArmor(LivingEntity entity) {
        var armor = entity.getAttribute(Attributes.ARMOR);
        return armor != null && armor.getModifier(ARMOR_MODIFIER_ID) != null;
    }

    @Override
    public double getAttributeModifierValue(int amplifier, AttributeModifier modifier) {
        return amplifier >= 2 ? 10.0D : amplifier == 1 ? 6.0D : 4.0D;
    }
}
