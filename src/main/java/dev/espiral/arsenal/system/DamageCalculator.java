package dev.espiral.arsenal.system;

import dev.espiral.arsenal.item.ManoplasItem;
import dev.espiral.arsenal.item.GauntletController;
import dev.espiral.arsenal.item.CommonFirearmItem;
import dev.espiral.arsenal.item.FirearmController;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class DamageCalculator {
    private DamageCalculator() {}

    public static Bonus bonuses(LivingEntity attacker, @Nullable LivingEntity target,
                                ItemStack weapon, boolean ranged, boolean ritual,
                                @Nullable ElementType element, long gameTick,
                                Predicate<SkillDefinition> hasSkill, boolean hatredActive,
                                boolean includeAttackAttributeBonus,
                                boolean includeEnchantments) {
        BonusBuilder result = new BonusBuilder();
        boolean validWeapon = !ritual && WeaponData.isWeapon(weapon);

        result.add(skillBonus(attacker, ranged && !ritual && FirearmController.isFirearm(weapon),
                ritual, element, hasSkill));
        if (ritual && attacker instanceof ServerPlayer player
                && NexSystem.hasAffinity(player, element)) result.add(3.0D);
        if (ritual && RitualManager.isOtherSideStrengthActive(attacker)) result.add(2.0D);
        if (validWeapon && ranged && hasSkill.test(SkillDefinition.SHELL_LOADER)
                && isShotgun(weapon)) {
            result.add(1.0D);
        }
        if (ritual) result.add(RitualCatalysts.damageBonus());
        if (ritual && attacker.hasEffect(ModEffects.CINERARIA)) result.add(7.0D);
        if (attacker.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.COLOSSO)) result.add(2.0D);
        if (attacker.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.FAIXAS_FANTASMA)) {
            if (validWeapon && ranged && FirearmController.isFirearm(weapon)) result.add(1.0D);
            if (attacker.isShiftKeyDown()) result.add(3.0D);
        }

        if (validWeapon && GauntletController.isPairEquipped(attacker) && isGauntletEmpowered(weapon, gameTick)) {
            result.addRandom(3.0D, 7.0D, true);
        }
        if (validWeapon && WeaponData.has(weapon, ModificationType.LETHAL)) result.add(1.0D);
        if (validWeapon && weapon.is(ModItems.PUNHAL_X) && attacker.isShiftKeyDown()) result.add(2.0D);
        if (validWeapon && !ranged && weapon.is(ModItems.KATANA_AGATA)
                && attacker.isShiftKeyDown()) result.add(3.0D);
        if (validWeapon && WeaponData.has(weapon, CurseType.PREDATORY)) {
            result.add(elementalBonus(3.0D, ElementType.BLOOD, element, target));
        }
        if (validWeapon && WeaponData.has(weapon, CurseType.ENERGETIC)) {
            double multiplier = elementalMultiplier(ElementType.ENERGY, element, target);
            result.addRandom(0.5D * multiplier, 4.0D * multiplier, false);
        }
        if (validWeapon && WeaponData.has(weapon, CurseType.SCORCHING)) result.add(1.0D);
        if (validWeapon && WeaponData.has(weapon, CurseType.SNEAKY) && attacker.isShiftKeyDown()) {
            result.add(4.0D);
        }
        if (validWeapon && WeaponData.has(weapon, CurseType.TIMELESS)) {
            result.add(elementalBonus(2.0D, ElementType.DEATH, element, target));
        }
        if (hatredActive) {
            result.add(4.0D);
            if (validWeapon && attacker instanceof ServerPlayer player
                    && RitualCatalysts.buffEnhanced(player, RitualDefinition.UNCONTROLLABLE_HATE)) result.add(2.0D);
        }

        if (validWeapon) {
            if (weapon.is(ModItems.BESTIAL_DESCONTROLADA)
                    && WeaponData.atrociousTier(weapon, gameTick) < 0) {
                result.addAfterMultipliers(2.0D * elementalMultiplier(ElementType.BLOOD, null, target));
            }
            ElementType temporaryElement = WeaponData.temporaryRitualElement(weapon, gameTick);
            if (temporaryElement != null) {
                result.addAfterMultipliers(WeaponData.temporaryRitualBonus(weapon, gameTick)
                        * elementalMultiplier(temporaryElement, null, target));
            }
            for (WeaponData.TemporaryWeaponEffect effect
                    : WeaponData.temporaryWeaponEffects(weapon, gameTick)) {
                result.addAfterMultipliers(effect.bonus()
                        * elementalMultiplier(effect.element(), null, target));
            }
        }

        if (includeAttackAttributeBonus && !ranged && !ritual) {
            result.add(attackAttributeBonus(attacker, weapon));
        }
        if (includeEnchantments && !ranged && !ritual) {
            MobType mobType = target == null ? MobType.UNDEFINED : target.getMobType();
            result.add(EnchantmentHelper.getDamageBonus(weapon, mobType));
        }
        return result.build();
    }

    public static double skillBonus(LivingEntity attacker, boolean ranged, boolean ritual,
                                    @Nullable ElementType element,
                                    Predicate<SkillDefinition> hasSkill) {
        double bonus = 0.0D;
        if (ranged && !ritual && hasSkill.test(SkillDefinition.APPLIED_BALLISTICS)) bonus += 2.0D;
        if (!ranged && !ritual && hasSkill.test(SkillDefinition.HEAVY_STRIKE)) bonus += 2.0D;
        if (ritual && hasSkill.test(SkillDefinition.POTENT_RITUAL)) bonus += 2.0D;
        SkillDefinition specialist = specialistFor(element);
        if (ritual && specialist != null && hasSkill.test(specialist)) bonus += 3.0D;

        boolean labirinto = attacker.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.LABIRINTO);
        boolean antenna = attacker.getMainHandItem().is(ModItems.ANTENA)
                || attacker.getOffhandItem().is(ModItems.ANTENA);
        if (ritual && labirinto) bonus += 4.0D;
        if (ritual && antenna) bonus += labirinto ? 6.0D : 3.0D;
        return bonus;
    }

    public static double attackAttributeBonus(LivingEntity attacker, ItemStack weapon) {
        double weaponBase = itemAttributeValue(weapon, Attributes.ATTACK_DAMAGE, 1.0D);
        AttributeInstance instance = attacker.getAttribute(Attributes.ATTACK_DAMAGE);
        if (instance == null) return 0.0D;

        List<AttributeModifier> modifiers = new ArrayList<>(instance.getModifiers());
        replaceItemModifiers(modifiers, attacker.getMainHandItem(), ItemStack.EMPTY,
                Attributes.ATTACK_DAMAGE);
        replaceItemModifiers(modifiers, ItemStack.EMPTY, weapon, Attributes.ATTACK_DAMAGE);
        double simulatedValue = applyModifiers(instance.getBaseValue(), modifiers);
        return simulatedValue - weaponBase;
    }

    public static double itemAttributeValue(ItemStack stack, Attribute attribute, double baseValue) {
        return applyModifiers(baseValue,
                stack.getAttributeModifiers(EquipmentSlot.MAINHAND).get(attribute));
    }

    private static void replaceItemModifiers(List<AttributeModifier> modifiers,
                                             ItemStack removeFrom, ItemStack addFrom,
                                             Attribute attribute) {
        for (AttributeModifier modifier
                : removeFrom.getAttributeModifiers(EquipmentSlot.MAINHAND).get(attribute)) {
            modifiers.removeIf(existing -> existing.getId().equals(modifier.getId()));
        }
        for (AttributeModifier modifier
                : addFrom.getAttributeModifiers(EquipmentSlot.MAINHAND).get(attribute)) {
            modifiers.removeIf(existing -> existing.getId().equals(modifier.getId()));
            modifiers.add(modifier);
        }
    }

    private static double applyModifiers(double baseValue,
                                         Iterable<AttributeModifier> modifiers) {
        double additions = 0.0D;
        double multiplyBase = 0.0D;
        List<Double> multiplyTotal = new ArrayList<>();
        for (AttributeModifier modifier : modifiers) {
            switch (modifier.getOperation()) {
                case ADDITION -> additions += modifier.getAmount();
                case MULTIPLY_BASE -> multiplyBase += modifier.getAmount();
                case MULTIPLY_TOTAL -> multiplyTotal.add(modifier.getAmount());
            }
        }
        double value = baseValue + additions + baseValue * multiplyBase;
        for (double amount : multiplyTotal) value *= 1.0D + amount;
        return value;
    }

    private static boolean isGauntletEmpowered(ItemStack weapon, long gameTick) {
        return weapon.getItem() instanceof ManoplasItem && weapon.getTag() != null
                && weapon.getTag().getLong(ManoplasItem.EMPOWERED_UNTIL_TAG) > gameTick;
    }

    private static boolean isShotgun(ItemStack weapon) {
        return weapon.getItem() instanceof CommonFirearmItem firearm && firearm.shotgun()
                || weapon.is(ModItems.DOZE_ALHEIA)
                || weapon.is(ModItems.DOZE_BORIS)
                || weapon.is(ModItems.DOZE_SANGUE);
    }

    private static double elementalBonus(double base, ElementType bonusElement,
                                         @Nullable ElementType primaryElement,
                                         @Nullable LivingEntity target) {
        return base * elementalMultiplier(bonusElement, primaryElement, target);
    }

    private static double elementalMultiplier(ElementType bonusElement,
                                              @Nullable ElementType primaryElement,
                                              @Nullable LivingEntity target) {
        return target != null && primaryElement != bonusElement
                && target.getTags().contains("espiral_vulneravel_" + bonusElement.id()) ? 2.0D : 1.0D;
    }

    private static SkillDefinition specialistFor(@Nullable ElementType element) {
        if (element == null) return null;
        return switch (element) {
            case BLOOD -> SkillDefinition.SPECIALIST_BLOOD;
            case DEATH -> SkillDefinition.SPECIALIST_DEATH;
            case ENERGY -> SkillDefinition.SPECIALIST_ENERGY;
            case KNOWLEDGE -> SkillDefinition.SPECIALIST_KNOWLEDGE;
            case FEAR -> null;
        };
    }

    public static final class Bonus {
        private final double fixed;
        private final double afterMultipliers;
        private final List<RandomTerm> randomTerms;
        private final boolean gauntletEmpowered;

        private Bonus(double fixed, double afterMultipliers, List<RandomTerm> randomTerms,
                      boolean gauntletEmpowered) {
            this.fixed = fixed;
            this.afterMultipliers = afterMultipliers;
            this.randomTerms = List.copyOf(randomTerms);
            this.gauntletEmpowered = gauntletEmpowered;
        }

        public double fixed() { return fixed + afterMultipliers; }
        public double afterMultipliers() { return afterMultipliers; }
        public boolean gauntletEmpowered() { return gauntletEmpowered; }

        public double randomMinimum() {
            return randomTerms.stream().mapToDouble(RandomTerm::minimum).sum();
        }

        public double randomMaximum() {
            return randomTerms.stream().mapToDouble(RandomTerm::maximum).sum();
        }

        public float rollBeforeMultipliers(net.minecraft.util.RandomSource random) {
            double value = fixed;
            for (RandomTerm term : randomTerms) {
                value += term.minimum() + random.nextDouble() * (term.maximum() - term.minimum());
            }
            return (float) value;
        }
    }

    private record RandomTerm(double minimum, double maximum) {}

    private static final class BonusBuilder {
        private double fixed;
        private double afterMultipliers;
        private final List<RandomTerm> randomTerms = new ArrayList<>();
        private boolean gauntletEmpowered;

        private void add(double value) { fixed += value; }
        private void addAfterMultipliers(double value) { afterMultipliers += value; }

        private void addRandom(double minimum, double maximum, boolean gauntlet) {
            randomTerms.add(new RandomTerm(minimum, maximum));
            gauntletEmpowered |= gauntlet;
        }

        private Bonus build() {
            return new Bonus(fixed, afterMultipliers, randomTerms, gauntletEmpowered);
        }
    }
}
