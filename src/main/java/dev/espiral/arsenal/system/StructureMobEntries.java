package dev.espiral.arsenal.system;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.worldgen.SurfaceTemplatePiece;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Refills authored structure mobs for new visitors without loading or generating chunks. */
public final class StructureMobEntries {
    private static final int SCAN_INTERVAL = 10;
    private static final int MAX_ACTIVE_JOBS = 4;
    private static final int MAX_SPAWNS_PER_TICK = 8;
    private static final Map<String, SpawnJob> JOBS = new LinkedHashMap<>();
    private static final Map<ResourceLocation, List<TemplateMob>> TEMPLATE_MOBS = new HashMap<>();
    private static final Set<String> RECONCILED_MISSIONS = new HashSet<>();
    private static final Map<UUID, Set<String>> PROCESSED_STAYS = new HashMap<>();

    private StructureMobEntries() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(StructureMobEntries::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            JOBS.clear();
            TEMPLATE_MOBS.clear();
            RECONCILED_MISSIONS.clear();
            PROCESSED_STAYS.clear();
        });
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % SCAN_INTERVAL == 0) scan(server);
        // Pause pending waves as well as new ones, preserving their already reserved budgets.
        if (!StructureRespawnSettings.enabled(server)) return;
        int remaining = MAX_SPAWNS_PER_TICK;
        for (SpawnJob job : List.copyOf(JOBS.values())) {
            if (remaining <= 0) break;
            if (isSuppressed(job.level, job.key)
                    || job.consumingFlame && !ConsumingFlames.hasFlame(job.level, job.key)) {
                finishVisit(server, job.key, job.newVisitors);
                JOBS.remove(job.key);
                continue;
            }
            if (!job.hasPlayersNearby(server)) {
                JOBS.remove(job.key);
                continue;
            }
            int fromThisJob = Math.min(2, remaining);
            while (fromThisJob-- > 0 && job.next < job.spawns.size()) {
                MobSpawn spawn = job.spawns.get(job.next);
                BlockPos block = BlockPos.containing(spawn.position);
                if (job.level.getChunkSource().getChunkNow(block.getX() >> 4, block.getZ() >> 4) == null)
                    break;
                spawn(job.level, spawn, job.bounds, job.boostNex);
                job.next++;
                remaining--;
            }
            if (job.next >= job.spawns.size()) {
                finishVisit(server, job.key, job.newVisitors);
                JOBS.remove(job.key);
            }
        }
    }

    private static void scan(MinecraftServer server) {
        ServerLevel level = server.getLevel(Level.OVERWORLD);
        if (level == null) return;
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Map<String, VisitorGroup> groups = new LinkedHashMap<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive() || player.level() != level || player.isSpectator()) continue;
            ChunkPos position = player.chunkPosition();
            ChunkAccess chunk = level.getChunkSource().getChunkNow(position.x, position.z);
            if (chunk == null) continue;
            for (var entry : chunk.getAllStarts().entrySet()) {
                addIfInside(registry, player, entry.getKey(), entry.getValue(), groups);
            }
            for (var entry : chunk.getAllReferences().entrySet()) {
                for (long packed : entry.getValue()) {
                    ChunkPos origin = new ChunkPos(packed);
                    ChunkAccess startChunk = level.getChunkSource().getChunkNow(origin.x, origin.z);
                    if (startChunk == null) continue;
                    addIfInside(registry, player, entry.getKey(),
                            startChunk.getStartForStructure(entry.getKey()), groups);
                }
            }
        }
        // Only a new stay can start another wave. Leaving clears this in-memory guard.
        Map<UUID, Set<String>> currentlyInside = new HashMap<>();
        for (VisitorGroup group : groups.values())
            for (ServerPlayer player : group.players)
                currentlyInside.computeIfAbsent(player.getUUID(), ignored -> new HashSet<>()).add(group.key);
        PROCESSED_STAYS.entrySet().removeIf(entry -> !currentlyInside.containsKey(entry.getKey()));
        PROCESSED_STAYS.forEach((id, keys) -> keys.retainAll(currentlyInside.get(id)));
        for (VisitorGroup group : groups.values()) {
            String mission = missionFor(group.piece.missionTemplateId());
            if (mission != null) {
                if (RECONCILED_MISSIONS.add(group.key))
                    MissionStructureRestoration.enforceSingleMiniboss(level,
                            group.start.getBoundingBox(), mission);
                List<UUID> newVisitors = new ArrayList<>();
                for (ServerPlayer player : group.players) {
                    if (!((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.ENTERED_STRUCTURE_MOBS)
                            .contains(group.key)) newVisitors.add(player.getUUID());
                }
                markEntered(server, group.key, newVisitors);
                continue;
            }
            if (!StructureRespawnSettings.enabled(server)) continue;
            if (JOBS.containsKey(group.key) || JOBS.size() >= MAX_ACTIVE_JOBS) continue;
            List<UUID> newVisitors = new ArrayList<>();
            int revisitNex = 0;
            for (ServerPlayer player : group.players) {
                if (PROCESSED_STAYS.getOrDefault(player.getUUID(), Set.of()).contains(group.key)) continue;
                AttachmentTarget data = (AttachmentTarget) player;
                boolean visited = data.getAttachedOrCreate(ModAttachments.ENTERED_STRUCTURE_MOBS)
                        .contains(group.key);
                if (!visited) {
                    newVisitors.add(player.getUUID());
                    continue;
                }
                long last = lastVisit(player, group.key);
                if (last < 0) {
                    // Upgrade old worlds without unexpectedly spawning a wave on login.
                    finishVisit(server, group.key, List.of(player.getUUID()));
                } else if (level.getGameTime() - last >= StructureRespawnSettings.intervalTicks(server)) {
                    newVisitors.add(player.getUUID());
                    revisitNex = Math.max(revisitNex, NexSystem.nex(player));
                } else {
                    // Staying inside until the timer expires is not a return visit.
                    PROCESSED_STAYS.computeIfAbsent(player.getUUID(), ignored -> new HashSet<>())
                            .add(group.key);
                }
            }
            if (newVisitors.isEmpty()) continue;
            if (isSuppressed(level, group.key)) {
                finishVisit(server, group.key, newVisitors);
                continue;
            }
            ResourceLocation templateId = group.piece.mobTemplateId(level);
            List<TemplateMob> authored = templateMobs(level, templateId);
            if (authored.isEmpty()) {
                finishVisit(server, group.key, newVisitors);
                continue;
            }
            boolean baselineClaimed = ((AttachmentTarget) level)
                    .getAttachedOrCreate(ModAttachments.CLAIMED_STRUCTURE_MOB_BASELINES).contains(group.key)
                    || group.players.stream().anyMatch(player -> ((AttachmentTarget) player)
                    .getAttachedOrCreate(ModAttachments.ENTERED_STRUCTURE_MOBS).contains(group.key));
            List<MobSpawn> spawns = missingMobs(level, group, authored, newVisitors.size(), baselineClaimed);
            if (spawns == null) continue; // Wait for normal exploration to load every authored spawn chunk.
            if (spawns.isEmpty()) {
                finishVisit(server, group.key, newVisitors);
            } else {
                // Reserve each player's wave before spawning: leaving/disconnecting mid-job
                // must not let the already spawned part be awarded again on re-entry.
                finishVisit(server, group.key, newVisitors);
                JOBS.put(group.key, new SpawnJob(group.key, level,
                        group.start.getBoundingBox(), newVisitors, spawns, revisitNex));
            }
        }
    }

    private static String missionFor(ResourceLocation templateId) {
        if (!EspiralArsenal.MOD_ID.equals(templateId.getNamespace())) return null;
        return switch (templateId.getPath()) {
            case "missions/sanatorio" -> "sanatorio";
            case "missions/casa_carnical" -> "carnical";
            default -> null;
        };
    }

    private static void addIfInside(Registry<Structure> registry, ServerPlayer player,
                                    Structure structure, StructureStart start,
                                    Map<String, VisitorGroup> groups) {
        if (start == null || !start.isValid()) return;
        ResourceLocation id = registry.getKey(structure);
        if (id == null || !id.getNamespace().equals(EspiralArsenal.MOD_ID)) return;
        SurfaceTemplatePiece inside = null;
        for (var piece : start.getPieces()) {
            if (piece instanceof SurfaceTemplatePiece surface
                    && surface.getBoundingBox().isInside(player.blockPosition())) {
                inside = surface;
                break;
            }
        }
        if (inside == null) return;
        SurfaceTemplatePiece selectedPiece = inside;
        ChunkPos origin = start.getChunkPos();
        String key = id + "|" + origin.x + "|" + origin.z;
        VisitorGroup group = groups.computeIfAbsent(key,
                ignored -> new VisitorGroup(key, start, selectedPiece));
        if (!group.players.contains(player)) group.players.add(player);
    }

    /** Uses only loaded structure starts, so checking a broken door never generates chunks. */
    public static boolean isInsideModStructure(ServerLevel level, BlockPos pos) {
        return isInsideModStructure(level, pos, false);
    }

    public static boolean isInsideQuestStructure(ServerLevel level, BlockPos pos) {
        return isInsideModStructure(level, pos, true);
    }

    private static boolean isInsideModStructure(ServerLevel level, BlockPos pos, boolean excludeOrdo) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        ChunkAccess chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return false;
        for (var entry : chunk.getAllStarts().entrySet())
            if (containsModPiece(registry, entry.getKey(), entry.getValue(), pos, excludeOrdo)) return true;
        for (var entry : chunk.getAllReferences().entrySet()) {
            for (long packed : entry.getValue()) {
                ChunkPos origin = new ChunkPos(packed);
                ChunkAccess startChunk = level.getChunkSource().getChunkNow(origin.x, origin.z);
                if (startChunk != null && containsModPiece(registry, entry.getKey(),
                        startChunk.getStartForStructure(entry.getKey()), pos, excludeOrdo)) return true;
            }
        }
        return false;
    }

    private static boolean containsModPiece(Registry<Structure> registry, Structure structure,
                                            StructureStart start, BlockPos pos, boolean excludeOrdo) {
        ResourceLocation id = registry.getKey(structure);
        if (id == null || !EspiralArsenal.MOD_ID.equals(id.getNamespace())
                || excludeOrdo && id.getPath().equals("ordo_realitas")
                || start == null || !start.isValid()) return false;
        return start.getPieces().stream().anyMatch(piece -> piece instanceof SurfaceTemplatePiece
                && piece.getBoundingBox().isInside(pos));
    }

    /** Resolves a containing start using loaded chunks only. */
    private static VisitorGroup groupAt(ServerLevel level, BlockPos pos) {
        return groupAt(level, pos, false);
    }

    static String documentSiteAt(ServerLevel level, BlockPos pos) {
        VisitorGroup group = groupAt(level, pos, true);
        if (group == null) return null;
        return MissionProgress.documentSite(level, missionFor(group.piece.missionTemplateId()), group.piece.getBoundingBox());
    }

    private static VisitorGroup groupAt(ServerLevel level, BlockPos pos, boolean documentsOnly) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        ChunkAccess chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return null;
        for (var entry : chunk.getAllStarts().entrySet()) {
            VisitorGroup group = containingGroup(registry, entry.getKey(), entry.getValue(), pos, documentsOnly);
            if (group != null) return group;
        }
        for (var entry : chunk.getAllReferences().entrySet()) {
            for (long packed : entry.getValue()) {
                ChunkPos origin = new ChunkPos(packed);
                ChunkAccess startChunk = level.getChunkSource().getChunkNow(origin.x, origin.z);
                if (startChunk == null) continue;
                VisitorGroup group = containingGroup(registry, entry.getKey(),
                        startChunk.getStartForStructure(entry.getKey()), pos, documentsOnly);
                if (group != null) return group;
            }
        }
        return null;
    }

    private static VisitorGroup containingGroup(Registry<Structure> registry, Structure structure,
                                                 StructureStart start, BlockPos pos, boolean documentsOnly) {
        ResourceLocation id = registry.getKey(structure);
        if (id == null || !EspiralArsenal.MOD_ID.equals(id.getNamespace())
                || start == null || !start.isValid()) return null;
        for (var piece : start.getPieces()) {
            if (piece instanceof SurfaceTemplatePiece surface && piece.getBoundingBox().isInside(pos)
                    && (!documentsOnly || missionFor(surface.missionTemplateId()) != null))
                return new VisitorGroup(registry.getKey(structure) + "|" + start.getChunkPos().x
                        + "|" + start.getChunkPos().z, start, surface);
        }
        return null;
    }

    public static String structureKeyAt(ServerLevel level, BlockPos pos) {
        VisitorGroup group = groupAt(level, pos);
        return group == null ? null : group.key;
    }

    /** Refills a single authored baseline. Existing creatures and minibosses count toward it. */
    public static boolean refillFromConsumingFlame(ServerLevel level, BlockPos pos) {
        if (!StructureRespawnSettings.enabled(level.getServer())) return false;
        VisitorGroup group = groupAt(level, pos);
        if (group == null || !ConsumingFlames.hasFlame(level, group.key)
                || JOBS.containsKey(group.key) || JOBS.size() >= MAX_ACTIVE_JOBS) return false;
        BoundingBox bounds = group.start.getBoundingBox();
        List<UUID> visitors = level.players().stream()
                .filter(player -> player.isAlive() && !player.isSpectator()
                        && bounds.isInside(player.blockPosition()))
                .map(ServerPlayer::getUUID).toList();
        if (visitors.isEmpty()) return false;
        List<TemplateMob> authored = templateMobs(level, group.piece.mobTemplateId(level));
        List<MobSpawn> missing = missingMobs(level, group, authored, 1, false);
        if (missing == null) return false;
        if (!missing.isEmpty()) {
            finishVisit(level.getServer(), group.key, visitors);
            SpawnJob job = new SpawnJob(group.key, level, bounds, visitors, missing, 0);
            job.consumingFlame = true;
            JOBS.put(group.key, job);
        }
        return true;
    }

    public static void suppressAt(ServerLevel level, BlockPos pos) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        ChunkPos chunkPos = new ChunkPos(pos);
        ChunkAccess chunk = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
        if (chunk == null) return;
        for (var entry : chunk.getAllStarts().entrySet())
            suppressIfInside(level, registry, entry.getKey(), entry.getValue(), pos);
        for (var entry : chunk.getAllReferences().entrySet()) {
            for (long packed : entry.getValue()) {
                ChunkPos origin = new ChunkPos(packed);
                ChunkAccess startChunk = level.getChunkSource().getChunkNow(origin.x, origin.z);
                StructureStart start = startChunk != null
                        ? startChunk.getStartForStructure(entry.getKey()) : null;
                suppressIfInside(level, registry, entry.getKey(), start, pos);
            }
        }
    }

    private static void suppressIfInside(ServerLevel level, Registry<Structure> registry,
                                         Structure structure, StructureStart start, BlockPos pos) {
        if (start == null || !start.isValid()) return;
        ResourceLocation id = registry.getKey(structure);
        if (id == null || !EspiralArsenal.MOD_ID.equals(id.getNamespace())) return;
        if (start.getPieces().stream().noneMatch(piece -> piece instanceof SurfaceTemplatePiece
                && piece.getBoundingBox().isInside(pos))) return;
        String key = id + "|" + start.getChunkPos().x + "|" + start.getChunkPos().z;
        AttachmentTarget target = (AttachmentTarget) level;
        List<String> suppressed = target.getAttachedOrCreate(ModAttachments.SUPPRESSED_STRUCTURE_MOBS);
        if (suppressed.contains(key)) return;
        List<String> updated = new ArrayList<>(suppressed);
        updated.add(key);
        target.setAttached(ModAttachments.SUPPRESSED_STRUCTURE_MOBS, List.copyOf(updated));
        if (!ConsumingFlames.hasFlame(level, key)) JOBS.remove(key);
    }

    private static boolean isSuppressed(ServerLevel level, String key) {
        return ((AttachmentTarget) level).getAttachedOrCreate(ModAttachments.SUPPRESSED_STRUCTURE_MOBS)
                .contains(key) && !ConsumingFlames.hasFlame(level, key);
    }

    private static List<TemplateMob> templateMobs(ServerLevel level, ResourceLocation id) {
        return TEMPLATE_MOBS.computeIfAbsent(id, key -> {
            StructureTemplate template = level.getServer().getStructureManager().getOrCreate(key);
            ListTag entities = template.save(new CompoundTag()).getList("entities", Tag.TAG_COMPOUND);
            List<TemplateMob> mobs = new ArrayList<>();
            for (int i = 0; i < entities.size(); i++) {
                CompoundTag info = entities.getCompound(i);
                CompoundTag entityTag = info.getCompound("nbt");
                EntityType<?> type = EntityType.by(entityTag).orElse(null);
                if (type == null || !isStructureMob(type)) continue;
                ListTag pos = info.getList("pos", Tag.TAG_DOUBLE);
                if (pos.size() != 3) continue;
                mobs.add(new TemplateMob(type, new Vec3(pos.getDouble(0), pos.getDouble(1),
                        pos.getDouble(2)), entityTag.copy()));
            }
            return List.copyOf(mobs);
        });
    }

    private static boolean isStructureMob(EntityType<?> type) {
        MobCategory category = type.getCategory();
        if (category == MobCategory.MONSTER) return true;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return category == MobCategory.CREATURE && id.getNamespace().equals(EspiralArsenal.MOD_ID);
    }

    /** Null means a part of the structure is not loaded yet. No chunk load is requested. */
    private static List<MobSpawn> missingMobs(ServerLevel level, VisitorGroup group,
                                               List<TemplateMob> authored, int newVisitorCount,
                                               boolean baselineClaimed) {
        Map<EntityType<?>, List<MobSpawn>> byType = new LinkedHashMap<>();
        for (TemplateMob mob : authored) {
            Vec3 position = group.piece.mobWorldPosition(mob.relative);
            BlockPos block = BlockPos.containing(position);
            if (level.getChunkSource().getChunkNow(block.getX() >> 4, block.getZ() >> 4) == null)
                return null;
            byType.computeIfAbsent(mob.type, ignored -> new ArrayList<>())
                    .add(new MobSpawn(mob.type, mob.nbt, position));
        }
        BoundingBox bounds = group.start.getBoundingBox();
        AABB area = new AABB(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX() + 1.0D, bounds.maxY() + 1.0D, bounds.maxZ() + 1.0D);
        Map<EntityType<?>, Integer> existing = new HashMap<>();
        for (Mob mob : level.getEntitiesOfClass(Mob.class, area)) {
            if (mob.isAlive()) existing.merge(mob.getType(), 1, Integer::sum);
        }
        List<MobSpawn> missing = new ArrayList<>();
        for (var entry : byType.entrySet()) {
            List<MobSpawn> positions = entry.getValue();
            EntityType<?> type = entry.getKey();
            // Keep a single miniboss if one is authored into any other structure.
            int needed = StructureMobWaveBudget.additionalMobs(positions.size(), newVisitorCount,
                    existing.getOrDefault(type, 0), baselineClaimed, isMissionMiniboss(type));
            for (int i = 0; i < needed; i++) missing.add(positions.get(i % positions.size()));
        }
        return missing;
    }

    private static void spawn(ServerLevel level, MobSpawn spawn, BoundingBox bounds, int boostNex) {
        if (isMissionMiniboss(spawn.type)) {
            AABB area = new AABB(bounds.minX(), bounds.minY(), bounds.minZ(),
                    bounds.maxX() + 1.0D, bounds.maxY() + 1.0D, bounds.maxZ() + 1.0D);
            if (!level.getEntitiesOfClass(Mob.class, area,
                    mob -> mob.isAlive() && mob.getType() == spawn.type).isEmpty()) return;
        }
        CompoundTag nbt = spawn.nbt.copy();
        nbt.remove("UUID");
        EntityType.create(nbt, level).ifPresent(entity -> {
            if (!(entity instanceof Mob mob)) return;
            StructureMobScaling.applyDungeonRespawn(mob, boostNex);
            Vec3 pos = spawn.position;
            entity.moveTo(pos.x, pos.y, pos.z, entity.getYRot(), entity.getXRot());
            if (!level.noCollision(entity)) {
                for (int radius = 1; radius <= 3; radius++) {
                    boolean found = false;
                    for (int dx = -radius; dx <= radius && !found; dx++) {
                        for (int dz = -radius; dz <= radius; dz++) {
                            BlockPos candidate = BlockPos.containing(pos.x + dx, pos.y, pos.z + dz);
                            if (!bounds.isInside(candidate)) continue;
                            if (level.getChunkSource().getChunkNow(candidate.getX() >> 4,
                                    candidate.getZ() >> 4) == null) continue;
                            if (level.getBlockState(candidate.below()).isAir()) continue;
                            entity.moveTo(pos.x + dx, pos.y, pos.z + dz,
                                    entity.getYRot(), entity.getXRot());
                            if (level.noCollision(entity)) {
                                found = true;
                                break;
                            }
                        }
                    }
                    if (found) break;
                }
            }
            if (!level.noCollision(entity)) entity.moveTo(pos.x, pos.y, pos.z,
                    entity.getYRot(), entity.getXRot());
            level.addFreshEntity(entity);
        });
    }

    private static boolean isMissionMiniboss(EntityType<?> type) {
        return type == ModEntities.CARNICAL || type == ModEntities.LURDETE_E_ANINHA
                || type == ModEntities.ARACNASITA;
    }

    private static void markEntered(MinecraftServer server, String key, List<UUID> players) {
        for (UUID id : players) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) continue;
            AttachmentTarget data = (AttachmentTarget) player;
            List<String> visited = data.getAttachedOrCreate(ModAttachments.ENTERED_STRUCTURE_MOBS);
            if (visited.contains(key)) continue;
            List<String> updated = new ArrayList<>(visited);
            updated.add(key);
            data.setAttached(ModAttachments.ENTERED_STRUCTURE_MOBS, List.copyOf(updated));
            SamuelQuests.syncStructureEntries(player);
        }
    }

    private static long lastVisit(ServerPlayer player, String key) {
        for (String entry : ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.STRUCTURE_VISIT_TIMES)) {
            if (!entry.startsWith(key + "=")) continue;
            try { return Long.parseLong(entry.substring(key.length() + 1)); }
            catch (NumberFormatException ignored) { return -1L; }
        }
        return -1L;
    }

    private static void finishVisit(MinecraftServer server, String key, List<UUID> players) {
        ServerLevel level = server.getLevel(Level.OVERWORLD);
        if (level != null) {
            AttachmentTarget world = (AttachmentTarget) level;
            List<String> claimed = world.getAttachedOrCreate(ModAttachments.CLAIMED_STRUCTURE_MOB_BASELINES);
            if (!claimed.contains(key)) {
                List<String> updated = new ArrayList<>(claimed);
                updated.add(key);
                world.setAttached(ModAttachments.CLAIMED_STRUCTURE_MOB_BASELINES, List.copyOf(updated));
            }
        }
        markEntered(server, key, players);
        for (UUID id : players) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) continue;
            PROCESSED_STAYS.computeIfAbsent(id, ignored -> new HashSet<>()).add(key);
            AttachmentTarget data = (AttachmentTarget) player;
            List<String> times = new ArrayList<>(data.getAttachedOrCreate(ModAttachments.STRUCTURE_VISIT_TIMES));
            times.removeIf(entry -> entry.startsWith(key + "="));
            times.add(key + "=" + player.level().getGameTime());
            data.setAttached(ModAttachments.STRUCTURE_VISIT_TIMES, List.copyOf(times));
        }
    }

    private record TemplateMob(EntityType<?> type, Vec3 relative, CompoundTag nbt) {}
    private record MobSpawn(EntityType<?> type, CompoundTag nbt, Vec3 position) {}

    private static final class VisitorGroup {
        private final String key;
        private final StructureStart start;
        private final SurfaceTemplatePiece piece;
        private final List<ServerPlayer> players = new ArrayList<>();

        private VisitorGroup(String key, StructureStart start, SurfaceTemplatePiece piece) {
            this.key = key;
            this.start = start;
            this.piece = piece;
        }
    }

    private static final class SpawnJob {
        private final String key;
        private final ServerLevel level;
        private final BoundingBox bounds;
        private final List<UUID> newVisitors;
        private final List<MobSpawn> spawns;
        private final int boostNex;
        private int next;
        private boolean consumingFlame;

        private SpawnJob(String key, ServerLevel level, BoundingBox bounds,
                         List<UUID> newVisitors, List<MobSpawn> spawns, int boostNex) {
            this.key = key;
            this.level = level;
            this.bounds = bounds;
            this.newVisitors = newVisitors;
            this.spawns = spawns;
            this.boostNex = boostNex;
        }

        private boolean hasPlayersNearby(MinecraftServer server) {
            for (UUID id : newVisitors) {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player != null && player.level() == level && player.isAlive()
                        && bounds.isInside(player.blockPosition())) return true;
            }
            return false;
        }
    }
}
