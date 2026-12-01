package dev.espiral.arsenal.client.probe.mixin;

import dev.espiral.arsenal.client.AmmoProjectileClientProbe;
import dev.espiral.arsenal.client.ClientAmmoProjectiles;
import dev.espiral.arsenal.network.AmmoProjectileVisuals;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

@Mixin(ClientAmmoProjectiles.class)
abstract class AmmoProjectileReceptionMixin {
    @Inject(method="add",at=@At("TAIL"),remap=false)
    private static void received(ClientLevel level,AmmoProjectileVisuals.Style style,List<AmmoProjectileVisuals.Path> paths,CallbackInfo ci) {
        AmmoProjectileClientProbe.receivedPaths(paths);
        AmmoProjectileClientProbe.received(paths.stream().map(path -> new AmmoProjectileVisuals.Shot(path.start(),path.end())).toList());
    }
}

@Mixin(targets="dev.espiral.arsenal.client.AmmoProjectileModel")
abstract class AmmoProjectileAnimationMixin {
    @Inject(method="animateFlight",at=@At("TAIL"),remap=false)
    private void animated(float seconds,CallbackInfo ci) { AmmoProjectileClientProbe.modelDrawn(); }
}

@Mixin(GameRenderer.class)
public abstract class AmmoProjectileProbeMixin {
    @Inject(method="render",at=@At("HEAD"))
    private void begin(float partialTick,long time,boolean tick,CallbackInfo ci) { AmmoProjectileClientProbe.beginFrame(); }
    @Inject(method="render",at=@At("TAIL"))
    private void capture(float partialTick,long time,boolean tick,CallbackInfo ci) {
        AmmoProjectileClientProbe.captureFrame();
    }
}
