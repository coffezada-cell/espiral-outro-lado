package dev.espiral.arsenal.item;

import dev.espiral.arsenal.system.PunhalXMarks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;

public final class PunhalXItem extends BaseWeaponItem implements SkillItem {
    public PunhalXItem(Tier tier, int tierDamage, float attackSpeedModifier, Properties properties) {
        super(tier, tierDamage, attackSpeedModifier, properties,
                "tooltip.espiral_arsenal.punhal_x", true);
    }

    @Override
    public void activateSkill(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        PunhalXMarks.create(player);
    }
}
