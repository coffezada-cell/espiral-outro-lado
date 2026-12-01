package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.*;
import dev.espiral.arsenal.registry.ModEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

public final class CorruptedVillagerRenderer<T extends Mob & CorruptedVillager> extends MobRenderer<T, CorruptedVillagerModel<T>> {
    public enum Kind {
        BLOOD("aldeao_de_sangue", 3), SLUDGE("aldeao_de_lodo", 3), ANARCHIC("aldeao_anarquico", 2), EXISTIDO("aldeao_existido", 1);
        final String id;
        final ModelLayerLocation layer;
        final ResourceLocation[] textures;
        Kind(String id, int count) {
            this.id = id;layer = new ModelLayerLocation(EspiralArsenal.id(id), "main");
            textures = new ResourceLocation[count];
            for (int i = 0; i < count; i++) textures[i] = EspiralArsenal.id("textures/entity/" + id + "/" + i + ".png");
        }
    }
    private final Kind kind;
    public CorruptedVillagerRenderer(EntityRendererProvider.Context context, Kind kind) {
        super(context, new CorruptedVillagerModel<>(context.bakeLayer(kind.layer), kind), 0.5F);this.kind = kind;
    }
    @Override public ResourceLocation getTextureLocation(T entity) {
        return kind.textures[Mth.clamp(entity.transformationStage(), 0, kind.textures.length - 1)];
    }
    public static void register() {
        for (Kind kind : Kind.values()) EntityModelLayerRegistry.registerModelLayer(kind.layer, () -> CorruptedVillagerModel.createLayer(kind));
        EntityRendererRegistry.register(ModEntities.BLOOD_VILLAGER, context -> new CorruptedVillagerRenderer<>(context, Kind.BLOOD));
        EntityRendererRegistry.register(ModEntities.SLUDGE_VILLAGER, context -> new CorruptedVillagerRenderer<>(context, Kind.SLUDGE));
        EntityRendererRegistry.register(ModEntities.ANARCHIC_VILLAGER, context -> new CorruptedVillagerRenderer<>(context, Kind.ANARCHIC));
        EntityRendererRegistry.register(ModEntities.EXISTIDO_VILLAGER, context -> new CorruptedVillagerRenderer<>(context, Kind.EXISTIDO));
    }
}
