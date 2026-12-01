package dev.espiral.arsenal.system;

import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.List;

/** The same loot is awarded at the final death of sludge remains or a drowned. */
public final class SludgeDeathLoot {
    private SludgeDeathLoot() {}

    public static void drop(Mob mob, boolean rooted, int looting) {
        mob.spawnAtLocation(ModItems.CHAVE_MORTE);
        mob.spawnAtLocation(ModItems.RELATORIO_DE_MISSAO);
        int level = Mth.clamp(looting, 0, 3);
        float[] componentChance = {0.80F, 0.90F, 0.95F, 1.0F};
        int[] componentMin = {1, 2, 3, 5};
        int[] componentMax = {4, 4, 5, 7};
        if (mob.getRandom().nextFloat() < componentChance[level]) {
            var components = ModItems.RITUAL_COMPONENTS.stream()
                    .filter(item -> item.element() == ElementType.DEATH).toList();
            int count = componentMin[level] + mob.getRandom().nextInt(componentMax[level] - componentMin[level] + 1);
            mob.spawnAtLocation(new ItemStack(components.get(mob.getRandom().nextInt(components.size())), count));
        }
        if (rooted) {
            float[] ritualChance = {0.02F, 0.06F, 0.12F, 0.24F};
            if (mob.getRandom().nextFloat() < ritualChance[level]) {
                List<RitualDefinition> rituals = Arrays.stream(RitualDefinition.values())
                        .filter(ritual -> ritual.element() == ElementType.DEATH).toList();
                mob.spawnAtLocation(ModItems.ritualPaper(rituals.get(mob.getRandom().nextInt(rituals.size()))));
            }
            float[] flaskChance = {0.01F, 0.04F, 0.08F, 0.16F};
            if (mob.getRandom().nextFloat() < flaskChance[level]) {
                mob.spawnAtLocation(new ItemStack(ModItems.elementalFlask(ElementType.DEATH),
                        level == 3 ? 1 + mob.getRandom().nextInt(2) : 1));
            }
        } else {
            float[] ritualChance = {0.01F, 0.04F, 0.08F, 0.16F};
            if (mob.getRandom().nextFloat() < ritualChance[level]) {
                List<RitualDefinition> rituals = List.of(RitualDefinition.CICATRIZATION,
                        RitualDefinition.DECAY, RitualDefinition.MUD_TENTACLES,
                        RitualDefinition.DEATH_TOUCH);
                mob.spawnAtLocation(ModItems.ritualPaper(rituals.get(mob.getRandom().nextInt(rituals.size()))));
            }
        }
    }
}
