package dev.espiral.arsenal.item;

import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.BundleTooltip;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/** Bundle-style container restricted to credits. The count stays in one integer NBT field. */
public final class CreditWalletItem extends BundleItem {
    public static final int CAPACITY = 67_676_767;
    private static final String CREDIT_COUNT = "EspiralWalletCredits";

    public CreditWalletItem() {
        super(new Properties().stacksTo(1));
    }

    public static int credits(ItemStack wallet) {
        CompoundTag tag = wallet.getTag();
        return tag == null ? 0 : Math.max(0, Math.min(CAPACITY, tag.getInt(CREDIT_COUNT)));
    }

    private static void setCredits(ItemStack wallet, int count) {
        if (count <= 0) {
            CompoundTag tag = wallet.getTag();
            if (tag != null) {
                tag.remove(CREDIT_COUNT);
                if (tag.isEmpty()) wallet.setTag(null);
            }
        } else {
            wallet.getOrCreateTag().putInt(CREDIT_COUNT, Math.min(CAPACITY, count));
        }
    }

    private static int insert(ItemStack wallet, ItemStack incoming, int limit) {
        if (!incoming.is(ModItems.CREDITOS) || incoming.isEmpty()) return 0;
        int amount = Math.min(Math.min(incoming.getCount(), limit), CAPACITY - credits(wallet));
        if (amount > 0) {
            setCredits(wallet, credits(wallet) + amount);
            incoming.shrink(amount);
        }
        return amount;
    }

    private static ItemStack withdraw(ItemStack wallet) {
        int amount = Math.min(64, credits(wallet));
        if (amount == 0) return ItemStack.EMPTY;
        setCredits(wallet, credits(wallet) - amount);
        return new ItemStack(ModItems.CREDITOS, amount);
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack wallet, Slot slot, ClickAction action, Player player) {
        ItemStack inSlot = slot.getItem();
        if (inSlot.is(ModItems.CREDITOS)) {
            int moved = insert(wallet, inSlot, action == ClickAction.SECONDARY ? 1 : Integer.MAX_VALUE);
            if (moved > 0) slot.setChanged();
            return moved > 0;
        }
        if (action == ClickAction.SECONDARY && inSlot.isEmpty() && credits(wallet) > 0) {
            ItemStack taken = withdraw(wallet);
            if (slot.mayPlace(taken)) {
                slot.set(taken);
                return true;
            }
            setCredits(wallet, credits(wallet) + taken.getCount());
        }
        return false;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack wallet, ItemStack cursorStack, Slot slot,
                                            ClickAction action, Player player, SlotAccess cursor) {
        if (cursorStack.is(ModItems.CREDITOS)) {
            int moved = insert(wallet, cursorStack, action == ClickAction.SECONDARY ? 1 : Integer.MAX_VALUE);
            if (moved > 0) slot.setChanged();
            return true;
        }
        if (cursorStack.isEmpty() && action == ClickAction.SECONDARY && credits(wallet) > 0) {
            ItemStack taken = withdraw(wallet);
            if (cursor.set(taken)) {
                slot.setChanged();
                return true;
            }
            setCredits(wallet, credits(wallet) + taken.getCount());
        }
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack wallet = player.getItemInHand(hand);
        if (credits(wallet) == 0) return InteractionResultHolder.pass(wallet);
        if (!level.isClientSide) player.drop(withdraw(wallet), true);
        return InteractionResultHolder.sidedSuccess(wallet, level.isClientSide);
    }

    @Override public boolean isBarVisible(ItemStack wallet) { return credits(wallet) > 0; }
    @Override public int getBarWidth(ItemStack wallet) {
        return (int) Math.ceil(13.0D * credits(wallet) / CAPACITY);
    }
    @Override public int getBarColor(ItemStack wallet) { return 0xC9974D; }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack wallet) {
        int count = credits(wallet);
        if (count == 0) return Optional.empty();
        NonNullList<ItemStack> contents = NonNullList.create();
        contents.add(new ItemStack(ModItems.CREDITOS, Math.min(64, count)));
        return Optional.of(new BundleTooltip(contents, (int) Math.ceil(64.0D * count / CAPACITY)));
    }

    @Override
    public void appendHoverText(ItemStack wallet, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.espiral_arsenal.carteira", credits(wallet), CAPACITY));
    }
}
