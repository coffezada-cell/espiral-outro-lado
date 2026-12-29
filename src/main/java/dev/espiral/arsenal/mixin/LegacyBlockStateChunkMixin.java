package dev.espiral.arsenal.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkSerializer.class)
abstract class LegacyBlockStateChunkMixin {
    /** Migrate obsolete properties before the block state codec discards them. */
    @Inject(method = "read", at = @At("HEAD"))
    private static void espiral$migrateBlockStates(ServerLevel level, PoiManager poi, ChunkPos pos,
                                                   CompoundTag chunk, CallbackInfoReturnable<ProtoChunk> callback) {
        for (Tag section : chunk.getList("sections", Tag.TAG_COMPOUND)) {
            var palette = ((CompoundTag) section).getCompound("block_states").getList("palette", Tag.TAG_COMPOUND);
            for (Tag entry : palette) {
                CompoundTag state = (CompoundTag) entry;
                String name = state.getString("Name");
                if ("espiral_arsenal:bancada_modificadora".equals(name)) {
                    CompoundTag properties = state.getCompound("Properties");
                    if (!properties.contains("variant")) continue;
                    if ("1".equals(properties.getString("variant")))
                        state.putString("Name", "espiral_arsenal:bancada_modificadora_sb");
                    properties.remove("variant");
                    chunk.putBoolean("shouldSave", true);
                    continue;
                }
                if (!"espiral_arsenal:vigilia_propagule".equals(name)) continue;
                CompoundTag properties = state.getCompound("Properties");
                if (!properties.contains("hanging")) continue;
                if ("true".equals(properties.getString("hanging"))) {
                    state.putString("Name", "true".equals(properties.getString("waterlogged"))
                            ? "minecraft:water" : "minecraft:air");
                    state.remove("Properties");
                } else {
                    properties.remove("age");
                    properties.remove("hanging");
                    properties.remove("waterlogged");
                }
                chunk.putBoolean("shouldSave", true);
            }
        }
    }
}
