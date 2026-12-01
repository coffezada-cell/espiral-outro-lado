package dev.espiral.arsenal.system;

import dev.espiral.arsenal.entity.PacocaVendorEntity;
import dev.espiral.arsenal.registry.ModEntities;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Occasional roaming vendor, using only chunks that players already loaded. */
public final class PacocaVendorSpawning {
    private static final long ATTEMPT_INTERVAL = 20L * 60L * 20L;
    private PacocaVendorSpawning() {}
    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % ATTEMPT_INTERVAL != 0) return;
            ServerLevel level = server.overworld();
            List<ServerPlayer> players = level.players().stream()
                    .filter(player -> !player.isSpectator()).toList();
            if (players.isEmpty() || level.random.nextInt(3) != 0) return;
            ServerPlayer player = players.get(level.random.nextInt(players.size()));
            if (!level.getEntitiesOfClass(PacocaVendorEntity.class,
                    new AABB(player.blockPosition()).inflate(128)).isEmpty()) return;
            for (int attempt = 0; attempt < 8; attempt++) {
                int dx = (level.random.nextBoolean() ? 1 : -1) * (24 + level.random.nextInt(17));
                int dz = (level.random.nextBoolean() ? 1 : -1) * (24 + level.random.nextInt(17));
                BlockPos candidate = player.blockPosition().offset(dx, 0, dz);
                if (!level.hasChunkAt(candidate)) continue;
                BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, candidate);
                if (!level.getBlockState(ground).isAir() || !level.getBlockState(ground.above()).isAir()) continue;
                PacocaVendorEntity vendor = ModEntities.PACOCA_VENDOR.create(level);
                if (vendor == null) return;
                vendor.moveTo(ground.getX() + 0.5D, ground.getY(), ground.getZ() + 0.5D,
                        level.random.nextFloat() * 360F, 0F);
                vendor.setDespawnDelay(48000);
                level.addFreshEntity(vendor);
                return;
            }
        });
    }
}
