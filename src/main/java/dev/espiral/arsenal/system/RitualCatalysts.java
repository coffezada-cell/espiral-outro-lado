package dev.espiral.arsenal.system;

import dev.espiral.arsenal.block.RitualCatalystBlock;
import dev.espiral.arsenal.block.RitualCatalystBlockEntity;
import dev.espiral.arsenal.data.ModAttachments;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Captures proximity at cast time so delayed ritual effects retain the same enhancement. */
public final class RitualCatalysts {
    private static final ThreadLocal<Boolean> ENHANCED = new ThreadLocal<>();

    private RitualCatalysts() {}

    public static Scope capture(ServerPlayer player, ElementType element) {
        return new Scope(isNearby(player, element));
    }

    public static Scope use(boolean enhanced) { return new Scope(enhanced); }

    public static boolean enhanced() { return Boolean.TRUE.equals(ENHANCED.get()); }

    public static boolean isNearby(ServerPlayer player, ElementType element) {
        if (element == ElementType.FEAR) return false;
        var level = player.serverLevel();
        var center = player.position();
        BlockPos lower = BlockPos.containing(center.add(-2, -2, -2));
        BlockPos upper = BlockPos.containing(center.add(2, 2, 2));
        for (BlockPos pos : BlockPos.betweenClosed(lower, upper)) {
            if (Vec3.atCenterOf(pos).distanceToSqr(center) > 4
                    || level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) continue;
            if (level.getBlockState(pos).getBlock() instanceof RitualCatalystBlock symbol
                    && symbol.element() == element
                    && level.getBlockEntity(pos) instanceof RitualCatalystBlockEntity data
                    && data.isActive(level.getGameTime())) return true;
        }
        return false;
    }

    public static int duration(int ticks) {
        return duration(ticks, enhanced());
    }

    public static int duration(int ticks, boolean enhanced) {
        return enhanced && ticks > 0 ? (int) Math.min(Integer.MAX_VALUE, (ticks * 5L + 3L) / 4L) : ticks;
    }

    public static float damageBonus() { return enhanced() ? 5.0F : 0.0F; }
    public static float weaponBonus() { return enhanced() ? 2.0F : 0.0F; }

    public static void recordBuff(ServerPlayer player, RitualDefinition ritual) {
        var data = (AttachmentTarget) player;
        var updated = new ArrayList<>(data.getAttachedOrCreate(ModAttachments.CATALYZED_RITUAL_BUFFS));
        updated.remove(ritual.id());
        if (enhanced()) updated.add(ritual.id());
        data.setAttached(ModAttachments.CATALYZED_RITUAL_BUFFS, List.copyOf(updated));
    }

    public static boolean buffEnhanced(ServerPlayer player, RitualDefinition ritual) {
        var data = (AttachmentTarget) player;
        long until = switch (ritual) {
            case UNCONTROLLABLE_HATE -> data.getAttachedOrCreate(ModAttachments.HATE_UNTIL_TICK);
            case CHAOS_BREATHS -> data.getAttachedOrCreate(ModAttachments.CHAOS_BREATHS_UNTIL);
            default -> -1L;
        };
        return player.level().getGameTime() < until
                && data.getAttachedOrCreate(ModAttachments.CATALYZED_RITUAL_BUFFS).contains(ritual.id());
    }

    public static final class Scope implements AutoCloseable {
        private final Boolean previous;

        private Scope(boolean enhanced) {
            previous = ENHANCED.get();
            ENHANCED.set(enhanced);
        }

        @Override public void close() {
            if (previous == null) ENHANCED.remove(); else ENHANCED.set(previous);
        }
    }
}
