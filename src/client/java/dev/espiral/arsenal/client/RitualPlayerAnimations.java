package dev.espiral.arsenal.client;

import dev.espiral.arsenal.client.firearm.AnimationClip;
import dev.espiral.arsenal.client.firearm.BlockbenchRig;
import dev.espiral.arsenal.client.firearm.FirearmPlayerPose;
import dev.espiral.arsenal.network.RitualAnimationEvents;
import dev.espiral.arsenal.registry.ModParticles;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Vanilla player geometry retains its skin and clothing while the supplied skeleton drives its pose. */
public final class RitualPlayerAnimations {
    private record Animation(BlockbenchRig rig, AnimationClip clip) {}
    private record Playback(Animation animation, int startTick) {}
    private record Effect(Animation animation, Vec3 pos, long startTick) {}
    private static final Map<String, Animation> ANIMATIONS = new HashMap<>();
    private static final Map<Integer, Playback> PLAYERS = new HashMap<>();
    private static final List<Effect> EFFECTS = new ArrayList<>();
    private static net.minecraft.client.multiplayer.ClientLevel animationLevel;

    private RitualPlayerAnimations() {}

    public static void register() {
        for (String name : List.of("blade", "consume_source", "deflagration", "other_side", "blood_armor",
                "blood_lance", "cineraria", "flay", "decay", "mud_webs", "heal_self", "heal_other",
                "lance_effect", "knowledge_effect")) {
            var rig = BlockbenchRig.load("ritual", name);
            ANIMATIONS.put(name, new Animation(rig, rig.clips().values().iterator().next()));
        }
        ClientPlayNetworking.registerGlobalReceiver(RitualAnimationEvents.CAST, (client, handler, buffer, sender) -> {
            int actor = buffer.readVarInt();
            String clip = buffer.readUtf(32);
            client.execute(() -> {
                if (client.getConnection() == handler && client.level != null
                        && client.level.getEntity(actor) instanceof AbstractClientPlayer player) play(player, clip);
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(RitualAnimationEvents.EFFECT, (client, handler, buffer, sender) -> {
            String clip = buffer.readUtf(32);
            Vec3 pos = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
            client.execute(() -> {
                if (client.getConnection() != handler || client.level == null
                        || !List.of("lance_effect", "knowledge_effect").contains(clip)) return;
                ensureLevel(client.level);
                Animation animation = ANIMATIONS.get(clip);
                if (animation == null) return;
                if (EFFECTS.size() >= 64) EFFECTS.remove(0);
                EFFECTS.add(new Effect(animation, pos, client.level.getGameTime()));
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level == null) { clear(); return; }
            ensureLevel(client.level);
            PLAYERS.entrySet().removeIf(entry -> !(client.level.getEntity(entry.getKey()) instanceof AbstractClientPlayer player)
                    || !player.isAlive() || player.tickCount - entry.getValue().startTick
                    >= entry.getValue().animation.clip.length() * 20);
            EFFECTS.removeIf(effect -> client.level.getGameTime() - effect.startTick >= effect.animation.clip.length() * 20);
            if (client.level.getGameTime() % 4 == 0) {
                for (Effect effect : EFFECTS) {
                    if (effect.animation != ANIMATIONS.get("knowledge_effect")) continue;
                    for (int i = 0; i < 2; i++) {
                        double angle = client.level.random.nextDouble() * Math.PI * 2;
                        double radius = 0.3 + client.level.random.nextDouble();
                        client.level.addParticle(ModParticles.PROTECTIVE_FLAME_SIGIL,
                                effect.pos.x + Math.cos(angle) * radius, effect.pos.y + 0.05,
                                effect.pos.z + Math.sin(angle) * radius, 0, 0.025, 0);
                    }
                }
            }
        });
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (context.world() == null || context.consumers() == null) return;
            Vec3 camera = context.camera().getPosition();
            for (Effect effect : EFFECTS) {
                if (effect.pos.distanceToSqr(camera) > 64 * 64) continue;
                float time = (context.world().getGameTime() - effect.startTick + context.tickDelta()) / 20F;
                var pose = context.matrixStack();
                pose.pushPose();
                pose.translate(effect.pos.x - camera.x, effect.pos.y - camera.y, effect.pos.z - camera.z);
                effect.animation.rig.renderEffect(pose, context.consumers(), LightTexture.FULL_BRIGHT,
                        effect.animation.clip, time);
                pose.popPose();
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
    }

    public static void play(AbstractClientPlayer player, String clip) {
        ensureLevel((net.minecraft.client.multiplayer.ClientLevel) player.level());
        Animation animation = ANIMATIONS.get(clip);
        if (animation != null && !clip.endsWith("_effect"))
            PLAYERS.put(player.getId(), new Playback(animation, player.tickCount));
    }

    public static boolean isPlaying(AbstractClientPlayer player) {
        Playback playback = PLAYERS.get(player.getId());
        return playback != null && player.isAlive() && !player.isSleeping() && !player.isVisuallySwimming()
                && !player.isFallFlying() && player.tickCount - playback.startTick < playback.animation.clip.length() * 20;
    }

    public static boolean apply(PlayerModel<?> model, AbstractClientPlayer player, float age) {
        if (!isPlaying(player)) return false;
        var client = Minecraft.getInstance();
        if (player == client.player && client.options.getCameraType().isFirstPerson()) return false;
        Playback playback = PLAYERS.get(player.getId());
        float time = (player.tickCount - playback.startTick + Mth.clamp(age - player.tickCount, 0, 1)) / 20F;
        FirearmPlayerPose.applyRitual(model, player, playback.animation.rig, playback.animation.clip, time);
        return true;
    }

    private static void ensureLevel(net.minecraft.client.multiplayer.ClientLevel level) {
        if (animationLevel != level) { clear(); animationLevel = level; }
    }

    private static void clear() { PLAYERS.clear(); EFFECTS.clear(); animationLevel = null; }
}
