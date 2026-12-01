package dev.espiral.arsenal.system;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.data.ModAttachments;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Protects the Ordo's generated blocks without changing a player's game mode. */
public final class OrdoBlockProtection {
    private OrdoBlockProtection() {}

    public static void register() {
        PlayerBlockBreakEvents.BEFORE.register((world, player, position, state, blockEntity) -> {
            if (!(world instanceof ServerLevel level) || !(player instanceof ServerPlayer serverPlayer)
                    || level.dimension() != Level.OVERWORLD
                    || serverPlayer.gameMode.getGameModeForPlayer() != GameType.SURVIVAL
                    || state.is(Blocks.REDSTONE_WIRE)) {
                return true;
            }

            Registry<Structure> structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
            Structure ordo = structures.get(EspiralArsenal.id("ordo_realitas"));
            if (ordo == null) return true;

            // An unloaded structure start must not cause chunk generation during a break attempt.
            // Until it is available, err on the side of keeping Ordo blocks protected.
            return Boolean.FALSE.equals(insideOrdo(level, ordo, position));
        });

        // Migrate players who were left in Adventure by previous mod versions.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                AttachmentTarget data = (AttachmentTarget) player;
                int previous = data.getAttachedOrCreate(ModAttachments.ORDO_PREVIOUS_GAME_MODE);
                if (previous == -1) continue;
                data.setAttached(ModAttachments.ORDO_PREVIOUS_GAME_MODE, -1);
                if (player.gameMode.getGameModeForPlayer() == GameType.ADVENTURE) {
                    GameType restore = GameType.byId(previous);
                    if (restore != GameType.ADVENTURE) player.setGameMode(restore);
                }
            }
        });
    }

    /** Null means a referenced start chunk is temporarily unavailable; never load it here. */
    private static Boolean insideOrdo(ServerLevel level, Structure ordo, BlockPos position) {
        ChunkAccess current = level.getChunkSource().getChunkNow(position.getX() >> 4, position.getZ() >> 4);
        if (current == null) return null;
        if (contains(current.getStartForStructure(ordo), position)) return true;
        for (long packed : current.getReferencesForStructure(ordo)) {
            ChunkPos origin = new ChunkPos(packed);
            ChunkAccess startChunk = level.getChunkSource().getChunkNow(origin.x, origin.z);
            if (startChunk == null) return null;
            if (contains(startChunk.getStartForStructure(ordo), position)) return true;
        }
        return false;
    }

    private static boolean contains(StructureStart start, BlockPos position) {
        if (start == null || !start.isValid()) return false;
        for (var piece : start.getPieces()) {
            if (piece.getBoundingBox().isInside(position)) return true;
        }
        return false;
    }
}
