package dev.espiral.arsenal.system;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.OrderNpcKind;
import dev.espiral.arsenal.entity.ElementalCreature;
import dev.espiral.arsenal.registry.ModItems;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Four per-player challenges rotate every three real-world hours. */
public final class DailyQuests {
    private static final long WINDOW_MS = 3L * 60L * 60L * 1000L;
    private record Quest(String key, String title, int target) {}
    public record QuestView(String title, int progress, int target) {}
    public static List<QuestView> views(ServerPlayer player) {
        List<String> stored = state(player);
        return selected(player).stream().map(q -> new QuestView(q.title, count(stored, q.key), q.target)).toList();
    }
    private static final List<Quest> ALL = List.of(
            new Quest("carnificina", "Carnificina: elimine 5 criaturas de Sangue", 5),
            new Quest("balburdia", "Balbúrdia: elimine 5 criaturas de Energia", 5),
            new Quest("putrefacao", "Putrefação: elimine 5 criaturas de Morte", 5),
            new Quest("arrogancia", "Arrogância: elimine 5 criaturas de Conhecimento", 5),
            new Quest("tigrinho", "Tigrinho: abra 10 baús elementais", 10),
            new Quest("faca_luz", "Que se faça a luz: acenda 10 lampiões", 10),
            new Quest("oprima_opressores", "Oprima os Opressores: 2 abates com elemento opressor", 2),
            new Quest("loot_sangue", "Looteador Sanguinário: abra 3 baús de Sangue", 3),
            new Quest("loot_morte", "Looteador Atemporal: abra 3 baús de Morte", 3),
            new Quest("loot_conhecimento", "Looteador Sábio: abra 3 baús de Conhecimento", 3),
            new Quest("loot_energia", "Looteador Caótico: abra 3 baús de Energia", 3),
            new Quest("loot_noite", "Looteador Noturno: abra 4 baús à noite", 4),
            new Quest("resenha_noite", "Resenhador Noturno: converse com todos os NPCs da Ordem à noite", 5)
    );
    private DailyQuests() {}
    public record DiscountState(long rotation, int completed, int total) {
        public boolean allCompleted() { return completed == total; }
    }
    public static DiscountState discountState(ServerPlayer player) {
        List<String> progress = state(player);
        List<Quest> quests = selected(player);
        int completed = (int) quests.stream().filter(q -> count(progress, q.key) >= q.target).count();
        return new DiscountState(window(), completed, quests.size());
    }
    public static long millisUntilNextCycle() {
        return millisUntilNextCycle(System.currentTimeMillis());
    }
    public static long millisUntilNextCycle(long now) {
        return WINDOW_MS - Math.floorMod(now, WINDOW_MS);
    }
    private static long window() { return System.currentTimeMillis() / WINDOW_MS; }
    private static List<Quest> selected(ServerPlayer player) {
        List<Quest> pool = new ArrayList<>(ALL);
        Collections.shuffle(pool, new Random(player.getUUID().getMostSignificantBits()
                ^ player.getUUID().getLeastSignificantBits() ^ window()));
        return pool.subList(0, 4);
    }
    private static List<String> state(ServerPlayer player) {
        AttachmentTarget data = (AttachmentTarget) player;
        List<String> stored = data.getAttachedOrCreate(ModAttachments.DAILY_QUEST_PROGRESS);
        String prefix = window() + "|";
        if (stored.stream().allMatch(s -> s.startsWith(prefix))) return stored;
        data.setAttached(ModAttachments.DAILY_QUEST_PROGRESS, List.of());
        return List.of();
    }
    public static void show(ServerPlayer player) {
        player.sendSystemMessage(Component.literal("§6Missões diárias §7(renovam em até 3 horas):"));
        List<String> stored = state(player);
        for (Quest quest : selected(player)) {
            int count = count(stored, quest.key);
            player.sendSystemMessage(Component.literal("§e" + quest.title + " §f(" + count + "/" + quest.target + ")"));
        }
        player.sendSystemMessage(Component.literal("§7Cada missão concluída concede 3 níveis de XP e 6 créditos."));
    }
    private static int count(List<String> stored, String key) {
        String prefix = window() + "|" + key + "|";
        for (String row : stored) if (row.startsWith(prefix)) {
            try { return Integer.parseInt(row.substring(prefix.length())); }
            catch (NumberFormatException ignored) { return 0; }
        }
        return 0;
    }
    public static void progress(ServerPlayer player, String key) {
        progressLocal(player, key);
        ClanData.forNearbyMembers(player, other -> progressLocal(other, key));
    }

