package dev.espiral.arsenal.client;

import dev.espiral.arsenal.item.Protection;
import dev.espiral.arsenal.system.ParanormalPower;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Mob;
import java.util.Set;

final class ProgressFeedback {
    private static int lastNex = -1;
    private static boolean syncedPowers;

    static void clear() {
        lastNex = -1;
        syncedPowers = false;
    }

    private static void toast(String title, String detail) {
        SystemToast.add(Minecraft.getInstance().getToasts(), SystemToast.SystemToastIds.TUTORIAL_HINT,
                Component.literal(title), Component.literal(detail));
    }

    static void nex(int value) {
        if (lastNex >= 0 && value > lastNex) toast("Exposição paranormal", "NEX " + value + "%");
        lastNex = value;
    }

    static void powers(Set<String> ids) {
        if (syncedPowers) for (var id : ids) {
            var power = ParanormalPower.byId(id);
            if (power != null && !ClientPowerState.has(id)) toast("Transcender", power.title());
        }
        syncedPowers = true;
    }

    static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            var mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui || context.consumers() == null
                    || !Protection.VISLUMBRE_DO_FIM.worn(mc.player)) return;
            var camera = context.camera();
            var pose = context.matrixStack();
            for (var entity : context.world().entitiesForRendering()) {
                if (!(entity instanceof Mob mob) || !mob.isAlive() || mob.isInvisibleTo(mc.player)
                        || mob.distanceToSqr(mc.player) > 1024 || !context.frustum().isVisible(mob.getBoundingBox())) continue;
                var at = mob.getPosition(context.tickDelta()).subtract(camera.getPosition());
                String text = (int)Math.ceil(mob.getHealth()) + " ♥";
                pose.pushPose();
                pose.translate(at.x, at.y + mob.getBbHeight() + .55, at.z);
                pose.mulPose(camera.rotation());
                pose.scale(-.025F, -.025F, .025F);
                mc.font.drawInBatch(text, -mc.font.width(text)/2F, 0, 0xffff7777, true,
                        pose.last().pose(), context.consumers(), Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
                pose.popPose();
            }
        });
    }
}
