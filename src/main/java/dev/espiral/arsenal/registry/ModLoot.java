package dev.espiral.arsenal.registry;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.RewardChestLoot;
import dev.espiral.arsenal.system.RitualDefinition;
import dev.espiral.arsenal.system.SkillDefinition;
import net.fabricmc.fabric.api.loot.v2.LootTableEvents;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

public final class ModLoot {
    private static final float NORMAL_CHEST_RITUAL_CHANCE = 0.006F;

    private ModLoot() {}

    public static void register() {
        LootTableEvents.MODIFY.register((resourceManager, lootManager, id, tableBuilder, source) -> {
            if (source.isBuiltin() && id.getNamespace().equals("minecraft")) {
                if (id.getPath().equals("chests/village/village_plains_house")) {
                    tableBuilder.withPool(LootPool.lootPool().when(LootItemRandomChanceCondition.randomChance(0.25F))
                            .add(LootItem.lootTableItem(ModItems.PEANUT))
                            .add(LootItem.lootTableItem(ModItems.GANJA_SEEDS)));
                } else if (id.getPath().equals("chests/simple_dungeon")) {
                    tableBuilder.withPool(LootPool.lootPool().when(LootItemRandomChanceCondition.randomChance(0.08F))
                            .add(LootItem.lootTableItem(ModItems.FURY_LARVA))
                            .add(LootItem.lootTableItem(ModItems.SEVERED_FINGER)));
                }
            }
            if (!id.getNamespace().equals(EspiralArsenal.MOD_ID)
                    || !id.getPath().matches("chests/(sangue|morte|energia|conhecimento)_nivel_[1-3]")) return;
            String elementId = id.getPath().substring("chests/".length()).split("_nivel_")[0];
            ElementType element = ElementType.findById(elementId);

            LootPool.Builder skills = LootPool.lootPool()
                    .setRolls(ConstantValue.exactly(1.0F))
                    .when(LootItemRandomChanceCondition.randomChance(0.18F));
            for (SkillDefinition skill : SkillDefinition.values()) {
                skills.add(LootItem.lootTableItem(ModItems.skillPaper(skill)));
            }
            tableBuilder.withPool(skills);

            LootPool.Builder rituals = LootPool.lootPool()
                    .setRolls(ConstantValue.exactly(1.0F))
                    .when(LootItemRandomChanceCondition.randomChance(NORMAL_CHEST_RITUAL_CHANCE));
            for (RitualDefinition ritual : RitualDefinition.values()) {
                if (ritual.element() == element) {
                    rituals.add(LootItem.lootTableItem(ModItems.ritualPaper(ritual))
                            .setWeight(RewardChestLoot.ritualWeight(ritual)));
                }
            }
            tableBuilder.withPool(rituals);
        });
    }
}
