package dev.espiral.arsenal.item;

import dev.espiral.arsenal.combat.CombatHelper;
import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.network.FirearmAnimationEvents;
import dev.espiral.arsenal.system.WeaponData;
import dev.espiral.arsenal.system.SkillDefinition;
import dev.espiral.arsenal.system.SkillManager;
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

public final class DozeAlheiaItem extends AimableFirearmItem {
    public DozeAlheiaItem(Properties properties) {
        super(properties);
    }

    static void fire(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean aiming = FirearmController.isAiming(player);
        boolean cartucheiro = SkillManager.has(player, SkillDefinition.SHELL_LOADER);
        double width = (aiming ? 0.26D : 0.75D) * (cartucheiro ? 1.5D : 1.0D);
        FirearmController.maybeConsumeShotEffort(player);
        CombatHelper.piercingAreaShot(player, cartucheiro ? 22.0D : 20.0D,
                13.0F, width, 0.10D,
                new DustParticleOptions(new Vector3f(0.70F, 0.92F, 0.22F), 0.64F), stack, aiming);
        int cooldown = WeaponData.adjustedCooldown(player, stack, 26);
        player.getCooldowns().addCooldown(stack.getItem(), cooldown);
        FirearmAnimationEvents.shot(player, stack, false, false, cooldown);
        player.level().playSound(null, player.blockPosition(), SoundEvents.END_PORTAL_FRAME_FILL,
                SoundSource.PLAYERS, 0.72F, 1.42F + player.getRandom().nextFloat() * 0.12F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 0.48F, 0.58F + player.getRandom().nextFloat() * 0.10F);
        ModNetworking.sendCameraRecoil(player, 2.5F, (player.getRandom().nextFloat() - 0.5F) * 0.8F);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        TooltipText.addWrapped(tooltip, "tooltip.espiral_arsenal.doze_alheia", ChatFormatting.GRAY);
        TooltipText.addWrapped(tooltip, "tooltip.espiral_arsenal.shotgun_effort", ChatFormatting.GRAY);
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
