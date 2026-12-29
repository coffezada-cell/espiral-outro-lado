package dev.espiral.arsenal.system;

import dev.espiral.arsenal.combat.CombatHelper;
import dev.espiral.arsenal.network.RitualAnimationEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Short, server-owned windups. Resources are validated and charged only when the effect executes. */
public final class RitualCastPreparation {
    private record Pending(int actor, ResourceKey<Level> dimension, RitualDefinition ritual,
                           RitualVersion version, UUID target, boolean self, int dueTick) {}
    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    private static final ThreadLocal<Pending> EXECUTING = new ThreadLocal<>();

    private RitualCastPreparation() {}

    public static boolean isPreparing(ServerPlayer player) { return PENDING.containsKey(player.getUUID()); }

    public static boolean prepare(ServerPlayer player, RitualDefinition ritual, RitualVersion version) {
        if (EXECUTING.get() != null || RitualAnimationEvents.delay(ritual) == 0) return false;
        boolean self = player.isShiftKeyDown();
        UUID target = null;
        if (ritual == RitualDefinition.FLAY || ritual == RitualDefinition.CICATRIZATION && !self) {
            var aimed = CombatHelper.aim(player, 12).entity();
            if (!(aimed instanceof LivingEntity living) || !living.isAlive()) return false;
            target = living.getUUID();
        }
        PENDING.put(player.getUUID(), new Pending(player.getId(), player.level().dimension(), ritual, version,
                target, self, player.server.getTickCount() + RitualAnimationEvents.delay(ritual)));
        RitualAnimationEvents.cast(player, ritual, self);
        return true;
    }

    public static boolean matches(RitualDefinition ritual, RitualVersion version) {
        Pending cast = EXECUTING.get();
        return cast == null || cast.ritual == ritual && cast.version == version;
    }

    public static boolean self(ServerPlayer player) {
        return EXECUTING.get() == null ? player.isShiftKeyDown() : EXECUTING.get().self;
    }

    public static boolean hasCapturedTarget() {
        return EXECUTING.get() != null && EXECUTING.get().target != null;
    }

    public static LivingEntity target(ServerPlayer player) {
        var entity = player.serverLevel().getEntity(EXECUTING.get().target);
        return entity instanceof LivingEntity living && living.isAlive()
                && player.distanceToSqr(living) <= 144 && player.hasLineOfSight(living) ? living : null;
    }

    public static boolean isExecuting() { return EXECUTING.get() != null; }

    public static void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, Pending>> iterator = PENDING.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            Pending cast = entry.getValue();
            if (player == null || !player.isAlive() || player.getId() != cast.actor
                    || !player.level().dimension().equals(cast.dimension)) {
                iterator.remove();
                continue;
            }
            if (server.getTickCount() < cast.dueTick) continue;
            iterator.remove();
            EXECUTING.set(cast);
            try { RitualManager.castSelected(player); }
            finally { EXECUTING.remove(); }
        }
    }

    public static void clear() { PENDING.clear(); EXECUTING.remove(); }
}
