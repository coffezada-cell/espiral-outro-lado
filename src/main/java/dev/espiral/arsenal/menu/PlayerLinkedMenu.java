package dev.espiral.arsenal.menu;

import dev.espiral.arsenal.item.SkillPaperItem;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.registry.ModMenus;
import dev.espiral.arsenal.system.SkillManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class PlayerLinkedMenu extends AbstractContainerMenu {
    private dev.espiral.arsenal.entity.OrderNpcEntity npc;
    private final Container container;
    private final PlayerLinkedContainer linkedContainer;
    private final ContainerLevelAccess access;
    private final int initialSlots;
    private final ContainerData presetData;

    public PlayerLinkedMenu(int id, Inventory inventory, BlockPos pos, int initialSlots) {
        this(id, inventory, new SimpleContainer(9), null, initialSlots,
                ContainerLevelAccess.create(inventory.player.level(), pos));
    }

    public PlayerLinkedMenu(int id, Inventory inventory, PlayerLinkedContainer container,
                            Level level, BlockPos pos) {
        this(id, inventory, container, container, container.unlockedSlots(),
                ContainerLevelAccess.create(level, pos));
    }

    public static PlayerLinkedMenu forNpc(int id, Inventory inventory, PlayerLinkedContainer container,
                                          dev.espiral.arsenal.entity.OrderNpcEntity npc) {
        PlayerLinkedMenu menu = new PlayerLinkedMenu(id, inventory, container, container, container.unlockedSlots(), ContainerLevelAccess.NULL);
        menu.npc = npc;
        return menu;
    }

    private PlayerLinkedMenu(int id, Inventory inventory, Container container,
                             PlayerLinkedContainer linkedContainer, int initialSlots,
                             ContainerLevelAccess access) {
        super(ModMenus.SKILL_LOADOUT, id);
        this.container = container;
        this.linkedContainer = linkedContainer;
        this.initialSlots = Math.max(2, Math.min(8, initialSlots));
        this.access = access;
        this.presetData = linkedContainer == null ? new SimpleContainerData(1) : new ContainerData() {
            @Override public int get(int index) {
                return index == 0 && inventory.player instanceof ServerPlayer serverPlayer
                        ? SkillManager.activePreset(serverPlayer) : 0;
            }
            @Override public void set(int index, int value) { }
            @Override public int getCount() { return 1; }
        };
        addDataSlots(presetData);
        checkContainerSize(container, 9);
        container.startOpen(inventory.player);

        for (int slot = 0; slot < 9; slot++) {
            final int index = slot;
            int visibleSlots = Math.max(6, Math.min(8, unlockedSlots()));
            int x = slot < visibleSlots ? 34 - Math.max(0, visibleSlots - 6) * 9 + slot * 18 : -1000;
            int y = slot < visibleSlots ? 18 : -1000;
            addSlot(new Slot(container, slot, x, y) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return index < unlockedSlots() && accepts(index, stack);
                }
                @Override public boolean mayPickup(Player player) {
                    return index < unlockedSlots();
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 48 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 107));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot source = slots.get(index);
        if (!source.hasItem()) return ItemStack.EMPTY;
        ItemStack original = source.getItem();
        ItemStack copy = original.copy();
        if (index < 9) {
            if (!moveItemStackTo(original, 9, 45, true)) return ItemStack.EMPTY;
        } else {
            if (!(original.getItem() instanceof SkillPaperItem)
                    || !moveItemStackTo(original, 0, unlockedSlots(), false)) return ItemStack.EMPTY;
        }
        if (original.isEmpty()) source.set(ItemStack.EMPTY); else source.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        if (npc != null) return player.isAlive() && npc.isAlive() && npc.level() == player.level()
                && npc.kind() == dev.espiral.arsenal.entity.OrderNpcKind.AARON && player.distanceToSqr(npc) <= 64;
        return stillValid(access, player, ModBlocks.TRAINING_BENCH);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
        if (linkedContainer != null) linkedContainer.setChanged();
    }

    public int unlockedSlots() {
        if (linkedContainer != null) return linkedContainer.unlockedSlots();
        if (slots.size() < 9) return initialSlots;
        for (int slot = 0; slot < 9; slot++) {
            if (container.getItem(slot).is(ModItems.LOCKED_SLOT)) return slot;
        }
        return initialSlots;
    }

    public int activePreset() { return presetData.get(0); }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (linkedContainer == null || linkedContainer.type() != PlayerLinkedContainer.Type.SKILLS
                || !(player instanceof ServerPlayer serverPlayer)
                || buttonId < 0 || buttonId >= SkillManager.PRESET_COUNT) return false;
        if (SkillManager.activatePreset(serverPlayer, buttonId)) {
            linkedContainer.loadSelectedSkillPreset();
            broadcastChanges();
        }
        return true;
    }

    private boolean accepts(int targetSlot, ItemStack stack) {
        if (linkedContainer != null) return linkedContainer.accepts(targetSlot, stack);
        if (!(stack.getItem() instanceof SkillPaperItem paper)) return false;
        for (int slot = 0; slot < unlockedSlots(); slot++) {
            if (slot == targetSlot) continue;
            ItemStack present = container.getItem(slot);
            if (present.getItem() instanceof SkillPaperItem existing
                    && existing.skill() == paper.skill()) return false;
        }
        return true;
    }
}
