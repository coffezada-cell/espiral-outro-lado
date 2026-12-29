package dev.espiral.arsenal.registry;

/*
 * Catálogo dos blocos do mod. Os estados e modelos ficam em resources.
 * Blocos com inventário ou lógica persistente também dependem de ModBlockEntities.
 */

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.block.ArcadeBlock;
import dev.espiral.arsenal.block.DecorativeHorizontalBlock;
import dev.espiral.arsenal.block.ExtinguishedLanternBlock;
import dev.espiral.arsenal.block.MudTileBrickStairBlock;
import dev.espiral.arsenal.block.LodoBlock;
import dev.espiral.arsenal.block.PlayerLinkedBenchBlock;
import dev.espiral.arsenal.block.ProtectiveFlameBlock;
import dev.espiral.arsenal.block.ConsumingFlameBlock;
import dev.espiral.arsenal.block.ProtectiveTorchBlock;
import dev.espiral.arsenal.block.ProtectiveWallTorchBlock;
import dev.espiral.arsenal.block.RitualBenchBlock;
import dev.espiral.arsenal.block.RewardChestBlock;
import dev.espiral.arsenal.block.VanChairBlock;
import dev.espiral.arsenal.block.MissionTotemBlock;
import dev.espiral.arsenal.block.MissionDocumentBlock;
import dev.espiral.arsenal.block.MonitorBlock;
import dev.espiral.arsenal.block.MembraneThinningBlock;
import java.util.List;
import java.util.Map;
import java.util.EnumMap;
import dev.espiral.arsenal.block.RitualCatalystBlock;
import dev.espiral.arsenal.block.MudWebBlock;
import dev.espiral.arsenal.block.AracnasitaTotemBlock;
import dev.espiral.arsenal.item.WearableSkullBlockItem;
import dev.espiral.arsenal.menu.PlayerLinkedContainer;
import dev.espiral.arsenal.system.ElementType;
import net.minecraft.core.Registry;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class ModBlocks {
    public static final Block PEANUT_CROP = registerBlockOnly("plantacao_de_amendoim",
            new dev.espiral.arsenal.block.HarvestCropBlock(BlockBehaviour.Properties.copy(Blocks.CARROTS), () -> ModItems.PEANUT));
    public static final Block GANJA_CROP = registerBlockOnly("plantacao_de_maconha",
            new dev.espiral.arsenal.block.HarvestCropBlock(BlockBehaviour.Properties.copy(Blocks.WHEAT), () -> ModItems.GANJA_SEEDS));

    public static final Block TRAINING_BENCH = register("bancada_treinamento_teste",
            new PlayerLinkedBenchBlock(PlayerLinkedContainer.Type.SKILLS,
                    BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5F)
                            .sound(SoundType.WOOD).requiresCorrectToolForDrops().noOcclusion()));
    public static final Block RITUAL_BENCH = register("bancada_ritualistica_teste",
            new RitualBenchBlock(
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(50.0F, 1200.0F)
                            .sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion()));
    public static final Block MODIFICATION_BENCH = register("bancada_modificadora",
            new PlayerLinkedBenchBlock(PlayerLinkedContainer.Type.MODIFICATIONS,
                    BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0F)
                            .sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final Block MELEE_MODIFICATION_BENCH = register("bancada_modificadora_sb",
            new PlayerLinkedBenchBlock(PlayerLinkedContainer.Type.MELEE_MODIFICATIONS,
                    BlockBehaviour.Properties.copy(MODIFICATION_BENCH)));
    public static final Block CURSE_BENCH = register("bancada_amaldicoadora",
            new dev.espiral.arsenal.block.CurseBenchBlock(PlayerLinkedContainer.Type.CURSES,
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(4.0F)
                            .sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion()));
    public static final Block MUD_TILE_BRICKS = register("mud_tile_bricks",
            new Block(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN)
                    .strength(1.5F, 6.0F).sound(SoundType.MUD_BRICKS).requiresCorrectToolForDrops()));
    public static final Block LODO = register("lodo", new LodoBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BLACK).strength(0.3F).sound(SoundType.SLIME_BLOCK).noOcclusion(), false));
    public static final Block LODO_TRAIL = register("rastro_de_lodo", new LodoBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BLACK).strength(0.3F).sound(SoundType.SLIME_BLOCK).noOcclusion(), true));
    public static final Block CHISELED_STONE_BRICK_TILES = register("chiseled_stone_brick_tiles",
            new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final Block MUD_TILE_BRICK_WALL = register("mud_tile_brick_wall",
            new WallBlock(BlockBehaviour.Properties.copy(MUD_TILE_BRICKS)));
    public static final Block MUD_TILE_BRICK_SLAB = register("mud_tile_brick_slab",
            new SlabBlock(BlockBehaviour.Properties.copy(MUD_TILE_BRICKS)));
    public static final Block MUD_TILE_BRICK_STAIRS = register("mud_tile_brick_stairs",
            new MudTileBrickStairBlock(MUD_TILE_BRICKS.defaultBlockState(),
                    BlockBehaviour.Properties.copy(MUD_TILE_BRICKS)));
    public static final Block ARCADE_LEGUMES_VS_ESQUELETOS = arcade("arcade_legumes_vs_esqueletos");
    public static final Block ARCADE_TETRIS = arcade("arcade_tetris");
    public static final Block ARCADE_JAMES_BONES = arcade("arcade_james_bones");
    public static final Block ARCADE_SOCOS_FURIOSOS = arcade("arcade_socos_furiosos");
    public static final Block REWARD_CHEST_BLOOD = rewardChest("bau_sangue", ElementType.BLOOD);
    public static final Block REWARD_CHEST_DEATH = rewardChest("bau_morte", ElementType.DEATH);
    public static final Block REWARD_CHEST_ENERGY = rewardChest("bau_energia", ElementType.ENERGY);
    public static final Block REWARD_CHEST_KNOWLEDGE = rewardChest("bau_conhecimento", ElementType.KNOWLEDGE);
    public static final Block UNIVERSAL_SEAT = register("assento_universal",
            new dev.espiral.arsenal.block.UniversalSeatBlock(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_SLAB).noOcclusion()));
    public static final Block VAN_CHAIR = register("cadeira_van", new VanChairBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(4.0F)
                    .sound(SoundType.WOOD).noOcclusion()));
    public static final Block CAFES_PIZZERIA_BENCH = register("banco_cafes_pizzaria", new VanChairBlock(
            BlockBehaviour.Properties.copy(VAN_CHAIR)));

    public static final Block CORPO_SANGUE_1 = register("corpo_sangue_1",
            new MembraneThinningBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .strength(1.0F).sound(SoundType.SLIME_BLOCK).noOcclusion(),
                    Block.box(-1.10417, 0, -1.42408, 17.10417, 9.60998, 17.42408)));
    public static final Block CORPO_SANGUE_2 = register("corpo_sangue_2",
            new MembraneThinningBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .strength(1.0F).sound(SoundType.SLIME_BLOCK).noOcclusion(),
                    Block.box(-3.31371, 0, -3.31371, 19.31371, 9.66149, 19.31371)));
    public static final Block CORPO_MORTE_1 = register("corpo_morte_1",
            new MembraneThinningBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .strength(1.0F).sound(SoundType.BONE_BLOCK).noOcclusion(),
                    Block.box(-1.0632, 0, -0.85001, 17.0632, 9.50208, 16.85001)));
    public static final Block CORPO_MORTE_2 = register("corpo_morte_2",
            new MembraneThinningBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .strength(1.0F).sound(SoundType.BONE_BLOCK).noOcclusion(),
                    Block.box(-0.6094, 0, -1.55005, 16.6094, 10.16936, 17.55005)));
    public static final Block CORPO_CONHECIMENTO_1 = register("corpo_conhecimento_1",
            new MembraneThinningBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .strength(1.0F).sound(SoundType.BONE_BLOCK).noOcclusion(),
                    Block.box(-3.0, 0, -3.0, 19.0, 8.55351, 19.0)));
    public static final Block CORPO_CONHECIMENTO_2 = register("corpo_conhecimento_2",
            new MembraneThinningBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .strength(1.0F).sound(SoundType.BONE_BLOCK).noOcclusion(),
                    Block.box(-3.0, 0, -3.16395, 19.0, 14.48872, 19.16395)));
    public static final Block CORPO_ENERGIA = register("corpo_energia",
            new MembraneThinningBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .strength(1.0F).sound(SoundType.BONE_BLOCK).noOcclusion(),
                    Block.box(3.0, 0, -1.66403, 13.0, 24.09879, 17.66403)));
    public static final List<Block> MEMBRANE_THINNERS = List.of(
            CORPO_SANGUE_1, CORPO_SANGUE_2, CORPO_MORTE_1, CORPO_MORTE_2, CORPO_CONHECIMENTO_1, CORPO_CONHECIMENTO_2, CORPO_ENERGIA);

    public static final Block BUFFALO_SKULL = registerWearableSkull("cranio_de_bufalo", new DecorativeHorizontalBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.0F)
                    .sound(SoundType.BONE_BLOCK).noOcclusion(),
            Block.box(0, 0, 3, 16, 15, 13)));
    public static final Block CUP = register("copo", new DecorativeHorizontalBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(0.3F)
                    .sound(SoundType.GLASS).noOcclusion(), Block.box(6, 0, 6, 10, 6, 10)));
    public static final Block GHOUL_SKULL = register("cranio_do_carnical", new DecorativeHorizontalBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.0F)
                    .sound(SoundType.BONE_BLOCK).noOcclusion(),
            Block.box(4, 0, 4, 12, 8, 12)));
    public static final Block EXTINGUISHED_LANTERN = register("lampiao_apagado",
            new ExtinguishedLanternBlock(BlockBehaviour.Properties.copy(Blocks.LANTERN)
                    .lightLevel(state -> 0)));
    public static final Block PROTECTIVE_FLAME = register("chama_protetora",
            new ProtectiveFlameBlock(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD)
                    .strength(1.5F).sound(SoundType.STONE).lightLevel(state -> 15).noOcclusion()));
    public static final Block CONSUMING_FLAME = register("chama_consumidora",
            new ConsumingFlameBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .strength(1.5F).sound(SoundType.STONE).lightLevel(state -> 15).noOcclusion()));
    public static final Block PROTECTIVE_TORCH = registerBlockOnly("tocha_de_protecao",
            new ProtectiveTorchBlock(BlockBehaviour.Properties.copy(Blocks.TORCH).lightLevel(state -> 15)));
    public static final Block WALL_PROTECTIVE_TORCH = registerBlockOnly("tocha_de_protecao_parede",
            new ProtectiveWallTorchBlock(BlockBehaviour.Properties.copy(Blocks.WALL_TORCH)
                    .lightLevel(state -> 15).dropsLike(PROTECTIVE_TORCH)));
    public static final Item PROTECTIVE_TORCH_ITEM = Registry.register(BuiltInRegistries.ITEM,
            EspiralArsenal.id("tocha_de_protecao"), new StandingAndWallBlockItem(PROTECTIVE_TORCH,
                    WALL_PROTECTIVE_TORCH, new Item.Properties(), Direction.DOWN));
    public static final Block MONITOR = register("monitor",
            new MonitorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(1.5F).sound(SoundType.METAL).noOcclusion()
                    .lightLevel(state -> state.getValue(MonitorBlock.SCREEN) == 0 ? 0 : 4)));
    public static final Block MUD_WEB = register("teia_de_lodo", new MudWebBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).noCollission()
                    .strength(0.2F).sound(SoundType.WOOL)));
    public static final Block ARACNASITA_TOTEM = register("totem_aracnasita", new AracnasitaTotemBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3600000.0F)
                    .pushReaction(PushReaction.BLOCK).sound(SoundType.STONE).noOcclusion()));
    public static final Block TOTEM_SANATORIO = register("totem_sanatorio", new MissionTotemBlock(
            "sanatorio", BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(-1.0F, 3600000.0F).pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.STONE).noOcclusion()));
    public static final Block TOTEM_CARNICAL = register("totem_carnical", new MissionTotemBlock(
            "carnical", BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(-1.0F, 3600000.0F).pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.STONE).noOcclusion()));
    public static final Block DOCUMENTO_SANATORIO = registerBlockOnly("documento_sanatorio",
            new MissionDocumentBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(0.2F).sound(SoundType.WOOD).noOcclusion()));
    public static final Block DOCUMENTO_CARNICAL = registerBlockOnly("documento_carnical",
            new MissionDocumentBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(0.2F).sound(SoundType.WOOD).noOcclusion()));

    private ModBlocks() {}

    private static Block register(String name, Block block) {
        Registry.register(BuiltInRegistries.BLOCK, EspiralArsenal.id(name), block);
        Registry.register(BuiltInRegistries.ITEM, EspiralArsenal.id(name),
                new BlockItem(block, new Item.Properties()));
        return block;
    }

    public static final Map<ElementType, RitualCatalystBlock> RITUAL_CATALYST_FLOORS = createCatalysts(false);
    public static final Map<ElementType, RitualCatalystBlock> RITUAL_CATALYST_WALLS = createCatalysts(true);

    private static Map<ElementType, RitualCatalystBlock> createCatalysts(boolean wall) {
        Map<ElementType, RitualCatalystBlock> result = new EnumMap<>(ElementType.class);
        for (ElementType element : ElementType.values()) {
            if (element == ElementType.FEAR) continue;
            var block = new RitualCatalystBlock(element, wall, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.NONE).strength(1.0F).noCollission().noOcclusion());
            registerBlockOnly("catalisador_" + element.id() + (wall ? "_parede" : ""), block);
            result.put(element, block);
        }
        return Map.copyOf(result);
    }

    private static Block registerBlockOnly(String name, Block block) {
        return Registry.register(BuiltInRegistries.BLOCK, EspiralArsenal.id(name), block);
    }

    private static Block registerWearableSkull(String name, Block block) {
        Registry.register(BuiltInRegistries.BLOCK, EspiralArsenal.id(name), block);
        Registry.register(BuiltInRegistries.ITEM, EspiralArsenal.id(name),
                new WearableSkullBlockItem(block, new Item.Properties().stacksTo(1)));
        return block;
    }

    private static Block arcade(String name) {
        return register(name, new ArcadeBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).strength(3.5F).sound(SoundType.METAL)
                .requiresCorrectToolForDrops().noOcclusion()));
    }

    private static Block rewardChest(String name, ElementType element) {
        return register(name, new RewardChestBlock(element, BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD).strength(45.0F).sound(SoundType.WOOD)
                .requiresCorrectToolForDrops().noOcclusion()));
    }

    public static void register() {}

    public static void addToCreativeTab(CreativeModeTab.Output output) {
        output.accept(TRAINING_BENCH);
        output.accept(RITUAL_BENCH);
        output.accept(MODIFICATION_BENCH);
        output.accept(MELEE_MODIFICATION_BENCH);
        output.accept(CURSE_BENCH);
        output.accept(CUP);
        output.accept(MUD_TILE_BRICKS);
        output.accept(LODO);
        output.accept(LODO_TRAIL);
        output.accept(CHISELED_STONE_BRICK_TILES);
        output.accept(MUD_TILE_BRICK_WALL);
        output.accept(MUD_TILE_BRICK_SLAB);
        output.accept(MUD_TILE_BRICK_STAIRS);
        output.accept(ARCADE_LEGUMES_VS_ESQUELETOS);
        output.accept(ARCADE_TETRIS);
        output.accept(ARCADE_JAMES_BONES);
        output.accept(ARCADE_SOCOS_FURIOSOS);
        output.accept(REWARD_CHEST_BLOOD);
        output.accept(REWARD_CHEST_DEATH);
        output.accept(REWARD_CHEST_ENERGY);
        output.accept(REWARD_CHEST_KNOWLEDGE);
        output.accept(VAN_CHAIR);
        output.accept(UNIVERSAL_SEAT);
        output.accept(CAFES_PIZZERIA_BENCH);
        List.of(CORPO_SANGUE_1, CORPO_MORTE_1, CORPO_CONHECIMENTO_1, CORPO_ENERGIA).forEach(output::accept);
        output.accept(BUFFALO_SKULL);
        output.accept(GHOUL_SKULL);
        output.accept(TOTEM_SANATORIO);
        output.accept(TOTEM_CARNICAL);
        output.accept(ARACNASITA_TOTEM);
        output.accept(MUD_WEB);
        output.accept(EXTINGUISHED_LANTERN);
        output.accept(PROTECTIVE_FLAME);
        output.accept(CONSUMING_FLAME);
        output.accept(PROTECTIVE_TORCH_ITEM);
        output.accept(MONITOR);
    }
}
