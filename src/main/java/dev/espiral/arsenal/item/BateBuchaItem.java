package dev.espiral.arsenal.item;

import dev.espiral.arsenal.network.FirearmAnimationEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Powder is consumed only by the server, at the end of each loading step. */
public final class BateBuchaItem extends CommonFirearmItem {
    public static final int SAFE_POWDER = 8;
    public static final int MAX_POWDER = 12;
    public static final int PREPARE = 1, POUR = 2, RAM = 3;
    private static final String POWDER = "EspiralBuchaPowder";
    private static final String STAGE = "EspiralBuchaStage";
    private static final String END = "EspiralBuchaEnd";
    private static final String OWNER = "EspiralBuchaOwner";
    private static final String LAST = "EspiralBuchaLastHeld";
    private static final String HELD = "EspiralBuchaInputUntil";

    public BateBuchaItem(Properties properties) {
        super(7.5F, 14, 26, 32, 1, CommonAmmoType.POWDER, false, false, false,
                4.3F, "tooltip.espiral_arsenal.bate_bucha", properties.durability(100));
    }

    public int powder(ItemStack stack) {
        return stack.hasTag() ? Math.max(0, Math.min(MAX_POWDER, stack.getTag().getInt(POWDER))) : 0;
    }

    public int reloadStage(ItemStack stack) {
        return stack.hasTag() ? Math.max(0, Math.min(RAM, stack.getTag().getInt(STAGE))) : 0;
    }

    @Override public boolean isReloading(ItemStack stack) { return reloadStage(stack) != 0; }
    @Override public int magazineSize(ItemStack stack) { return 1; }
    @Override public double shotRange(ItemStack stack) { return 14 + 3 * powder(stack); }
    @Override public float baseShotDamage(ItemStack stack, long now) {
        return 7.5F + Math.max(0, powder(stack) - 1) * 2.5F;
    }

    public int durabilityPerShot(ItemStack stack) {
        return switch (powder(stack)) { case 9 -> 4; case 10 -> 16; case 11 -> 32; case 12 -> 100; default -> 1; };
    }

    public float overloadDamage(ItemStack stack) {
        int excess = powder(stack) - SAFE_POWDER;
        return excess > 0 ? 1 << excess : 0.0F;
    }
    @Override public int reloadDuration(ItemStack stack) {
        return switch (reloadStage(stack)) { case POUR -> 10; case RAM -> 40; default -> 32; };
    }

    @Override public int reloadAnimationUseTicksRemaining(ItemStack stack, long gameTime) {
        long remaining = stack.hasTag() ? stack.getTag().getLong(END) - gameTime : 0;
        return getUseDuration(stack) - (reloadDuration(stack) - (int) Math.max(0, Math.min(reloadDuration(stack), remaining)));
    }

    @Override public boolean beginReload(ServerPlayer player, ItemStack stack) {
        if (!player.isAlive() || player.isSpectator() || player.getMainHandItem() != stack
                || isReloading(stack) || getLoadedAmmo(stack) > 0 || player.getCooldowns().isOnCooldown(this)) return false;
        if (powder(stack) == 0 && !hasPowder(player)) return false;
        player.stopUsingItem();
        CompoundTag tag = stack.getOrCreateTag();
        tag.putUUID(OWNER, player.getUUID());
        tag.putLong(HELD, player.level().getGameTime() + 10);
        enterStage(player, stack, PREPARE);
        return true;
    }

    /** A heartbeat prevents a lost release packet from loading indefinitely. It never starts a reload. */
    public void reloadInput(ServerPlayer player, ItemStack stack, boolean held) {
        if (!isReloading(stack) || player.getMainHandItem() != stack || !ownedBy(player, stack)) return;
        stack.getOrCreateTag().putLong(HELD, held ? player.level().getGameTime() + 10 : Long.MIN_VALUE);
        if (!held && reloadStage(stack) == POUR && powder(stack) > 0) enterStage(player, stack, RAM);
    }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player) || !isReloading(stack)) return;
        long now = level.getGameTime();
        CompoundTag tag = stack.getOrCreateTag();
        if (!selected || player.getMainHandItem() != stack || !player.isAlive() || player.isSpectator()
                || !ownedBy(player, stack) || now - tag.getLong(LAST) > 1) {
            clearReload(player, stack);
            return;
        }
        tag.putLong(LAST, now);
        int stage = reloadStage(stack);
        if (stage == POUR && powder(stack) > 0 && tag.getLong(HELD) < now) {
            enterStage(player, stack, RAM);
            return;
        }
        if (now < tag.getLong(END)) return;
        if (stage == PREPARE) {
            enterStage(player, stack, powder(stack) == MAX_POWDER ? RAM : POUR);
        } else if (stage == POUR) {
            if (consumePowder(player)) {
                tag.putInt(POWDER, powder(stack) + 1);
                boolean more = tag.getLong(HELD) >= now && powder(stack) < MAX_POWDER && hasPowder(player);
                enterStage(player, stack, more ? POUR : RAM);
            } else if (powder(stack) > 0) enterStage(player, stack, RAM);
            else clearReload(player, stack);
        } else if (stage == RAM) {
            setLoadedAmmo(stack, powder(stack) > 0 ? 1 : 0);
            clearReload(player, stack);
            level.playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_LOADING_END,
                    SoundSource.PLAYERS, .5F, .7F);
        }
    }

    @Override public void fire(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        if (isReloading(stack)) return;
        super.fire(player, hand, stack);
    }

    @Override protected void onShotFired(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        int wear = durabilityPerShot(stack);
        float recoilDamage = overloadDamage(stack);
        if (getLoadedAmmo(stack) == 0) stack.removeTagKey(POWDER);
        stack.hurtAndBreak(wear, player, owner -> owner.broadcastBreakEvent(hand));
        if (recoilDamage > 0.0F) {
            player.hurt(player.damageSources().explosion(null, null), recoilDamage);
            player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                    SoundSource.PLAYERS, .7F, 1.2F);
        }
        sync(player);
    }

    private boolean ownedBy(ServerPlayer player, ItemStack stack) {
        return stack.hasTag() && stack.getTag().hasUUID(OWNER)
                && stack.getTag().getUUID(OWNER).equals(player.getUUID());
    }

    private void enterStage(ServerPlayer player, ItemStack stack, int stage) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putInt(STAGE, stage);
        tag.putLong(LAST, player.level().getGameTime());
        tag.putLong(END, player.level().getGameTime() + reloadDuration(stack));
        FirearmAnimationEvents.reload(player, stack, reloadDuration(stack));
        player.level().playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_LOADING_MIDDLE,
                SoundSource.PLAYERS, .35F, stage == RAM ? .65F : 1.15F);
        sync(player);
    }

    private void clearReload(ServerPlayer player, ItemStack stack) {
        for (String key : new String[]{STAGE, END, OWNER, LAST, HELD}) stack.removeTagKey(key);
        FirearmAnimationEvents.reload(player, stack, 0);
        sync(player);
    }

    private boolean hasPowder(ServerPlayer player) {
        return player.getAbilities().instabuild || player.getInventory().countItem(Items.GUNPOWDER) > 0;
    }

    private boolean consumePowder(ServerPlayer player) {
        if (player.getAbilities().instabuild) return true;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack ammo = player.getInventory().getItem(slot);
            if (ammo.is(Items.GUNPOWDER)) { ammo.shrink(1); return true; }
        }
        return false;
    }

    private static void sync(ServerPlayer player) {
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }
}
