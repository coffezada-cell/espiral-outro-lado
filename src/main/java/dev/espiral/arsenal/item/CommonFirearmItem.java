package dev.espiral.arsenal.item;

/*
 * Base compartilhada pelas armas de fogo. Consulte esta classe para
 * carregadores, recarga e disparos antes de alterar uma arma individual.
 */

import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.combat.CombatHelper;
import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.network.FirearmAnimationEvents;
import dev.espiral.arsenal.system.WeaponData;
import dev.espiral.arsenal.system.ModificationType;
import dev.espiral.arsenal.system.EffortManager;
import dev.espiral.arsenal.system.SkillDefinition;
import dev.espiral.arsenal.system.SkillManager;
import dev.espiral.arsenal.system.NexSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;

public class CommonFirearmItem extends AimableFirearmItem {
    private static final String LOADED_AMMO_TAG = "EspiralLoadedAmmo";
    private static final String RELOAD_UNTIL_TAG = "EspiralReloadUntil";
    private static final String RELOAD_LAST_HELD_TAG = "EspiralReloadLastHeld";
    private static final String QUICK_RELOAD_TAG = "EspiralQuickReload";
    private static final String RELOAD_OWNER_TAG = "EspiralReloadOwner";

    private final float damage;
    private final double range;
    private final int shotIntervalTicks;
    private final int reloadTicks;
    private final int magazineSize;
    private final CommonAmmoType ammoType;
    private final boolean shotgun;
    private final boolean automatic;
    private final boolean incrementalReload;
    private final float recoil;
    @Nullable
    private final String descriptionKey;

    public CommonFirearmItem(float damage, double range, int shotIntervalTicks, int reloadTicks,
                             int magazineSize, CommonAmmoType ammoType, boolean shotgun,
                             boolean automatic, boolean incrementalReload,
                             float recoil, Properties properties) {
        this(damage, range, shotIntervalTicks, reloadTicks, magazineSize, ammoType, shotgun,
                automatic, incrementalReload, recoil, null, properties);
    }

    public CommonFirearmItem(float damage, double range, int shotIntervalTicks, int reloadTicks,
                             int magazineSize, CommonAmmoType ammoType, boolean shotgun,
                             boolean automatic, boolean incrementalReload,
                             float recoil, @Nullable String descriptionKey, Properties properties) {
        super(properties);
        this.damage = damage;
        this.range = range;
        this.shotIntervalTicks = shotIntervalTicks;
        this.reloadTicks = reloadTicks;
        this.magazineSize = magazineSize;
        this.ammoType = ammoType;
        this.shotgun = shotgun;
        this.automatic = automatic;
        this.incrementalReload = incrementalReload;
        this.recoil = recoil;
        this.descriptionKey = descriptionKey;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (level.isClientSide || !(entity instanceof ServerPlayer player) || !isReloading(stack)) return;
        long now = level.getGameTime();
        boolean sameOwner = stack.getOrCreateTag().hasUUID(RELOAD_OWNER_TAG)
                && stack.getOrCreateTag().getUUID(RELOAD_OWNER_TAG).equals(player.getUUID());
        long lastHeld = stack.getOrCreateTag().getLong(RELOAD_LAST_HELD_TAG);
        if (!selected || player.getMainHandItem() != stack || !sameOwner || now - lastHeld > 1L) {
            cancelReload(player, stack);
            return;
        }
        stack.getOrCreateTag().putLong(RELOAD_LAST_HELD_TAG, now);
        if (now < stack.getOrCreateTag().getLong(RELOAD_UNTIL_TAG)) return;
        finishReloadStep(player, stack);
    }

    public void fire(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        if (hand != InteractionHand.MAIN_HAND || player.getMainHandItem() != stack) return;
        if (isReloading(stack)) cancelReload(player, stack);
        if (player.getCooldowns().isOnCooldown(this)) return;

        int loaded = getLoadedAmmo(stack);
        if (loaded <= 0) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.common_gun_empty"), true);
            return;
        }
        int effortCost = effortCostPerShot();
        if (effortCost > 0 && !EffortManager.consume(player, effortCost)) return;

