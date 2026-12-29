package dev.espiral.arsenal.system;

/*
 * Progressão das missões de estruturas e das conversas do Veríssimo.
 * Confira este sistema ao mudar condições de documentos, chefes ou entrega de missões.
 */

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.OrderNpcEntity;
import dev.espiral.arsenal.block.MissionDocumentBlock;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.registry.ModItems;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

/** Tracks numbered mission documents and the Carniçal mission's completion conditions. */
public final class MissionProgress {
    private MissionProgress() {}

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> {
            if (state.getBlock() instanceof MissionDocumentBlock && player instanceof ServerPlayer collector)
                recordDocumentFromWorld(collector, pos, state);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 5 != 0) return;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                syncDocumentHud(player);
                if (server.getTickCount() % 20 == 0) syncMissionProgress(player);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
            if (victim.getType() == ModEntities.CARNICAL
                    && source.getEntity() instanceof ServerPlayer player) {
                recordCarnicalKill(player);
                ClanData.forNearbyMembers(player, MissionProgress::recordCarnicalKill);
            }
        });
    }

    private static void syncMissionProgress(ServerPlayer player) {
        Campaign.syncPin(player);
        SamuelQuests.syncSanatoriumDocuments(player, countDocuments(player, "sanatorio"));
        if (SamuelQuests.isQuestCompleted(player, "sanatorio")
                && SamuelQuests.isQuestCompleted(player, "amalgama_lodo"))
            QuestAdvancements.award(player, "verissimo/sanatorio");
        if (hasFlag(player, "aracnasita_key_issued")
                && SamuelQuests.isQuestCompleted(player, "aracnasita")) {
            addFlag(player, "aracnasita_completed");
            QuestAdvancements.award(player, "verissimo/aracnasita");
        }
        if (hasFlag(player, "carnical_completed"))
            QuestAdvancements.award(player, "verissimo/carnical");
    }

    static String documentSite(ServerLevel level, String mission, BoundingBox bounds) {
        long anchor = BlockPos.asLong(bounds.minX(), bounds.minY(), bounds.minZ());
        return mission + ":" + level.dimension().location() + "/" + anchor + ":";
    }

    private static void syncDocumentHud(ServerPlayer player) {
        String site = StructureMobEntries.documentSiteAt(player.serverLevel(), player.blockPosition());
        int count = -1;
        if (site != null) {
            count = 0;
            for (String page : ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.MISSION_DOCUMENTS)) {
                if (page.startsWith(site) && ++count == 4) break;
            }
        }
        Campaign.syncClues(player, count);
    }

    public static void recordDocumentFromWorld(ServerPlayer player, BlockPos pos, BlockState state) {
        if (state.getValue(MissionDocumentBlock.PLAYER_PLACED)) return;
        String mission = state.is(ModBlocks.DOCUMENTO_SANATORIO) ? "sanatorio" : "carnical";
        var level = player.serverLevel();
        var piece = MissionStructureRestoration.findMissionPiece(level, pos, mission);
        if (piece == null) return;
        String site = documentSite(level, mission, piece.getBoundingBox());
        int index = state.getValue(MissionDocumentBlock.INDEX);
        recordDocument(player, mission, site, index);
        ClanData.forNearbyMembers(player, other -> recordDocument(other, mission, site, index));
    }

    private static void recordDocument(ServerPlayer player, String mission, String site, int index) {
        AttachmentTarget target = (AttachmentTarget) player;
        List<String> seen = target.getAttachedOrCreate(ModAttachments.MISSION_DOCUMENTS);
        String document = site + index;
        if (seen.contains(document)) return;
        List<String> updated = new ArrayList<>(seen);
        // Old saves only stored mission:index. Bind those pages to the first site visited after updating.
        for (int page = 0; page <= 4; page++) {
            if (updated.remove(mission + ":" + page) && !updated.contains(site + page))
                updated.add(site + page);
        }
        boolean discovered = !updated.contains(document);
        if (discovered) updated.add(document);
        target.setAttached(ModAttachments.MISSION_DOCUMENTS, List.copyOf(updated));
        if (discovered) {
            syncDocumentHud(player);
            Campaign.syncPin(player);
        }
        if (mission.equals("sanatorio"))
            SamuelQuests.syncSanatoriumDocuments(player, countDocuments(player, "sanatorio"));
        else {
            SamuelQuests.syncCarnicalDocuments(player);
            tryCompleteCarnical(player);
        }
    }

    private static void recordCarnicalKill(ServerPlayer player) {
        if (!hasFlag(player, "carnical_activated")) return;
        addFlag(player, "carnical_boss_killed");
        tryCompleteCarnical(player);
    }

    public static int countDocuments(ServerPlayer player, String mission) {
        List<String> documents = ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.MISSION_DOCUMENTS);
        if (documents.isEmpty()) return 0;
        Map<String, Integer> counts = new HashMap<>();
        int best = 0;
        String prefix = mission + ":";
        for (String document : documents) {
            if (document.startsWith(prefix)) {
                String site = document.substring(0, document.lastIndexOf(':'));
                best = Math.max(best, counts.merge(site, 1, Integer::sum));
            }
        }
        return best;
    }

    /** The first mission requires four completed Samuel quests. Later missions use their own progress. */
    public static String availableVerissimoMission(ServerPlayer player) {
        AttachmentTarget target = (AttachmentTarget) player;
        List<String> flags = target.getAttachedOrCreate(ModAttachments.MISSION_FLAGS);
        return VerissimoMissionGate.available(SamuelQuests.completedQuestCount(player),
                SamuelQuests.isQuestCompleted(player, "sanatorio"),
                SamuelQuests.isQuestCompleted(player, "amalgama_lodo"),
                SamuelQuests.isQuestCompleted(player, "aracnasita"),
                flags.contains("sanatorio_key_issued"), flags.contains("aracnasita_key_issued"),
                flags.contains("carnical_key_issued"));
    }

    public static void onVerissimoMissionSelected(ServerPlayer player, OrderNpcEntity npc) {
        String mission = availableVerissimoMission(player);
        if (mission == null) {
            player.sendSystemMessage(Component.literal("<Sr.Veríssimo>: Você ainda não tem nenhuma missão"));
        } else if (mission.equals("sanatorio")) {
            NpcDialogueManager.speak(player, npc, NpcDialogueData.sanatorioMission(),
                    recipient -> grant(recipient, "sanatorio_key_issued", mission,
                            ModItems.MAPA_MISSAO_SANATORIO));
        } else if (mission.equals("aracnasita")) {
            NpcDialogueManager.speak(player, npc, NpcDialogueData.aracnasitaMission(),
                    recipient -> grant(recipient, "aracnasita_key_issued", mission,
                            ModItems.MAPA_MISSAO_ARACNASITA));
        } else {
            NpcDialogueManager.speak(player, npc, NpcDialogueData.carnicalMission(),
                    recipient -> grant(recipient, "carnical_key_issued", mission,
                            ModItems.MAPA_MISSAO_CARNICAL));
        }
    }

    public static Item keyFor(String mission) {
        return switch (mission) {
            case "sanatorio" -> ModItems.CHAVE_SANATORIO;
            case "carnical" -> ModItems.CHAVE_CARNICAL;
            case "aracnasita" -> ModItems.CHAVE_ARACNASITA;
            default -> throw new IllegalArgumentException("Unknown mission: " + mission);
        };
    }

    public static void markActivated(ServerPlayer player, String mission) {
        addFlag(player, mission + "_activated");
        if (mission.equals("carnical")) tryCompleteCarnical(player);
    }

    static boolean hasFlag(ServerPlayer player, String flag) {
        return ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.MISSION_FLAGS).contains(flag);
    }

    private static void addFlag(ServerPlayer player, String flag) {
        AttachmentTarget target = (AttachmentTarget) player;
        List<String> flags = target.getAttachedOrCreate(ModAttachments.MISSION_FLAGS);
        if (flags.contains(flag)) return;
        List<String> updated = new ArrayList<>(flags);
        updated.add(flag);
        target.setAttached(ModAttachments.MISSION_FLAGS, List.copyOf(updated));
    }

    /** Administrative reset: mission state and collected documents are both player-local. */
    public static void reset(ServerPlayer player) {
        Campaign.reset(player);
        AttachmentTarget target = (AttachmentTarget) player;
        target.setAttached(ModAttachments.MISSION_FLAGS, List.of());
        target.setAttached(ModAttachments.MISSION_DOCUMENTS, List.of());
        QuestAdvancements.revoke(player, "verissimo/sanatorio");
        QuestAdvancements.revoke(player, "verissimo/aracnasita");
        QuestAdvancements.revoke(player, "verissimo/carnical");
    }

    /** Administrative completion for testing the next mission gate. */
    public static void completeAll(ServerPlayer player) {
        for (String flag : List.of("sanatorio_key_issued", "aracnasita_key_issued",
                "carnical_key_issued", "sanatorio_completed", "aracnasita_completed",
                "carnical_completed")) addFlag(player, flag);
    }

    private static void tryCompleteCarnical(ServerPlayer player) {
        if (!hasFlag(player, "carnical_activated") || !hasFlag(player, "carnical_boss_killed")
                || hasFlag(player, "carnical_completed") || countDocuments(player, "carnical") < 4) return;
        addFlag(player, "carnical_completed");
        QuestAdvancements.award(player, "verissimo/carnical");
        player.sendSystemMessage(Component.translatable("message.espiral_arsenal.carnical_mission_completed"));
    }

    private static void grant(ServerPlayer player, String flag, String mission, Item map) {
        if (hasFlag(player, flag)) return;
        addFlag(player, flag);
        give(player, new ItemStack(keyFor(mission)));
        give(player, new ItemStack(map));
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }
}
