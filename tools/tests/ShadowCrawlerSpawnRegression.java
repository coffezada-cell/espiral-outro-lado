import dev.espiral.arsenal.system.ShadowCrawlerSpawnRules;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;

public final class ShadowCrawlerSpawnRegression {
    public static void main(String[] args) {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        RandomSource random = RandomSource.create(184721);
        int crawlers = 0, babies = 0, attempts = 1000000;
        for (int i = 0; i < attempts; i++) {
            if (ShadowCrawlerSpawnRules.shouldReplaceZombie(EntityType.ZOMBIE, Level.OVERWORLD, random)) crawlers++;
            else if (Zombie.getSpawnAsBabyOdds(random)) babies++;
        }
        if (Math.abs(crawlers - babies) > attempts * 0.001)
            throw new AssertionError("Crawler and vanilla baby frequencies differ: " + crawlers + " / " + babies);
        for (int i = 0; i < 10000; i++) {
            if (ShadowCrawlerSpawnRules.shouldReplaceZombie(EntityType.SKELETON, Level.OVERWORLD, random)
                    || ShadowCrawlerSpawnRules.shouldReplaceZombie(EntityType.ZOMBIE, Level.NETHER, random)
                    || ShadowCrawlerSpawnRules.shouldReplaceZombie(EntityType.ZOMBIE, Level.END, random))
                throw new AssertionError("Other mobs and dimensions must remain unchanged");
        }
        System.out.println("PASS: " + attempts + " natural zombie opportunities; crawlers=" + crawlers
                + ", vanilla babies=" + babies + "; other mobs/dimensions unchanged");
    }
}
