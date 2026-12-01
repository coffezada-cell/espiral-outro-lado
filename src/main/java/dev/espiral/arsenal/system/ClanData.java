package dev.espiral.arsenal.system;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Server-wide, persistent clan membership. Quest counters remain individual player data. */
public final class ClanData extends SavedData {
    private static final String SAVE_ID = "espiral_clans";
    private final Map<UUID, Clan> clans = new LinkedHashMap<>();
    private final Map<UUID, UUID> membership = new LinkedHashMap<>();
    private final Map<UUID, UUID> invitations = new LinkedHashMap<>();

    public static final class Clan {
        public final UUID id;
        public final UUID owner;
        public final String name;
        public final String tag;
        public boolean pvp;
        public final Map<UUID, String> members = new LinkedHashMap<>();

        private Clan(UUID id, UUID owner, String name, String tag) {
            this.id = id;
            this.owner = owner;
            this.name = name;
            this.tag = tag;
        }
    }

    public static ClanData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(ClanData::load, ClanData::new, SAVE_ID);
    }

    public Clan clanOf(UUID player) {
        return clans.get(membership.get(player));
    }

    public void refreshName(ServerPlayer player) {
        Clan clan = clanOf(player.getUUID());
        if (clan == null) return;
        String current = player.getGameProfile().getName();
        if (!current.equals(clan.members.get(player.getUUID()))) {
            clan.members.put(player.getUUID(), current);
            setDirty();
        }
    }

    public boolean taken(String name, String tag) {
        String plainTag = plainTag(tag);
        for (Clan clan : clans.values()) {
            if (clan.name.equalsIgnoreCase(name) || plainTag(clan.tag).equalsIgnoreCase(plainTag)) return true;
        }
        return false;
    }

    public static String normalizeTag(String raw) {
        StringBuilder tag = new StringBuilder();
        int letters = 0;
        for (int i = 0; i < raw.length();) {
            char c = raw.charAt(i);
            if (c == '§' || c == '&') {
                if (i + 1 >= raw.length() || "0123456789abcdefABCDEF".indexOf(raw.charAt(i + 1)) < 0)
                    throw new IllegalArgumentException("Use apenas códigos de cor como §c ou &c.");
                tag.append('§').append(Character.toLowerCase(raw.charAt(i + 1)));
                i += 2;
                continue;
            }
            int codePoint = raw.codePointAt(i);
            if (!Character.isLetter(codePoint)) throw new IllegalArgumentException("A tag deve conter apenas letras e cores.");
            tag.appendCodePoint(codePoint);
            letters++;
            if (letters > 5) throw new IllegalArgumentException("A tag pode ter no máximo 5 letras.");
            i += Character.charCount(codePoint);
        }
        if (letters == 0) throw new IllegalArgumentException("A tag deve ter de 1 a 5 letras.");
        return tag.toString();
    }

    private static String plainTag(String tag) { return tag.replaceAll("§[0-9a-f]", ""); }

    public Clan create(ServerPlayer owner, String name, String tag) {
        Clan clan = new Clan(UUID.randomUUID(), owner.getUUID(), name, tag);
        clan.members.put(owner.getUUID(), owner.getGameProfile().getName());
        clans.put(clan.id, clan);
        membership.put(owner.getUUID(), clan.id);
        invitations.remove(owner.getUUID());
        setDirty();
        return clan;
    }

    public void invite(UUID player, Clan clan) {
        invitations.put(player, clan.id);
        setDirty();
    }

    public Clan invitationFor(UUID player) { return clans.get(invitations.get(player)); }

    public void decline(UUID player) { if (invitations.remove(player) != null) setDirty(); }

    public void join(ServerPlayer player, Clan clan) {
        clan.members.put(player.getUUID(), player.getGameProfile().getName());
        membership.put(player.getUUID(), clan.id);
        invitations.remove(player.getUUID());
        setDirty();
    }

    public void remove(UUID player) {
        Clan clan = clanOf(player);
        if (clan == null) return;
        clan.members.remove(player);
        membership.remove(player);
        invitations.remove(player);
        setDirty();
    }

    public void disband(Clan clan) {
        for (UUID player : clan.members.keySet()) membership.remove(player);
        invitations.values().removeIf(clan.id::equals);
        clans.remove(clan.id);
        setDirty();
    }

    public void setPvp(Clan clan, boolean enabled) { clan.pvp = enabled; setDirty(); }

    public static void forNearbyMembers(ServerPlayer actor, Consumer<ServerPlayer> action) {
        Clan clan = get(actor.server).clanOf(actor.getUUID());
        if (clan == null) return;
        for (ServerPlayer other : actor.server.getPlayerList().getPlayers()) {
            if (other != actor && clan.members.containsKey(other.getUUID())
                    && other.level() == actor.level() && other.distanceToSqr(actor) <= 100.0 * 100.0)
                action.accept(other);
        }
    }

    public static boolean blocksFriendlyDamage(ServerPlayer victim, DamageSource source) {
        Entity attacker = source.getEntity();
        if (!(attacker instanceof ServerPlayer) && source.getDirectEntity() instanceof Projectile projectile)
            attacker = projectile.getOwner();
        if (!(attacker instanceof ServerPlayer player) || player == victim) return false;
        ClanData data = get(victim.server);
        Clan clan = data.clanOf(victim.getUUID());
        return clan != null && !clan.pvp && clan.id.equals(data.membership.get(player.getUUID()));
    }

    private static ClanData load(CompoundTag tag) {
        ClanData data = new ClanData();
        ListTag entries = tag.getList("Clans", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompound(i);
            if (!entry.hasUUID("Id") || !entry.hasUUID("Owner")) continue;
            Clan clan = new Clan(entry.getUUID("Id"), entry.getUUID("Owner"),
                    entry.getString("Name"), entry.getString("Tag"));
            clan.pvp = entry.getBoolean("Pvp");
            ListTag members = entry.getList("Members", Tag.TAG_COMPOUND);
            for (int j = 0; j < members.size(); j++) {
                CompoundTag member = members.getCompound(j);
                if (!member.hasUUID("Id")) continue;
                UUID id = member.getUUID("Id");
                clan.members.put(id, member.getString("Name"));
                data.membership.put(id, clan.id);
            }
            if (clan.members.containsKey(clan.owner)) data.clans.put(clan.id, clan);
            else for (UUID id : clan.members.keySet()) data.membership.remove(id);
        }
        ListTag invites = tag.getList("Invites", Tag.TAG_COMPOUND);
        for (int i = 0; i < invites.size(); i++) {
            CompoundTag invite = invites.getCompound(i);
            if (invite.hasUUID("Player") && invite.hasUUID("Clan") && data.clans.containsKey(invite.getUUID("Clan")))
                data.invitations.put(invite.getUUID("Player"), invite.getUUID("Clan"));
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        ListTag entries = new ListTag();
        for (Clan clan : clans.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", clan.id);
            entry.putUUID("Owner", clan.owner);
            entry.putString("Name", clan.name);
            entry.putString("Tag", clan.tag);
            entry.putBoolean("Pvp", clan.pvp);
            ListTag members = new ListTag();
            for (Map.Entry<UUID, String> member : clan.members.entrySet()) {
                CompoundTag item = new CompoundTag();
                item.putUUID("Id", member.getKey());
                item.putString("Name", member.getValue());
                members.add(item);
            }
            entry.put("Members", members);
            entries.add(entry);
        }
        tag.put("Clans", entries);
        ListTag invites = new ListTag();
        for (Map.Entry<UUID, UUID> invitation : invitations.entrySet()) {
            CompoundTag item = new CompoundTag();
            item.putUUID("Player", invitation.getKey());
            item.putUUID("Clan", invitation.getValue());
            invites.add(item);
        }
        tag.put("Invites", invites);
        return tag;
    }
}
