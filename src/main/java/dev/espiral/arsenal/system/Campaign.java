package dev.espiral.arsenal.system;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.mojang.serialization.Codec;
import java.util.List;

public final class Campaign {
    private Campaign() {}
    public static final ResourceLocation OPEN = EspiralArsenal.id("campanha");
    public static final ResourceLocation CLUE = EspiralArsenal.id("contador_documentos");
    private static final AttachmentType<Integer> LAST_CLUE = AttachmentRegistry.<Integer>builder()
            .buildAndRegister(CLUE);
    public static final ResourceLocation PIN = EspiralArsenal.id("objetivo_campanha");
    private static final List<String> IDS = List.of("sanatorio","aracnasita","carnical");
    private static final AttachmentType<Integer> PINNED = AttachmentRegistry.<Integer>builder()
            .initializer(() -> -1).persistent(Codec.INT).copyOnDeath().buildAndRegister(PIN);
    private static final AttachmentType<Integer> LAST = AttachmentRegistry.<Integer>builder()
            .buildAndRegister(EspiralArsenal.id("ultimo_objetivo"));

    private static int state(ServerPlayer player,int i) {
        String id=IDS.get(i);
        int docs = i==1 ? 0 : Math.min(5,MissionProgress.countDocuments(player,id));
        boolean boss = switch(i) {
            case 0 -> SamuelQuests.isQuestCompleted(player,"amalgama_lodo");
            case 1 -> SamuelQuests.isQuestCompleted(player,"aracnasita");
            default -> MissionProgress.hasFlag(player,"carnical_boss_killed");
        };
        boolean issued = MissionProgress.hasFlag(player,id+"_key_issued");
        boolean complete = MissionProgress.hasFlag(player,id+"_completed") ||
                (issued && boss && (i==1 || docs>=4));
        int status=complete ? 3 : issued ? 2 : id.equals(MissionProgress.availableVerissimoMission(player)) ? 1 : 0;
        return status | (boss ? 4 : 0) | (docs<<3);
    }

    public static void open(ServerPlayer player,OrderNpcEntity npc) {
        var buf=PacketByteBufs.create();
        buf.writeVarInt(npc.getId());
        writeProgress(player, buf);
        ServerPlayNetworking.send(player,OPEN,buf);
    }

    public static void writeProgress(ServerPlayer player, net.minecraft.network.FriendlyByteBuf buf) {
        for(int i=0;i<3;i++) buf.writeByte(state(player,i));
        buf.writeByte(((AttachmentTarget)player).getAttachedOrCreate(PINNED));
        buf.writeVarInt(SamuelQuests.completedQuestCount(player));
    }

    public static void reset(ServerPlayer player) {
        ((AttachmentTarget)player).setAttached(PINNED,-1);
        syncPin(player);
    }

    /** -1 hides the folder. Only transmit changes, including the first state after respawn. */
    static void syncClues(ServerPlayer player, int count) {
        AttachmentTarget target = (AttachmentTarget) player;
        if (Integer.valueOf(count).equals(target.getAttached(LAST_CLUE))
                || !ServerPlayNetworking.canSend(player, CLUE)) return;
        var buf = PacketByteBufs.create();
        buf.writeByte(count);
        ServerPlayNetworking.send(player, CLUE, buf);
        target.setAttached(LAST_CLUE, count);
    }

    public static void syncPin(ServerPlayer player) {
        var data=(AttachmentTarget)player;
        int i=data.getAttachedOrCreate(PINNED);
        int status=i<0 || i>=3 ? -1 : state(player,i);
        int value=status<0 ? -1 : i*64+status;
        if (Integer.valueOf(value).equals(data.getAttached(LAST))) return;
        data.setAttached(LAST,value);
        var buf=PacketByteBufs.create();
        buf.writeInt(value);
        ServerPlayNetworking.send(player,PIN,buf);
    }

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(OPEN,(server,player,handler,buf,sender)-> {
            int entity=buf.readVarInt(), i=buf.readByte();
            boolean accept=buf.readBoolean();
            server.execute(()-> {
                if (i<0 || i>=3 || !player.isAlive() || player.isSpectator()
                        || !(player.level().getEntity(entity) instanceof OrderNpcEntity npc)
                        || npc.kind()!=OrderNpcKind.VERISSIMO || !npc.isAlive() || player.distanceToSqr(npc)>64
                        || !NpcDialogueManager.introduced(player,npc.kind()) || NpcDialogueManager.isTalking(player)) return;
                if (accept) {
                    if (IDS.get(i).equals(MissionProgress.availableVerissimoMission(player)) && !NexSystem.canTrain(player))
                        MissionProgress.onVerissimoMissionSelected(player,npc);
                } else if ((state(player,i)&3)>0) {
                    var data=(AttachmentTarget)player;
                    data.setAttached(PINNED,data.getAttachedOrCreate(PINNED)==i ? -1 : i);
                    syncPin(player);
                }
            });
        });
    }
}
