package dev.espiral.arsenal.system;

/*
 * Coordena as interações e ações dos menus de NPCs no servidor.
 * As falas ficam em NpcDialogueData e as ofertas em NpcTrades.
 */

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.OrderNpcEntity;
import dev.espiral.arsenal.entity.OrderNpcKind;
import dev.espiral.arsenal.registry.ModItems;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public final class NpcDialogueManager {
    private static final Map<UUID, Conversation> CONVERSATIONS = new HashMap<>();

    private NpcDialogueManager() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(NpcDialogueManager::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> CONVERSATIONS.remove(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> CONVERSATIONS.clear());
    }

    public static boolean introduced(ServerPlayer player, OrderNpcKind kind) {
        if (kind == OrderNpcKind.IVETE_BARISTA) return true;
        return ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.COMPLETED_NPC_INTRODUCTIONS).contains(kind.id());
    }

    public static boolean isTalking(ServerPlayer player) {
        return CONVERSATIONS.containsKey(player.getUUID());
    }

    public static void talk(ServerPlayer player, OrderNpcEntity npc) {
        if (isTalking(player)) return;
        if (introduced(player, npc.kind())) {
            player.sendSystemMessage(styledLine(npc.kind(), smallTalk(player, npc)));
            return;
        }
        Conversation conversation = new Conversation(npc, player.server.getTickCount());
        CONVERSATIONS.put(player.getUUID(), conversation);
        sendNext(player, conversation, player.server.getTickCount());
    }

    /** Plays a mission script without treating it as an NPC introduction. */
    public static void speak(ServerPlayer player, OrderNpcEntity npc, List<String> lines) {
        speak(player, npc, lines, ignored -> {});
    }

    public static void speak(ServerPlayer player, OrderNpcEntity npc, List<String> lines,
                             Consumer<ServerPlayer> onFinish) {
        if (isTalking(player) || lines.isEmpty()) return;
        Conversation conversation = new Conversation(npc, lines, player.server.getTickCount(), false, onFinish);
        CONVERSATIONS.put(player.getUUID(), conversation);
        sendNext(player, conversation, player.server.getTickCount());
    }

    private static String smallTalk(ServerPlayer player, OrderNpcEntity npc) {
        if (npc.kind() == OrderNpcKind.AGATHA
                && (player.getShoulderEntityLeft().getString("id").equals("minecraft:parrot")
                || player.getShoulderEntityRight().getString("id").equals("minecraft:parrot"))) {
            return "<Agatha> EU POSSO MATAR ESSE PÁSSARO?";
        }
        if (npc.kind() == OrderNpcKind.VERISSIMO && player.hasEffect(MobEffects.BLINDNESS)) {
            return "<Sr.Verissimo> Olha pra trás Dante";
        }
        List<String> lines = NpcDialogueData.smallTalk(npc.kind());
        return lines.get(npc.getRandom().nextInt(lines.size()));
    }

    private static void tick(MinecraftServer server) {
        var iterator = CONVERSATIONS.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            Conversation conversation = entry.getValue();
            if (player == null || !player.isAlive() || !conversation.npc.isAlive()
                    || player.level() != conversation.npc.level() || player.distanceToSqr(conversation.npc) > 144.0D) {
                iterator.remove();
                continue;
            }
            if (server.getTickCount() < conversation.nextTick) continue;
            if (conversation.line < conversation.lines.size()) {
                sendNext(player, conversation, server.getTickCount());
            } else {
                if (conversation.introduction) finishIntroduction(player, conversation.npc.kind());
                else conversation.onFinish.accept(player);
                iterator.remove();
            }
        }
    }

    private static void sendNext(ServerPlayer player, Conversation conversation, int tick) {
        if (conversation.line < conversation.lines.size()) {
            String line = conversation.lines.get(conversation.line++).replace("<[Player]>", "<" + player.getGameProfile().getName() + ">");
            player.sendSystemMessage(styledLine(conversation.npc.kind(), line));
            conversation.nextTick = tick + lineDelayTicks(line);
        }
    }

    private static Component styledLine(OrderNpcKind kind, String line) {
        int end = line.indexOf('>');
        if (!line.startsWith("<") || end < 0)
            return Component.literal(ChatFormatting.stripFormatting(line)).withStyle(ChatFormatting.WHITE);
        ChatFormatting color = switch (kind) {
            case AGATHA -> ChatFormatting.DARK_RED;
            case IVETE, IVETE_BARISTA -> ChatFormatting.AQUA;
            case MARCELA -> ChatFormatting.YELLOW;
            case SAMUEL -> ChatFormatting.GREEN;
            case VERISSIMO -> ChatFormatting.GRAY;
            case AARON -> line.startsWith("<Aaron>") ? ChatFormatting.RED : ChatFormatting.WHITE;
        };
        String rest = line.substring(end + 1).replaceFirst("^:?\\s*", "");
        return Component.empty()
                .append(Component.literal(line.substring(0, end + 1)).withStyle(color))
                .append(Component.literal(" " + ChatFormatting.stripFormatting(rest))
                        .withStyle(ChatFormatting.WHITE));
    }

    private static int lineDelayTicks(String line) {
        String spokenWords = line.replaceFirst("^<[^>]+>:?\\s*", "").trim();
        if (spokenWords.isEmpty()) return 30;
        int wordCount = spokenWords.split("\\s+").length;
        return wordCount <= 5 ? 30 : wordCount <= 9 ? 50 : 70;
    }

    private static void finishIntroduction(ServerPlayer player, OrderNpcKind kind) {
        if (introduced(player, kind)) return;
        AttachmentTarget data = (AttachmentTarget) player;
        List<String> completed = new ArrayList<>(data.getAttachedOrCreate(ModAttachments.COMPLETED_NPC_INTRODUCTIONS));
        completed.add(kind.id());
        data.setAttached(ModAttachments.COMPLETED_NPC_INTRODUCTIONS, List.copyOf(completed));
        switch (kind) {
            case AGATHA -> {
                for (ElementType element : NpcTrades.ELEMENTS) {
                    ItemStack bag = new ItemStack(ModItems.RITUAL_COMPONENT_BAGS.get(element));
                    bag.setDamageValue(bag.getMaxDamage() - 1);
                    dropGift(player, bag);
                    dropGift(player, new ItemStack(NpcTrades.component(element)));
                }
                dropGift(player, new ItemStack(Items.REDSTONE, 8));
            }
            case IVETE -> dropGift(player, new ItemStack(ModItems.CREDITOS, 5));
            case IVETE_BARISTA -> { }
            case VERISSIMO -> {
                dropGift(player, new ItemStack(ModItems.CREDITOS, 4));
                dropGift(player, new ItemStack(ModItems.skillPaper(SkillDefinition.ORDER_MEMBER)));
            }
            case MARCELA -> { }
            case SAMUEL, AARON -> { }
        }
        player.sendSystemMessage(Component.translatable("message.espiral_arsenal.npc_introduction_complete", kind.displayName()));
    }

    private static void dropGift(ServerPlayer player, ItemStack gift) {
        ItemEntity entity = new ItemEntity(player.level(), player.getX(), player.getY() + 0.5D, player.getZ(), gift);
        entity.setTarget(player.getUUID());
        entity.setPickUpDelay(10);
        player.serverLevel().addFreshEntity(entity);
    }

    private static final class Conversation {
        private final OrderNpcEntity npc;
        private final List<String> lines;
        private final boolean introduction;
        private final Consumer<ServerPlayer> onFinish;
        private int line;
        private int nextTick;

        private Conversation(OrderNpcEntity npc, int tick) {
            this(npc, NpcDialogueData.introduction(npc.kind()), tick, true, ignored -> {});
        }

        private Conversation(OrderNpcEntity npc, List<String> lines, int tick, boolean introduction,
                             Consumer<ServerPlayer> onFinish) {
            this.npc = npc;
            this.lines = lines;
            this.introduction = introduction;
            this.onFinish = onFinish;
            this.nextTick = tick;
        }
    }
}
