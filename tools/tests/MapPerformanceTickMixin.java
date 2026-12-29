package dev.espiral.arsenal.worldgen.probe.mixin;

import dev.espiral.arsenal.worldgen.MapPerformanceServerProbe;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.function.BooleanSupplier;

/** Wrap the whole tick so Fabric START/END handlers and map clicks are included. */
@Mixin(MinecraftServer.class)
public abstract class MapPerformanceTickMixin {
    @WrapMethod(method="tickServer")
    private void measureTick(BooleanSupplier running, Operation<Void> original) {
        var server = (MinecraftServer)(Object)this;
        MapPerformanceServerProbe.tickHead(server);
        try { original.call(running); }
        finally { MapPerformanceServerProbe.tickTail(server); }
    }
}
