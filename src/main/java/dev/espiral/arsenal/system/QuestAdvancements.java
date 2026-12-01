package dev.espiral.arsenal.system;

import dev.espiral.arsenal.EspiralArsenal;
import net.minecraft.advancements.Advancement;
import net.minecraft.server.level.ServerPlayer;

/** Mirrors mod quest completion in the vanilla advancements screen. */
public final class QuestAdvancements {
    private QuestAdvancements() {}

    public static void unlockRoot(ServerPlayer player) {
        Advancement root = player.server.getAdvancements().getAdvancement(EspiralArsenal.id("quests/root"));
        if (root != null && !player.getAdvancements().getOrStartProgress(root).isDone())
            player.getAdvancements().award(root, "started");
    }

    public static void award(ServerPlayer player, String path) {
        Advancement quest = player.server.getAdvancements().getAdvancement(EspiralArsenal.id("quests/" + path));
        if (quest == null) return;
        unlockRoot(player);
        if (!player.getAdvancements().getOrStartProgress(quest).isDone())
            player.getAdvancements().award(quest, "completed");
    }

    public static void revoke(ServerPlayer player, String path) {
        Advancement quest = player.server.getAdvancements().getAdvancement(EspiralArsenal.id("quests/" + path));
        if (quest != null && player.getAdvancements().getOrStartProgress(quest).hasProgress())
            player.getAdvancements().revoke(quest, "completed");
    }
}
