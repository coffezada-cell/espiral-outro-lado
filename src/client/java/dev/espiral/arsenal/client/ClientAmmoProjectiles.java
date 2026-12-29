package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.network.AmmoProjectileVisuals;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Bounded client visuals: no ticking entities or far-away block searches on the server. */
public final class ClientAmmoProjectiles {
    private static final ResourceLocation TEXTURE = EspiralArsenal.id("textures/entity/projetil.png");
    private static final net.minecraft.world.item.ItemStack FLARE = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FIREWORK_ROCKET);
    private static final int MAX_ACTIVE = 256;
    private static final float CROSS_SECTION_SCALE = 0.4F;
    private static final AmmoProjectileVisuals.Style[] STYLES = AmmoProjectileVisuals.Style.values();
    private static final ArrayDeque<AmmoProjectileFlight> FLIGHTS = new ArrayDeque<>();
    private static final ProjectileVisualClock CLOCK = new ProjectileVisualClock();
    private static final Quaternionf ROTATION = new Quaternionf();
    private static ClientLevel flightLevel;
    private static AmmoProjectileModel model;

    private ClientAmmoProjectiles() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(AmmoProjectileVisuals.CHANNEL,
                (client, handler, packet, sender) -> {
                    if (packet.readableBytes() < 3 || packet.readUnsignedByte() != AmmoProjectileVisuals.FORMAT) return;
                    int styleId = packet.readUnsignedByte();
                    int count = packet.readUnsignedByte();
                    if (styleId >= STYLES.length || count < 1 || count > AmmoProjectileVisuals.MAX_PROJECTILES
                            || packet.readableBytes() != 3 * Double.BYTES + count * 6 * Double.BYTES) return;
                    Vec3 start = readPoint(packet);
                    List<AmmoProjectileVisuals.Path> paths = new ArrayList<>(count);
                    for (int index = 0; index < count; index++) {
                        Vec3 join = readPoint(packet);
                        Vec3 end = readPoint(packet);
                        if (!validPath(start, end) || !validPath(start, join)
                                || start.distanceToSqr(join) > 25.0D) return;
                        paths.add(new AmmoProjectileVisuals.Path(start, join, end));
                    }
                    client.execute(() -> {
                        if (client.getConnection() == handler && client.level != null)
                            add(client.level, STYLES[styleId], paths);
                    });
                });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (flightLevel != client.level) clear();
            if (client.level != null) {
                double now = CLOCK.now(client.isPaused());
                FLIGHTS.removeIf(flight -> now - flight.started > flight.duration + 0.05D);
                if (!client.isPaused()) for (var flight : FLIGHTS) {
                    double age = now - flight.started;
                    if (flight.style == AmmoProjectileVisuals.Style.FLARE && age >= 0 && age < flight.duration) {
                        var point = flight.position(age);
                        client.level.addParticle(net.minecraft.core.particles.ParticleTypes.FIREWORK,
                                point.x, point.y, point.z, 0, .01, 0);
                    }
                }
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ClientAmmoProjectiles::clear));
        WorldRenderEvents.AFTER_ENTITIES.register(ClientAmmoProjectiles::render);
    }

    static boolean validPath(Vec3 start, Vec3 end) {
        return finite(start) && finite(end) && Math.abs(start.x) <= 30_000_000.0D
                && Math.abs(start.z) <= 30_000_000.0D && Math.abs(start.y) <= 30_000_000.0D
                && start.distanceToSqr(end) <= AmmoProjectileVisuals.MAX_RANGE * AmmoProjectileVisuals.MAX_RANGE + 1.0D;
    }

    private static Vec3 readPoint(FriendlyByteBuf packet) {
        return new Vec3(packet.readDouble(), packet.readDouble(), packet.readDouble());
    }

    private static boolean finite(Vec3 point) {
        return Double.isFinite(point.x) && Double.isFinite(point.y) && Double.isFinite(point.z);
    }

    static void add(ClientLevel level, AmmoProjectileVisuals.Style style, List<AmmoProjectileVisuals.Path> paths) {
        if (flightLevel != level) clear();
        flightLevel = level;
        double now = CLOCK.now(Minecraft.getInstance().isPaused());
        if (!paths.isEmpty() && style != AmmoProjectileVisuals.Style.FLARE && style != AmmoProjectileVisuals.Style.POWDER) {
            var muzzle = paths.get(0).start();
            var direction = paths.get(0).join().subtract(muzzle).normalize().scale(0.035D);
            var particle = style == AmmoProjectileVisuals.Style.HANDGUN
                    ? dev.espiral.arsenal.registry.ModParticles.SHORT_AMMO_MUZZLE
                    : dev.espiral.arsenal.registry.ModParticles.LONG_AMMO_MUZZLE;
            level.addParticle(particle, muzzle.x, muzzle.y, muzzle.z, direction.x, direction.y, direction.z);
        }
        for (var path : paths) {
            if (path.start().distanceToSqr(path.join()) + path.join().distanceToSqr(path.end()) < 0.0001D) continue;
            while (FLIGHTS.size() >= MAX_ACTIVE) FLIGHTS.removeFirst();
            FLIGHTS.addLast(new AmmoProjectileFlight(path, style, now));
        }
    }

    private static void render(WorldRenderContext context) {
        if (flightLevel != context.world() || FLIGHTS.isEmpty() || context.consumers() == null) return;
        if (model == null) model = new AmmoProjectileModel();
        var poses = context.matrixStack();

        Vec3 camera = context.camera().getPosition();
        double time = CLOCK.now(Minecraft.getInstance().isPaused());
        for (var flight : FLIGHTS) {
            double age = time - flight.started;
            if (age < 0.0D || age >= flight.duration) continue;
            Vec3 position = flight.position(age);
            double cameraDistance = position.distanceToSqr(camera);
            if (cameraDistance > 192.0D * 192.0D || cameraDistance < 0.12D * 0.12D) continue;
            poses.pushPose();
            poses.translate(position.x - camera.x, position.y - camera.y, position.z - camera.z);
            poses.mulPose(flight.rotation(age, ROTATION));
            if (flight.style == AmmoProjectileVisuals.Style.FLARE) {
                poses.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90));
                poses.scale(.5F, .5F, .5F);
                Minecraft.getInstance().getItemRenderer().renderStatic(FLARE,
                        net.minecraft.world.item.ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, poses, context.consumers(), context.world(), 0);
                poses.popPose();
                continue;
            }
            float scale = flight.style.scale;
            poses.scale(scale * CROSS_SECTION_SCALE, -scale * CROSS_SECTION_SCALE, scale);
            // Anchor the authored model at its tip, with the original animation and texture intact.
            poses.translate(0.0D, -17.0D / 16.0D, 0.5D);
            model.animateFlight((float) age);
            var vertices = context.consumers().getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));
            model.renderToBuffer(poses, vertices, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    1, 1, 1, flight.alpha(age));
            poses.popPose();
        }
    }

    static void clear() {
        FLIGHTS.clear();
        flightLevel = null;
        CLOCK.reset();
    }
}
