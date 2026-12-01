package dev.espiral.arsenal.client.firearm;

/*
 * Seleciona os modelos e clipes de animação das armas conforme mira, disparo e recarga.
 * Os arquivos de animação ficam em resources/assets/espiral_arsenal/firearm_animations.
 */

import com.mojang.blaze3d.vertex.PoseStack;
import dev.espiral.arsenal.client.EspiralArsenalClient;
import dev.espiral.arsenal.item.CommonFirearmItem;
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

    private record Reload(Weapon weapon, int tick, int duration) {}
    private static final Map<AbstractClientPlayer, Reload> RELOADS = new WeakHashMap<>();

    record Frame(BlockbenchRig rig, AnimationClip clip, float time) {}
    private record Shot(Weapon weapon, int tick, int cadence, boolean aimed, boolean empty, boolean twoRounds) {}

    private record Weapon(FirstPersonSight sight, BlockbenchRig first, BlockbenchRig third, AnimationClip hip,
                          AnimationClip lastRound, AnimationClip emptyPose, AnimationClip reload,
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
            var reload = first.clips().values().stream().filter(c -> c.name().startsWith("recarga")
                    && !c.name().endsWith("_zerada")).findFirst().orElse(first.clips().get("disparo_espingarda2"));
            var thirdShot = third.clips().values().stream().filter(c -> List.of("atirar", "atirando", "atirarando")
                    .contains(c.name())).findFirst().orElseThrow();
            var aimed = third.clips().getOrDefault("mirando_atirando", third.clips().get("mirando_e_atirando"));
            return new Weapon(FirstPersonSight.forRig(key), first, third, hip, first.clips().getOrDefault("disparo_pistola2", hip),
                    first.clips().get("disparo_parada_semzerada"), reload,
                    first.clips().getOrDefault("recarga_pistola_zerada", reload), thirdShot, aimed != null ? aimed : thirdShot,
                    third.clips().getOrDefault("atirando_habilidade", thirdShot),
                    third.clips().getOrDefault("recarregar", third.clips().get("recarregando")));
        }
    }

    private FirearmAnimations() {}

    public static void register() {
        for (String name : List.of("1911", "pistola", "pistoladara", "revolver", "fuzil", "ak47", "uzi",
                "rifle", "sniper", "sniper_cobra", "kemi", "espingarda", "espingarda_cano_duplo",
                "espingarda_serrada", "arcabuz", "doze_alheia", "doze_boris", "doze_sangue"))
            WEAPONS.put(name, Weapon.load(name));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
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
                    RELOADS.remove(player);
                    SHOTS.put(player, new Shot(weapon, player.tickCount, cadence, aimed, empty, two));
                }
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(FirearmAnimationEvents.RELOAD, (client, handler, buf, sender) -> {
            int actor = buf.readVarInt();
            Weapon weapon = WEAPONS.get(buf.readUtf(32));
            int duration = buf.readVarInt();
            client.execute(() -> {
                if (client.getConnection() != handler || client.level == null || weapon == null
                        || !(client.level.getEntity(actor) instanceof AbstractClientPlayer player)) return;
                if (duration <= 0) RELOADS.remove(player);
                else RELOADS.put(player, new Reload(weapon, player.tickCount, duration));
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

    private static Frame frame(AbstractClientPlayer player, ItemStack stack, float partial, boolean thirdPerson) {
        if (!FirearmController.isFirearm(stack)) return null;
        Weapon weapon = WEAPONS.get(FirearmAnimationEvents.rig(stack));
        if (weapon == null) return null;
        BlockbenchRig rig = thirdPerson ? weapon.third : weapon.first;
        var gun = stack.getItem() instanceof CommonFirearmItem firearm ? firearm : null;
        boolean empty = gun != null && gun.getLoadedAmmo(stack) == 0;
        Reload reload = RELOADS.get(player);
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
        if (!thirdPerson) return new Frame(rig, empty ? weapon.emptyPose : null, 0);
        boolean moving = player.walkAnimation.speed(partial) > .03F;
        String pose = FirearmController.isAiming(player) ? "mirando" : moving
                ? player.isSprinting() ? "correndo" : "andando" : "segurando";
        var clip = rig.clips().get(pose);
        return new Frame(rig, clip, ((player.tickCount + partial) / 20F) % clip.length());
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
        weapon.sight.apply(pose, left, aim, pistolSlide ? -.30F : -.38F, pistolSlide ? -.61F : -.30F);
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
