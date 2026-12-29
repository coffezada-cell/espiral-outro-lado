package dev.espiral.arsenal.menu;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.item.RitualPaperItem;
import dev.espiral.arsenal.item.SkillPaperItem;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.ProgressionManager;
import dev.espiral.arsenal.system.SkillManager;
import dev.espiral.arsenal.system.RitualManager;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class PlayerLinkedContainer extends SimpleContainer {
    public enum Type { SKILLS, RITUALS, MODIFICATIONS, MELEE_MODIFICATIONS, CURSES }

    private final ServerPlayer player;
    private final Type type;
    private final int unlockedSlots;
    private boolean loading = true;

    public PlayerLinkedContainer(ServerPlayer player, Type type) {
        super(9);
        this.player = player;
        this.type = type;
        this.unlockedSlots = type == Type.SKILLS ? SkillManager.slots(player) : ProgressionManager.ritualSlots(player);
        List<String> ids = type == Type.SKILLS ? SkillManager.activeIds(player)
                : ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.ACTIVE_RITUALS);
        for (int slot = 0; slot < unlockedSlots && slot < ids.size(); slot++) {
            ItemStack stack = itemFor(ids.get(slot));
            if (!stack.isEmpty()) setItem(slot, stack);
        }
        for (int slot = unlockedSlots; slot < 9; slot++) {
            ItemStack barrier = new ItemStack(ModItems.LOCKED_SLOT);
            barrier.setHoverName(Component.translatable("menu.espiral_arsenal.locked_slot"));
            setItem(slot, barrier);
        }
        loading = false;
    }

    public int unlockedSlots() { return unlockedSlots; }
    public Type type() { return type; }

    public void loadSelectedSkillPreset() {
        if (type != Type.SKILLS) return;
        loading = true;
        try {
            List<String> ids = SkillManager.activeIds(player);
            for (int slot = 0; slot < unlockedSlots; slot++)
                setItem(slot, slot < ids.size() ? itemFor(ids.get(slot)) : ItemStack.EMPTY);
        } finally {
            loading = false;
        }
    }

    public boolean accepts(ItemStack stack) {
        return type == Type.SKILLS ? stack.getItem() instanceof SkillPaperItem
                : stack.getItem() instanceof RitualPaperItem;
    }

    public boolean accepts(int targetSlot, ItemStack stack) {
        if (targetSlot < 0 || targetSlot >= unlockedSlots || !accepts(stack)) return false;
        String candidate = paperId(stack);
        if (candidate == null) return false;
        for (int slot = 0; slot < unlockedSlots; slot++) {
            if (slot != targetSlot && candidate.equals(paperId(getItem(slot)))) return false;
        }
        return true;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (loading) return;
        List<String> ids = new ArrayList<>();
        for (int slot = 0; slot < unlockedSlots; slot++) {
            ItemStack stack = getItem(slot);
            if (stack.getItem() instanceof SkillPaperItem paper) ids.add(paper.skill().id());
            if (stack.getItem() instanceof RitualPaperItem paper) ids.add(paper.ritual().id());
        }
        if (type == Type.SKILLS) SkillManager.save(player, ids);
        else RitualManager.save(player, ids);
    }

    private ItemStack itemFor(String id) {
        if (type == Type.SKILLS) {
            var skill = dev.espiral.arsenal.system.SkillDefinition.byId(id);
            return skill == null ? ItemStack.EMPTY : new ItemStack(ModItems.skillPaper(skill));
        }
        var ritual = dev.espiral.arsenal.system.RitualDefinition.byId(id);
        return ritual == null ? ItemStack.EMPTY : new ItemStack(ModItems.ritualPaper(ritual));
    }

    private static String paperId(ItemStack stack) {
        if (stack.getItem() instanceof SkillPaperItem paper) return "habilidade:" + paper.skill().id();
        if (stack.getItem() instanceof RitualPaperItem paper) return "ritual:" + paper.ritual().id();
        return null;
    }
}
