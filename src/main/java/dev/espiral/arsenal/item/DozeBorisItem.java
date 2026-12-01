package dev.espiral.arsenal.item;

import dev.espiral.arsenal.combat.CombatHelper;
import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.network.FirearmAnimationEvents;
import dev.espiral.arsenal.system.EffortManager;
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

public final class DozeBorisItem extends AimableFirearmItem {
    public DozeBorisItem(Properties properties) { super(properties); }

    static void fire(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Level level = player.level();
        boolean aiming = FirearmController.isAiming(player);
        boolean cartucheiro = SkillManager.has(player, SkillDefinition.SHELL_LOADER);
        double cone = (aiming ? 4.5D : 11.5D) * (cartucheiro ? 1.5D : 1.0D);
        FirearmController.maybeConsumeShotEffort(player);
        int hits = CombatHelper.coneShot(player, cartucheiro ? 18.0D : 16.0D,
                14.0F, cone, 0.18D,
                new DustParticleOptions(new Vector3f(1.0F, 0.20F, 0.06F), 0.74F), stack, aiming);
        if (hits > 0) {
            player.heal(hits * 2.0F);
            for (int i = 0; i < hits; i++) {
                if (level.random.nextFloat() < 0.05F) EffortManager.restore(player, 1);
            }
        }
        int cooldown = WeaponData.adjustedCooldown(player, stack, 30);
        player.getCooldowns().addCooldown(stack.getItem(), cooldown);
        FirearmAnimationEvents.shot(player, stack, false, false, cooldown);
        level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                SoundSource.PLAYERS, 0.75F, 1.25F);
        ModNetworking.sendCameraRecoil(player, 3.8F, (level.random.nextFloat() - 0.5F) * 1.4F);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        TooltipText.addWrapped(tooltip, "tooltip.espiral_arsenal.doze_boris", ChatFormatting.GRAY);
        TooltipText.addWrapped(tooltip, "tooltip.espiral_arsenal.shotgun_effort", ChatFormatting.GRAY);
    }
}
