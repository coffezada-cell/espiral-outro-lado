package dev.espiral.arsenal.client;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.ShadowCrawlerEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

public final class ShadowCrawlerRenderer extends MobRenderer<ShadowCrawlerEntity, ShadowCrawlerModel> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(EspiralArsenal.id("rastejador_sombrio"), "main");
    private static final ResourceLocation TRUE_TEXTURE =
            EspiralArsenal.id("textures/entity/rastejador_sombrio.png");
    private static final ResourceLocation HEROBRINE_TEXTURE =
            EspiralArsenal.id("textures/entity/rastejador_sombrio_herobrine.png");
    private static final ResourceLocation GOD_TEXTURE =
            EspiralArsenal.id("textures/entity/rastejador_sombrio_god.png");
    private static final ResourceLocation PACOCA_TEXTURE =
            EspiralArsenal.id("textures/entity/npc/vendedor_de_pacocas.png");
    private static final ResourceLocation HEROBRINE_LEGACY_TEXTURE =
            EspiralArsenal.id("rastejador_sombrio_herobrine_legacy");
    private final ResourceLocation herobrineTexture;

    public ShadowCrawlerRenderer(EntityRendererProvider.Context context) {
        super(context, new ShadowCrawlerModel(context.bakeLayer(LAYER),
                new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false)), 0.45F);
        herobrineTexture = expandLegacySkin();
    }

    @Override public ResourceLocation getTextureLocation(ShadowCrawlerEntity entity) {
        if (entity.isRevealed()) return TRUE_TEXTURE;
        if (!entity.disguiseUuid().isEmpty()) {
            try {
                UUID uuid = UUID.fromString(entity.disguiseUuid());
                if (Minecraft.getInstance().getConnection() != null) {
                    var info = Minecraft.getInstance().getConnection().getPlayerInfo(uuid);
                    if (info != null) return info.getSkinLocation();
                }
                return Minecraft.getInstance().getSkinManager().getInsecureSkinLocation(
                        new GameProfile(uuid, entity.disguiseName()));
            } catch (IllegalArgumentException ignored) {
                // Old or invalid saved disguises fall back to the solo appearance.
            }
        }
        return switch (entity.soloDisguise()) {
            case 1 -> GOD_TEXTURE;
            case 2 -> PACOCA_TEXTURE;
            default -> herobrineTexture;
        };
    }

    /** Minecraft's 64x32 skin layout has no separate left limbs; mirror them into the modern UV layout. */
    private static ResourceLocation expandLegacySkin() {
        try (InputStream stream = Minecraft.getInstance().getResourceManager().open(HEROBRINE_TEXTURE);
             NativeImage old = NativeImage.read(stream)) {
            if (old.getWidth() != 64 || old.getHeight() != 32) return HEROBRINE_TEXTURE;
            NativeImage skin = new NativeImage(64, 64, true);
            skin.copyFrom(old);
            skin.fillRect(0, 32, 64, 32, 0);
            // Same mirrored limb placement used for legacy player skins by Minecraft.
            skin.copyRect(4, 16, 16, 32, 4, 4, true, false);
            skin.copyRect(8, 16, 16, 32, 4, 4, true, false);
            skin.copyRect(0, 20, 24, 32, 4, 12, true, false);
            skin.copyRect(4, 20, 16, 32, 4, 12, true, false);
            skin.copyRect(8, 20, 8, 32, 4, 12, true, false);
            skin.copyRect(12, 20, 16, 32, 4, 12, true, false);
            skin.copyRect(44, 16, -8, 32, 4, 4, true, false);
            skin.copyRect(48, 16, -8, 32, 4, 4, true, false);
            skin.copyRect(40, 20, 0, 32, 4, 12, true, false);
            skin.copyRect(44, 20, -8, 32, 4, 12, true, false);
            skin.copyRect(48, 20, -16, 32, 4, 12, true, false);
            skin.copyRect(52, 20, -8, 32, 4, 12, true, false);
            Minecraft.getInstance().getTextureManager().register(HEROBRINE_LEGACY_TEXTURE, new DynamicTexture(skin));
            return HEROBRINE_LEGACY_TEXTURE;
        } catch (IOException exception) {
            EspiralArsenal.LOGGER.warn("Não foi possível carregar a skin do Herobrine", exception);
            return HEROBRINE_TEXTURE;
        }
    }

}
