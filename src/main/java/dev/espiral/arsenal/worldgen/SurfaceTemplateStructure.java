package dev.espiral.arsenal.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.espiral.arsenal.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public final class SurfaceTemplateStructure extends Structure {
    public static final Codec<SurfaceTemplateStructure> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            settingsCodec(instance),
            ResourceLocation.CODEC.fieldOf("template").forGetter(structure -> structure.template),
            Codec.INT.fieldOf("surface_level").forGetter(structure -> structure.surfaceLevel),
            Codec.intRange(0, 6).optionalFieldOf("max_slope", 2).forGetter(structure -> structure.maxSlope),
            Codec.BOOL.optionalFieldOf("adapt_terrain", false).forGetter(structure -> structure.adaptTerrain)
    ).apply(instance, SurfaceTemplateStructure::new));

    private final ResourceLocation template;
    private final int surfaceLevel;
    private final int maxSlope;
    private final boolean adaptTerrain;

    public SurfaceTemplateStructure(StructureSettings settings, ResourceLocation template,
                                    int surfaceLevel, int maxSlope, boolean adaptTerrain) {
        super(settings);
        this.template = template;
        this.surfaceLevel = surfaceLevel;
        this.maxSlope = maxSlope;
        this.adaptTerrain = adaptTerrain;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        StructureTemplate source = context.structureTemplateManager().getOrCreate(template);
        if (source.getSize().getX() == 0 || source.getSize().getY() <= surfaceLevel) return Optional.empty();

        Rotation rotation = Rotation.getRandom(context.random());
        BoundingBox rawBounds = source.getBoundingBox(new StructurePlaceSettings().setRotation(rotation), BlockPos.ZERO);
        int centerX = context.chunkPos().getMiddleBlockX();
        int centerZ = context.chunkPos().getMiddleBlockZ();
        int originX = centerX - Math.floorDiv(rawBounds.minX() + rawBounds.maxX(), 2);
        int originZ = centerZ - Math.floorDiv(rawBounds.minZ() + rawBounds.maxZ(), 2);
        int minX = rawBounds.minX() + originX;
        int maxX = rawBounds.maxX() + originX;
        int minZ = rawBounds.minZ() + originZ;
        int maxZ = rawBounds.maxZ() + originZ;

        if (adaptTerrain && !OrdoTerrain.isDry(context.chunkGenerator(), context.randomState(),
                context.heightAccessor(), centerX, centerZ)) return Optional.empty();

        List<Integer> heights = new ArrayList<>();
        for (int x : new int[] {minX, (minX + maxX) / 2, maxX}) {
            for (int z : new int[] {minZ, (minZ + maxZ) / 2, maxZ}) {
                int height = landHeight(context, x, z);
                if (height == Integer.MIN_VALUE) return Optional.empty();
                heights.add(height);
            }
        }
        var grassBlocks = source.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.GRASS_BLOCK);
        int grassStep = Math.max(1, (grassBlocks.size() + 15) / 16);
        for (int index = 0; index < grassBlocks.size(); index += grassStep) {
            var grass = grassBlocks.get(index);
            BlockPos rotated = StructureTemplate.transform(grass.pos(), Mirror.NONE, rotation, BlockPos.ZERO);
            int height = landHeight(context, originX + rotated.getX(), originZ + rotated.getZ());
            if (height == Integer.MIN_VALUE) return Optional.empty();
            heights.add(height);
        }
        int minHeight = Collections.min(heights);
        int maxHeight = Collections.max(heights);
        if (!adaptTerrain && maxHeight - minHeight > maxSlope) return Optional.empty();
        Collections.sort(heights);
        int surfaceY = heights.get(heights.size() / 2) - (adaptTerrain ? 0 : 1);
        if (adaptTerrain) {
            surfaceY = net.minecraft.util.Mth.clamp(surfaceY,
                    context.heightAccessor().getMinBuildHeight() + surfaceLevel + 1,
                    context.heightAccessor().getMaxBuildHeight() - source.getSize().getY() + surfaceLevel - 2);
        }
        int originY = surfaceY - surfaceLevel;
        if (originY < context.heightAccessor().getMinBuildHeight() + 1
                || originY + source.getSize().getY() >= context.heightAccessor().getMaxBuildHeight() - 1) {
            return Optional.empty();
        }
        BlockPos origin = new BlockPos(originX, originY, originZ);
        BoundingBox placedBounds = rawBounds.moved(originX, originY, originZ);
        // Terrain blending also clears ground above the template and fills just below it.
        BoundingBox affectedBounds = new BoundingBox(placedBounds.minX(), originY - 1,
                placedBounds.minZ(), placedBounds.maxX(),
                Math.max(placedBounds.maxY(), maxHeight + maxSlope + 1), placedBounds.maxZ());
        if (VanillaStructureOverlap.intersects(context, affectedBounds)) return Optional.empty();
        return Optional.of(new GenerationStub(new BlockPos(centerX, surfaceY, centerZ),
                builder -> builder.addPiece(new SurfaceTemplatePiece(context.structureTemplateManager(),
                        template, origin, rotation, surfaceLevel, maxSlope, adaptTerrain))));
    }

    private int landHeight(GenerationContext context, int x, int z) {
        int surface = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), context.randomState());
        int floor = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                context.heightAccessor(), context.randomState());
        return surface == floor ? surface : Integer.MIN_VALUE;
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.SURFACE_TEMPLATE;
    }
}
