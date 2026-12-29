package dev.espiral.arsenal.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public final class SignalFlareItem extends CommonFirearmItem {
    public SignalFlareItem(Properties properties) {
        super(26, 32, 20, 40, 1, CommonAmmoType.FLARE, false, false, false,
                2.8F, "tooltip.espiral_arsenal.sinalizador", properties);
    }

    @Override public int magazineSize(ItemStack stack) { return 1; }

    @Override protected void onSuccessfulBulletHit(ServerPlayer player, LivingEntity target, ItemStack stack) {
        player.serverLevel().sendParticles(ParticleTypes.FIREWORK, target.getX(), target.getY(.5),
                target.getZ(), 12, .2, .2, .2, .04);
        player.level().playSound(null, target.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST,
                SoundSource.PLAYERS, .7F, 1.2F);
    }
}
