package dev.espiral.arsenal.client;

import dev.espiral.arsenal.EspiralArsenal;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import java.util.*;

public final class EquipmentIcons {
    private static final Map<ResourceLocation,ResourceLocation> MODELS=new HashMap<>();
    public static void register() {
        for (String id : List.of("1911",
                "aguiar",
                "ak47",
                "alabarda_andre",
                "antena",
                "arcabuz",
                "bestial_contida",
                "bestial_descontrolada",
                "canivete",
                "casaco_x",
                "colosso",
                "doze_alheia",
                "ereshkigal",
                "doze_boris",
                "escudoskate",
                "espada",
                "doze_sangue",
                "espingarda",
                "bate_bucha",
                "espingarda_cano_duplo",
                "espingarda_serrada",
                "facao",
                "faixas_fantasma",
                "figora",
                "fuzil",
                "glaive",
                "katana_xeno",
                "katana_agata",
                "katana_andre",
                "kemi",
                "labirinto",
                "lanca",
                "leonora",
                "machado",
                "machado_comum",
                "machado_de_sangue",
                "machado_demonio",
                "machete",
                "manoplas",
                "marreta",
                "massa",
                "mutilador_noturno",
                "pistola",
                "pistoladara",
                "punhal",
                "punhal_x",
                "revolver",
                "rifle",
                "sinalizador",
                "sniper",
                "soco_ingles",
                "taco",
                "uzi",
                "xenoblade"))
            MODELS.put(EspiralArsenal.id(id),EspiralArsenal.id("item/gui/"+id));
        MODELS.put(EspiralArsenal.id("aguiar_com_corda"),MODELS.get(EspiralArsenal.id("aguiar")));
        ModelLoadingPlugin.register(context -> MODELS.values().forEach(context::addModels));
    }
    public static BakedModel guiModel(ItemStack stack, BakedModel original) {
        ResourceLocation id = icon(stack);
        if (id == null) return original;
        var manager = Minecraft.getInstance().getModelManager();
        BakedModel icon = manager.getModel(id);
        return icon == manager.getMissingModel() ? original : icon;
    }

    public static ResourceLocation icon(ItemStack item) { return MODELS.get(BuiltInRegistries.ITEM.getKey(item.getItem())); }
}
