package dev.espiral.arsenal;

/*
 * Ponto de entrada comum do mod. Registra conteúdo, eventos e rede.
 * Itens e blocos são registrados antes dos sistemas que usam suas referências.
 */

import dev.espiral.arsenal.command.ModCommands;
import dev.espiral.arsenal.command.ClanCommands;
import dev.espiral.arsenal.entity.CarnicalEntity;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.registry.ModBlockEntities;
import dev.espiral.arsenal.registry.ModLoot;
import dev.espiral.arsenal.registry.ModMenus;
import dev.espiral.arsenal.registry.ModPaintings;
import dev.espiral.arsenal.registry.ModParticles;
import dev.espiral.arsenal.registry.ModRecipes;
import dev.espiral.arsenal.registry.ModStructures;
import dev.espiral.arsenal.registry.ModSounds;
import dev.espiral.arsenal.system.GameplayEvents;
import dev.espiral.arsenal.system.NaturalCrawlerSlots;
import dev.espiral.arsenal.system.ElementalMapSearch;
import dev.espiral.arsenal.system.StructureMobEntries;
import dev.espiral.arsenal.system.OrdoGameModeRecovery;
import dev.espiral.arsenal.system.MembraneManager;
import dev.espiral.arsenal.system.MissionProgress;
import dev.espiral.arsenal.system.ParanormalPowers;
import dev.espiral.arsenal.system.NpcDialogueManager;
import dev.espiral.arsenal.system.RitualDefinition;
import dev.espiral.arsenal.system.SamuelQuests;
import dev.espiral.arsenal.system.SkillDefinition;
import dev.espiral.arsenal.item.GauntletController;
import dev.espiral.arsenal.block.LanternInteractions;
import dev.espiral.arsenal.block.RitualRedstonePlacement;
import net.fabricmc.api.ModInitializer;
import dev.espiral.arsenal.registry.VigiliaWood;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class EspiralArsenal implements ModInitializer {
    public static final String MOD_ID = "espiral_arsenal";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ModAttachments.register();
        dev.espiral.arsenal.registry.ModGameRules.register();
        ModEffects.register();
        ModItems.register();
        ModMenus.register();
        ModBlocks.register();
        dev.espiral.arsenal.block.Gasoline.register();
        VigiliaWood.register();
        ModBlockEntities.register();
        ModPaintings.register();
        ModLoot.register();
        ModEntities.register();
        NaturalCrawlerSlots.register();
        CarnicalEntity.registerDeathWatcher();
        ModSounds.register();
        ModParticles.register();
        ModRecipes.register();
        ModStructures.register();
        ElementalMapSearch.register();
        StructureMobEntries.register();
        OrdoGameModeRecovery.register();
        dev.espiral.arsenal.menu.BackpackMenu.register();
        dev.espiral.arsenal.system.Campaign.register();
        ModNetworking.register();
        GauntletController.register();
        ClanCommands.register();
        GameplayEvents.register();
        dev.espiral.arsenal.system.StarterItems.register();
        ParanormalPowers.register();
        MembraneManager.register();
        MissionProgress.register();
        LanternInteractions.register();
        RitualRedstonePlacement.register();
        ModCommands.register();
        dev.espiral.arsenal.command.SaturationCommands.register();
        NpcDialogueManager.register();
        SamuelQuests.register();
        dev.espiral.arsenal.system.PacocaVendorSpawning.register();

        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("arsenal"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup.espiral_arsenal.weapons"))
                        .icon(() -> ModItems.ADEMAR.getDefaultInstance())
                        .displayItems((parameters, output) -> ModItems.addWeaponsToCreativeTab(output))
                        .build());

        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("rituais"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup.espiral_arsenal.rituals"))
                        .icon(() -> ModItems.ritualPaper(RitualDefinition.CURSE_WEAPON_KNOWLEDGE).getDefaultInstance())
                        .displayItems((parameters, output) -> ModItems.addRitualsToCreativeTab(output))
                        .build());

        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("habilidades"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup.espiral_arsenal.skills"))
                        .icon(() -> ModItems.skillPaper(SkillDefinition.COUNTER_ATTACKER).getDefaultInstance())
                        .displayItems((parameters, output) -> ModItems.addSkillsToCreativeTab(output))
                        .build());

        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("alimentos"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup.espiral_arsenal.foods"))
                        .icon(() -> ModItems.PACOCA.getDefaultInstance())
                        .displayItems((parameters, output) -> ModItems.addFoodsToCreativeTab(output))
                        .build());

        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("missoes"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup.espiral_arsenal.missions"))
                        .icon(() -> ModItems.RELATORIO_DE_MISSAO.getDefaultInstance())
                        .displayItems((parameters, output) -> ModItems.addMissionItemsToCreativeTab(output))
                        .build());

        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("blocos"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup.espiral_arsenal.blocks"))
                        .icon(() -> ModBlocks.MUD_TILE_BRICKS.asItem().getDefaultInstance())
                        .displayItems((parameters, output) -> {
                            ModBlocks.addToCreativeTab(output);
                            VigiliaWood.addToCreativeTab(output);
                            ModPaintings.addToCreativeTab(output);
                        })
                        .build());

        LOGGER.info("Espiral Arsenal carregado com Fabric.");
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }
}
