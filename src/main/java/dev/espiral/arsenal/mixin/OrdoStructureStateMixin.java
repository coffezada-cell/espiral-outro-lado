package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.worldgen.OrdoPlacementState;
import dev.espiral.arsenal.worldgen.OrdoWorldLayout;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Mixin(ChunkGeneratorStructureState.class)
public abstract class OrdoStructureStateMixin implements OrdoPlacementState {
    @Shadow public abstract List<Holder<StructureSet>> possibleStructureSets();
    @Unique private volatile List<ChunkPos> espiral$ordoPositions = List.of();

    @Override
    public void espiral$setOrdoPositions(List<ChunkPos> positions) {
        espiral$ordoPositions = List.copyOf(positions);
    }

    @Inject(method = "generateRingPositions", at = @At("HEAD"), cancellable = true)
    private void espiral$deferOrdoUntilSpawnKnown(Holder<StructureSet> set,
            ConcentricRingsStructurePlacement placement,
            CallbackInfoReturnable<CompletableFuture<List<ChunkPos>>> cir) {
        if (set.is(OrdoWorldLayout.STRUCTURE_SET)) {
            cir.setReturnValue(CompletableFuture.completedFuture(List.of()));
        }
    }

    @Inject(method = "getRingPositionsFor", at = @At("HEAD"), cancellable = true)
    private void espiral$spawnRelativePositions(ConcentricRingsStructurePlacement placement,
                                              CallbackInfoReturnable<List<ChunkPos>> cir) {
        for (Holder<StructureSet> set : possibleStructureSets()) {
            if (set.is(OrdoWorldLayout.STRUCTURE_SET) && set.value().placement() == placement) {
                cir.setReturnValue(espiral$ordoPositions);
                return;
            }
        }
    }
}
