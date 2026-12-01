package dev.espiral.arsenal.registry;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.worldgen.SurfaceTemplatePiece;
import dev.espiral.arsenal.worldgen.SurfaceTemplateStructure;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

public final class ModStructures {
    public static final StructureType<SurfaceTemplateStructure> SURFACE_TEMPLATE = Registry.register(
            BuiltInRegistries.STRUCTURE_TYPE, EspiralArsenal.id("surface_template"),
            () -> SurfaceTemplateStructure.CODEC);
    public static final StructurePieceType SURFACE_TEMPLATE_PIECE = Registry.register(
            BuiltInRegistries.STRUCTURE_PIECE, EspiralArsenal.id("surface_template_piece"),
            (context, tag) -> new SurfaceTemplatePiece(context.structureTemplateManager(), tag));

    private ModStructures() {}

    public static void register() {}
}
