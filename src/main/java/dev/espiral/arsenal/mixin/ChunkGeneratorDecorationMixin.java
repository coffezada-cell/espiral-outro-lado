package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.worldgen.SurfaceTemplatePiece;
import dev.espiral.arsenal.worldgen.SurfaceTemplateStructure;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorDecorationMixin {
    @Inject(method = "applyBiomeDecoration", at = @At("TAIL"))
    private void espiral$removeLateWaterFromOrdo(WorldGenLevel level, ChunkAccess chunk,
                                                  StructureManager structures, CallbackInfo ci) {
        if (!chunk.hasAnyStructureReferences()) return;
        for (var start : structures.startsForStructure(chunk.getPos(),
                structure -> structure instanceof SurfaceTemplateStructure)) {
            if (!start.isValid()) continue;
            for (var piece : start.getPieces()) {
                if (piece instanceof SurfaceTemplatePiece templatePiece) {
                    templatePiece.removeDecorationWater(level, chunk.getPos());
                }
            }
        }
    }
}
