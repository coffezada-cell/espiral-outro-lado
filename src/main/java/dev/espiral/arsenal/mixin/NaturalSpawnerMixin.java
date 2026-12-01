package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.system.MembraneManager;
import dev.espiral.arsenal.system.ShadowCrawlerSpawnRules;
import dev.espiral.arsenal.registry.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NaturalSpawner.class)
public abstract class NaturalSpawnerMixin {
    @Inject(method = "getMobForSpawn", at = @At("RETURN"), cancellable = true)
    private static void espiral$naturalShadowCrawler(ServerLevel level, EntityType<?> type,
                                                    CallbackInfoReturnable<Mob> callback) {
        if (callback.getReturnValue() == null
                || !ShadowCrawlerSpawnRules.shouldReplaceZombie(type, level.dimension(), level.random)) return;
        var crawler = ModEntities.SHADOW_CRAWLER.create(level);
        if (crawler != null) callback.setReturnValue(crawler);
    }

    @Inject(method = "spawnForChunk", at = @At("TAIL"))
    private static void espiral$extraVanillaHostileAttempt(ServerLevel level, LevelChunk chunk,
                                                           NaturalSpawner.SpawnState state,
                                                           boolean spawnAnimals, boolean spawnMonsters,
                                                           boolean spawnPersistent, CallbackInfo ci) {
        if (!spawnMonsters) return;
        int stage = MembraneManager.stageForChunk(level, chunk.getPos());
        if (stage == 0 || level.random.nextFloat() >= 0.05F + (stage - 1) * 0.10F) return;
        NaturalSpawnerSpawnStateAccessor access = (NaturalSpawnerSpawnStateAccessor) state;
        if (!access.espiral$canSpawnForCategory(MobCategory.MONSTER, chunk.getPos())) return;
        NaturalSpawner.spawnCategoryForChunk(MobCategory.MONSTER, level, chunk,
                (type, pos, targetChunk) -> "minecraft".equals(BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace())
                        && access.espiral$canSpawn(type, pos, targetChunk),
                access::espiral$afterSpawn);
    }
}
