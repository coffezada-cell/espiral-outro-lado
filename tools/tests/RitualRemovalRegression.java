import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.RitualDefinition;
import dev.espiral.arsenal.system.RitualManager;
import dev.espiral.arsenal.system.WeaponData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.List;

public final class RitualRemovalRegression {
    public static void main(String[] args) {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        check(RitualManager.cooldownTicks(RitualDefinition.BLOOD_ARMOR) == 200, "10-second cooldown");
        check(RitualDefinition.byId("decadencia_maior") == null, "Removed ritual cannot be selected");
        check(RitualDefinition.byId("decadencia") == RitualDefinition.DECAY, "Basic Decadencia remains available");
        ItemStack weapon = new ItemStack(Items.IRON_SWORD);
        WeaponData.applyTemporaryWeaponEffect(weapon, ElementType.DEATH, 3, "greater_decay", 1000, List.of(), List.of());
        WeaponData.applyTemporaryWeaponEffect(weapon, ElementType.KNOWLEDGE, 3, "desolating", 1000, List.of(), List.of());
        check(WeaponData.temporaryWeaponEffects(weapon, 1).size() == 1, "Removed buff ignored immediately");
        check(WeaponData.secondaryTemporaryRitualBonus(weapon, 1) == 3, "Other ritual bonus preserved");
        WeaponData.clearExpiredTemporaryRitualElement(weapon, 1);
        check(!weapon.getTag().toString().contains("greater_decay"), "Retired buff cleaned from NBT");
        for (String prefix : List.of("EspiralTemporaryRitual", "EspiralSecondaryRitual")) {
            ItemStack legacy = new ItemStack(Items.IRON_SWORD);
            var tag = legacy.getOrCreateTag();
            tag.putString(prefix + "Element", "morte");
            tag.putLong(prefix.equals("EspiralTemporaryRitual") ? prefix + "ElementUntil" : prefix + "Until", 1000);
            tag.putFloat(prefix + "Bonus", 3);
            tag.putString(prefix + "Effect", "greater_decay");
            check(WeaponData.temporaryRitualBonus(legacy, 1) == 0
                    && WeaponData.secondaryTemporaryRitualBonus(legacy, 1) == 0, "Legacy buff has no effect");
            WeaponData.clearExpiredTemporaryRitualElement(legacy, 1);
            check(!legacy.hasTag() || !legacy.getTag().toString().contains("greater_decay"), "Legacy NBT cleaned");
        }
        System.out.println("PASS: cooldown, ritual removal, retained basic ritual and saved weapon cleanup");
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
