package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.client.GrenadeSmokeSheet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
public abstract class GrenadeSmokeMixin {
    @Shadow @Final @Mutable private static List<ParticleRenderType> RENDER_ORDER;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void espiral$addSmokePass(CallbackInfo ci) {
        var order = new ArrayList<>(RENDER_ORDER);
        order.add(GrenadeSmokeSheet.INSTANCE);
        RENDER_ORDER = List.copyOf(order);
    }
}
