package dev.espiral.arsenal.registry;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.worldgen.VigiliaTreeGrower;
import net.fabricmc.fabric.api.object.builder.v1.block.type.WoodTypeBuilder;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.fabricmc.fabric.api.registry.StrippableBlockRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import java.util.List;

public final class VigiliaWood {
    private static final BlockSetType SET = BlockSetType.MANGROVE;
    private static final WoodType TYPE = WoodTypeBuilder.copyOf(WoodType.MANGROVE).register(EspiralArsenal.id("vigilia"), SET);
    public static final Block LOG = block("vigilia_log", new RotatedPillarBlock(copy(Blocks.MANGROVE_LOG)));
    public static final Block STRIPPED_LOG = block("stripped_vigilia_log", new RotatedPillarBlock(copy(Blocks.STRIPPED_MANGROVE_LOG)));
    public static final Block WOOD = block("vigilia_wood", new RotatedPillarBlock(copy(Blocks.MANGROVE_WOOD)));
    public static final Block STRIPPED_WOOD = block("stripped_vigilia_wood", new RotatedPillarBlock(copy(Blocks.STRIPPED_MANGROVE_WOOD)));
    public static final Block PLANKS = block("vigilia_planks", new Block(copy(Blocks.MANGROVE_PLANKS)));
    public static final Block ROOTS = block("vigilia_roots", new MangroveRootsBlock(copy(Blocks.MANGROVE_ROOTS)) {});
    public static final Block MUDDY_ROOTS = block("muddy_vigilia_roots", new RotatedPillarBlock(copy(Blocks.MUDDY_MANGROVE_ROOTS)));
    public static final Block SAPLING = block("vigilia_propagule",
            new SaplingBlock(new VigiliaTreeGrower(), copy(Blocks.OAK_SAPLING)) {});
    public static final Block LEAVES = block("vigilia_leaves", new LeavesBlock(copy(Blocks.OAK_LEAVES)));
    public static final Block STAIRS = block("vigilia_stairs", new StairBlock(PLANKS.defaultBlockState(), copy(Blocks.MANGROVE_STAIRS)) {});
    public static final Block SLAB = block("vigilia_slab", new SlabBlock(copy(Blocks.MANGROVE_SLAB)));
    public static final Block FENCE = block("vigilia_fence", new FenceBlock(copy(Blocks.MANGROVE_FENCE)));
    public static final Block GATE = block("vigilia_fence_gate", new FenceGateBlock(copy(Blocks.MANGROVE_FENCE_GATE), TYPE));
    public static final Block BUTTON = block("vigilia_button", new ButtonBlock(copy(Blocks.MANGROVE_BUTTON), SET, 30, true) {});
    public static final Block PLATE = block("vigilia_pressure_plate", new PressurePlateBlock(PressurePlateBlock.Sensitivity.EVERYTHING, copy(Blocks.MANGROVE_PRESSURE_PLATE), SET) {});
    public static final Block DOOR = bare("vigilia_door", new DoorBlock(copy(Blocks.MANGROVE_DOOR), SET) {});
    public static final Block TRAPDOOR = block("vigilia_trapdoor", new TrapDoorBlock(copy(Blocks.MANGROVE_TRAPDOOR), SET) {});
    public static final Block SIGN = bare("vigilia_sign", new StandingSignBlock(copy(Blocks.MANGROVE_SIGN), TYPE));
    public static final Block WALL_SIGN = bare("vigilia_wall_sign", new WallSignBlock(copy(Blocks.MANGROVE_WALL_SIGN).dropsLike(SIGN), TYPE));
    public static final Block HANGING_SIGN = bare("vigilia_hanging_sign", new CeilingHangingSignBlock(copy(Blocks.MANGROVE_HANGING_SIGN), TYPE));
    public static final Block WALL_HANGING_SIGN = bare("vigilia_wall_hanging_sign", new WallHangingSignBlock(copy(Blocks.MANGROVE_WALL_HANGING_SIGN).dropsLike(HANGING_SIGN), TYPE));

    private VigiliaWood() {}

    public static void register() {
        item(DOOR, new DoubleHighBlockItem(DOOR, new Item.Properties()));
        item(SIGN, new SignItem(new Item.Properties().stacksTo(16), SIGN, WALL_SIGN));
        item(HANGING_SIGN, new HangingSignItem(HANGING_SIGN, WALL_HANGING_SIGN, new Item.Properties().stacksTo(16)));
        StrippableBlockRegistry.register(LOG, STRIPPED_LOG);
        StrippableBlockRegistry.register(WOOD, STRIPPED_WOOD);
        var fire = FlammableBlockRegistry.getDefaultInstance();
        for (var b : List.of(LOG, WOOD, STRIPPED_LOG, STRIPPED_WOOD)) fire.add(b, 5, 5);
        for (var b : List.of(PLANKS, STAIRS, SLAB, FENCE, GATE)) fire.add(b, 5, 20);
        fire.add(ROOTS, 5, 20);
        fire.add(LEAVES, 30, 60);
        CompostingChanceRegistry.INSTANCE.add(LEAVES, .3F);
        CompostingChanceRegistry.INSTANCE.add(SAPLING, .3F);
        CompostingChanceRegistry.INSTANCE.add(ROOTS, .3F);
    }
    public static void addToCreativeTab(CreativeModeTab.Output output) {
        List.of(LOG, WOOD, STRIPPED_LOG, STRIPPED_WOOD, ROOTS, MUDDY_ROOTS, LEAVES, SAPLING, PLANKS,
                STAIRS, SLAB, FENCE, GATE, BUTTON, PLATE, DOOR, TRAPDOOR, SIGN, HANGING_SIGN).forEach(output::accept);
    }
    private static Properties copy(Block vanilla) { return Properties.copy(vanilla); }
    private static Block bare(String name, Block block) {
        return Registry.register(BuiltInRegistries.BLOCK, EspiralArsenal.id(name), block);
    }
    private static Block block(String name, Block block) {
        bare(name, block);
        item(block, new BlockItem(block, new Item.Properties()));
        return block;
    }
    private static void item(Block block, Item item) {
        Registry.register(BuiltInRegistries.ITEM, BuiltInRegistries.BLOCK.getKey(block), item);
    }
}
