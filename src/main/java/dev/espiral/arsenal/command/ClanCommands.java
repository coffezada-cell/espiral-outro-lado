package dev.espiral.arsenal.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.espiral.arsenal.system.ClanData;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;

/** Player commands deliberately have no OP/creative requirement. */
public final class ClanCommands {
    private ClanCommands() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                Commands.literal("clan")
                        .requires(source -> source.getEntity() instanceof ServerPlayer)
                        .executes(ctx -> info(ctx.getSource().getPlayerOrException()))
                        .then(Commands.literal("create")
                                .then(Commands.argument("nome", StringArgumentType.word())
                                        .then(Commands.argument("tag", StringArgumentType.greedyString())
                                                .executes(ctx -> create(ctx.getSource().getPlayerOrException(),
                                                        StringArgumentType.getString(ctx, "nome"),
                                                        StringArgumentType.getString(ctx, "tag"))))))
                        .then(Commands.literal("invite")
                                .then(Commands.argument("jogador", EntityArgument.player())
                                        .executes(ctx -> invite(ctx.getSource().getPlayerOrException(),
                                                EntityArgument.getPlayer(ctx, "jogador")))))
                        .then(Commands.literal("accept").executes(ctx -> accept(ctx.getSource().getPlayerOrException())))
                        .then(Commands.literal("decline").executes(ctx -> decline(ctx.getSource().getPlayerOrException())))
                        .then(Commands.literal("kick")
                                .then(Commands.argument("jogador", StringArgumentType.word())
                                        .executes(ctx -> kick(ctx.getSource().getPlayerOrException(),
                                                StringArgumentType.getString(ctx, "jogador")))))
                        .then(Commands.literal("members").executes(ctx -> members(ctx.getSource().getPlayerOrException())))
                        .then(Commands.literal("pvp")
                                .then(Commands.literal("on").executes(ctx -> pvp(ctx.getSource().getPlayerOrException(), true)))
                                .then(Commands.literal("off").executes(ctx -> pvp(ctx.getSource().getPlayerOrException(), false))))
                        .then(Commands.literal("leave").executes(ctx -> leave(ctx.getSource().getPlayerOrException())))
                        .then(Commands.literal("disband").executes(ctx -> disband(ctx.getSource().getPlayerOrException())))
        ));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((target, source, amount) ->
                !(target instanceof ServerPlayer player) || !ClanData.blocksFriendlyDamage(player, source));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                ClanData.get(server).refreshName(handler.player));
    }

    private static ClanData data(ServerPlayer player) { return ClanData.get(player.server); }
    private static int fail(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal("§c" + message));
        return 0;
    }
    private static void tell(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal(message));
    }
    private static void announce(ServerPlayer actor, ClanData.Clan clan, String message) {
        for (UUID id : clan.members.keySet()) {
            ServerPlayer member = actor.server.getPlayerList().getPlayer(id);
            if (member != null) tell(member, "§6[Clã] §f" + message);
        }
    }
    private static ClanData.Clan owned(ServerPlayer player) {
        ClanData.Clan clan = data(player).clanOf(player.getUUID());
        return clan != null && clan.owner.equals(player.getUUID()) ? clan : null;
    }

    private static int create(ServerPlayer player, String name, String rawTag) {
        ClanData data = data(player);
        if (data.clanOf(player.getUUID()) != null) return fail(player, "Saia do clã atual antes de criar outro.");
        if (name.length() < 2 || name.length() > 24) return fail(player, "O nome deve ter de 2 a 24 caracteres.");
        String tag;
        try { tag = ClanData.normalizeTag(rawTag); }
        catch (IllegalArgumentException e) { return fail(player, e.getMessage()); }
        if (data.taken(name, tag)) return fail(player, "Já existe um clã com esse nome ou essa tag.");
        ClanData.Clan clan = data.create(player, name, tag);
        tell(player, "§aClã " + clan.name + " [" + clan.tag + "§r§a] criado. PvP entre membros: desligado.");
        return 1;
    }

    private static int invite(ServerPlayer player, ServerPlayer target) {
        ClanData.Clan clan = owned(player);
        if (clan == null) return fail(player, "Somente o líder do clã pode convidar jogadores.");
        if (data(player).clanOf(target.getUUID()) != null) return fail(player, "Esse jogador já pertence a um clã.");
        if (target == player) return fail(player, "Você já está no seu clã.");
        data(player).invite(target.getUUID(), clan);
        tell(player, "§aConvite enviado a " + target.getGameProfile().getName() + ".");
        tell(target, "§e" + player.getGameProfile().getName() + " convidou você para " + clan.name
                + " [" + clan.tag + "§r§e]. Use /clan accept ou /clan decline.");
        return 1;
    }

    private static int accept(ServerPlayer player) {
        ClanData data = data(player);
        if (data.clanOf(player.getUUID()) != null) return fail(player, "Você já pertence a um clã.");
        ClanData.Clan clan = data.invitationFor(player.getUUID());
        if (clan == null) return fail(player, "Você não tem convite pendente.");
        data.join(player, clan);
        announce(player, clan, player.getGameProfile().getName() + " entrou no clã.");
        tell(player, "§7Seu progresso anterior de missões continua individual. Novos avanços são compartilhados com membros online a até 100 blocos.");
        return 1;
    }

    private static int decline(ServerPlayer player) {
        if (data(player).invitationFor(player.getUUID()) == null) return fail(player, "Você não tem convite pendente.");
        data(player).decline(player.getUUID());
        tell(player, "§7Convite recusado.");
        return 1;
    }

    private static int kick(ServerPlayer player, String name) {
        ClanData.Clan clan = owned(player);
        if (clan == null) return fail(player, "Somente o líder pode expulsar membros.");
        UUID id = null;
        for (Map.Entry<UUID, String> member : clan.members.entrySet())
            if (member.getValue().equalsIgnoreCase(name)) { id = member.getKey(); break; }
        if (id == null) return fail(player, "Jogador não encontrado no seu clã.");
        if (id.equals(clan.owner)) return fail(player, "O líder deve usar /clan disband.");
        data(player).remove(id);
        announce(player, clan, name + " foi expulso do clã.");
        ServerPlayer kicked = player.server.getPlayerList().getPlayer(id);
        if (kicked != null) tell(kicked, "§cVocê foi expulso do clã " + clan.name + ".");
        return 1;
    }

    private static int members(ServerPlayer player) {
        ClanData.Clan clan = data(player).clanOf(player.getUUID());
        if (clan == null) return fail(player, "Você não pertence a um clã.");
        tell(player, "§6" + clan.name + " [" + clan.tag + "§r§6] §7— " + clan.members.size() + " membro(s)");
        for (Map.Entry<UUID, String> entry : clan.members.entrySet()) {
            boolean online = player.server.getPlayerList().getPlayer(entry.getKey()) != null;
            tell(player, (online ? "§a" : "§7") + entry.getValue()
                    + (entry.getKey().equals(clan.owner) ? " §e(líder)" : ""));
        }
        return clan.members.size();
    }

    private static int pvp(ServerPlayer player, boolean enabled) {
        ClanData.Clan clan = owned(player);
        if (clan == null) return fail(player, "Somente o líder pode alterar o PvP do clã.");
        data(player).setPvp(clan, enabled);
        announce(player, clan, "PvP entre membros " + (enabled ? "ativado" : "desativado") + ".");
        return 1;
    }

    private static int leave(ServerPlayer player) {
        ClanData.Clan clan = data(player).clanOf(player.getUUID());
        if (clan == null) return fail(player, "Você não pertence a um clã.");
        if (clan.owner.equals(player.getUUID())) return fail(player, "O líder deve usar /clan disband.");
        data(player).remove(player.getUUID());
        announce(player, clan, player.getGameProfile().getName() + " saiu do clã.");
        tell(player, "§7Você saiu do clã.");
        return 1;
    }

    private static int disband(ServerPlayer player) {
        ClanData.Clan clan = owned(player);
        if (clan == null) return fail(player, "Somente o líder pode desfazer o clã.");
        announce(player, clan, "O clã foi desfeito.");
        data(player).disband(clan);
        return 1;
    }

    private static int info(ServerPlayer player) {
        ClanData.Clan clan = data(player).clanOf(player.getUUID());
        if (clan == null) return fail(player, "Você não pertence a um clã. Use /clan create <nome> <tag>.");
        tell(player, "§6" + clan.name + " [" + clan.tag + "§r§6] §7| PvP: " + (clan.pvp ? "ligado" : "desligado")
                + " | " + clan.members.size() + " membro(s)");
        return 1;
    }
}
