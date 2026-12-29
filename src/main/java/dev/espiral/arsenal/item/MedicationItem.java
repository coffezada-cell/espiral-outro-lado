package dev.espiral.arsenal.item;

import dev.espiral.arsenal.system.AdrenalineManager;
import dev.espiral.arsenal.system.MedicationManager;
import dev.espiral.arsenal.system.ModDeathMessages;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import java.util.List;

public final class MedicationItem extends Item {
    public enum Kind {
        MELATONIN("melatonina", 10), LISDEXAMFETAMINE("lisdexanfetamina", 1), ANTIEMETIC("antiemetico", 4);
        final String id;
        final int uses;
        Kind(String id, int uses) { this.id = id; this.uses = uses; }
    }
    private final Kind kind;
    public MedicationItem(Kind kind) {
        super(new Properties().durability(kind.uses));
        this.kind = kind;
    }
    @Override public int getUseDuration(ItemStack stack) { return 10; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.BOW; }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!player.isAlive() || player.isSpectator()) return InteractionResultHolder.fail(player.getItemInHand(hand));
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }
    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (level.isClientSide || stack.isEmpty() || !(user instanceof ServerPlayer player)
                || !player.isAlive() || player.isSpectator()) return stack;
        if (!player.getAbilities().instabuild)
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(p.getUsedItemHand()));
        if (!AdrenalineManager.recordUse(player, ModDeathMessages.Cause.MEDICATION_OVERDOSE))
            MedicationManager.use(player, kind);
        return stack;
    }
    @Override public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        TooltipText.addWrapped(lines, "tooltip.espiral_arsenal." + kind.id, ChatFormatting.GRAY);
        TooltipText.addWrapped(lines, "tooltip.espiral_arsenal.medication_dependence", ChatFormatting.GRAY);
    }
}
