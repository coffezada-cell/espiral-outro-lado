package dev.espiral.arsenal.tests;

import dev.espiral.arsenal.registry.VigiliaWood;
import dev.espiral.arsenal.worldgen.VigiliaSwamp;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.treedecorators.AttachedToLeavesDecorator;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class VigiliaSaplingServerProbe implements ModInitializer {
    @Override public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            String result;
            try {
                ServerLevel level = server.overworld();
                var block = (SaplingBlock) VigiliaWood.SAPLING;
                var state = block.defaultBlockState();
                check(state.getProperties().size() == 1 && state.hasProperty(SaplingBlock.STAGE)
                        && block.getStateDefinition().getPossibleStates().size() == 2, "only the two vanilla growth stages");
                var origin = new BlockPos(40, 215, 40);
                level.setBlock(origin.above(), VigiliaWood.LEAVES.defaultBlockState(), 2);
                level.removeBlock(origin.below(), false);
                check(!state.canSurvive(level, origin), "cannot attach to leaves");
                level.removeBlock(origin.above(), false);
                for (Block soil : List.of(Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.MUD, Blocks.CLAY, Blocks.STONE)) {
                    level.setBlock(origin.below(), soil.defaultBlockState(), 2);
                    check(state.canSurvive(level, origin) == Blocks.OAK_SAPLING.defaultBlockState().canSurvive(level, origin),
                            "oak soil rules: " + soil);
                }
                for (int x = -16; x <= 16; x++) for (int z = -16; z <= 16; z++)
                    level.setBlock(origin.offset(x,-1,z), Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(origin, state, 2);
                for (var stage : block.getStateDefinition().getPossibleStates()) {
                    var loot = Block.getDrops(stage, level, origin, null);
                    check(loot.size() == 1 && loot.get(0).is(block.asItem()) && loot.get(0).getCount() == 1, "drops itself");
                }
                var features = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
                for (var key : List.of(VigiliaSwamp.TREE, VigiliaSwamp.TALL_TREE, VigiliaSwamp.COMPACT_TREE)) {
                    var config = (TreeConfiguration) features.getHolderOrThrow(key).value().config();
                    check(config.decorators.stream().noneMatch(AttachedToLeavesDecorator.class::isInstance),
                            "no sapling decorator: " + key);
                }
                block.performBonemeal(level, RandomSource.create(52), origin, state);
                var staged = level.getBlockState(origin);
                check(staged.getValue(SaplingBlock.STAGE) == 1, "first growth stage");
                block.performBonemeal(level, RandomSource.create(53), origin, staged);
                int wood = 0;
                for (var pos : BlockPos.betweenClosed(origin.offset(-14,0,-14), origin.offset(14,35,14))) {
                    var grown = level.getBlockState(pos);
                    if (grown.is(VigiliaWood.LOG)) wood++;
                    check(!grown.is(block) && !grown.is(Blocks.MANGROVE_PROPAGULE), "tree has no propagules");
                }
                check(wood > 0, "grew a Vigilia tree");
                int drops = 0;
                level.random.setSeed(457);
                for (int i = 0; i < 512; i++)
                    for (var item : Block.getDrops(VigiliaWood.LEAVES.defaultBlockState(), level, origin, null, null, ItemStack.EMPTY))
                        if (item.is(block.asItem())) drops += item.getCount();
                check(drops > 0 && drops < 512, "leaf sapling drops");
                checkLegacyChunk(level, origin.east(48));
                result = "PASS: exactly two growth stages, ground-only placement, oak soils, self drops at both stages, bonemeal, tree without propagules, leaf drops=" + drops + "/512, legacy chunk migration";
            } catch (Throwable failure) { failure.printStackTrace(); result = "FAIL: " + failure; }
            try { Files.writeString(Path.of("result.txt"), result); } catch (Exception e) { throw new RuntimeException(e); }
            System.out.println(result);
            server.halt(false);
        });
    }

    private static void checkLegacyChunk(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.PURPLE_CONCRETE.defaultBlockState(), 2);
        level.setBlock(pos.east(), Blocks.BLUE_CONCRETE.defaultBlockState(), 2);
        level.setBlock(pos.east(2), Blocks.GREEN_CONCRETE.defaultBlockState(), 2);
        var chunk = level.getChunkAt(pos);
        var nbt = ChunkSerializer.write(level, chunk);
        for (Tag section : nbt.getList("sections", Tag.TAG_COMPOUND)) {
            var palette = ((CompoundTag)section).getCompound("block_states").getList("palette", Tag.TAG_COMPOUND);
            for (Tag tag : palette) {
                var entry = (CompoundTag)tag;
                String marker = entry.getString("Name");
                if (!List.of("minecraft:purple_concrete","minecraft:blue_concrete","minecraft:green_concrete").contains(marker)) continue;
                var props = new CompoundTag();
                props.putString("stage", "1");
                props.putString("age", "4");
                props.putString("waterlogged", String.valueOf(marker.contains("blue")));
                props.putString("hanging", String.valueOf(!marker.contains("green")));
                entry.putString("Name", "espiral_arsenal:vigilia_propagule");
                entry.put("Properties", props);
            }
        }
        var loaded = ChunkSerializer.read(level, level.getPoiManager(), chunk.getPos(), nbt);
        check(loaded.getBlockState(pos).isAir(), "old hanging sapling decoded as air");
        check(loaded.getBlockState(pos.east()).is(Blocks.WATER), "old waterlogged hanging sapling decoded as water");
        var planted = loaded.getBlockState(pos.east(2));
        check(planted.is(VigiliaWood.SAPLING) && planted.getValue(SaplingBlock.STAGE) == 1, "old planted stage preserved");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
