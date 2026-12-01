package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.AracnasitaEntity;
import dev.espiral.arsenal.entity.CarnicalEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/** Draws the supplied full-colour and depleted frames for a nearby active boss. */
public final class CustomBossBars {
    private static final ResourceLocation CARNICAL = EspiralArsenal.id("textures/gui/boss/carnical.png");
    private static final ResourceLocation ARACNASITA = EspiralArsenal.id("textures/gui/boss/aracnasita.png");
    private CustomBossBars() {}

    public static void render(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return;
        LivingEntity nearest = null;
        double distance = 64 * 64;
        for (var boss : minecraft.level.getEntitiesOfClass(CarnicalEntity.class,
                minecraft.player.getBoundingBox().inflate(64), LivingEntity::isAlive)) {
            double candidate = minecraft.player.distanceToSqr(boss);
            if (candidate < distance) { nearest = boss; distance = candidate; }
        }
        for (var boss : minecraft.level.getEntitiesOfClass(AracnasitaEntity.class,
                minecraft.player.getBoundingBox().inflate(64), LivingEntity::isAlive)) {
            double candidate = minecraft.player.distanceToSqr(boss);
            if (candidate < distance) { nearest = boss; distance = candidate; }
        }
        if (nearest == null) return;
        ResourceLocation texture = nearest instanceof CarnicalEntity ? CARNICAL : ARACNASITA;
        int x = (graphics.guiWidth() - 176) / 2;
        int y = 8;
        int textureHeight = nearest instanceof CarnicalEntity ? 64 : 96;
        int height = textureHeight / 2;
        graphics.blit(texture, x, y, 0, height, 176, height, 176, textureHeight);
        int filled = Math.max(0, Math.min(176,
                Math.round(176 * nearest.getHealth() / nearest.getMaxHealth())));
        if (filled > 0) {
            graphics.enableScissor(x, y, x + filled, y + height);
            graphics.blit(texture, x, y, 0, 0, 176, height, 176, textureHeight);
            graphics.disableScissor();
        }
    }
}
