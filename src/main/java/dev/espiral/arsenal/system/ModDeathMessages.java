package dev.espiral.arsenal.system;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Changes only the death text while preserving the original damage type and attacker. */
public final class ModDeathMessages {
    public enum Cause {
        RITUAL("ritual"),
        FIREARM("firearm"),
        UNCONTROLLABLE_HATE("uncontrollable_hate"),
        BOMBORO("bomboro"),
        COROTINHO_SDOL("corotinho_sdol"),
        MAISER("maiser"),
        OVERDOSE("overdose"),
        ADRENALINE_OVERDOSE("adrenaline_overdose"),
        MEDICATION_OVERDOSE("medication_overdose"),
        DIRTY_BANDAGE("dirty_bandage");

        private final String id;

        Cause(String id) {
            this.id = id;
        }
    }

    private ModDeathMessages() {}

    public static DamageSource ritual(ServerPlayer attacker) {
        return withMessage(attacker.damageSources().playerAttack(attacker), Cause.RITUAL);
    }

    public static DamageSource firearm(ServerPlayer attacker) {
        return withMessage(attacker.damageSources().playerAttack(attacker), Cause.FIREARM);
    }

    public static boolean isFirearm(DamageSource source) {
        return source instanceof NamedDamageSource named && named.cause == Cause.FIREARM;
    }

    public static DamageSource selfInflicted(LivingEntity player, Cause cause) {
        return withMessage(player.damageSources().magic(), cause);
    }

    private static DamageSource withMessage(DamageSource original, Cause cause) {
        return new NamedDamageSource(original, cause);
    }

    private static final class NamedDamageSource extends DamageSource {
        private final Cause cause;

        private NamedDamageSource(DamageSource original, Cause cause) {
            super(original.typeHolder(), original.getDirectEntity(), original.getEntity());
            this.cause = cause;
        }

        @Override
        public Component getLocalizedDeathMessage(LivingEntity victim) {
            String key = "death.attack.espiral_arsenal." + cause.id;
            Entity attacker = getEntity();
            if (attacker == null) attacker = victim.getKillCredit();
            if (attacker != null) {
                return Component.translatable(key + ".player",
                        victim.getDisplayName(), attacker.getDisplayName());
            }
            return Component.translatable(key, victim.getDisplayName());
        }
    }
}
