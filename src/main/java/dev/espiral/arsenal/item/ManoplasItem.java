package dev.espiral.arsenal.item;

import dev.espiral.arsenal.system.EffortManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;

public final class ManoplasItem extends BaseWeaponItem implements SkillItem {
    public static final String EMPOWERED_UNTIL_TAG = "EspiralGauntletsEmpoweredUntil";
    private static final int ABILITY_DURATION_TICKS = 100;

    public ManoplasItem(Tier tier, int tierDamage, float attackSpeedModifier, Properties properties) {
        super(tier, tierDamage, attackSpeedModifier, properties, "tooltip.espiral_arsenal.manoplas");
    }

    @Override
    public void activateSkill(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        if (!GauntletController.isPairEquipped(player)) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.manoplas_requires_pair"), true);
            return;
        }
        if (!EffortManager.consumeWeaponSkill(player, 3)) return;

        long until = player.level().getGameTime() + ABILITY_DURATION_TICKS;
        player.getMainHandItem().getOrCreateTag().putLong(EMPOWERED_UNTIL_TAG, until);
        player.getOffhandItem().getOrCreateTag().putLong(EMPOWERED_UNTIL_TAG, until);
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    player.getX(), player.getY() + 1.0D, player.getZ(),
                    12, 0.38D, 0.45D, 0.38D, 0.07D);
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT,
                    SoundSource.PLAYERS, 0.8F, 1.45F);
        }
        player.displayClientMessage(Component.translatable(
                "message.espiral_arsenal.manoplas_empowered"), true);
    }

    public static float empoweredBonus(ItemStack stack, LivingEntity attacker) {
        if (!GauntletController.isPairEquipped(attacker)
                || !(stack.getItem() instanceof ManoplasItem) || stack.getTag() == null
                || stack.getTag().getLong(EMPOWERED_UNTIL_TAG) <= attacker.level().getGameTime()) {
            return 0.0F;
        }
        return 3.0F + attacker.getRandom().nextFloat() * 4.0F;
    }
}
