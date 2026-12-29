package dev.espiral.arsenal.registry;

import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.world.level.GameRules;

public final class ModGameRules {
    public static final GameRules.Key<GameRules.BooleanValue> ALLY_DEATH_PE_LOSS =
            GameRuleRegistry.register("espiralAllyDeathPeLoss", GameRules.Category.PLAYER,
                    GameRuleFactory.createBooleanRule(true));

    private ModGameRules() {}

    public static void register() {
        // Initialize the registry entry before any world reads its saved game rules.
    }
}
