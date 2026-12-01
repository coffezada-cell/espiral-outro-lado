package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.worldgen.OrdoWorldLayout;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.progress.ChunkProgressListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
public abstract class OrdoSpawnLayoutMixin {
    // Spawn has been selected here, but the spawn-region preparation has not started yet.
    @Inject(method = "createLevels", at = @At("RETURN"))
    private void espiral$initializeOrdoLayout(ChunkProgressListener listener, CallbackInfo ci) {
        MinecraftServer server = (MinecraftServer) (Object) this;
        if (server.getWorldData().worldGenOptions().generateStructures()
                && !server.getWorldData().isDebugWorld()) {
            OrdoWorldLayout.install(server.overworld());
        }
    }
}
