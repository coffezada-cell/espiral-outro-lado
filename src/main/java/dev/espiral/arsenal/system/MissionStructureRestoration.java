package dev.espiral.arsenal.system;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.block.MissionDocumentBlock;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.worldgen.SurfaceTemplatePiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Only restores a verified mod structure whose template matches the mission. */
public final class MissionStructureRestoration {
    private MissionStructureRestoration() {}

    public static boolean restore(ServerLevel level, BlockPos totem, String mission) {
        String templateName = mission.equals("carnical") ? "casa_carnical" : mission;
        SurfaceTemplatePiece surface = findMissionPiece(level, totem, mission);
        if (surface == null || !surface.restoreMissionTemplate(level,
                EspiralArsenal.id("missions/" + templateName + "_missao"))) return false;
        enforceSingleMiniboss(level, surface.getBoundingBox(), mission);
        return placeDocuments(level, surface.getBoundingBox(), mission);
    }

    static SurfaceTemplatePiece findMissionPiece(ServerLevel level, BlockPos pos, String mission) {
        String templateName = mission.equals("carnical") ? "casa_carnical" : mission;
        ResourceLocation expected = EspiralArsenal.id("missions/" + templateName);
        for (var structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            StructureStart start = level.structureManager().getStructureWithPieceAt(pos, structure);
            if (!start.isValid()) continue;
            for (var piece : start.getPieces()) {
                if (piece instanceof SurfaceTemplatePiece surface && expected.equals(surface.missionTemplateId())
                        && surface.getBoundingBox().isInside(pos)) return surface;
            }
        }
        return null;
    }

    /** Cleans up duplicates left by older versions and repeated activations. */
    public static void enforceSingleMiniboss(ServerLevel level, BoundingBox bounds, String mission) {
        EntityType<?> boss = mission.equals("carnical")
                ? ModEntities.CARNICAL : ModEntities.LURDETE_E_ANINHA;
        AABB area = new AABB(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX() + 1.0D, bounds.maxY() + 1.0D, bounds.maxZ() + 1.0D);
        List<Mob> bosses = level.getEntitiesOfClass(Mob.class, area,
                mob -> mob.isAlive() && mob.getType() == boss);
        for (int i = 1; i < bosses.size(); i++) bosses.get(i).discard();
    }

    private static boolean placeDocuments(ServerLevel level, BoundingBox bounds, String mission) {
        Block document = mission.equals("sanatorio")
                ? ModBlocks.DOCUMENTO_SANATORIO : ModBlocks.DOCUMENTO_CARNICAL;
        List<BlockPos> authored = new ArrayList<>();
        List<BlockPos> indoors = new ArrayList<>();
        List<BlockPos> outdoors = new ArrayList<>();
        int minY = Math.max(bounds.minY(), level.getMinBuildHeight() + 1);
        int maxY = Math.min(bounds.maxY(), level.getMaxBuildHeight() - 2);
        for (int y = minY; y <= maxY; y++) {
            for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (state.is(document)) {
                        authored.add(pos);
                    } else if (state.isAir() && level.getBlockState(pos.above()).isAir()
                            && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                            && level.getBlockEntity(pos.below()) == null) {
                        (level.canSeeSky(pos) ? outdoors : indoors).add(pos);
                    }
                }
            }
        }

        List<BlockPos> placed = new ArrayList<>(authored.size());
        for (BlockPos pos : authored) {
            level.setBlock(pos, document.defaultBlockState().setValue(MissionDocumentBlock.INDEX, placed.size() % 5), 3);
            placed.add(pos);
        }
        if (placed.size() >= 5) return true;
        Random random = new Random(level.random.nextLong());
        Collections.shuffle(indoors, random);
        Collections.shuffle(outdoors, random);
        placeOnFloor(level, document, indoors, placed);
        placeOnFloor(level, document, outdoors, placed);
        if (placed.size() >= 5) return true;
        EspiralArsenal.LOGGER.warn("A estrutura da missão {} não tem espaço para cinco documentos", mission);
        return false;
    }

    private static void placeOnFloor(ServerLevel level, Block document,
                                     List<BlockPos> candidates, List<BlockPos> placed) {
        for (int pass = 0; pass < 2 && placed.size() < 5; pass++) {
            for (BlockPos pos : candidates) {
                if (placed.size() == 5) return;
                if (!level.getBlockState(pos).isAir()) continue;
                if (pass == 0 && placed.stream().anyMatch(other -> other.distSqr(pos) < 9.0D)) continue;
                level.setBlock(pos, document.defaultBlockState()
                        .setValue(MissionDocumentBlock.INDEX, placed.size()), 3);
                placed.add(pos);
            }
        }
    }

}
