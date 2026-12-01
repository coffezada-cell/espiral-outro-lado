package dev.espiral.arsenal.menu;

import dev.espiral.arsenal.item.RitualPaperItem;
import dev.espiral.arsenal.block.RitualBenchBlock;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.registry.ModMenus;
import dev.espiral.arsenal.system.ProgressionManager;
import dev.espiral.arsenal.system.NexSystem;
import dev.espiral.arsenal.system.RitualDefinition;
import dev.espiral.arsenal.system.RitualManager;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;

public final class RitualLibraryMenu extends AbstractContainerMenu {
    public static final int BASE_Y = 84;
    public static final int LIBRARY_PAGE_SIZE = 6;
    public static final int ACTIVE_SLOT_COUNT = 6;
    public static final int INPUT_SLOT = 0;
    public static final int LIBRARY_START = 1;
    public static final int ACTIVE_START = LIBRARY_START + LIBRARY_PAGE_SIZE;
    public static final int PLAYER_START = ACTIVE_START + ACTIVE_SLOT_COUNT;

    private final SimpleContainer input = new SimpleContainer(1);
    private final SimpleContainer libraryView = new SimpleContainer(LIBRARY_PAGE_SIZE);
    private final SimpleContainer activeView = new SimpleContainer(ACTIVE_SLOT_COUNT);
    private final ServerPlayer serverPlayer;
    private final DataSlot pageData = DataSlot.standalone();
    private final DataSlot activePageData = DataSlot.standalone();
    private final DataSlot learnedCountData = DataSlot.standalone();
    private final DataSlot unlockedCountData = DataSlot.standalone();
    private final DataSlot activeCountData = DataSlot.standalone();
    private final DataSlot sortModeData = DataSlot.standalone();
    private final DataSlot inactiveWarningData = DataSlot.standalone();
    private final DataSlot availableCircleData = DataSlot.standalone();
    private boolean absorbing;
    private boolean ritualsChanged;
    private final ContainerLevelAccess access;

    public RitualLibraryMenu(int syncId, Inventory inventory) {
        this(syncId, inventory, null, ContainerLevelAccess.NULL);
    }

    public RitualLibraryMenu(int syncId, Inventory inventory, ServerPlayer serverPlayer,
                             Level level, BlockPos pos) {
        this(syncId, inventory, serverPlayer, ContainerLevelAccess.create(level, pos));
    }

