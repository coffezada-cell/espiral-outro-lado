package dev.espiral.arsenal.system;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Target-independent, non-critical damage from the same calculator used during a cast. */
public final class RitualDamagePreview {
    private RitualDamagePreview() {}

    public static float bonus(ServerPlayer player, RitualDefinition ritual) {
        return bonus(player, ritual, RitualCatalysts.isNearby(player, ritual.element()));
    }

    public static float bonus(ServerPlayer player, RitualDefinition ritual, boolean enhanced) {
        try (var scope = RitualCatalysts.use(enhanced)) {
            var bonus = DamageCalculator.bonuses(player, null, ItemStack.EMPTY, true, true,
                    ritual.element(), player.level().getGameTime(), skill -> SkillManager.has(player, skill),
                    RitualManager.isHatredActive(player), false, false);
            float result = (float) bonus.fixed() + NexSystem.attackBonus(player, true)
                    + ParanormalPowers.attackBonus(player, true, true);
            if (RitualManager.isHatredActive(player))
                result += RitualManager.hatredTier(player) >= 2 ? 2 : RitualManager.hatredTier(player) == 0 ? -1 : 0;
            if (RitualManager.otherSideStrengthTier(player) >= 1) result += 2;
            return result + WeaponData.fingerBonus(player, ritual);
        }
    }
}
