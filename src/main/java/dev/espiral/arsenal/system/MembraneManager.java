package dev.espiral.arsenal.system;

/*
 * Lógica da membrana e seus efeitos sobre áreas do mundo.
 * Consulte também MembraneDeaths para a contribuição de mortes na fragilidade.
 */

import dev.espiral.arsenal.entity.ElementalRelations;
import dev.espiral.arsenal.entity.OrderNpcEntity;
import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.registry.ModEntities;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.VillagerPanicTrigger;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class MembraneManager {
    private static final double MEASUREMENT_RADIUS = 32.0D;
    private static final double SEARCH_RADIUS = 96.0D;
    private static final int UPDATE_TICKS = 40;
    private static final float[] TRANSFORMATION_CHANCES = {0.0F, 0.05F, 0.15F, 0.40F, 0.50F, 0.65F};
    private static final Map<ServerLevel, List<Zone>> ZONES = new IdentityHashMap<>();
    private static final Map<ServerLevel, Map<UUID, FearBladeSource>> FEAR_BLADE_SOURCES = new IdentityHashMap<>();

    private MembraneManager() {}

    public static void register() {
        MembraneBlockSources.register();
        VillagerCorruptionEvents.register();
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity.level() instanceof ServerLevel level)) return;
            int stage = stageAt(level, entity.position());
            if (entity instanceof Villager villager) {
                VillagerCorruptionEvents.finishDeath(villager);
                MembraneDeaths.get(level).record(entity.blockPosition(), level.getGameTime());
            }
            EntityType<? extends Mob> replacement = entity instanceof Pig ? EntityType.ZOGLIN
                    : entity instanceof Cow ? ModEntities.BUFFALIN
                    : entity instanceof Sheep ? ModEntities.EWELIN
                    : (entity.getType() == EntityType.SPIDER || entity.getType() == EntityType.CAVE_SPIDER)
                            && source.getEntity() instanceof ServerPlayer ? ModEntities.DESOVADA_SPIDER : null;
            if (replacement == null || stage == 0
                    || level.random.nextFloat() >= TRANSFORMATION_CHANCES[stage]) return;
            Mob transformed = replacement.create(level);
            if (transformed == null) return;
            transformed.moveTo(entity.getX(), entity.getY(), entity.getZ(), entity.getYRot(), 0.0F);
            level.addFreshEntity(transformed);
        });
        ServerTickEvents.END_SERVER_TICK.register(MembraneManager::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            ZONES.clear();
            FEAR_BLADE_SOURCES.clear();
        });
    }

    /** A conjuração equivale a três criaturas no local durante quinze segundos. */
    public static void fearBladeCast(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        FEAR_BLADE_SOURCES.computeIfAbsent(level, ignored -> new HashMap<>())
                .put(caster.getUUID(), new FearBladeSource(caster.position(), level.getGameTime() + 300L));
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % UPDATE_TICKS != 0) return;
        for (ServerLevel level : server.getAllLevels()) {
            updateLevel(level);
        }
    }

    private static void updateLevel(ServerLevel level) {
        long now = level.getGameTime();
        MembraneDeaths savedDeaths = MembraneDeaths.get(level);
        savedDeaths.prune(now);
        List<Source> sources = new ArrayList<>();
        List<LivingEntity> paranormal = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();
        Set<BlockPos> seenBlocks = new HashSet<>();
        Set<MembraneDeaths.Death> seenDeaths = Collections.newSetFromMap(new IdentityHashMap<>());
        for (ServerPlayer player : level.players()) {
            AABB search = player.getBoundingBox().inflate(SEARCH_RADIUS);
            for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, search)) {
                if (!seen.add(entity.getUUID()) || !entity.isAlive()) continue;
                if (entity instanceof Villager villager && VillagerPanicTrigger.hasHostile(villager)) {
                    sources.add(new Source(villager.position(), 0.0D, true, -1L));
                } else if (isParanormal(entity) || entity.getType() == EntityType.ZOGLIN) {
                    sources.add(new Source(entity.position(), paranormalWeight(entity), false, -1L));
                    if (isParanormal(entity)) paranormal.add(entity);
                }
            }
            for (BlockPos pos : MembraneBlockSources.nearby(level, search)) {
                if (seenBlocks.add(pos)) sources.add(new Source(Vec3.atCenterOf(pos),
                        MembraneBlockSources.WEIGHT, false, -1L));
            }
            for (MembraneDeaths.Death death : savedDeaths.nearby(player.blockPosition(), SEARCH_RADIUS)) {
                if (seenDeaths.add(death)) sources.add(new Source(Vec3.atCenterOf(death.position()),
                        0.0D, false, death.time()));
            }
        }
        Map<UUID, FearBladeSource> fearSources = FEAR_BLADE_SOURCES.get(level);
        if (fearSources != null) {
            fearSources.values().removeIf(source -> source.expiresAt() <= now);
            for (FearBladeSource source : fearSources.values())
                sources.add(new Source(source.position(), 3.0D, false, -1L));
            if (fearSources.isEmpty()) FEAR_BLADE_SOURCES.remove(level);
        }
        Map<Long, SourceBucket> sourceCells = new HashMap<>();
        for (Source source : sources) {
            BlockPos cell = BlockPos.containing(source.position());
            long key = BlockPos.asLong(cell.getX() >> 4, cell.getY() >> 4, cell.getZ() >> 4);
            sourceCells.computeIfAbsent(key, ignored -> new SourceBucket()).add(source, now);
        }
        Map<Long, Zone> zonesByCell = new HashMap<>();
        for (Source center : sources) {
            double creatures = 0.0D;
            int afraid = 0;
            int recentDeaths = 0;
            BlockPos lower = BlockPos.containing(center.position().subtract(MEASUREMENT_RADIUS, MEASUREMENT_RADIUS, MEASUREMENT_RADIUS));
            BlockPos upper = BlockPos.containing(center.position().add(MEASUREMENT_RADIUS, MEASUREMENT_RADIUS, MEASUREMENT_RADIUS));
            for (int x = lower.getX() >> 4; x <= upper.getX() >> 4; x++) {
                for (int y = lower.getY() >> 4; y <= upper.getY() >> 4; y++) {
                    for (int z = lower.getZ() >> 4; z <= upper.getZ() >> 4; z++) {
                        SourceBucket bucket = sourceCells.get(BlockPos.asLong(x, y, z));
                        if (bucket == null) continue;
                        if (bucketInsideRadius(center.position(), x, y, z)) {
                            creatures += bucket.weight;
                            afraid += bucket.afraid;
                            recentDeaths += bucket.recentDeaths;
                        } else {
                            for (Source source : bucket.sources) {
                                if (center.position().distanceToSqr(source.position())
                                        > MEASUREMENT_RADIUS * MEASUREMENT_RADIUS) continue;
                                creatures += source.weight();
                                if (source.afraid()) afraid++;
                                if (recentDeath(source, now)) recentDeaths++;
                            }
                        }
                    }
                }
            }
            int stage = Math.max(creatureStage(creatures),
                    Math.max(fearStage(afraid), deathStage(recentDeaths)));
            if (stage > 0) {
                BlockPos cell = BlockPos.containing(center.position());
                long key = BlockPos.asLong(cell.getX() >> 4, cell.getY() >> 4, cell.getZ() >> 4);
                Zone previous = zonesByCell.get(key);
                if (previous == null || stage > previous.stage()) {
                    zonesByCell.put(key, new Zone(center.position(), stage, radius(stage)));
                }
            }
        }
        ZONES.put(level, List.copyOf(zonesByCell.values()));
        for (LivingEntity entity : paranormal) {
            int stage = stageAt(level, entity.position());
            if (stage >= 2) entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION,
                    UPDATE_TICKS + 10, stage >= 4 ? 1 : 0, true, false));
            if (stage >= 3) entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,
                    UPDATE_TICKS + 10, stage >= 5 ? 1 : 0, true, false));
        }
        for (ServerPlayer player : level.players()) {
            int stage = stageAt(level, player.position());
            ModNetworking.sendMembraneStage(player, stage);
        }
    }

    public static void writeMistZones(ServerPlayer player, net.minecraft.network.FriendlyByteBuf buffer) {
        var nearby = ZONES.getOrDefault(player.serverLevel(), List.of()).stream()
                .filter(zone -> zone.center().distanceToSqr(player.position())
                        <= (zone.radius() + 48) * (zone.radius() + 48))
                .sorted(java.util.Comparator.comparingDouble(zone -> zone.center().distanceToSqr(player.position())))
                .limit(32).toList();
        buffer.writeVarInt(nearby.size());
        for (Zone zone : nearby) {
            buffer.writeDouble(zone.center().x);
            buffer.writeDouble(zone.center().y);
            buffer.writeDouble(zone.center().z);
            buffer.writeFloat((float) zone.radius());
            buffer.writeByte(zone.stage());
        }
    }

    public static int stageAt(ServerLevel level, Vec3 position) {
        int stage = 0;
        for (Zone zone : ZONES.getOrDefault(level, List.of())) {
            if (zone.center().distanceToSqr(position) <= zone.radius() * zone.radius()) {
                stage = Math.max(stage, zone.stage());
            }
        }
        return stage;
    }

    public static int stageForChunk(ServerLevel level, ChunkPos chunk) {
        int stage = 0;
        double x = chunk.getMiddleBlockX() + 0.5D;
        double z = chunk.getMiddleBlockZ() + 0.5D;
        for (Zone zone : ZONES.getOrDefault(level, List.of())) {
            double dx = zone.center().x - x;
            double dz = zone.center().z - z;
            double reach = zone.radius() + 12.0D;
            if (dx * dx + dz * dz <= reach * reach) stage = Math.max(stage, zone.stage());
        }
        return stage;
    }

    public static int ritualBonus(LivingEntity caster) {
        if (!(caster.level() instanceof ServerLevel level) || !isParanormal(caster)) return 0;
        return switch (stageAt(level, caster.position())) {
            case 3 -> 3;
            case 4 -> 6;
            case 5 -> 14;
            default -> 0;
        };
    }

    private static boolean isParanormal(LivingEntity entity) {
        return entity instanceof Mob && !(entity instanceof OrderNpcEntity)
                && !(entity instanceof dev.espiral.arsenal.entity.PacocaVendorEntity)
                && ElementalRelations.isModCreature(entity);
    }

    public static double paranormalWeight(LivingEntity entity) {
        EntityType<?> type = entity.getType();
        if (type == ModEntities.ARACNASITA) return 3.0D;
        if (type == EntityType.ZOGLIN || type == ModEntities.BUFFALIN
                || type == ModEntities.EWELIN) return 0.20D;
        if (type == ModEntities.DESOVADA_SPIDER) return 0.25D;
        if (entity instanceof dev.espiral.arsenal.entity.DeadSludgeSkeletonEntity) return 0.5D;
        if (type == ModEntities.QUIBUNGO) return 3.0D;
        if (type == ModEntities.SPINY_BLOOD_ZOMBIE || type == ModEntities.BESTIAL_BLOOD_ZOMBIE
                || type == ModEntities.UNCONTROLLED_ANARCHIC
                || type == ModEntities.ROOTED || type == ModEntities.LEMBRADO
                || type == ModEntities.ABERRADO) return 2.0D;
        return 1.0D;
    }

    private static int creatureStage(double count) {
        count = Math.round(count * 100.0D) / 100.0D;
        if (count > 20.0D) return 5;
        if (count >= 16.0D) return 4;
        if (count >= 11.0D) return 3;
        if (count >= 5.0D) return 2;
        return count >= 1.0D ? 1 : 0;
    }

    private static int fearStage(int count) {
        if (count > 20) return 5;
        if (count >= 17) return 4;
        if (count >= 13) return 3;
        if (count >= 8) return 2;
        return count >= 3 ? 1 : 0;
    }

    private static int deathStage(int recentDeaths) {
        if (recentDeaths > 20) return 5;
        if (recentDeaths >= 17) return 4;
        if (recentDeaths >= 13) return 3;
        if (recentDeaths >= 8) return 2;
        return recentDeaths >= 3 ? 1 : 0;
    }

    private static double radius(int stage) {
        return stage >= 5 ? 50.0D : stage >= 3 ? 40.0D : 32.0D;
    }

    private static boolean bucketInsideRadius(Vec3 center, int x, int y, int z) {
        double dx = Math.max(Math.abs(center.x - x * 16.0D), Math.abs(center.x - (x + 1) * 16.0D));
        double dy = Math.max(Math.abs(center.y - y * 16.0D), Math.abs(center.y - (y + 1) * 16.0D));
        double dz = Math.max(Math.abs(center.z - z * 16.0D), Math.abs(center.z - (z + 1) * 16.0D));
        return dx * dx + dy * dy + dz * dz <= MEASUREMENT_RADIUS * MEASUREMENT_RADIUS;
    }

    private static boolean recentDeath(Source source, long now) {
        long age = now - source.deathTime();
        return source.deathTime() >= 0L && age >= 0L && age < MembraneDeaths.MAX_AGE;
    }

    private static final class SourceBucket {
        private final List<Source> sources = new ArrayList<>();
        private double weight;
        private int afraid;
        private int recentDeaths;

        private void add(Source source, long now) {
            sources.add(source);
            weight += source.weight();
            if (source.afraid()) afraid++;
            if (recentDeath(source, now)) recentDeaths++;
        }
    }

    private record Source(Vec3 position, double weight, boolean afraid, long deathTime) {}
    private record FearBladeSource(Vec3 position, long expiresAt) {}
    private record Zone(Vec3 center, int stage, double radius) {}
}
