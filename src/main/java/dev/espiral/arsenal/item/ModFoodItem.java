package dev.espiral.arsenal.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

public class ModFoodItem extends Item {
    private final String descriptionKey;
    private final boolean durable;
    private final UseAnim useAnimation;

    public ModFoodItem(Properties properties, String descriptionKey) {
        this(properties, descriptionKey, false, UseAnim.EAT);
    }

    public ModFoodItem(Properties properties, String descriptionKey, boolean durable) {
        this(properties, descriptionKey, durable, UseAnim.EAT);
    }

    public ModFoodItem(Properties properties, String descriptionKey, UseAnim useAnimation) {
        this(properties, descriptionKey, false, useAnimation);
    }

    public ModFoodItem(Properties properties, String descriptionKey, boolean durable, UseAnim useAnimation) {
        super(properties);
        this.descriptionKey = descriptionKey;
        this.durable = durable;
        this.useAnimation = useAnimation;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable(descriptionKey));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!durable) return super.finishUsingItem(stack, level, entity);
        if (entity instanceof Player player && !player.getAbilities().instabuild) {
            EquipmentSlot slot = player.getMainHandItem() == stack ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
            stack.hurtAndBreak(1, player, brokenSlot -> player.broadcastBreakEvent(slot));
        }
        return stack;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return useAnimation;
    }
}
