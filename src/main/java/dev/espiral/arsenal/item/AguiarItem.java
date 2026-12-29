package dev.espiral.arsenal.item;

import dev.espiral.arsenal.entity.AguiarProjectile;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.DamageSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class AguiarItem extends BaseWeaponItem {
    public static final float THROW_DAMAGE = 16.0F;
    public static final int ROPE_DURABILITY = 32;
    private static final int MIN_CHARGE_TICKS = 10;

    public AguiarItem(Tier tier, int tierDamage, float speed, Properties properties) {
        this(tier, tierDamage, speed, properties, "tooltip.espiral_arsenal.aguiar");
    }

    public AguiarItem(Tier tier, int tierDamage, float speed, Properties properties, String tooltipKey) {
        super(tier, tierDamage, speed, properties, tooltipKey);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_AXE) ? Tiers.GOLD.getSpeed() : super.getDestroySpeed(stack, state);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        tryBleed(target, attacker.level().random.nextFloat());
        boolean hit = super.hurtEnemy(stack, target, attacker);
        wearRopeInHand(stack, attacker);
        return hit;
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        boolean mined = super.mineBlock(stack, level, state, pos, miner);
        if (state.getDestroySpeed(level, pos) != 0.0F) wearRopeInHand(stack, miner);
        return mined;
    }

    private static void wearRopeInHand(ItemStack stack, LivingEntity user) {
        if (!stack.is(ModItems.AGUIAR_COM_CORDA) || user.level().isClientSide
                || !(user instanceof Player player) || player.getAbilities().instabuild) return;
        stack.setDamageValue(Math.min(ROPE_DURABILITY, stack.getDamageValue() + 1));
        if (stack.getDamageValue() < ROPE_DURABILITY) return;
        ItemStack untethered = untetheredCopy(stack);
        if (player.getMainHandItem() == stack) player.setItemInHand(InteractionHand.MAIN_HAND, untethered);
        else if (player.getOffhandItem() == stack) player.setItemInHand(InteractionHand.OFF_HAND, untethered);
    }

    public static ItemStack untetheredCopy(ItemStack stack) {
        ItemStack axe = new ItemStack(ModItems.AGUIAR);
        if (stack.hasTag()) {
            axe.setTag(stack.getTag().copy());
            axe.removeTagKey("Damage");
        }
        return axe;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(held);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeLeft) {
        if (level.isClientSide || !(living instanceof ServerPlayer player)
                || stack.isEmpty() || getUseDuration(stack) - timeLeft < MIN_CHARGE_TICKS) return;

        AguiarProjectile projectile = new AguiarProjectile(ModEntities.AGUIAR_PROJECTILE, player, level);
        ItemStack thrown = stack.copy();
        thrown.setCount(1);
        if (thrown.is(ModItems.AGUIAR_COM_CORDA) && !player.getAbilities().instabuild)
            thrown.setDamageValue(Math.min(ROPE_DURABILITY, thrown.getDamageValue() + 1));
        projectile.setItem(thrown);
        projectile.setCreativeThrow(player.getAbilities().instabuild);
        projectile.setThrownHand(player.getUsedItemHand());
        projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 2.25F, 0.6F);
        if (!level.addFreshEntity(projectile)) return;

        DamageSystem.onWeaponAttack(player, stack);
        if (!player.getAbilities().instabuild) stack.shrink(1);
        level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW,
                SoundSource.PLAYERS, 1.0F, 1.1F);
        player.swing(player.getUsedItemHand(), true);
    }

    public static void tryBleed(LivingEntity target, float roll) {
        if (roll < 0.30F) {
            target.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 100, 0));
        }
    }
}
