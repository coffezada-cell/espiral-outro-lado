package dev.espiral.arsenal.item;

import dev.espiral.arsenal.system.NexSystem;
import dev.espiral.arsenal.system.EffortManager;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.network.ModNetworking;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class ProgressionResetItem extends Item {
    public enum Kind { NEX, CLASS, TRANSCEND }

    private final Kind kind;

    public ProgressionResetItem(Kind kind) {
        super(new Properties().stacksTo(1));
        this.kind = kind;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(switch (kind) {
            case NEX -> "tooltip.espiral_arsenal.nex_reseter";
            case CLASS -> "tooltip.espiral_arsenal.class_reseter";
            case TRANSCEND -> "tooltip.espiral_arsenal.trancender_reseter";
        }));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!(user instanceof ServerPlayer player)) return InteractionResultHolder.pass(stack);

        if (kind == Kind.NEX) {
            if (NexSystem.nex(player) == 0
                    && ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.NEX_V2_KILL_FRACTION) == 0
                    && NexSystem.playerClass(player) == null
                    && NexSystem.affinity(player) == null
                    && ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.PARANORMAL_POWERS).isEmpty()
                    && ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.PERMANENT_SKILLS).isEmpty()
                    && ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.SKILL_SLOTS) == 2
                    && ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.RITUAL_SLOTS) == 2)
                return InteractionResultHolder.pass(stack);
            NexSystem.setNex(player, 0);
            NexSystem.setClassForTesting(player, null);
            NexSystem.setAffinityForTesting(player, null);
            ((AttachmentTarget) player).setAttached(ModAttachments.PARANORMAL_POWERS, List.of());
            ((AttachmentTarget) player).setAttached(ModAttachments.PERMANENT_SKILLS, List.of());
            EffortManager.set(player, EffortManager.getCurrent(player), EffortManager.getMax(player));
            ModNetworking.syncPowers(player);
            NexSystem.applyClassAttributes(player);
            AttachmentTarget data = (AttachmentTarget) player;
            data.setAttached(ModAttachments.SKILL_SLOTS, 2);
            data.setAttached(ModAttachments.RITUAL_SLOTS, 2);
            data.setAttached(ModAttachments.RITUAL_SLOT_OVERRIDE, -1);
            data.setAttached(ModAttachments.ACTIVE_SKILLS, List.of());
            data.setAttached(ModAttachments.SKILL_PRESETS, List.of());
            data.setAttached(ModAttachments.ACTIVE_RITUALS, List.of());
            ModNetworking.syncRituals(player);
            player.sendSystemMessage(Component.translatable("message.espiral_arsenal.nex_reset_item"));
        } else if (kind == Kind.CLASS) {
            if (NexSystem.playerClass(player) == null) return InteractionResultHolder.pass(stack);
            NexSystem.setClassForTesting(player, null);
            player.sendSystemMessage(Component.translatable("message.espiral_arsenal.class_reset_item"));
        } else {
            if (NexSystem.affinity(player) == null
                    && ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.PARANORMAL_POWERS).isEmpty()
                    && ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.PERMANENT_SKILLS).isEmpty())
                return InteractionResultHolder.pass(stack);
            NexSystem.setAffinityForTesting(player, null);
            ((AttachmentTarget) player).setAttached(ModAttachments.PARANORMAL_POWERS, List.of());
            ((AttachmentTarget) player).setAttached(ModAttachments.PERMANENT_SKILLS, List.of());
            EffortManager.set(player, EffortManager.getCurrent(player), EffortManager.getMax(player));
            ModNetworking.syncPowers(player);
            NexSystem.applyClassAttributes(player);
            ModNetworking.syncRituals(player);
            player.sendSystemMessage(Component.translatable("message.espiral_arsenal.transcend_reset_item"));
        }
        if (!player.isCreative()) stack.shrink(1);
        return InteractionResultHolder.consume(stack);
    }
}
