package dev.espiral.arsenal.item;

import dev.espiral.arsenal.entity.GrenadeProjectile;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

public final class GrenadeItem extends Item {
    public enum Kind { FRAG, GERMAN, FLASH, SMOKE, POISON, MOLOTOV }
    public final Kind kind;
    public GrenadeItem(Kind kind) { super(new Properties().stacksTo(16)); this.kind=kind; }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.BOW; }
    @Override public int getUseDuration(ItemStack stack) { return 72000; }

    @Override public void releaseUsing(ItemStack stack, Level level, net.minecraft.world.entity.LivingEntity user, int remaining) {
        if (!level.isClientSide && user instanceof Player player && !player.getCooldowns().isOnCooldown(this)) {
            float power = BowItem.getPowerForTime(getUseDuration(stack) - remaining);
            if (power < .1F || stack.isEmpty() || !player.isAlive()) return;
            var grenade=new GrenadeProjectile(player,level,stack);
            grenade.shootFromRotation(player,player.getXRot(),player.getYRot(),0,1.25F * power,.6F);
            if (!level.addFreshEntity(grenade)) return;
            level.playSound(null,player.blockPosition(),SoundEvents.SNOWBALL_THROW,SoundSource.PLAYERS,.8F,.65F);
            player.getCooldowns().addCooldown(this,15);
            if (!player.getAbilities().instabuild) stack.shrink(1);
        }
    }
}
