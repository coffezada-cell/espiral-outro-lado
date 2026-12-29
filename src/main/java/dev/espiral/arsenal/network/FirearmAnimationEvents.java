package dev.espiral.arsenal.network;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.item.FirearmController;
import dev.espiral.arsenal.registry.ModItems;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class FirearmAnimationEvents {
    public static final ResourceLocation SHOT = EspiralArsenal.id("firearm_shot_pose");

    public static final ResourceLocation RELOAD = EspiralArsenal.id("firearm_reload_pose");

    /** Only observers need this event. The owner already receives the authoritative inventory state. */
    public static void reload(ServerPlayer actor, ItemStack stack, int ticks) {
        for (ServerPlayer viewer : PlayerLookup.tracking(actor)) {
            if (viewer == actor || !ServerPlayNetworking.canSend(viewer, RELOAD)) continue;
            var buf = PacketByteBufs.create();
            buf.writeVarInt(actor.getId());
            buf.writeUtf(rig(stack), 32);
            buf.writeVarInt(ticks);
            buf.writeVarInt(stack.getItem() instanceof dev.espiral.arsenal.item.BateBuchaItem gun ? gun.reloadStage(stack) : 0);
            ServerPlayNetworking.send(viewer, RELOAD, buf);
        }
    }

    private FirearmAnimationEvents() {}

    public static String rig(ItemStack stack) {
        if (stack.is(ModItems.SNIPER) && stack.hasCustomHoverName()) {
            String name = stack.getHoverName().getString().trim();
            if (name.equalsIgnoreCase("cobra") || name.equalsIgnoreCase("carrack 300")) return "sniper_cobra";
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }

    public static void shot(ServerPlayer actor, ItemStack stack, boolean empty, boolean doubleShot, int ticks) {
        String key = rig(stack);
        boolean aiming = FirearmController.isAiming(actor);
        send(actor, actor.getId(), key, aiming, empty, doubleShot, ticks);
        for (ServerPlayer viewer : PlayerLookup.tracking(actor)) {
            if (viewer != actor) send(viewer, actor.getId(), key, aiming, empty, doubleShot, ticks);
        }
    }

    private static void send(ServerPlayer viewer, int actor, String key, boolean aiming, boolean empty,
                             boolean doubleShot, int ticks) {
        if (!ServerPlayNetworking.canSend(viewer, SHOT)) return;
        var buffer = PacketByteBufs.create();
        buffer.writeVarInt(actor);
        buffer.writeUtf(key, 32);
        buffer.writeBoolean(aiming);
        buffer.writeBoolean(empty);
        buffer.writeBoolean(doubleShot);
        buffer.writeVarInt(ticks);
        ServerPlayNetworking.send(viewer, SHOT, buffer);
    }
}
