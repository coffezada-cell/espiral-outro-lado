package dev.espiral.arsenal.entity;

import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Each casting boss controls its own targets for the same two-second window. */
final class CompelledGaze {
    private static final int DURATION = 40;
    private final Map<UUID, Long> expires = new HashMap<>();

    void apply(LivingEntity caster, Player player) {
        expires.put(player.getUUID(), caster.level().getGameTime() + DURATION);
        player.lookAt(Anchor.EYES, caster.getEyePosition());
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DURATION, 4), caster);
    }

    boolean affects(Player player) {
        return expires.getOrDefault(player.getUUID(), 0L) > player.level().getGameTime();
    }

    void tick(LivingEntity caster) {
        expires.entrySet().removeIf(entry -> {
            Player player = caster.level().getPlayerByUUID(entry.getKey());
            if (caster.level().getGameTime() >= entry.getValue() || player == null
                    || !player.isAlive() || player.isSpectator()) return true;
            player.lookAt(Anchor.EYES, caster.getEyePosition());
            return false;
        });
    }
}
