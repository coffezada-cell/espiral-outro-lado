package dev.espiral.arsenal.worldgen;

import net.minecraft.world.level.ChunkPos;
import java.util.List;

public interface OrdoPlacementState {
    void espiral$setOrdoPositions(List<ChunkPos> positions);
}
