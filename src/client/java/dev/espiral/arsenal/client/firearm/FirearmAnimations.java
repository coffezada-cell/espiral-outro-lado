package dev.espiral.arsenal.client.firearm;

/*
 * Seleciona os modelos e clipes de animação das armas conforme mira, disparo e recarga.
 * Os arquivos de animação ficam em resources/assets/espiral_arsenal/firearm_animations.
 */

import com.mojang.blaze3d.vertex.PoseStack;
import dev.espiral.arsenal.client.EspiralArsenalClient;
import dev.espiral.arsenal.item.CommonFirearmItem;
import dev.espiral.arsenal.item.BateBuchaItem;
import dev.espiral.arsenal.item.FirearmController;
import dev.espiral.arsenal.network.FirearmAnimationEvents;
import dev.espiral.arsenal.registry.ModItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class FirearmAnimations {
    private static final Map<String, Weapon> WEAPONS = new HashMap<>();
    private static final Map<AbstractClientPlayer, Shot> SHOTS = new WeakHashMap<>();

    private static AbstractClientPlayer localPlayer;
    private static Weapon localWeapon;
    private static float previousAim;
    private static float currentAim;

    private record Reload(Weapon weapon, int tick, int duration, int stage) {}
    private static final Map<AbstractClientPlayer, Reload> RELOADS = new WeakHashMap<>();

    record Frame(BlockbenchRig rig, AnimationClip clip, float time) {}
    private record Shot(Weapon weapon, int tick, int cadence, boolean aimed, boolean empty, boolean twoRounds) {}

    private record Weapon(FirstPersonSight sight, BlockbenchRig first, BlockbenchRig third, AnimationClip hip,
                          AnimationClip lastRound, AnimationClip emptyPose, AnimationClip idle, AnimationClip reload,
                          AnimationClip emptyReload, AnimationClip thirdShot, AnimationClip aimedShot,
                          AnimationClip doubleShot, AnimationClip thirdReload) {
        static Weapon load(String key) {
            BlockbenchRig first = BlockbenchRig.load("first", key);
            BlockbenchRig third = BlockbenchRig.load("third", key);
            var hip = first.clips().values().stream()
                    .filter(c -> c.name().startsWith("disparo_e_preparacao") || c.name().startsWith("automatico"))
                    .findFirst().orElseGet(() -> first.clips().values().stream()
                            .filter(c -> c.name().startsWith("disparo") && !c.name().endsWith("2")
                                    && !c.name().contains("parada")).findFirst().orElseThrow());
            var reload = first.clips().values().stream().filter(c -> (c.name().startsWith("recarga") || c.name().startsWith("recarregar") || c.name().equals("reccaregando"))
                    && !c.name().endsWith("_zerada")).findFirst().orElse(first.clips().get("disparo_espingarda2"));
            var idle = first.clips().values().stream().filter(c -> c.name().endsWith(" segurando")).findFirst().orElse(null);
            var thirdShot = third.clips().values().stream().filter(c -> List.of("atirar", "atirando", "atirarando")
                    .contains(c.name())).findFirst().orElseThrow();
            var aimed = third.clips().getOrDefault("mirando_atirando", third.clips().get("mirando_e_atirando"));
            return new Weapon(FirstPersonSight.forRig(key), first, third, hip, first.clips().getOrDefault("disparo_pistola2", hip),
                    first.clips().getOrDefault("disparo_parada_semzerada", idle), idle, reload,
                    first.clips().getOrDefault("recarga_pistola_zerada", reload), thirdShot, aimed != null ? aimed : thirdShot,
                    third.clips().getOrDefault("atirando_habilidade", thirdShot),
                    third.clips().getOrDefault("recarregar", third.clips().get("recarregando")));
        }
    }

    private static BlockbenchRig ademarFirst, ademarThird;
    private FirearmAnimations() {}

    public static void register() {
        ademarFirst = BlockbenchRig.load("first", "ademar");
        ademarThird = BlockbenchRig.load("third", "ademar");
        for (String name : List.of("1911", "pistola", "pistoladara", "revolver", "fuzil", "ak47", "uzi",
                "rifle", "sniper", "sniper_cobra", "kemi", "espingarda", "espingarda_cano_duplo",
                "espingarda_serrada", "arcabuz", "doze_alheia", "doze_boris", "doze_sangue", "bate_bucha", "sinalizador"))
            WEAPONS.put(name, Weapon.load(name));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level != null) {
                for (var armed : client.level.players()) {
                    if (!FirearmController.isFirearm(armed.getMainHandItem())) continue;
                    Shot shot = SHOTS.get(armed);
                    boolean firing = shot != null && shot.weapon == WEAPONS.get(FirearmAnimationEvents.rig(armed.getMainHandItem()))
                            && armed.tickCount - shot.tick < Math.min(shot.cadence, 5);
                    alignTorso(armed, firing);
                }
            }
            var player = client.player;
            var stack = player == null ? ItemStack.EMPTY : player.getMainHandItem();
            var weapon = FirearmController.isFirearm(stack) ? WEAPONS.get(FirearmAnimationEvents.rig(stack)) : null;
            if (localPlayer != player || localWeapon != weapon) {
                localPlayer = player;
                localWeapon = weapon;
                currentAim = 0;
            }
            previousAim = currentAim;
            boolean aiming = weapon != null && FirearmController.isAiming(player)
                    && !(stack.getItem() instanceof CommonFirearmItem gun && gun.isReloading(stack));
            currentAim = Mth.approach(currentAim, aiming ? 1 : 0, 0.25F);
        });
        ClientPlayNetworking.registerGlobalReceiver(FirearmAnimationEvents.SHOT, (client, handler, buf, sender) -> {
            int actor = buf.readVarInt();
            Weapon weapon = WEAPONS.get(buf.readUtf(32));
            boolean aimed = buf.readBoolean(), empty = buf.readBoolean(), two = buf.readBoolean();
            int cadence = buf.readVarInt();
            client.execute(() -> {
                if (client.getConnection() == handler && client.level != null && weapon != null
                        && client.level.getEntity(actor) instanceof AbstractClientPlayer player) {
                    alignTorso(player, true);
                    RELOADS.remove(player);
                    SHOTS.put(player, new Shot(weapon, player.tickCount, cadence, aimed, empty, two));
                }
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(FirearmAnimationEvents.RELOAD, (client, handler, buf, sender) -> {
            int actor = buf.readVarInt();
            Weapon weapon = WEAPONS.get(buf.readUtf(32));
            int duration = buf.readVarInt();
            int stage = buf.readVarInt();
            client.execute(() -> {
                if (client.getConnection() != handler || client.level == null || weapon == null
                        || !(client.level.getEntity(actor) instanceof AbstractClientPlayer player)) return;
                if (duration <= 0) RELOADS.remove(player);
                else RELOADS.put(player, new Reload(weapon, player.tickCount, duration, stage));
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            localPlayer = null;
            localWeapon = null;
            previousAim = currentAim = 0;
            SHOTS.clear();
            RELOADS.clear();
        });
    }

    private static void alignTorso(AbstractClientPlayer player, boolean firing) {
        float head = player == Minecraft.getInstance().player ? player.getYRot() : player.yHeadRot;
        // Half of vanilla's 75-degree free head turn. Firing brings the torso onto the sight line.
        float limit = firing ? 0 : 37.5F;
        player.yBodyRot = head - Mth.clamp(Mth.wrapDegrees(head - player.yBodyRot), -limit, limit);
    }

    private static Frame frame(AbstractClientPlayer player, ItemStack stack, float partial, boolean thirdPerson) {
        if (stack.is(ModItems.ADEMAR)) {
            var rig = thirdPerson ? ademarThird : ademarFirst;
            boolean using = player.isUsingItem() && player.getUseItem().is(ModItems.ADEMAR);
            float swing = player.getAttackAnim(partial);
            float elapsed = player.getTicksUsingItem() + partial;
            String name;
            if (using) name = thirdPerson ? "girar" : elapsed < 5 ? "começando a girar" : "girando";
            else if (swing > 0) name = !thirdPerson && player.getCooldowns().isOnCooldown(ModItems.ADEMAR)
                    ? "girando_ataque" : "ataque";
            else name = thirdPerson ? "parado" : "segurando";
            var clip = rig.clips().get(name);
            float time = using ? (elapsed - (!thirdPerson && elapsed >= 5 ? 5 : 0)) / 20F
                    : swing > 0 ? swing * clip.length() : (player.tickCount + partial) / 20F;
            return new Frame(rig, clip, time % clip.length());
        }
        if (!FirearmController.isFirearm(stack)) return null;
        Weapon weapon = WEAPONS.get(FirearmAnimationEvents.rig(stack));
        if (weapon == null) return null;
        BlockbenchRig rig = thirdPerson ? weapon.third : weapon.first;
        var gun = stack.getItem() instanceof CommonFirearmItem firearm ? firearm : null;
        boolean empty = gun != null && gun.getLoadedAmmo(stack) == 0;
        Reload reload = RELOADS.get(player);
        if (gun instanceof BateBuchaItem bucha) {
            boolean remoteReload = thirdPerson && reload != null && reload.weapon == weapon;
            int stage = remoteReload ? reload.stage : bucha.reloadStage(stack);
            if (stage > 0) {
                String name = switch (stage) {
                    case BateBuchaItem.POUR -> thirdPerson ? "abastencendo pólvora" : "colocando pólvora";
                    case BateBuchaItem.RAM -> "batendo bucha";
                    default -> "recarregar_inicio";
                };
                AnimationClip clip = rig.clips().get(name);
                float progress = remoteReload ? (player.tickCount - reload.tick + partial) / reload.duration
                        : (bucha.getUseDuration(stack) - bucha.reloadAnimationUseTicksRemaining(stack, player.level().getGameTime()) + partial)
                        / bucha.reloadDuration(stack);
                if (clip != null && progress < 1) return new Frame(rig, clip, clip.length() * Mth.clamp(progress, 0, 1));
            }
        }
        if (thirdPerson && reload != null && reload.weapon == weapon && weapon.thirdReload != null) {
            float progress = (player.tickCount - reload.tick + partial) / reload.duration;
            if (progress >= 0 && progress < 1) return new Frame(rig, weapon.thirdReload, progress * weapon.thirdReload.length());
        }
        if (gun != null && gun.isReloading(stack)) {
            AnimationClip clip = thirdPerson ? weapon.thirdReload : empty ? weapon.emptyReload : weapon.reload;
            if (clip != null) {
                long now = player.level().getGameTime();
                int elapsed = gun.getUseDuration(stack) - gun.reloadAnimationUseTicksRemaining(stack, now);
                return new Frame(rig, clip, clip.length() * Mth.clamp((elapsed + partial) / gun.reloadDuration(stack), 0F, 1F));
            }
        }
        Shot shot = SHOTS.get(player);
        if (shot != null && shot.weapon == weapon) {
            AnimationClip clip;
            if (thirdPerson) clip = shot.aimed ? weapon.aimedShot : shot.twoRounds ? weapon.doubleShot : weapon.thirdShot;
            else clip = shot.empty ? weapon.lastRound : weapon.hip;
            float elapsed = player.tickCount - shot.tick + partial;
            float duration = Math.max(1F, Math.min(shot.cadence, clip.length() * 20F));
            if (elapsed >= 0 && elapsed < duration) return new Frame(rig, clip, elapsed * clip.length() / duration);
        }
        if (!thirdPerson) {
            AnimationClip idle = empty ? weapon.emptyPose : weapon.idle;
            float time = idle != null && idle == weapon.idle
                    ? loopTime(player, partial, stack, idle, true) : 0;
            return new Frame(rig, idle, time);
        }
        boolean moving = player.walkAnimation.speed(partial) > .03F;
        String pose = FirearmController.isAiming(player) ? "mirando" : moving
                ? player.isSprinting() ? "correndo" : "andando" : "segurando";
        var clip = rig.clips().get(pose);
        return new Frame(rig, clip, loopTime(player, partial, stack, clip, pose.equals("segurando")));
    }

    private static float loopTime(AbstractClientPlayer player, float partial, ItemStack stack,
                                  AnimationClip clip, boolean idle) {
        boolean slowIdle = idle && (stack.is(ModItems.ARCABUZ) || stack.is(ModItems.SAWED_OFF_SHOTGUN));
        double seconds = (player.tickCount + (double) partial) / 20.0;
        return (float) ((slowIdle ? seconds / 10.0 : seconds) % clip.length());
    }

    public static float aimProgress(AbstractClientPlayer player, float partial) {
        if (player == null || player != localPlayer || localWeapon == null
                || localWeapon != WEAPONS.get(FirearmAnimationEvents.rig(player.getMainHandItem()))) return 0;
        float t = Mth.lerp(partial, previousAim, currentAim);
        return t * t * (3 - 2 * t);
    }

    public static boolean renderFirst(AbstractClientPlayer player, ItemStack stack, float partial, PoseStack pose,
                                      MultiBufferSource buffers, int light) {
        if (!player.getMainHandItem().is(stack.getItem())) return false;
        Frame frame = frame(player, player.getMainHandItem(), partial, false);
        if (frame == null) return false;
        if (EspiralArsenalClient.isAimingSniper(Minecraft.getInstance())) return true;
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        float aim = aimProgress(player, partial);
        pose.pushPose();
        boolean pistolSlide = stack.is(ModItems.PISTOL_1911) || stack.is(ModItems.PISTOL);
        Weapon weapon = WEAPONS.get(FirearmAnimationEvents.rig(stack));
        if (stack.is(ModItems.ADEMAR)) {
            if (left) pose.scale(-1, 1, 1);
            pose.translate(0, -.38F, -.30F);
        } else weapon.sight.apply(pose, left, aim, pistolSlide ? -.30F : -.38F, pistolSlide ? -.61F : -.30F);
        frame.rig.render(pose, buffers, light, player, frame.clip, frame.time,
                !player.getOffhandItem().isEmpty() && !FirearmController.hidesOffhand(player), left, false);
        pose.popPose();
        return true;
    }

    static Frame third(AbstractClientPlayer player, float partial) {
        if (player.isFallFlying() || player.isVisuallySwimming() || player.isSleeping()) return null;
        return frame(player, player.getMainHandItem(), partial, true);
    }

    static Quaternionf aimRotation(AbstractClientPlayer player, float partial) {
        float yaw = Mth.rotLerp(partial, player.yHeadRotO, player.yHeadRot)
                - Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        return new Quaternionf().rotateY(Mth.wrapDegrees(yaw) * Mth.DEG_TO_RAD)
                .rotateX(player.getViewXRot(partial) * Mth.DEG_TO_RAD);
    }

    public static boolean renderThird(AbstractClientPlayer player, PoseStack pose, MultiBufferSource buffers, int light) {
        if (dev.espiral.arsenal.client.RitualPlayerAnimations.isPlaying(player)) return false;
        Frame frame = third(player, Minecraft.getInstance().getFrameTime());
        if (frame == null) return false;
        pose.pushPose();
        float crouch = player.isCrouching() ? .2F : 0F;
        pose.translate(0, crouch, 0);
        if (FirearmController.isAiming(player)) {
            pose.translate(0, .125, 0);
            pose.mulPose(aimRotation(player, Minecraft.getInstance().getFrameTime()));
            pose.translate(0, -.125, 0);
        }
        pose.translate(0, 1.5F, 0);
        pose.scale(player.getMainArm() == HumanoidArm.LEFT ? 1 : -1, -1, 1);
        frame.rig.render(pose, buffers, light, player, frame.clip, frame.time, false, false, true);
        pose.popPose();
        return true;
    }
}
