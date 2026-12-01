import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.RitualDefinition;
import dev.espiral.arsenal.system.RitualVersion;
import dev.espiral.arsenal.system.TemporalCookingBatch;
import dev.espiral.arsenal.system.TemporalLeapRitual;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicInteger;

public final class TemporalLeapRegression {
    private static Method burn;
    public static void main(String[] args) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var ritual = RitualDefinition.TEMPORAL_LEAP;
        check(ritual.element() == ElementType.DEATH && RitualVersion.documented(ritual), "Death ritual with three versions");
        for (RitualVersion version : RitualVersion.values()) {
            check(version.effortCost(ritual) == 8 && version.circle(ritual) == 2 + version.ordinal(), "Cost and circle");
            var area = TemporalLeapRitual.area(new BlockPos(-15, 64, -16), version);
            check(area.getXSpan() == 3 + version.ordinal() && area.getZSpan() == 3 + version.ordinal()
                    && area.getYSpan() == 3, "Exact footprint and bounded vertical range");
        }
        check(RitualVersion.nextAvailable(ritual, RitualVersion.PADRAO, 1, 3, 2) == null, "NEX circle gate");
        check(RitualVersion.nextAvailable(ritual, RitualVersion.PADRAO, 1, 3, 3) == RitualVersion.DISCENTE, "Discente selectable");
        check(RitualVersion.nextAvailable(ritual, RitualVersion.DISCENTE, 1, 6, 4) == RitualVersion.VERDADEIRO, "Verdadeiro selectable");
        for (var block : new net.minecraft.world.level.block.Block[]{Blocks.WHEAT, Blocks.POTATOES, Blocks.CARROTS, Blocks.BEETROOTS}) {
            var crop = (CropBlock) block;
            var mature = TemporalLeapRitual.matureCrop(block.defaultBlockState());
            check(mature.equals(crop.getStateForAge(crop.getMaxAge())), "Correct crop maximum");
            check(TemporalLeapRitual.matureCrop(mature).equals(mature), "Mature crops are unchanged");
        }
        check(TemporalLeapRitual.matureCrop(Blocks.NETHER_WART.defaultBlockState()).getValue(NetherWartBlock.AGE) == 3, "Nether wart");
        check(TemporalLeapRitual.matureCrop(Blocks.COCOA.defaultBlockState()).getValue(CocoaBlock.AGE) == 2, "Cocoa");
        check(TemporalLeapRitual.matureCrop(Blocks.SWEET_BERRY_BUSH.defaultBlockState()).getValue(SweetBerryBushBlock.AGE) == 3, "Berries");
        check(TemporalLeapRitual.matureCrop(Blocks.MELON_STEM.defaultBlockState()).getValue(StemBlock.AGE) == 7, "Stems");
        check(TemporalLeapRitual.matureCrop(Blocks.TORCHFLOWER_CROP.defaultBlockState()).is(Blocks.TORCHFLOWER), "Torchflower final block");
        check(TemporalLeapRitual.matureCrop(Blocks.STONE.defaultBlockState()).is(Blocks.STONE), "Other blocks unchanged");
        burn = AbstractFurnaceBlockEntity.class.getDeclaredMethod("burn", RegistryAccess.class, Recipe.class, NonNullList.class, int.class);
        burn.setAccessible(true);
        var recipe = new SmeltingRecipe(new ResourceLocation("test", "iron"), "", CookingBookCategory.MISC,
                Ingredient.of(Items.IRON_ORE), new ItemStack(Items.IRON_INGOT), 0.7F, 200);
        var inventory = NonNullList.withSize(3, ItemStack.EMPTY);
        inventory.set(0, new ItemStack(Items.IRON_ORE, 64));
        inventory.set(1, new ItemStack(Items.COAL, 3));
        var recorded = new AtomicInteger();
        check(finish(inventory, recipe, recorded) == 64, "Entire input stack cooked");
        check(inventory.get(0).isEmpty() && inventory.get(2).getCount() == 64 && recorded.get() == 64, "Input consumed and recipe XP recorded");
        check(inventory.get(1).getCount() == 3 && finish(inventory, recipe, recorded) == 0, "No extra fuel consumed or duplicated output");
        inventory.set(0, new ItemStack(Items.IRON_ORE, 10));
        inventory.set(2, new ItemStack(Items.IRON_INGOT, 63));
        check(finish(inventory, recipe, new AtomicInteger()) == 1 && inventory.get(0).getCount() == 9
                && inventory.get(2).getCount() == 64, "Full outputs stop safely with ingredients preserved");
        inventory.set(2, new ItemStack(Items.GOLD_INGOT));
        check(finish(inventory, recipe, new AtomicInteger()) == 0 && inventory.get(0).getCount() == 9, "Incompatible output preserved");
        var attempts = new AtomicInteger();
        check(TemporalCookingBatch.finish(Integer.MAX_VALUE, () -> { attempts.incrementAndGet(); return true; }, () -> {}) == 64
                && attempts.get() == 64, "Work remains bounded even with invalid oversized stacks");
        System.out.println("PASS: three versions, exact areas, circle gates, crops and vanilla cooking without duplication");
    }
    private static int finish(NonNullList<ItemStack> inventory, Recipe<?> recipe, AtomicInteger recorded) {
        return TemporalCookingBatch.finish(inventory.get(0).getCount(), () -> {
            try { return (boolean) burn.invoke(null, RegistryAccess.EMPTY, recipe, inventory, 64); }
            catch (ReflectiveOperationException error) { throw new RuntimeException(error); }
        }, recorded::incrementAndGet);
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
