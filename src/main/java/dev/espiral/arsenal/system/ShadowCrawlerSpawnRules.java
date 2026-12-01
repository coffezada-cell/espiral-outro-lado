package dev.espiral.arsenal.system;

import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Reuses validated natural zombie opportunities instead of running extra spawn attempts. */
public final class ShadowCrawlerSpawnRules {
    private ShadowCrawlerSpawnRules() {}

    public static boolean shouldReplaceZombie(EntityType<?> type, ResourceKey<Level> dimension, RandomSource random) {
        // Vanilla makes 1/20 remaining zombies babies. Allocating 1/21 zombie
        // opportunities to crawlers gives the same frequency: (20/21) * (1/20).
        return type == EntityType.ZOMBIE && dimension == Level.OVERWORLD && random.nextInt(21) == 0;
    }
}
