package dev.espiral.arsenal.system;

/*
 * Busca de destinos dos mapas elementais. Ao alterar a busca, acompanhe
 * os limites de trabalho para evitar que a procura de estruturas trave o tick do servidor.
 */

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.item.ElementalStructureMapItem;
import dev.espiral.arsenal.item.MissionMapItem;
import dev.espiral.arsenal.registry.ModItems;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Locates only saved, fully generated structures; never requests chunk generation. */
public final class ElementalMapSearch {
    private static final int SEARCH_RADIUS_CHUNKS = 256;
    private static final int MAX_CANDIDATES = 512;
    private static final int MAX_JOBS = 4;
    private static final int CHECKS_PER_TICK = 4;
    private static final int REQUEST_COOLDOWN_TICKS = 40;
    private static final String REQUEST_TAG = "EspiralMapSearchRequest";
    private static final String STRUCTURE_TAG = "EspiralMapStructure";
    private static final String CONFIRMED_TAG = "EspiralMapConfirmed";
    private static final String TARGET_X_TAG = "EspiralMapTargetX";
    private static final String TARGET_Y_TAG = "EspiralMapTargetY";
    private static final String TARGET_Z_TAG = "EspiralMapTargetZ";
    private static final String WORLD_SEED_TAG = "EspiralMapWorldSeed";
    private static final Map<UUID, SearchJob> JOBS = new LinkedHashMap<>();
    private static final Map<UUID, Integer> LAST_REQUEST_TICK = new HashMap<>();
    private static final ExecutorService CANDIDATE_EXECUTOR = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "espiral-structure-candidates");
        thread.setDaemon(true);
        return thread;
    });
    private static boolean diskReadInFlight;

    private ElementalMapSearch() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(ElementalMapSearch::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            JOBS.remove(handler.player.getUUID());
            LAST_REQUEST_TICK.remove(handler.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            JOBS.clear();
            LAST_REQUEST_TICK.clear();
            diskReadInFlight = false;
        });
    }

    /** An assigned map shows its coordinates instantly; after visiting, it searches again. */
    public static boolean showSavedCoordinates(ServerPlayer player, ItemStack stack) {
        if (player.level() instanceof ServerLevel level) recordVisit(level, player);
        if (!stack.hasTag()) return false;
        CompoundTag tag = stack.getTag();
        if (tag.getBoolean(CONFIRMED_TAG) && player.level() instanceof ServerLevel level
                && (!tag.contains(WORLD_SEED_TAG, Tag.TAG_LONG)
                || tag.getLong(WORLD_SEED_TAG) != level.getChunkSource().getGeneratorState().getLevelSeed())) {
            clearDestination(tag);
            return false;
        }
        if (!tag.getBoolean(CONFIRMED_TAG) || !tag.contains(TARGET_X_TAG, Tag.TAG_INT)
                || !tag.contains(TARGET_Y_TAG, Tag.TAG_INT)
                || !tag.contains(TARGET_Z_TAG, Tag.TAG_INT)) return false;
        ResourceLocation id = ResourceLocation.tryParse(tag.getString(STRUCTURE_TAG));
        if (id == null || !id.getNamespace().equals(EspiralArsenal.MOD_ID)) return false;
        ChunkPos chunk = new ChunkPos(tag.getInt(ElementalStructureMapItem.TARGET_CHUNK_X_TAG),
                tag.getInt(ElementalStructureMapItem.TARGET_CHUNK_Z_TAG));
        if (hasVisited(player, id, chunk)) {
            clearDestination(tag);
            return false;
        }
        showCoordinates(player, id, new BlockPos(tag.getInt(TARGET_X_TAG),
                tag.getInt(TARGET_Y_TAG), tag.getInt(TARGET_Z_TAG)));
        stack.shrink(1);
        return true;
    }

    public static void appendCoordinates(ItemStack stack, List<Component> tooltip) {
        if (!stack.hasTag() || !stack.getTag().getBoolean(CONFIRMED_TAG)) return;
        CompoundTag tag = stack.getTag();
        ResourceLocation id = ResourceLocation.tryParse(tag.getString(STRUCTURE_TAG));
        if (id == null) return;
        tooltip.add(Component.translatable("tooltip.espiral_arsenal.map_destination", structureName(id)));
        tooltip.add(Component.translatable("tooltip.espiral_arsenal.map_coordinates",
                tag.getInt(TARGET_X_TAG), tag.getInt(TARGET_Y_TAG), tag.getInt(TARGET_Z_TAG)));
    }

    public static boolean begin(ServerLevel level, ServerPlayer player, InteractionHand hand,
                                ItemStack item, TagKey<Structure> destinations) {
        if (JOBS.containsKey(player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.map_searching"), true);
            return false;
        }
        if (JOBS.size() >= MAX_JOBS) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.map_search_busy"), true);
            return false;
        }
        int now = player.server.getTickCount();
        Integer last = LAST_REQUEST_TICK.get(player.getUUID());
        if (last != null && now - last < REQUEST_COOLDOWN_TICKS) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.map_search_cooldown"), true);
            return false;
        }
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        HolderSet<Structure> tagged = registry.getTag(destinations).orElse(null);
        if (tagged == null || tagged.size() == 0) return notFound(player);
        ResourceLocation requested = item.hasTag() ? ResourceLocation.tryParse(item.getTag()
                .getString(ElementalStructureMapItem.REQUESTED_STRUCTURE_TAG)) : null;
        boolean hasRequest = item.hasTag()
                && item.getTag().contains(ElementalStructureMapItem.REQUESTED_STRUCTURE_TAG);
        Set<Holder<Structure>> wanted = new HashSet<>();
        if (hasRequest) {
            Holder<Structure> selected = requested == null ? null
                    : registry.getHolder(ResourceKey.create(Registries.STRUCTURE, requested)).orElse(null);
            if (selected == null || !tagged.contains(selected)) return notFound(player);
            wanted.add(selected);
        } else {
            tagged.forEach(wanted::add);
        }

        // Snapshot immutable placement information; the region calculation runs off the server thread.
        List<SearchSpec> specs = new ArrayList<>();
        for (Holder<StructureSet> holder : level.getChunkSource().getGeneratorState().possibleStructureSets()) {
            StructureSet set = holder.value();
            if (!(set.placement() instanceof RandomSpreadStructurePlacement spread)) continue;
            List<Target> targets = new ArrayList<>();
            for (StructureSet.StructureSelectionEntry entry : set.structures()) {
                if (!wanted.contains(entry.structure())) continue;
                ResourceLocation id = entry.structure().unwrapKey().map(ResourceKey::location).orElse(null);
                if (id != null) targets.add(new Target(id, entry.structure().value()));
            }
            if (!targets.isEmpty()) specs.add(new SearchSpec(spread, List.copyOf(targets)));
        }
        if (specs.isEmpty()) return notFound(player);

        recordVisit(level, player);
        LAST_REQUEST_TICK.put(player.getUUID(), now);
        String request = UUID.randomUUID().toString();
        item.getOrCreateTag().putString(REQUEST_TAG, request);
        SearchJob job = new SearchJob(level, player.getUUID(), hand, request);
        JOBS.put(player.getUUID(), job);
        long seed = level.getChunkSource().getGeneratorState().getLevelSeed();
        BlockPos origin = player.blockPosition();
        CompletableFuture.supplyAsync(() -> candidates(seed, origin, specs), CANDIDATE_EXECUTOR)
                .whenComplete((candidates, error) -> player.server.execute(() -> {
                    if (JOBS.get(job.playerId) != job) return;
                    if (error != null) {
                        EspiralArsenal.LOGGER.warn("Falha ao preparar busca de estruturas confirmadas", error);
                        finishFailure(player, job);
                    } else if (candidates.isEmpty()) {
                        finishNotFound(player, job);
                    } else {
                        job.candidates = candidates;
                    }
                }));
        player.displayClientMessage(Component.translatable("message.espiral_arsenal.map_searching"), true);
        return true;
    }

    private static List<Candidate> candidates(long seed, BlockPos origin, List<SearchSpec> specs) {
        int originX = origin.getX() >> 4;
        int originZ = origin.getZ() >> 4;
        Map<Long, CandidateBuilder> byChunk = new HashMap<>();
        for (SearchSpec spec : specs) {
            int spacing = spec.placement.spacing();
            int regionX = Math.floorDiv(originX, spacing);
            int regionZ = Math.floorDiv(originZ, spacing);
            int regions = SEARCH_RADIUS_CHUNKS / spacing + 2;
            for (int dx = -regions; dx <= regions; dx++) {
                for (int dz = -regions; dz <= regions; dz++) {
                    ChunkPos chunk = spec.placement.getPotentialStructureChunk(seed,
                            (regionX + dx) * spacing, (regionZ + dz) * spacing);
                    if (Math.abs(chunk.x - originX) > SEARCH_RADIUS_CHUNKS
                            || Math.abs(chunk.z - originZ) > SEARCH_RADIUS_CHUNKS) continue;
                    CandidateBuilder builder = byChunk.computeIfAbsent(chunk.toLong(), key ->
                            new CandidateBuilder(chunk, distance(origin, chunk.getMiddleBlockX(),
                                    chunk.getMiddleBlockZ())));
                    builder.targets.addAll(spec.targets);
                }
            }
        }
        return byChunk.values().stream()
                .map(builder -> new Candidate(builder.chunk, builder.targets.stream()
                        .sorted(Comparator.comparing(target -> target.id.toString())).toList(), builder.distance))
                .sorted(Comparator.comparingLong(Candidate::distance)
                        .thenComparingLong(candidate -> candidate.chunk.toLong()))
                .limit(MAX_CANDIDATES).toList();
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if ((server.getTickCount() + player.getId()) % 40 == 0
                    && player.level() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD)
                recordVisit(level, player);
        }
        for (SearchJob job : List.copyOf(JOBS.values())) {
            ServerPlayer player = server.getPlayerList().getPlayer(job.playerId);
            if (player == null || !player.isAlive() || player.level() != job.level
                    || !matches(player.getItemInHand(job.hand), job.request)) JOBS.remove(job.playerId);
        }
        if (diskReadInFlight) return;
        for (int checks = 0; checks < CHECKS_PER_TICK; checks++) {
            SearchJob job = nextReadyJob();
            if (job == null) break;
            ServerPlayer player = server.getPlayerList().getPlayer(job.playerId);
            if (player == null) continue;
            Candidate candidate = job.candidates.get(job.next++);
            if (allVisited(player, candidate)) {
                finishIfExhausted(player, job);
                continue;
            }
            ChunkAccess loaded = job.level.getChunkSource().getChunkNow(candidate.chunk.x, candidate.chunk.z);
            if (loaded != null) {
                Found found = inspectLoaded(loaded, candidate, player);
                if (found != null)
                    assignCoordinates(player, job, found);
                else finishIfExhausted(player, job);
            } else {
                diskReadInFlight = true;
                try {
                    job.level.getChunkSource().chunkMap.read(candidate.chunk)
                            .whenComplete((saved, error) -> server.execute(() -> {
                                diskReadInFlight = false;
                                if (JOBS.get(job.playerId) != job) return;
                                ServerPlayer current = server.getPlayerList().getPlayer(job.playerId);
                                if (current == null || !matches(current.getItemInHand(job.hand), job.request)) {
                                    JOBS.remove(job.playerId);
                                    return;
                                }
                                if (error != null) {
                                    EspiralArsenal.LOGGER.warn("Falha ao ler dados de estrutura já gerada", error);
                                    if (++job.readFailures >= 3) {
                                        finishFailure(current, job);
                                        return;
                                    }
                                } else {
                                    Found found = inspectSaved(saved, candidate, current);
                                    if (found != null) {
                                        assignCoordinates(current, job, found);
                                        return;
                                    }
                                }
                                finishIfExhausted(current, job);
                            }));
                } catch (RuntimeException exception) {
                    diskReadInFlight = false;
                    EspiralArsenal.LOGGER.warn("Falha ao iniciar leitura de estrutura já gerada", exception);
                    finishFailure(player, job);
                }
                break;
            }
        }
    }

    private static SearchJob nextReadyJob() {
        for (SearchJob job : List.copyOf(JOBS.values())) {
            if (job.candidates == null || job.next >= job.candidates.size()) continue;
            // Rotate jobs so one player cannot monopolize disk reads.
            JOBS.remove(job.playerId);
            JOBS.put(job.playerId, job);
            return job;
        }
        return null;
    }

    private static Found inspectLoaded(ChunkAccess loaded, Candidate candidate, ServerPlayer player) {
        if (!loaded.getStatus().isOrAfter(ChunkStatus.FULL)) return null;
        for (Target target : candidate.targets) {
            if (hasVisited(player, target.id, candidate.chunk)) continue;
            StructureStart start = loaded.getStartForStructure(target.structure);
            if (start != null && start.isValid() && start.getChunkPos().equals(candidate.chunk))
                return new Found(target, candidate.chunk, start.getBoundingBox().getCenter());
        }
        return null;
    }

    private static Found inspectSaved(Optional<CompoundTag> saved, Candidate candidate, ServerPlayer player) {
        if (saved.isEmpty()) return null;
        CompoundTag chunk = saved.get();
        if (!"minecraft:full".equals(chunk.getString("Status"))
                || chunk.getInt("xPos") != candidate.chunk.x
                || chunk.getInt("zPos") != candidate.chunk.z) return null;
        CompoundTag starts = chunk.getCompound("structures").getCompound("starts");
        for (Target target : candidate.targets) {
            if (hasVisited(player, target.id, candidate.chunk)) continue;
            if (!starts.contains(target.id.toString(), Tag.TAG_COMPOUND)) continue;
            CompoundTag start = starts.getCompound(target.id.toString());
            if (!target.id.toString().equals(start.getString("id"))
                    || start.getInt("ChunkX") != candidate.chunk.x
                    || start.getInt("ChunkZ") != candidate.chunk.z) continue;
            ListTag pieces = start.getList("Children", Tag.TAG_COMPOUND);
            int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            for (int index = 0; index < pieces.size(); index++) {
                int[] bounds = pieces.getCompound(index).getIntArray("BB");
                if (bounds.length != 6) continue;
                minX = Math.min(minX, bounds[0]);
                minY = Math.min(minY, bounds[1]);
                minZ = Math.min(minZ, bounds[2]);
                maxX = Math.max(maxX, bounds[3]);
                maxY = Math.max(maxY, bounds[4]);
                maxZ = Math.max(maxZ, bounds[5]);
            }
            if (minX <= maxX && minY <= maxY && minZ <= maxZ) {
                BlockPos center = new BlockPos((int) (((long) minX + maxX) / 2),
                        (int) (((long) minY + maxY) / 2), (int) (((long) minZ + maxZ) / 2));
                return new Found(target, candidate.chunk, center);
            }
        }
        return null;
    }

    private static void assignCoordinates(ServerPlayer player, SearchJob job, Found found) {
        ItemStack stack = player.getItemInHand(job.hand);
        if (!matches(stack, job.request)) {
            JOBS.remove(job.playerId);
            return;
        }
        CompoundTag tag = stack.getOrCreateTag();
        tag.remove(REQUEST_TAG);
        tag.putBoolean(CONFIRMED_TAG, true);
        tag.putString(STRUCTURE_TAG, found.target.id.toString());
        tag.putInt(ElementalStructureMapItem.TARGET_CHUNK_X_TAG, found.chunk.x);
        tag.putInt(ElementalStructureMapItem.TARGET_CHUNK_Z_TAG, found.chunk.z);
        tag.putInt(TARGET_X_TAG, found.position.getX());
        tag.putInt(TARGET_Y_TAG, found.position.getY());
        tag.putInt(TARGET_Z_TAG, found.position.getZ());
        tag.putLong(WORLD_SEED_TAG, job.level.getChunkSource().getGeneratorState().getLevelSeed());
        showCoordinates(player, found.target.id, found.position);
        player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        job.level.playSound(null, player.blockPosition(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT,
                player.getSoundSource(), 1.0F, 1.0F);
        stack.shrink(1);
        JOBS.remove(job.playerId);
    }

    private static void showCoordinates(ServerPlayer player, ResourceLocation id, BlockPos position) {
        String coordinates = position.getX() + " " + position.getY() + " " + position.getZ();
        player.sendSystemMessage(Component.translatable("message.espiral_arsenal.map_coordinates",
                structureName(id), position.getX(), position.getY(), position.getZ())
                .withStyle(style -> style.withColor(ChatFormatting.GOLD)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, coordinates))));
    }

    private static Component structureName(ResourceLocation id) {
        return Component.translatable("structure." + id.getNamespace() + "."
                + id.getPath().replace('/', '.'));
    }

    private static void clearDestination(CompoundTag tag) {
        tag.remove(CONFIRMED_TAG);
        tag.remove(STRUCTURE_TAG);
        tag.remove(ElementalStructureMapItem.TARGET_CHUNK_X_TAG);
        tag.remove(ElementalStructureMapItem.TARGET_CHUNK_Z_TAG);
        tag.remove(TARGET_X_TAG);
        tag.remove(TARGET_Y_TAG);
        tag.remove(TARGET_Z_TAG);
        tag.remove(WORLD_SEED_TAG);
    }

    private static void finishIfExhausted(ServerPlayer player, SearchJob job) {
        if (job.next >= job.candidates.size()) finishNotFound(player, job);
    }

    private static void finishNotFound(ServerPlayer player, SearchJob job) {
        clearRequest(player, job);
        JOBS.remove(job.playerId);
        notFound(player);
    }

    private static void finishFailure(ServerPlayer player, SearchJob job) {
        clearRequest(player, job);
        JOBS.remove(job.playerId);
        player.displayClientMessage(Component.translatable("message.espiral_arsenal.map_search_failed"), true);
    }

    private static void clearRequest(ServerPlayer player, SearchJob job) {
        ItemStack stack = player.getItemInHand(job.hand);
        if (matches(stack, job.request)) stack.removeTagKey(REQUEST_TAG);
    }

    private static boolean notFound(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.espiral_arsenal.map_not_found"), true);
        return false;
    }

    private static boolean matches(ItemStack stack, String request) {
        return (stack.getItem() instanceof ElementalStructureMapItem
                || stack.getItem() instanceof MissionMapItem) && stack.hasTag()
                && request.equals(stack.getTag().getString(REQUEST_TAG));
    }

    private static boolean allVisited(ServerPlayer player, Candidate candidate) {
        for (Target target : candidate.targets) {
            if (!hasVisited(player, target.id, candidate.chunk)) return false;
        }
        return true;
    }

    private static boolean hasVisited(ServerPlayer player, ResourceLocation id, ChunkPos chunk) {
        return ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.VISITED_ELEMENTAL_STRUCTURES)
                .contains(visitKey(id, chunk));
    }

    private static String visitKey(ResourceLocation id, ChunkPos chunk) {
        return id + "|" + chunk.x + "|" + chunk.z;
    }

    /** Visit tracking touches only inventory tags and chunks already loaded by normal exploration. */
    private static void recordVisit(ServerLevel level, ServerPlayer player) {
        AttachmentTarget data = (AttachmentTarget) player;
        List<String> visited = data.getAttachedOrCreate(ModAttachments.VISITED_ELEMENTAL_STRUCTURES);
        Set<String> additions = new HashSet<>();
        BlockPos here = player.blockPosition();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(Items.FILLED_MAP) && stack.hasTag()
                    && stack.getTag().contains(ElementalStructureMapItem.ELEMENT_TAG, Tag.TAG_STRING)) {
                Item replacement = switch (stack.getTag().getString(ElementalStructureMapItem.ELEMENT_TAG)) {
                    case "conhecimento" -> ModItems.MAPA_CONHECIMENTO;
                    case "energia" -> ModItems.MAPA_ENERGIA;
                    case "morte" -> ModItems.MAPA_MORTE;
                    case "sangue" -> ModItems.MAPA_SANGUE;
                    case "missao_sanatorio" -> ModItems.MAPA_MISSAO_SANATORIO;
                    case "missao_carnical" -> ModItems.MAPA_MISSAO_CARNICAL;
                    default -> null;
                };
                if (replacement != null) {
                    ItemStack converted = new ItemStack(replacement);
                    String oldTarget = stack.getTag().getString(STRUCTURE_TAG);
                    ResourceLocation oldId = ResourceLocation.tryParse(oldTarget);
                    if (replacement instanceof ElementalStructureMapItem elementMap && oldId != null
                            && oldId.getNamespace().equals(EspiralArsenal.MOD_ID)
                            && oldId.getPath().startsWith(elementMap.element() + "/")) {
                        converted.getOrCreateTag().putString(ElementalStructureMapItem.REQUESTED_STRUCTURE_TAG,
                                oldTarget);
                    }
                    player.getInventory().setItem(slot, converted);
                }
                continue;
            }
            if (!(stack.getItem() instanceof ElementalStructureMapItem
                    || stack.getItem() instanceof MissionMapItem) || !stack.hasTag()) continue;
            CompoundTag tag = stack.getTag();
            if (!tag.getBoolean(CONFIRMED_TAG)) continue;
            if (!tag.contains(WORLD_SEED_TAG, Tag.TAG_LONG)
                    || tag.getLong(WORLD_SEED_TAG) != level.getChunkSource().getGeneratorState().getLevelSeed()) {
                clearDestination(tag);
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(tag.getString(STRUCTURE_TAG));
            if (id == null || !id.getNamespace().equals(EspiralArsenal.MOD_ID)) continue;
            if (distance(here, tag.getInt(TARGET_X_TAG), tag.getInt(TARGET_Z_TAG)) > 64L * 64L) continue;
            ChunkPos chunk = new ChunkPos(tag.getInt(ElementalStructureMapItem.TARGET_CHUNK_X_TAG),
                    tag.getInt(ElementalStructureMapItem.TARGET_CHUNK_Z_TAG));
            String key = visitKey(id, chunk);
            if (!visited.contains(key)) additions.add(key);
        }

        ChunkAccess current = level.getChunkSource().getChunkNow(player.chunkPosition().x,
                player.chunkPosition().z);
        if (current != null) {
            Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
            for (var entry : current.getAllStarts().entrySet()) {
                ResourceLocation id = registry.getKey(entry.getKey());
                if (id != null && id.getNamespace().equals(EspiralArsenal.MOD_ID))
                    addNearbyVisit(here, id, entry.getValue(), current.getPos(), visited, additions);
            }
            for (var entry : current.getAllReferences().entrySet()) {
                ResourceLocation id = registry.getKey(entry.getKey());
                if (id == null || !id.getNamespace().equals(EspiralArsenal.MOD_ID)) continue;
                for (long startPos : entry.getValue()) {
                    ChunkPos chunk = new ChunkPos(startPos);
                    ChunkAccess loadedStart = level.getChunkSource().getChunkNow(chunk.x, chunk.z);
                    if (loadedStart == null) continue;
                    StructureStart start = loadedStart.getStartForStructure(entry.getKey());
                    addNearbyVisit(here, id, start, chunk, visited, additions);
                }
            }
        }
        if (!additions.isEmpty()) {
            List<String> updated = new ArrayList<>(visited);
            updated.addAll(additions);
            data.setAttached(ModAttachments.VISITED_ELEMENTAL_STRUCTURES, List.copyOf(updated));
        }
    }

    private static void addNearbyVisit(BlockPos here, ResourceLocation id, StructureStart start,
                                       ChunkPos chunk, List<String> visited, Set<String> additions) {
        if (start == null || !start.isValid()) return;
        var bounds = start.getBoundingBox();
        int nearestX = Math.max(bounds.minX(), Math.min(here.getX(), bounds.maxX()));
        int nearestZ = Math.max(bounds.minZ(), Math.min(here.getZ(), bounds.maxZ()));
        if (distance(here, nearestX, nearestZ) > 16L * 16L) return;
        String key = visitKey(id, chunk);
        if (!visited.contains(key)) additions.add(key);
    }

    private static long distance(BlockPos origin, int x, int z) {
        long dx = (long) origin.getX() - x;
        long dz = (long) origin.getZ() - z;
        return dx * dx + dz * dz;
    }

    private record Target(ResourceLocation id, Structure structure) {}
    private record SearchSpec(RandomSpreadStructurePlacement placement, List<Target> targets) {}
    private record Candidate(ChunkPos chunk, List<Target> targets, long distance) {}
    private record Found(Target target, ChunkPos chunk, BlockPos position) {}

    private static final class CandidateBuilder {
        private final ChunkPos chunk;
        private final long distance;
        private final Set<Target> targets = new HashSet<>();

        private CandidateBuilder(ChunkPos chunk, long distance) {
            this.chunk = chunk;
            this.distance = distance;
        }
    }

    private static final class SearchJob {
        private final ServerLevel level;
        private final UUID playerId;
        private final InteractionHand hand;
        private final String request;
        private List<Candidate> candidates;
        private int next;
        private int readFailures;

        private SearchJob(ServerLevel level, UUID playerId, InteractionHand hand, String request) {
            this.level = level;
            this.playerId = playerId;
            this.hand = hand;
            this.request = request;
        }
    }
}
