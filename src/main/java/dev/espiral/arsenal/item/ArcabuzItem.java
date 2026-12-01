package dev.espiral.arsenal.item;

import dev.espiral.arsenal.combat.CombatHelper;
import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.network.FirearmAnimationEvents;
import dev.espiral.arsenal.system.EffortManager;
import dev.espiral.arsenal.system.WeaponData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;

public final class ArcabuzItem extends AimableFirearmItem {
    public ArcabuzItem(Properties properties) {
        super(properties);
    }

    static void fire(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Level level = player.level();
        int damage = 4 + level.random.nextInt(22);
        boolean aiming = FirearmController.isAiming(player);
        CombatHelper.piercingAreaShot(player, aiming ? 15.0D : 7.0D, damage, aiming ? 0.55D : 1.15D, 0.24D,
                new DustParticleOptions(new Vector3f(0.72F, 0.18F, 0.92F), 0.82F), stack, aiming);
        if (level.random.nextFloat() < 0.12F) EffortManager.consume(player, 1);
        int cooldown = WeaponData.adjustedCooldown(player, stack, 25);
        player.getCooldowns().addCooldown(stack.getItem(), cooldown);
        FirearmAnimationEvents.shot(player, stack, false, false, cooldown);
        level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM,
                SoundSource.PLAYERS, 0.58F, 1.38F + level.random.nextFloat() * 0.12F);
        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT,
                SoundSource.PLAYERS, 0.46F, 0.54F + level.random.nextFloat() * 0.10F);
        ModNetworking.sendCameraRecoil(player, 3.4F, (level.random.nextFloat() - 0.5F) * 1.3F);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        TooltipText.addWrapped(tooltip, "tooltip.espiral_arsenal.arcabuz", ChatFormatting.GRAY);
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