    private static void progressLocal(ServerPlayer player, String key) {
        Quest quest = selected(player).stream().filter(q -> q.key.equals(key)).findFirst().orElse(null);
        if (quest == null) return;
        List<String> stored = state(player);
        int before = count(stored, key);
        if (before >= quest.target) return;
        List<String> updated = new ArrayList<>(stored);
        updated.removeIf(row -> row.startsWith(window() + "|" + key + "|"));
        updated.add(window() + "|" + key + "|" + (before + 1));
        ((AttachmentTarget) player).setAttached(ModAttachments.DAILY_QUEST_PROGRESS, List.copyOf(updated));
        if (before + 1 == quest.target) {
            QuestAdvancements.award(player, "daily/" + key);
            player.giveExperienceLevels(3);
            ItemStack credits = new ItemStack(ModItems.CREDITOS, 6);
            if (!player.addItem(credits)) player.drop(credits, false);
            player.sendSystemMessage(Component.literal("§aMissão diária concluída: " + quest.title + " (+3 níveis, +6 créditos)"));
        }
    }
    public static void kill(ServerPlayer player, LivingEntity victim, net.minecraft.world.damagesource.DamageSource source) {
        if (victim instanceof ElementalCreature creature) {
            switch (creature.element()) {
                case BLOOD -> progress(player, "carnificina");
                case ENERGY -> progress(player, "balburdia");
                case DEATH -> progress(player, "putrefacao");
                case KNOWLEDGE -> progress(player, "arrogancia");
                default -> { }
            }
            ElementType attack = DamageSystem.currentAttackElement(player, source);
            if ((creature.element() == ElementType.BLOOD && attack == ElementType.DEATH)
                    || (creature.element() == ElementType.KNOWLEDGE && attack == ElementType.BLOOD)
                    || (creature.element() == ElementType.ENERGY && attack == ElementType.KNOWLEDGE)
                    || (creature.element() == ElementType.DEATH && attack == ElementType.ENERGY))
                progress(player, "oprima_opressores");
        }
    }
    private static boolean night(ServerPlayer player) {
        long time = player.level().getDayTime() % 24000L;
        return time >= 13000L && time < 23000L;
    }
    public static void chest(ServerPlayer player, ElementType element) {
        progress(player, "tigrinho");
        if (element != null) progress(player, "loot_" + element.id());
        if (night(player)) progress(player, "loot_noite");
    }
    public static void lantern(ServerPlayer player) { progress(player, "faca_luz"); }
    public static void npc(ServerPlayer player, OrderNpcKind kind) {
        if (!night(player) || kind == OrderNpcKind.IVETE_BARISTA) return;
        recordNpcLocal(player, kind);
        ClanData.forNearbyMembers(player, other -> recordNpcLocal(other, kind));
    }

    private static void recordNpcLocal(ServerPlayer player, OrderNpcKind kind) {
        AttachmentTarget data = (AttachmentTarget) player;
        String key = window() + "|npc|" + kind.id();
        List<String> stored = state(player);
        if (stored.contains(key)) return;
        List<String> updated = new ArrayList<>(stored);
        updated.add(key);
        data.setAttached(ModAttachments.DAILY_QUEST_PROGRESS, List.copyOf(updated));
        progressLocal(player, "resenha_noite");
    }
}
