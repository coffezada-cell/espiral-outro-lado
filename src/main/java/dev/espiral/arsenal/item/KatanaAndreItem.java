package dev.espiral.arsenal.item;

import dev.espiral.arsenal.combat.CombatHelper;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.EffortManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;

public final class KatanaAndreItem extends BaseWeaponItem implements SkillItem {
    public KatanaAndreItem(Tier tier, int tierDamage, float speed, Properties properties) {
        super(tier, tierDamage, speed, properties, "tooltip.espiral_arsenal.katana_andre");
    }

    @Override
    public void activateSkill(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        if (!EffortManager.consumeWeaponSkill(player, 1)) {
            return;
        }

        ItemStack halberd = CombatHelper.copyAs(stack, ModItems.ALABARDA_ANDRE);
        halberd.getOrCreateTag().putLong(AlabardaAndreItem.RETURN_AT_TAG, player.level().getGameTime() + 3600L);
        halberd.getOrCreateTag().putLong(AlabardaAndreItem.NEXT_DRAIN_AT_TAG,
                player.level().getGameTime() + 40L);
        player.setItemInHand(hand, halberd);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS, 0.8F, 1.3F);
        player.displayClientMessage(Component.translatable("message.espiral_arsenal.katana_transformed"), true);
    }
}
