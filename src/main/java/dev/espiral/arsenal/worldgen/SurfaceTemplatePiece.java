package dev.espiral.arsenal.worldgen;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.registry.ModStructures;
import dev.espiral.arsenal.block.MissionTotemBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SurfaceTemplatePiece extends TemplateStructurePiece {
    private final Rotation rotation;
    private final int surfaceLevel;
    private final int maxSlope;
    private final boolean adaptTerrain;

    public SurfaceTemplatePiece(StructureTemplateManager manager, ResourceLocation template, BlockPos origin,
                                Rotation rotation, int surfaceLevel, int maxSlope, boolean adaptTerrain) {
        super(ModStructures.SURFACE_TEMPLATE_PIECE, 0, manager, template, template.toString(), settings(rotation), origin);
        this.rotation = rotation;
        this.surfaceLevel = surfaceLevel;
        this.maxSlope = maxSlope;
        this.adaptTerrain = adaptTerrain;
    }

    public SurfaceTemplatePiece(StructureTemplateManager manager, CompoundTag tag) {
        super(ModStructures.SURFACE_TEMPLATE_PIECE, tag, manager,
                template -> settings(Rotation.valueOf(tag.getString("Rotation"))));
        this.rotation = Rotation.valueOf(tag.getString("Rotation"));
        this.surfaceLevel = tag.getInt("SurfaceLevel");
        this.maxSlope = tag.getInt("MaxSlope");
        this.adaptTerrain = tag.getBoolean("AdaptTerrain");
    }

    private static StructurePlaceSettings settings(Rotation rotation) {
        return new StructurePlaceSettings().setRotation(rotation).setIgnoreEntities(false)
                .addProcessor(new BlockIgnoreProcessor(List.of(Blocks.STRUCTURE_VOID, Blocks.STRUCTURE_BLOCK)));
    }

    // A negative surface level places the template above ground (Van do Chico).
    private int groundY() {
        return templatePosition.getY() + Math.max(-1, surfaceLevel);
    }

    /** Only the vanilla terrain kernel sees this box. Keep the full piece for placement and gameplay. */
    public BoundingBox terrainBounds(BoundingBox box) {
        return new BoundingBox(box.minX(), groundY() + 1, box.minZ(),
                box.maxX(), Math.max(box.maxY(), groundY() + 1), box.maxZ());
    }

    /** Authored block evidence, with the same origin and rotation used during placement. */
    public List<StructurePresence.Sample> navigationSamples() {
        return StructurePresence.samples(template).stream().map(block -> new StructurePresence.Sample(
                StructureTemplate.transform(block.pos(), Mirror.NONE, rotation, BlockPos.ZERO).offset(templatePosition),
                net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block.state().getBlock()))).toList();
    }

    /** Exposes only the template identity needed for mission-totem verification. */
    public ResourceLocation missionTemplateId() { return new ResourceLocation(templateName); }

    /** Resolves authored mob positions with the same transform used by structure placement. */
    public Vec3 mobWorldPosition(Vec3 relative) {
        Vec3 rotated = StructureTemplate.transform(relative, Mirror.NONE, rotation, BlockPos.ZERO);
        return rotated.add(templatePosition.getX(), templatePosition.getY(), templatePosition.getZ());
    }

    public ResourceLocation mobTemplateId(net.minecraft.server.level.ServerLevel level) {
        ResourceLocation base = missionTemplateId();
        String path = base.getPath();
        net.minecraft.world.level.block.Block totem;
        ResourceLocation active;
        if (path.equals("missions/sanatorio")) {
            totem = ModBlocks.TOTEM_SANATORIO;
            active = EspiralArsenal.id("missions/sanatorio_missao");
        } else if (path.equals("missions/casa_carnical")) {
            totem = ModBlocks.TOTEM_CARNICAL;
            active = EspiralArsenal.id("missions/casa_carnical_missao");
        } else return base;
        for (var block : template.filterBlocks(templatePosition, placeSettings, totem)) {
            BlockPos pos = block.pos();
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) continue;
            BlockState state = level.getBlockState(pos);
            if (state.hasProperty(MissionTotemBlock.ACTIVE)
                    && state.getValue(MissionTotemBlock.ACTIVE)) return active;
        }
        return base;
    }

    public boolean restoreMissionTemplate(ServerLevel level,
                                          ResourceLocation activeTemplateId) {
        StructureTemplate active = level.getServer().getStructureManager().getOrCreate(activeTemplateId);
        if (!active.getSize().equals(template.getSize())
                || active.getSize().getX() == 0 || active.getSize().getY() == 0
                || active.getSize().getZ() == 0) return false;
        // The mission templates keep their containers in the same positions as the base templates.
        // Replacing one with an identical block still clears its block entity and spills its contents.
        StructurePlaceSettings restoreSettings = settings(rotation)
                .addProcessor(new BlockIgnoreProcessor(List.of(
                        Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.BARREL,
                        ModBlocks.REWARD_CHEST_BLOOD, ModBlocks.REWARD_CHEST_DEATH,
                        ModBlocks.REWARD_CHEST_ENERGY, ModBlocks.REWARD_CHEST_KNOWLEDGE)));
        removeAuthoredPaintings(level, active);
        return active.placeInWorld(level, templatePosition, templatePosition,
                restoreSettings, level.random, 3);
    }

    /** Prevents old template paintings from dropping when their supporting blocks are replaced. */
    private void removeAuthoredPaintings(ServerLevel level, StructureTemplate active) {
        Set<BlockPos> anchors = new HashSet<>();
        collectPaintingAnchors(template, anchors);
        collectPaintingAnchors(active, anchors);
        if (anchors.isEmpty()) return;

        BoundingBox bounds = template.getBoundingBox(placeSettings, templatePosition);
        AABB area = new AABB(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX() + 1.0D, bounds.maxY() + 1.0D, bounds.maxZ() + 1.0D).inflate(5.0D);
        for (Painting painting : level.getEntitiesOfClass(Painting.class, area,
                painting -> anchors.contains(painting.getPos()))) {
            painting.discard(); // No item drop; the mission template places its painting once.
        }
    }

    private void collectPaintingAnchors(StructureTemplate source, Set<BlockPos> anchors) {
        ListTag entities = source.save(new CompoundTag()).getList("entities", Tag.TAG_COMPOUND);
        for (int i = 0; i < entities.size(); i++) {
            CompoundTag entry = entities.getCompound(i);
            if (!entry.getCompound("nbt").getString("id").equals("minecraft:painting")) continue;
            ListTag local = entry.getList("blockPos", Tag.TAG_INT);
            if (local.size() != 3) continue;
            BlockPos anchor = new BlockPos(local.getInt(0), local.getInt(1), local.getInt(2));
            anchors.add(StructureTemplate.transform(anchor, Mirror.NONE, rotation, BlockPos.ZERO)
                    .offset(templatePosition));
        }
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Rotation", rotation.name());
        tag.putInt("SurfaceLevel", surfaceLevel);
        tag.putInt("MaxSlope", maxSlope);
        tag.putBoolean("AdaptTerrain", adaptTerrain);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBounds, net.minecraft.world.level.ChunkPos chunkPos,
                            BlockPos pivot) {
        int surfaceY = groundY();
        BoundingBox templateBounds = template.getBoundingBox(placeSettings, templatePosition);
        int minX = Math.max(templateBounds.minX(), chunkBounds.minX());
        int maxX = Math.min(templateBounds.maxX(), chunkBounds.maxX());
        int minZ = Math.max(templateBounds.minZ(), chunkBounds.minZ());
        int maxZ = Math.min(templateBounds.maxZ(), chunkBounds.maxZ());
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int clearTop = adaptTerrain
                        ? Math.max(surfaceY + maxSlope + 1, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z))
                        : surfaceY + maxSlope + 1;
                for (int y = surfaceY + 1; y <= clearTop; y++) {
                    BlockPos above = new BlockPos(x, y, z);
                    if (!level.getBlockState(above).isAir()) level.setBlock(above, Blocks.AIR.defaultBlockState(), 2);
                }
                if (surfaceLevel < 0) {
                    BlockPos ground = new BlockPos(x, surfaceY, z);
                    if (level.getBlockState(ground).canBeReplaced()) {
                        level.setBlock(ground, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                    }
                }
                int fillBottom = adaptTerrain ? templatePosition.getY() - 1 : surfaceY - maxSlope;
                for (int y = surfaceY - 1; y >= fillBottom; y--) {
                    BlockPos below = new BlockPos(x, y, z);
                    BlockState state = level.getBlockState(below);
                    if (state.isAir() || (adaptTerrain && !state.getFluidState().isEmpty())) {
                        level.setBlock(below, Blocks.DIRT.defaultBlockState(), 2);
                    }
                }
            }
        }
        super.postProcess(level, structureManager, generator, random, chunkBounds, chunkPos, pivot);
        if (!adaptTerrain) {
            assignElementalChestLoot(level, random, chunkBounds);
        }
        // The Ordo template deliberately leaves most of its surface layer empty so it can
        // blend with the terrain. In stony/desert biomes that exposed layer must still be
        // grass, independent of the biome's natural top block.
        if (adaptTerrain) {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    // The template's underground perimeter has empty cells. Seal those
                    // openings so water from a nearby aquifer cannot flow into the rooms.
                    if (x == templateBounds.minX() || x == templateBounds.maxX()
                            || z == templateBounds.minZ() || z == templateBounds.maxZ()) {
                        for (int y = templatePosition.getY(); y < surfaceY; y++) {
                            BlockPos edge = new BlockPos(x, y, z);
                            BlockState state = level.getBlockState(edge);
                            if (state.isAir() || !state.getFluidState().isEmpty()) {
                                level.setBlock(edge, Blocks.DIRT.defaultBlockState(), 2);
                            }
                        }
                    }
                    BlockPos surface = new BlockPos(x, surfaceY, z);
                    BlockState current = level.getBlockState(surface);
                    BlockState above = level.getBlockState(surface.above());
                    if (current.isAir() && above.canBeReplaced()) {
                        level.setBlock(surface, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    private void assignElementalChestLoot(WorldGenLevel level, RandomSource random, BoundingBox chunkBounds) {
        ResourceLocation templateId = new ResourceLocation(templateName);
        if (!templateId.getNamespace().equals(EspiralArsenal.MOD_ID)) return;
        String path = templateId.getPath();
        String[] parts = path.split("/");
        if (parts.length < 3 || !parts[0].equals("worldgen")) return;
        String element = parts[1];
        if (!element.equals("sangue") && !element.equals("morte")
                && !element.equals("energia") && !element.equals("conhecimento")) return;

        for (var block : template.filterBlocks(templatePosition, placeSettings, Blocks.CHEST)) {
            BlockPos pos = block.pos();
            if (!chunkBounds.isInside(pos)
                    || !(level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest)) continue;
            int roll = random.nextInt(10);
            int rarity = roll < 6 ? 1 : roll < 9 ? 2 : 3;
            chest.setLootTable(EspiralArsenal.id("chests/" + element + "_nivel_" + rarity), random.nextLong());
            chest.setChanged();
        }
    }

    /** Called after vanilla features (including water springs) have decorated this chunk. */
    public void removeDecorationWater(WorldGenLevel level, net.minecraft.world.level.ChunkPos chunkPos) {
        if (!adaptTerrain) return;
        BoundingBox bounds = template.getBoundingBox(placeSettings, templatePosition);
        int minX = Math.max(bounds.minX(), chunkPos.getMinBlockX());
        int maxX = Math.min(bounds.maxX(), chunkPos.getMaxBlockX());
        int minZ = Math.max(bounds.minZ(), chunkPos.getMinBlockZ());
        int maxZ = Math.min(bounds.maxZ(), chunkPos.getMaxBlockZ());
        int surfaceY = groundY();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                boolean perimeter = x == bounds.minX() || x == bounds.maxX()
                        || z == bounds.minZ() || z == bounds.maxZ();
                for (int y = templatePosition.getY(); y < surfaceY; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (level.getBlockState(pos).is(Blocks.WATER)) {
                        level.setBlock(pos, perimeter ? Blocks.DIRT.defaultBlockState()
                                : Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    @Override
    protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level,
                                    RandomSource random, BoundingBox bounds) {}
}
