package dev.espiral.arsenal.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public interface SkillItem {
    void activateSkill(ServerPlayer player, InteractionHand hand, ItemStack stack);
}