    private RitualLibraryMenu(int syncId, Inventory inventory, ServerPlayer serverPlayer,
                              ContainerLevelAccess access) {
        super(ModMenus.RITUAL_LIBRARY, syncId);
        this.serverPlayer = serverPlayer;
        this.access = access;

        addSlot(new Slot(input, 0, -1000, -1000) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof RitualPaperItem;
            }
        });

        for (int index = 0; index < LIBRARY_PAGE_SIZE; index++) {
            addSlot(new ReadOnlySlot(libraryView, index, 8, BASE_Y + 31 + index * 19));
        }
        for (int index = 0; index < ACTIVE_SLOT_COUNT; index++) {
            addSlot(new ReadOnlySlot(activeView, index, 276, BASE_Y + 31 + index * 19));
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9,
                        108 + column * 18, BASE_Y + 59 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 108 + column * 18, BASE_Y + 117));
        }

        addDataSlot(pageData);
        addDataSlot(activePageData);
        addDataSlot(learnedCountData);
        addDataSlot(unlockedCountData);
        addDataSlot(activeCountData);
        addDataSlot(sortModeData);
        addDataSlot(inactiveWarningData);
        addDataSlot(availableCircleData);
        if (serverPlayer != null) {
            refreshViews();
        }
    }

    public int page() {
        return pageData.get();
    }

    public int learnedCount() {
        return learnedCountData.get();
    }

    public int activePage() {
        return activePageData.get();
    }

    public int unlockedCount() {
        return unlockedCountData.get();
    }

    public int activeCount() {
        return activeCountData.get();
    }

    public int sortMode() { return sortModeData.get(); }

    public int inactiveWarning() { return inactiveWarningData.get(); }

    public int availableCircle() { return availableCircleData.get(); }

    public static int versionButtonId(RitualDefinition ritual, int direction) {
        return 5 + ritual.ordinal() * 2 + (direction > 0 ? 1 : 0);
    }

    public int pageCount() {
        return Math.max(1, (learnedCount() + LIBRARY_PAGE_SIZE - 1) / LIBRARY_PAGE_SIZE);
    }

    public int activePageCount() {
        return Math.max(1, (unlockedCount() + ACTIVE_SLOT_COUNT - 1) / ACTIVE_SLOT_COUNT);
    }

    @Override
    public void broadcastChanges() {
        if (serverPlayer != null) absorbInput();
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (serverPlayer == null || buttonId < 0) return false;
        if (buttonId >= 5) {
            int versionButton = buttonId - 5;
            RitualDefinition[] rituals = RitualDefinition.values();
            if (versionButton / 2 >= rituals.length) return false;
            RitualDefinition ritual = rituals[versionButton / 2];
            if (!RitualManager.learnedIds(serverPlayer).contains(ritual.id())
                    || !canChangeRituals()) return false;
            if (!RitualManager.changeVersion(serverPlayer, ritual,
                    versionButton % 2 == 0 ? -1 : 1)) return false;
            ritualsChanged = true;
            refreshViews();
            return true;
        }
        if (buttonId == 4) {
            sortModeData.set((sortModeData.get() + 1) % 3);
            pageData.set(0);
            refreshViews();
            return true;
        }
        boolean activeSide = buttonId >= 2;
        DataSlot pageSlot = activeSide ? activePageData : pageData;
        int pageCount = activeSide ? activePageCount() : pageCount();
        int requested = pageSlot.get() + ((buttonId & 1) == 0 ? -1 : 1);
        int clamped = Math.max(0, Math.min(requested, pageCount - 1));
        if (clamped != pageSlot.get()) pageSlot.set(clamped);
        refreshViews();
        return true;
    }

    @Override
    public void clicked(int slotId, int button, net.minecraft.world.inventory.ClickType clickType, Player player) {
        if (serverPlayer != null && slotId >= LIBRARY_START && slotId < ACTIVE_START) {
            int learnedIndex = page() * LIBRARY_PAGE_SIZE + slotId - LIBRARY_START;
            List<String> learned = orderedLearned();
            if (learnedIndex < learned.size() && canChangeRituals()) {
                RitualDefinition ritual = RitualDefinition.byId(learned.get(learnedIndex));
                boolean changed = button == 0 && clickType == net.minecraft.world.inventory.ClickType.PICKUP
                        && RitualManager.activateLearned(serverPlayer, learned.get(learnedIndex));
                if (changed) {
                    ritualsChanged = true;
                    refreshViews();
                }
            }
            return;
        }
        if (serverPlayer != null && slotId >= ACTIVE_START && slotId < PLAYER_START) {
            int activeIndex = activePage() * ACTIVE_SLOT_COUNT + slotId - ACTIVE_START;
            List<String> active = RitualManager.preparedIds(serverPlayer);
            if (activeIndex < active.size() && canChangeRituals()) {
                RitualDefinition ritual = RitualDefinition.byId(active.get(activeIndex));
                boolean changed = button == 0 && clickType == net.minecraft.world.inventory.ClickType.PICKUP
                        && RitualManager.deactivate(serverPlayer, active.get(activeIndex));
                if (changed) {
                    ritualsChanged = true;
                    refreshViews();
                }
            }
            return;
        }
        if (serverPlayer != null && slotId >= PLAYER_START && slotId < slots.size()) {
            ItemStack inventoryStack = slots.get(slotId).getItem();
            if (inventoryStack.getItem() instanceof RitualPaperItem paper
                    && RitualManager.learn(serverPlayer, paper.ritual())) {
                inventoryStack.shrink(1);
                slots.get(slotId).setChanged();
                refreshViews();
                return;
            }
        }
        super.clicked(slotId, button, clickType, player);
        if (serverPlayer != null && slotId == INPUT_SLOT) absorbInput();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot source = slots.get(index);
        if (!source.hasItem()) return ItemStack.EMPTY;
        ItemStack original = source.getItem();
        ItemStack copy = original.copy();

        if (index == INPUT_SLOT) {
            if (!moveItemStackTo(original, PLAYER_START, slots.size(), true)) return ItemStack.EMPTY;
        } else if (index >= PLAYER_START && original.getItem() instanceof RitualPaperItem paper) {
            if (serverPlayer == null || !RitualManager.learn(serverPlayer, paper.ritual())) return ItemStack.EMPTY;
            original.shrink(1);
            refreshViews();
        } else {
            return ItemStack.EMPTY;
        }

        if (original.isEmpty()) source.set(ItemStack.EMPTY); else source.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.RITUAL_BENCH);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (serverPlayer != null) {
            if (ritualsChanged) {
                ritualsChanged = false;
                access.execute((level, pos) -> {
                    if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                        RitualBenchBlock.deactivateCircle(serverLevel, pos);
                    }
                });
            }
            ItemStack remaining = input.removeItemNoUpdate(0);
            if (!remaining.isEmpty()) serverPlayer.getInventory().placeItemBackInInventory(remaining);
        }
    }

    private boolean canChangeRituals() {
        boolean active = access.evaluate((level, pos) -> {
            var state = level.getBlockState(pos);
            return state.is(ModBlocks.RITUAL_BENCH) && state.getValue(RitualBenchBlock.CIRCLE);
        }, false);
        if (!active) {
            inactiveWarningData.set((inactiveWarningData.get() + 1) & 0x7FFF);
            serverPlayer.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.ritual_bench_inactive"), true);
            broadcastChanges();
        }
        return active;
    }

    private void absorbInput() {
        if (absorbing) return;
        ItemStack stack = input.getItem(0);
        if (!(stack.getItem() instanceof RitualPaperItem paper)) return;
        absorbing = true;
        if (RitualManager.learn(serverPlayer, paper.ritual())) {
            stack.shrink(1);
            input.setItem(0, stack.isEmpty() ? ItemStack.EMPTY : stack);
            refreshViews();
        } else {
            ItemStack duplicate = input.removeItemNoUpdate(0);
            serverPlayer.getInventory().placeItemBackInInventory(duplicate);
        }
        absorbing = false;
    }

    private void refreshViews() {
        availableCircleData.set(NexSystem.availableCircle(serverPlayer));
        List<String> learned = orderedLearned();
        int pages = Math.max(1, (learned.size() + LIBRARY_PAGE_SIZE - 1) / LIBRARY_PAGE_SIZE);
        if (page() >= pages) pageData.set(pages - 1);
        learnedCountData.set(learned.size());
        unlockedCountData.set(ProgressionManager.ritualSlots(serverPlayer));

        for (int slot = 0; slot < LIBRARY_PAGE_SIZE; slot++) {
            int learnedIndex = page() * LIBRARY_PAGE_SIZE + slot;
            libraryView.setItem(slot, learnedIndex < learned.size()
                    ? paperFor(learned.get(learnedIndex)) : ItemStack.EMPTY);
        }

        List<String> active = RitualManager.preparedIds(serverPlayer);
        activeCountData.set(active.size());
        int activePages = Math.max(1,
                (unlockedCount() + ACTIVE_SLOT_COUNT - 1) / ACTIVE_SLOT_COUNT);
        if (activePage() >= activePages) activePageData.set(activePages - 1);
        for (int slot = 0; slot < ACTIVE_SLOT_COUNT; slot++) {
            int activeIndex = activePage() * ACTIVE_SLOT_COUNT + slot;
            if (activeIndex < active.size()) {
                activeView.setItem(slot, paperFor(active.get(activeIndex)));
            } else if (activeIndex >= unlockedCount()) {
                ItemStack locked = new ItemStack(ModItems.LOCKED_SLOT);
                locked.setHoverName(Component.translatable("menu.espiral_arsenal.locked_slot"));
                activeView.setItem(slot, locked);
            } else {
                activeView.setItem(slot, ItemStack.EMPTY);
            }
        }
        super.broadcastChanges();
    }

    private List<String> orderedLearned() {
        List<String> result = new ArrayList<>(RitualManager.learnedIds(serverPlayer));
        Comparator<String> byId = Comparator.comparing(id -> {
            RitualDefinition ritual = RitualDefinition.byId(id);
            return ritual == null ? id : ritual.sortKey();
        });
        if (sortMode() == 0) result.sort(byId);
        if (sortMode() == 1) {
            result.sort(Comparator.comparingInt((String id) -> {
                RitualDefinition ritual = RitualDefinition.byId(id);
                return ritual == null ? Integer.MAX_VALUE : ritual.element().ordinal();
            }).thenComparing(byId));
        } else if (sortMode() == 2) {
            result.sort(Comparator.comparingInt((String id) -> {
                RitualDefinition ritual = RitualDefinition.byId(id);
                return ritual == null ? Integer.MAX_VALUE : ritual.effortCost();
            }).thenComparing(byId));
        }
        return result;
    }

    private ItemStack paperFor(String id) {
        RitualDefinition ritual = RitualDefinition.byId(id);
        if (ritual == null) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(ModItems.ritualPaper(ritual));
        stack.getOrCreateTag().putInt("EspiralLibraryPapers", RitualManager.paperCount(serverPlayer, ritual));
        stack.getOrCreateTag().putInt("EspiralLibraryVersion",
                RitualManager.selectedVersion(serverPlayer, ritual).ordinal());
        return stack;
    }

    private static final class ReadOnlySlot extends Slot {
        private ReadOnlySlot(SimpleContainer container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }
}
