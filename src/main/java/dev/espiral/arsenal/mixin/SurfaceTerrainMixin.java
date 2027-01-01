package dev.espiral.arsenal.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.espiral.arsenal.worldgen.SurfaceTemplatePiece;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Beardifier.class)
abstract class SurfaceTerrainMixin {
    // Vanilla's non-jigsaw branch uses minY as ground level. Our templates include basements.
    @WrapOperation(method = "method_42694", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/structure/StructurePiece;getBoundingBox()Lnet/minecraft/world/level/levelgen/structure/BoundingBox;"))
    private static BoundingBox espiral$alignGround(StructurePiece piece, Operation<BoundingBox> original) {
        BoundingBox box = original.call(piece);
        return piece instanceof SurfaceTemplatePiece surface ? surface.terrainBounds(box) : box;
    }
}
