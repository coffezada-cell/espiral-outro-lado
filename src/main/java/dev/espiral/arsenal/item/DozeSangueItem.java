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

public final class DozeSangueItem extends AimableFirearmItem {
    public DozeSangueItem(Properties properties) { super(properties); }

    static void fire(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean aiming = FirearmController.isAiming(player);
        boolean cartucheiro = SkillManager.has(player, SkillDefinition.SHELL_LOADER);
        double cone = (aiming ? 5.0D : 13.0D) * (cartucheiro ? 1.5D : 1.0D);
        FirearmController.maybeConsumeShotEffort(player);
        CombatHelper.coneShot(player, cartucheiro ? 15.0D : 13.0D,
                13.0F, cone, 0.22D,
                new DustParticleOptions(new Vector3f(0.72F, 0.02F, 0.025F), 0.78F), stack, aiming);
        int cooldown = WeaponData.adjustedCooldown(player, stack, 26);
        player.getCooldowns().addCooldown(stack.getItem(), cooldown);
        FirearmAnimationEvents.shot(player, stack, false, false, cooldown);
        player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                SoundSource.PLAYERS, 0.9F, 0.8F);
        ModNetworking.sendCameraRecoil(player, 4.4F, (player.getRandom().nextFloat() - 0.5F) * 1.8F);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        TooltipText.addWrapped(tooltip, "tooltip.espiral_arsenal.doze_sangue", ChatFormatting.GRAY);
        TooltipText.addWrapped(tooltip, "tooltip.espiral_arsenal.shotgun_effort", ChatFormatting.GRAY);
    }
}
