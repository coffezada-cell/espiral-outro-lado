package dev.espiral.arsenal.client;

import dev.espiral.arsenal.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

public final class ClientMembraneState {
    private static final float TRANSITION_SPEED = 0.06F;
    private static ClientLevel currentLevel;
    private static int stage;
    public record MistZone(net.minecraft.world.phys.Vec3 center, float radius, int stage) {}
    private static java.util.List<MistZone> zones = java.util.List.of();
    public static void setZones(java.util.List<MistZone> nearby) { zones = java.util.List.copyOf(nearby); }

    private static int mistStage(double x, double y, double z) {
        int result = 0;
        var point = new net.minecraft.world.phys.Vec3(x, y, z);
        for (MistZone zone : zones)
            if (point.distanceToSqr(zone.center) <= zone.radius * zone.radius)
                result = Math.max(result, zone.stage);
        return result;
    }
    private static float viewDistance = 192.0F;
    private static float fogDistance = Float.NaN;
    private static float skyBlend;
    private static float mistRate;
    private static float mistOpacity;
    private static float mistAccumulator;

    private ClientMembraneState() {}

    public static int stage() { return stage; }

    public static float skyBlend() { return skyBlend; }

    public static float mistOpacity() { return mistOpacity; }

    public static float fogDistance(float distance) {
        syncLevel(Minecraft.getInstance().level);
        viewDistance = distance;
        if (Float.isNaN(fogDistance)) fogDistance = distance;
        return Math.min(distance, fogDistance);
    }

    public static void update(int newStage) {
        syncLevel(Minecraft.getInstance().level);
        stage = Mth.clamp(newStage, 0, 5);
    }

    public static void tick(Minecraft client) {
        syncLevel(client.level);
        if (client.level == null || client.player == null || client.isPaused()) return;

        // Keep transitions smooth while progressively shortening visibility inside a zone.
        float targetFogDistance = switch (stage) {
            case 1 -> 64.0F;
            case 2 -> 48.0F;
            case 3 -> 32.0F;
            case 4 -> 22.0F;
            case 5 -> 14.0F;
            default -> viewDistance;
        };
        if (Float.isNaN(fogDistance)) fogDistance = viewDistance;
        fogDistance = Mth.lerp(TRANSITION_SPEED, fogDistance,
                Math.min(viewDistance, targetFogDistance));
        skyBlend = Mth.lerp(TRANSITION_SPEED, skyBlend, stage >= 2 ? Math.min(1.0F, (stage - 1) * 0.08F) : 0.0F);
        mistOpacity = Mth.lerp(TRANSITION_SPEED, mistOpacity,
                zones.isEmpty() ? 0.0F : 1.0F);
        int nearbyStage = zones.stream().mapToInt(MistZone::stage).max().orElse(0);
        float targetMistRate = switch (nearbyStage) {
            case 1 -> 0.55F;
            case 2 -> 0.85F;
            case 3 -> 1.15F;
            case 4 -> 1.50F;
            case 5 -> 1.80F;
            default -> 0.0F;
        };
        mistRate = Mth.lerp(TRANSITION_SPEED, mistRate, targetMistRate);
        if (targetMistRate == 0.0F && mistRate < 0.005F) {
            mistRate = 0.0F;
            mistAccumulator = 0.0F;
        }
        mistAccumulator += mistRate;
        while (mistAccumulator >= 1.0F) {
            mistAccumulator -= 1.0F;
            spawnMist(client);
        }
    }

    private static void syncLevel(ClientLevel level) {
        if (level == currentLevel) return;
        currentLevel = level;
        stage = 0;
        zones = java.util.List.of();
        viewDistance = 192.0F;
        fogDistance = Float.NaN;
        skyBlend = 0.0F;
        mistRate = 0.0F;
        mistOpacity = 0.0F;
        mistAccumulator = 0.0F;
    }

    private static void spawnMist(Minecraft client) {
        ClientLevel level = client.level;
        int playerY = client.player.blockPosition().getY();
        // Spawn within the visible region, rather than scattering most wisps beyond the fog.
        double reach = Mth.clamp(fogDistance * 0.65D, 6.0D, 18.0D);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int attempt = 0; attempt < 3; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            double radius = Math.sqrt(9.0D + level.random.nextDouble() * (reach * reach - 9.0D));
            double x = client.player.getX() + Math.cos(angle) * radius;
            double z = client.player.getZ() + Math.sin(angle) * radius;
            int blockX = Mth.floor(x);
            int blockZ = Mth.floor(z);
            for (int y = playerY + 1; y >= playerY - 12; y--) {
                pos.set(blockX, y, blockZ);
                if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) continue;
                pos.move(0, 1, 0);
                if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) break;
                double particleY = y + 1.4D + level.random.nextDouble() * 1.2D;
                int localStage = mistStage(x, particleY, z);
                if (localStage < 1 || localStage > 5) break;
                level.addParticle(ModParticles.MEMBRANE_MIST, x, particleY, z,
                        0.003D + (level.random.nextDouble() - 0.5D) * 0.0015D, 0.0D,
                        0.001D + (level.random.nextDouble() - 0.5D) * 0.0015D);
                return;
            }
        }
    }
}
