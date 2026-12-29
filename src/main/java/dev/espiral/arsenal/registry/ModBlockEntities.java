package dev.espiral.arsenal.registry;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.block.RewardChestBlockEntity;
import dev.espiral.arsenal.block.VanChairBlockEntity;
import dev.espiral.arsenal.block.RitualCatalystBlockEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {
    public static final BlockEntityType<RewardChestBlockEntity> REWARD_CHEST = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, EspiralArsenal.id("reward_chest"),
            BlockEntityType.Builder.of(RewardChestBlockEntity::new,
                    ModBlocks.REWARD_CHEST_BLOOD, ModBlocks.REWARD_CHEST_DEATH,
                    ModBlocks.REWARD_CHEST_ENERGY, ModBlocks.REWARD_CHEST_KNOWLEDGE).build(null));
    public static final BlockEntityType<VanChairBlockEntity> VAN_CHAIR = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, EspiralArsenal.id("cadeira_van"),
            BlockEntityType.Builder.of(VanChairBlockEntity::new, ModBlocks.VAN_CHAIR, ModBlocks.CAFES_PIZZERIA_BENCH).build(null));

    public static final BlockEntityType<RitualCatalystBlockEntity> RITUAL_CATALYST = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, EspiralArsenal.id("ritual_catalyst"),
            BlockEntityType.Builder.of(RitualCatalystBlockEntity::new,
                    java.util.stream.Stream.concat(ModBlocks.RITUAL_CATALYST_FLOORS.values().stream(),
                            ModBlocks.RITUAL_CATALYST_WALLS.values().stream()).toArray(net.minecraft.world.level.block.Block[]::new))
                    .build(null));

    public static final BlockEntityType<dev.espiral.arsenal.block.CurseBenchEntity> CURSE_BENCH = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, EspiralArsenal.id("bancada_amaldicoadora"),
            BlockEntityType.Builder.of(dev.espiral.arsenal.block.CurseBenchEntity::new, ModBlocks.CURSE_BENCH).build(null));

    private ModBlockEntities() {}

    public static void register() {}
}