        long now = player.level().getGameTime();
        boolean aiming = FirearmController.isAiming(player);
        int rounds = roundsPerShot(stack, now, aiming);
        int pellets = pelletCount(stack, aiming);
        float shotDamage = shotDamage(stack, now, aiming) + WeaponAbility.damageBonus(stack, now);
        var modification = round(stack, 0);
        boolean consume = rounds > 1 || !NexSystem.saveAmmunition(player);
        DustParticleOptions tracer = new DustParticleOptions(new Vector3f(0.96F, 0.72F, 0.28F), 0.62F);
        double shotRange = shotRange(stack);
        double hipCone = 10.5D;
        double aimedCone = 7.5D;
        if (shotgun && SkillManager.has(player, SkillDefinition.SHELL_LOADER)) {
            shotRange += 2.0D;
            hipCone *= 1.5D;
            aimedCone *= 1.5D;
        }
        boolean split = rounds == 2 && shotgun && round(stack, 1) != modification;
        for (int i = 0; i < (split ? 2 : 1); i++) {
            var current = round(stack, i);
            try (var ammoEffects = new dev.espiral.arsenal.combat.AmmoShotEffects(current)) {
                if (shotgun) {
                    double cone = current == AmmoModification.SLUG ? 0 : aiming ? aimedCone : hipCone;
                    int count = split ? (current == AmmoModification.BIRDSHOT ? 16 : 8) : pellets;
                    float damage = split ? modifiedDamage(unmodifiedShotDamage(stack, now, aiming), current)
                            + WeaponAbility.damageBonus(stack, now) : shotDamage;
                    CombatHelper.coneShot(player, shotRange, damage, cone, 0.14D, tracer, stack, aiming, count);
                } else {
                    CombatHelper.bulletShot(player, shotRange, shotDamage, tracer, stack, aiming,
                            target -> onSuccessfulBulletHit(player, target, stack));
                }
            }
        }
        if (consume) {
            var queue = magazine(stack);
            for (int i = 0; i < rounds && !queue.isEmpty(); i++) queue.remove(0);
            saveMagazine(stack, queue);
        }
        if (stack.is(ModItems.RIFLE) || stack.is(ModItems.SNIPER))
            WeaponAbility.clearCharge(stack);
        int baseCadence = shotIntervalTicks(aiming);
        int cooldown = WeaponData.adjustedCooldown(player, stack, baseCadence);
        player.getCooldowns().addCooldown(this, cooldown);
        FirearmAnimationEvents.shot(player, stack, getLoadedAmmo(stack) == 0, rounds > 1, cooldown);
        playShotSound(player);
        ModNetworking.sendCameraRecoil(player, recoil,
                (player.getRandom().nextFloat() - 0.5F) * recoil * 0.34F);
        if (getLoadedAmmo(stack) == 0) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.common_gun_empty"), true);
        }
        onShotFired(player, hand, stack);
    }

    /** Runs exactly once per successful trigger pull, including when a power saves ammunition. */
    protected void onShotFired(ServerPlayer player, InteractionHand hand, ItemStack stack) {}

    public boolean beginReload(ServerPlayer player, ItemStack stack) {
        if (player.getMainHandItem() != stack || isReloading(stack) || getLoadedAmmo(stack) >= magazineSize(stack)
                || player.getCooldowns().isOnCooldown(this)) return false;
        if (!player.getAbilities().instabuild && countAmmo(player.getInventory(), stack) <= 0) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.common_gun_no_ammo",
                    Component.translatable(ammoType.translationKey())), true);
            return false;
        }
        player.stopUsingItem();
        long now = player.level().getGameTime();
        if (WeaponAbility.PISTOL.stacks(stack, now) > 0) {
            stack.getOrCreateTag().putBoolean(QUICK_RELOAD_TAG, true);
            WeaponAbility.clearCharge(stack);
        }
        stack.getOrCreateTag().putLong(RELOAD_UNTIL_TAG, now + reloadDuration(stack));
        stack.getOrCreateTag().putLong(RELOAD_LAST_HELD_TAG, now);
        stack.getOrCreateTag().putUUID(RELOAD_OWNER_TAG, player.getUUID());
        FirearmAnimationEvents.reload(player, stack, reloadDuration(stack));
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        player.level().playSound(null, player.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN,
                SoundSource.PLAYERS, 0.34F, shotgun ? 1.15F : 1.65F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_LOADING_START,
                SoundSource.PLAYERS, 0.24F, shotgun ? 0.82F : 1.35F);
        player.displayClientMessage(Component.translatable(incrementalReload
                        ? "message.espiral_arsenal.common_gun_reloading_round"
                        : "message.espiral_arsenal.common_gun_reloading",
                reloadSecondsText(stack)), true);
        return true;
    }

    private void finishReloadStep(ServerPlayer player, ItemStack stack) {
        int needed = magazineSize(stack) - getLoadedAmmo(stack);
        int requested = incrementalReload ? Math.min(1, needed) : needed;
        int supplied = consumeAmmo(player.getInventory(), stack, requested);
        if (supplied <= 0) {
            clearReloadState(player, stack);
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.common_gun_no_ammo",
                    Component.translatable(ammoType.translationKey())), true);
            syncInventory(player);
            return;
        }


        boolean hasMoreAmmo = player.getAbilities().instabuild
                || countAmmo(player.getInventory(), stack) > 0;
        if (incrementalReload && getLoadedAmmo(stack) < magazineSize(stack) && hasMoreAmmo) {
            long now = player.level().getGameTime();
            stack.getOrCreateTag().putLong(RELOAD_UNTIL_TAG, now + reloadTicks);
            stack.getOrCreateTag().putLong(RELOAD_LAST_HELD_TAG, now);
            player.level().playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_LOADING_MIDDLE,
                    SoundSource.PLAYERS, 0.28F, shotgun ? 0.82F : 1.28F);
            FirearmAnimationEvents.reload(player, stack, reloadTicks);
            syncInventory(player);
            return;
        }

        clearReloadState(player, stack);
        player.level().playSound(null, player.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE,
                SoundSource.PLAYERS, 0.48F, shotgun ? 0.92F : 1.48F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_LOADING_END,
                SoundSource.PLAYERS, 0.22F, shotgun ? 0.72F : 1.18F);
        player.displayClientMessage(Component.translatable(
                "message.espiral_arsenal.common_gun_loaded", getLoadedAmmo(stack), magazineSize(stack)), true);
        syncInventory(player);
    }

    private void cancelReload(ServerPlayer player, ItemStack stack) {
        clearReloadState(player, stack);
        syncInventory(player);
    }

    private static void clearReloadState(ServerPlayer player, ItemStack stack) {
        if (!stack.hasTag()) return;
        stack.getTag().remove(RELOAD_UNTIL_TAG);
        stack.getTag().remove(RELOAD_LAST_HELD_TAG);
        stack.getTag().remove(RELOAD_OWNER_TAG);
        stack.removeTagKey(QUICK_RELOAD_TAG);
        FirearmAnimationEvents.reload(player, stack, 0);
    }

    private static void syncInventory(ServerPlayer player) {
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    private void playShotSound(ServerPlayer player) {
        if (shotgun) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                    SoundSource.PLAYERS, 0.92F, 0.78F);
            player.level().playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST,
                    SoundSource.PLAYERS, 0.48F, 0.68F);
        } else if (range >= 100.0D) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                    SoundSource.PLAYERS, 1.0F, 0.64F);
            player.level().playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_SHOOT,
                    SoundSource.PLAYERS, 0.50F, 0.52F);
        } else if (automatic) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST,
                    SoundSource.PLAYERS, 0.66F, 1.42F);
            player.level().playSound(null, player.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE,
                    SoundSource.PLAYERS, 0.20F, 1.85F);
        } else if (magazineSize == 7) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                    SoundSource.PLAYERS, 0.72F, 1.05F);
            player.level().playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_SHOOT,
                    SoundSource.PLAYERS, 0.36F, 0.68F);
        } else if (range >= 30.0D) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST,
                    SoundSource.PLAYERS, 0.82F, 0.92F);
            player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                    SoundSource.PLAYERS, 0.26F, 1.22F);
        } else {
            player.level().playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST,
                    SoundSource.PLAYERS, 0.70F, 1.28F);
            player.level().playSound(null, player.blockPosition(), SoundEvents.DISPENSER_LAUNCH,
                    SoundSource.PLAYERS, 0.32F, 0.78F);
        }
    }

    private int countAmmo(Inventory inventory, ItemStack weapon) {
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack candidate = inventory.getItem(slot);
            if (ammoType.matches(candidate)) count += candidate.getCount();
        }
        return count;
    }

    // Store stable names in firing order. Legacy weapons start with one uniform load.
    private static final String QUEUE = "EspiralMagazine";
    private java.util.List<String> magazine(ItemStack stack) {
        var result = new java.util.ArrayList<String>();
        int count = getLoadedAmmo(stack);
        if (count == 0) return result;
        var saved = stack.getTag().getList(QUEUE, 8);
        var old = AmmoModification.get(stack);
        for (int i = 0; i < count; i++)
            result.add(i < saved.size() ? saved.getString(i) : old == null ? "" : old.name());
        return result;
    }

    private AmmoModification round(ItemStack stack, int index) {
        if (ammoType == CommonAmmoType.FLARE) return AmmoModification.SIGNAL;
        if (index == 0) return AmmoModification.get(stack);
        return AmmoModification.named(magazine(stack).get(index));
    }

    private void saveMagazine(ItemStack stack, java.util.List<String> rounds) {
        setLoadedAmmo(stack, rounds.size());
        stack.removeTagKey(AmmoModification.TAG);
        if (rounds.isEmpty()) {
            stack.removeTagKey(QUEUE);
            return;
        }
        var list = new net.minecraft.nbt.ListTag();
        for (String name : rounds) list.add(net.minecraft.nbt.StringTag.valueOf(name));
        stack.getOrCreateTag().put(QUEUE, list);
        var next = AmmoModification.named(rounds.get(0));
        if (next != null) next.apply(stack);
    }

    public ItemStack nextAmmoIcon(ItemStack stack) {
        var icon = new ItemStack(ammoType.item());
        var next = ammoType == CommonAmmoType.FLARE ? AmmoModification.SIGNAL : AmmoModification.get(stack);
        if (next != null) next.apply(icon);
        return icon;
    }

    private int consumeAmmo(Inventory inventory, ItemStack weapon, int amount) {
        var queue = magazine(weapon);
        boolean creative = inventory.player.getAbilities().instabuild;
        int remaining = amount;
        for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
            ItemStack candidate = inventory.getItem(slot);
            if (!ammoType.matches(candidate)) continue;
            int consumed = Math.min(remaining, candidate.getCount());
            var mod = AmmoModification.get(candidate);
            for (int i = 0; i < consumed; i++) queue.add(mod == null ? "" : mod.name());
            if (!creative) candidate.shrink(consumed);
            remaining -= consumed;
        }
        if (creative && remaining > 0) {
            String fill = ammoType == CommonAmmoType.FLARE ? "SIGNAL" : queue.isEmpty() ? "" : queue.get(queue.size()-1);
            for (int i = 0; i < remaining; i++) queue.add(fill);
            remaining = 0;
        }
        saveMagazine(weapon, queue);
        return amount - remaining;
    }

    public int getLoadedAmmo(ItemStack stack) {
        if (!stack.hasTag()) return 0;
        return Math.max(0, Math.min(magazineSize(stack),
                stack.getTag().getInt(LOADED_AMMO_TAG)));
    }

    protected void setLoadedAmmo(ItemStack stack, int amount) {
        stack.getOrCreateTag().putInt(LOADED_AMMO_TAG,
                Math.max(0, Math.min(magazineSize(stack), amount)));
    }

    public boolean isReloading(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains(RELOAD_UNTIL_TAG);
    }

    public int reloadAnimationUseTicksRemaining(ItemStack stack, long gameTime) {
        if (!isReloading(stack)) return getUseDuration(stack);
        long ticksLeft = Math.max(0L, stack.getTag().getLong(RELOAD_UNTIL_TAG) - gameTime);
        int duration = reloadDuration(stack);
        int elapsed = duration - (int) Math.min(duration, ticksLeft);
        return Math.max(1, getUseDuration(stack) - elapsed);
    }

    private boolean doubleShot(ItemStack stack, long now) {
        return WeaponAbility.REVOLVER.stacks(stack, now) > 0 && getLoadedAmmo(stack) >= 2;
    }

    public float baseShotDamage(ItemStack stack, long now) {
        return doubleShot(stack, now) ? 28.0F : damage;
    }

    public float shotDamage(ItemStack stack, long now, boolean aiming) {
        return modifiedDamage(unmodifiedShotDamage(stack, now, aiming), AmmoModification.get(stack));
    }

    private float modifiedDamage(float result, AmmoModification modification) {
        if (modification == AmmoModification.BIRDSHOT) return result * .5F;
        if (modification == AmmoModification.EXPLOSIVE) return result + 3;
        if (modification == AmmoModification.BLANK) return 0;
        return result;
    }

    protected float unmodifiedShotDamage(ItemStack stack, long now, boolean aiming) {
        return stack.is(ModItems.ASSAULT_RIFLE) && aiming ? 12.0F : baseShotDamage(stack, now);
    }

    public int shotIntervalTicks(boolean aiming) {
        return this == ModItems.ASSAULT_RIFLE && aiming ? 14 : shotIntervalTicks;
    }

    public int roundsPerShot(ItemStack stack, long now, boolean aiming) {
        return doubleShot(stack, now) ? 2 : 1;
    }

    public int pelletCount(ItemStack stack, boolean aiming) {
        return shotgun ? AmmoModification.get(stack) == AmmoModification.BIRDSHOT ? 14 : 7 : 0;
    }

    public int reloadDuration(ItemStack stack) {
        return stack.getTag() != null && (stack.getTag().getBoolean(QUICK_RELOAD_TAG)
                || WeaponAbility.PISTOL.stacks(stack, 0) > 0) ? 20 : reloadTicks;
    }

    public float damage() { return damage; }
    public double range() { return range; }
    public double shotRange(ItemStack stack) { return range; }
    public String rangeText(ItemStack stack) { return shotRange(stack) >= 100 ? "∞" : Integer.toString((int) shotRange(stack)); }
    public int shotIntervalTicks() { return shotIntervalTicks; }
    public int reloadTicks() { return reloadTicks; }
    public int magazineSize() { return magazineSize; }
    public int magazineSize(ItemStack stack) {
        return magazineSize + (WeaponData.has(stack, ModificationType.EXTENDED_MAGAZINE) ? 3 : 0);
    }
    public CommonAmmoType ammoType() { return ammoType; }
    public boolean automatic() { return automatic; }
    public boolean shotgun() { return shotgun; }
    public boolean incrementalReload() { return incrementalReload; }

    protected int effortCostPerShot() { return 0; }

    protected void onSuccessfulBulletHit(ServerPlayer player, LivingEntity target, ItemStack stack) {}

    public String shotIntervalSecondsText() { return secondsText(shotIntervalTicks); }
    public String reloadSecondsText(ItemStack stack) { return secondsText(reloadDuration(stack)); }
    public String rangeText() { return range >= 100.0D ? "∞" : Integer.toString((int) range); }

    private static String secondsText(int ticks) {
        double seconds = ticks / 20.0D;
        return Math.abs(seconds - Math.rint(seconds)) < 0.001D
                ? Integer.toString((int) seconds)
                : String.format(java.util.Locale.ROOT, "%.2f", seconds)
                .replaceAll("0+$", "").replace('.', ',');
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        if (getLoadedAmmo(stack) > 0 && AmmoModification.get(stack) != null)
            tooltip.add(Component.translatable(AmmoModification.get(stack).type().translationKey()).withStyle(ChatFormatting.GOLD));
        if (descriptionKey != null) {
            TooltipText.addWrapped(tooltip, descriptionKey, ChatFormatting.GRAY);
        }
        super.appendHoverText(stack, level, tooltip, flag);
    }

}
