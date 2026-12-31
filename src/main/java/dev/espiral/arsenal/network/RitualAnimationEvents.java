package dev.espiral.arsenal.network;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.system.RitualDefinition;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

public final class RitualAnimationEvents {
    public static final ResourceLocation CAST = EspiralArsenal.id("ritual_cast_pose");
    public static final ResourceLocation EFFECT = EspiralArsenal.id("ritual_model_effect");

    private RitualAnimationEvents() {}

    public static String clip(RitualDefinition ritual, boolean self) {
        return switch (ritual) {
            case FEAR_BLADE -> "blade";
            case ABSORB_ENTROPY -> "consume_source";
            case DEFLAGRATION -> "deflagration";
            case OTHER_SIDE_STRENGTH -> "other_side";
            case BLOOD_ARMOR -> "blood_armor";
            case BLOOD_LANCE -> "blood_lance";
            case CINERARIA -> "cineraria";
            case FLAY -> "flay";
            case DECAY -> "decay";
            case MUD_WEBS -> "mud_webs";
            case CICATRIZATION -> self ? "heal_self" : "heal_other";
            default -> null;
        };
    }

    public static int delay(RitualDefinition ritual) {
        return switch (ritual) {
            case ABSORB_ENTROPY -> 8;
            case OTHER_SIDE_STRENGTH -> 20;
            case BLOOD_ARMOR -> 4;
            case FLAY, CICATRIZATION, MUD_WEBS -> 6;
            default -> 0;
        };
    }

    public static void cast(ServerPlayer actor, RitualDefinition ritual, boolean self) {
        String clip = clip(ritual, self);
        if (clip == null) return;
        sendCast(actor, actor, clip);
        for (ServerPlayer viewer : PlayerLookup.tracking(actor))
            if (viewer != actor) sendCast(viewer, actor, clip);
        if (ritual == RitualDefinition.OTHER_SIDE_STRENGTH)
            effect(actor.serverLevel(), "knowledge_effect", actor.position());
    }

    private static void sendCast(ServerPlayer viewer, ServerPlayer actor, String clip) {
        if (!ServerPlayNetworking.canSend(viewer, CAST)) return;
        var buffer = PacketByteBufs.create();
        buffer.writeVarInt(actor.getId());
        buffer.writeUtf(clip, 32);
        ServerPlayNetworking.send(viewer, CAST, buffer);
    }

    public static void effect(ServerLevel level, String clip, Vec3 pos) {
        for (ServerPlayer viewer : PlayerLookup.around(level, pos, 64)) {
            if (!ServerPlayNetworking.canSend(viewer, EFFECT)) continue;
            var buffer = PacketByteBufs.create();
            buffer.writeUtf(clip, 32);
            buffer.writeDouble(pos.x);
            buffer.writeDouble(pos.y);
            buffer.writeDouble(pos.z);
            ServerPlayNetworking.send(viewer, EFFECT, buffer);
        }
    }
}
