package dev.espiral.arsenal.item;

import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.AdrenalineManager;
import dev.espiral.arsenal.system.ModDeathMessages;
import dev.espiral.arsenal.system.SkillDefinition;
import dev.espiral.arsenal.system.SkillManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class HealingItem extends Item {
    public enum Kind { BANDAGE, DIRTY_BANDAGE, MEDICAL_KIT, HEALING_AGENT, ADRENALINE }

    private final Kind kind;

    public HealingItem(Kind kind) {
        super(new Properties().stacksTo(64));
        this.kind = kind;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, level, lines, flag);
        if (kind == Kind.HEALING_AGENT) return;
        String key = BuiltInRegistries.ITEM.getKey(this).toLanguageKey("tooltip");
        TooltipText.addWrapped(lines, key, ChatFormatting.GRAY);
        if (kind == Kind.ADRENALINE) {
            TooltipText.addWrapped(lines, key + ".risk", ChatFormatting.GOLD);
        }
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return switch (kind) {
            case BANDAGE, DIRTY_BANDAGE, MEDICAL_KIT -> 32;
            case HEALING_AGENT -> 28;
            case ADRENALINE -> 10;
        };
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) return stack;
        boolean creative = player.getAbilities().instabuild;
        boolean paramedic = SkillManager.has(player, SkillDefinition.PARAMEDIC);
        if (!creative) stack.shrink(1);

        switch (kind) {
            case BANDAGE -> {
                player.heal(paramedic ? 12.0F : 6.0F);
                if (!creative) {
                    ItemStack dirty = new ItemStack(ModItems.BANDAGEM_SUJA);
                    if (stack.isEmpty()) return dirty;
                    if (!player.getInventory().add(dirty)) player.drop(dirty, false);
                }
            }
            case DIRTY_BANDAGE -> {
                if (!paramedic && player.getRandom().nextFloat() < 0.30F) {
                    player.hurt(ModDeathMessages.selfInflicted(player,
                            ModDeathMessages.Cause.DIRTY_BANDAGE), 4.0F);
                } else {
                    player.heal(4.0F);
                }
            }
            case MEDICAL_KIT -> player.heal(paramedic ? 18.0F : 9.0F);
            case HEALING_AGENT -> player.addEffect(new MobEffectInstance(
                    ModEffects.HEALING_OVER_TIME, paramedic ? 360 : 180, 0, false, true, true));
            case ADRENALINE -> {
                if (!AdrenalineManager.recordUse(player)) {
                    player.addEffect(new MobEffectInstance(
                            ModEffects.ADRENALINE_VITALITY, 400, 0, false, true, true));
                    player.heal(12.0F);
                }
            }
        }
        return stack;
    }

}
