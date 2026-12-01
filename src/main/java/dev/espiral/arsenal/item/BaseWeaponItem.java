package dev.espiral.arsenal.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class BaseWeaponItem extends SwordItem {
    private final String descriptionKey;
    private final boolean losesDurability;

    public BaseWeaponItem(Tier tier, int tierDamage, float attackSpeedModifier, Properties properties, String descriptionKey) {
        this(tier, tierDamage, attackSpeedModifier, properties, descriptionKey, false);
    }

    public BaseWeaponItem(Tier tier, int tierDamage, float attackSpeedModifier, Properties properties,
                          String descriptionKey, boolean losesDurability) {
        super(tier, tierDamage, attackSpeedModifier, properties);
        this.descriptionKey = descriptionKey;
        this.losesDurability = losesDurability;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return losesDurability ? super.hurtEnemy(stack, target, attacker) : true;
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        return losesDurability ? super.mineBlock(stack, level, state, pos, miner) : true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (!descriptionKey.isEmpty()) TooltipText.addWrapped(tooltip, descriptionKey, ChatFormatting.GRAY);
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
