package dev.espiral.arsenal.item;

import dev.espiral.arsenal.registry.ModEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class KemiItem extends CommonFirearmItem {
    public KemiItem(Properties properties) {
        super(30.0F, 1024.0D, 40, 70, 4, CommonAmmoType.LONG,
                false, false, false, 5.2F, properties);
    }

    @Override
    protected int effortCostPerShot() {
        return 2;
    }

    @Override
    protected void onSuccessfulBulletHit(net.minecraft.server.level.ServerPlayer player,
                                         LivingEntity target, ItemStack stack) {
        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 200, 0,
                false, true, true));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 0,
                false, true, true));
        target.addEffect(new MobEffectInstance(ModEffects.DEBILITATED, 200, 0,
                false, true, true));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        TooltipText.addWrapped(tooltip, "tooltip.espiral_arsenal.kemi", ChatFormatting.DARK_PURPLE);
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
