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

        float targetFogDistance = switch (stage) {
            case 1 -> 85.0F;
            case 2 -> 65.0F;
            case 3 -> 48.0F;
            case 4 -> 34.0F;
            default -> viewDistance;
        };
        if (Float.isNaN(fogDistance)) fogDistance = viewDistance;
        fogDistance = Mth.lerp(TRANSITION_SPEED, fogDistance,
                Math.min(viewDistance, targetFogDistance));
        skyBlend = Mth.lerp(TRANSITION_SPEED, skyBlend, stage >= 2 ? Math.min(1.0F, (stage - 1) * 0.25F) : 0.0F);
        mistOpacity = Mth.lerp(TRANSITION_SPEED, mistOpacity,
                stage > 0 && stage < 5 ? 1.0F : 0.0F);
        float targetMistRate = switch (stage) {
            case 1 -> 0.1875F;
            case 2 -> 0.45F;
            case 3 -> 0.85F;
            case 4 -> 1.25F;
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
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int attempt = 0; attempt < 3; attempt++) {
            double x = client.player.getX() + (level.random.nextDouble() - 0.5D) * 22.0D;
            double z = client.player.getZ() + (level.random.nextDouble() - 0.5D) * 22.0D;
            int blockX = Mth.floor(x);
            int blockZ = Mth.floor(z);
            for (int y = playerY + 1; y >= playerY - 12; y--) {
                pos.set(blockX, y, blockZ);
                if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) continue;
                pos.move(0, 1, 0);
                if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) break;
                level.addParticle(ModParticles.MEMBRANE_MIST, x, y + 1.82D, z,
                        0.003D + (level.random.nextDouble() - 0.5D) * 0.0015D, 0.0D,
                        0.001D + (level.random.nextDouble() - 0.5D) * 0.0015D);
                return;
            }
        }
    }
}
