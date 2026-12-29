package dev.espiral.arsenal.registry;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.system.ModDeathMessages;
import dev.espiral.arsenal.effect.BleedingEffect;
import dev.espiral.arsenal.effect.ParalyzedEffect;
import dev.espiral.arsenal.effect.PurgatoryBoundEffect;
import dev.espiral.arsenal.effect.DesolatedEffect;
import dev.espiral.arsenal.effect.DebilitatedEffect;
import dev.espiral.arsenal.effect.FrightenedEffect;
import dev.espiral.arsenal.effect.CinerariaEffect;
import dev.espiral.arsenal.effect.NoiseScreenEffect;
import dev.espiral.arsenal.effect.BloodArmorEffect;
import dev.espiral.arsenal.effect.HealingOverTimeEffect;
import dev.espiral.arsenal.effect.AdrenalineVitalityEffect;
import dev.espiral.arsenal.effect.DependenteEffect;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;

public final class ModEffects {
    public static final MobEffect BLEEDING = Registry.register(BuiltInRegistries.MOB_EFFECT,
            EspiralArsenal.id("bleeding"), new BleedingEffect());
    public static final MobEffect PARALYZED = Registry.register(BuiltInRegistries.MOB_EFFECT,
            EspiralArsenal.id("paralyzed"), new ParalyzedEffect());
    public static final MobEffect PURGATORY_BOUND = Registry.register(BuiltInRegistries.MOB_EFFECT,
            EspiralArsenal.id("purgatory_bound"), new PurgatoryBoundEffect());
    public static final MobEffect DESOLATED = Registry.register(BuiltInRegistries.MOB_EFFECT,
            EspiralArsenal.id("desolated"), new DesolatedEffect());
    public static final MobEffect DEBILITATED = Registry.register(BuiltInRegistries.MOB_EFFECT,
            EspiralArsenal.id("debilitated"), new DebilitatedEffect());
    public static final MobEffect FRIGHTENED = Registry.register(BuiltInRegistries.MOB_EFFECT,
            EspiralArsenal.id("frightened"), new FrightenedEffect());
    public static final MobEffect CINERARIA = Registry.register(BuiltInRegistries.MOB_EFFECT,
            EspiralArsenal.id("cineraria"), new CinerariaEffect());
    public static final MobEffect NOISE_SCREEN = Registry.register(BuiltInRegistries.MOB_EFFECT,
            EspiralArsenal.id("noise_screen"), new NoiseScreenEffect());
    public static final MobEffect BLOOD_ARMOR = Registry.register(BuiltInRegistries.MOB_EFFECT,
            EspiralArsenal.id("blood_armor"), new BloodArmorEffect());
    public static final MobEffect DEPENDENT = Registry.register(BuiltInRegistries.MOB_EFFECT,
            EspiralArsenal.id("dependente"), new DependenteEffect());
    public static final MobEffect HEALING_OVER_TIME = Registry.register(BuiltInRegistries.MOB_EFFECT,
            EspiralArsenal.id("healing_over_time"), new HealingOverTimeEffect());
    public static final MobEffect ADRENALINE_VITALITY = Registry.register(BuiltInRegistries.MOB_EFFECT,
            EspiralArsenal.id("adrenaline_vitality"), new AdrenalineVitalityEffect());

    public static final MobEffect BROKEN = negative("alquebrado", 0x8555A7);
    public static final MobEffect FLASH = negative("ofuscado", 0xFFFFEE);
    public static final MobEffect OVERDOSE = Registry.register(BuiltInRegistries.MOB_EFFECT,
            EspiralArsenal.id("overdose"), new MobEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0x638552) {
                @Override public boolean isDurationEffectTick(int duration, int amplifier) { return duration % 10 == 0; }
                @Override public void applyEffectTick(net.minecraft.world.entity.LivingEntity target, int amplifier) {
                    if (!target.level().isClientSide) target.hurt(ModDeathMessages.selfInflicted(target, ModDeathMessages.Cause.OVERDOSE), 1);
                }
            });

    private static MobEffect negative(String name, int color) {
        return Registry.register(BuiltInRegistries.MOB_EFFECT, EspiralArsenal.id(name),
                new MobEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, color) {});
    }

    private ModEffects() {
    }

    public static void register() {
    }
}
