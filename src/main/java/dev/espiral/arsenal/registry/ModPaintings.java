package dev.espiral.arsenal.registry;

import dev.espiral.arsenal.EspiralArsenal;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.decoration.PaintingVariant;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ModPaintings {
    public static final PaintingVariant CAFE_PIZZERIA = register("cafe_pizzeria", 80, 48);
    public static final PaintingVariant COLISEU = register("coliseu", 48, 32);
    public static final PaintingVariant INVESTIGATION_BOARD = register("investigation_board", 48, 32);
    public static final PaintingVariant BUG = register("bug", 16, 16);
    public static final PaintingVariant ESPIRAL_ARSENAL = register("espiral_arsenal", 64, 32);

    private ModPaintings() {}

    private static PaintingVariant register(String name, int width, int height) {
        return Registry.register(BuiltInRegistries.PAINTING_VARIANT, EspiralArsenal.id(name),
                new PaintingVariant(width, height));
    }

    public static void register() {}

    public static void addToCreativeTab(CreativeModeTab.Output output) {
        output.accept(presetPainting(CAFE_PIZZERIA));
        output.accept(presetPainting(COLISEU));
        output.accept(presetPainting(INVESTIGATION_BOARD));
        output.accept(presetPainting(BUG));
        output.accept(presetPainting(ESPIRAL_ARSENAL));
    }

    private static ItemStack presetPainting(PaintingVariant variant) {
        ItemStack stack = new ItemStack(Items.PAINTING);
        Painting.storeVariant(stack.getOrCreateTagElement("EntityTag"),
                BuiltInRegistries.PAINTING_VARIANT.wrapAsHolder(variant));
        return stack;
    }
}
