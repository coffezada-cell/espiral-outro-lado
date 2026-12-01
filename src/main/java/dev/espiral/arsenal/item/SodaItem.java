package dev.espiral.arsenal.item;

import dev.espiral.arsenal.system.EffortManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

public final class SodaItem extends ModFoodItem {
    public SodaItem(net.minecraft.world.item.Item.Properties properties, String descriptionKey) {
        super(properties, descriptionKey, UseAnim.DRINK);
    }
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof ServerPlayer player) {
            EffortManager.restore(player, 2);
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0));
        }
        return super.finishUsingItem(stack, level, entity);
    }
}
