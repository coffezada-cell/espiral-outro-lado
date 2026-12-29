package dev.espiral.arsenal.menu;

import dev.espiral.arsenal.item.ElementalFlaskItem;
import dev.espiral.arsenal.registry.ModMenus;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.system.CurseType;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.ModificationType;
import dev.espiral.arsenal.system.WeaponData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

public final class UpgradeBenchMenu extends AbstractContainerMenu {
    public enum Kind { MODIFICATION, MELEE_MODIFICATION, CURSE }

    public static final int WEAPON_SLOT = 0;
    public static final int CATALYST_SLOT = 1;
    public static final int FLASK_SLOT = 2;

    private final Kind kind;
    private boolean persistent;
    private final SimpleContainer inputs;
    private final int inputSlotCount;
    private final ContainerLevelAccess access;

    public UpgradeBenchMenu(int id, Inventory inventory, Kind kind) {
        this(id, inventory, kind, new SimpleContainer(3), ContainerLevelAccess.NULL);
    }

    public UpgradeBenchMenu(int id, Inventory inventory, Kind kind, Level level, BlockPos pos) {
        this(id, inventory, kind, storage(kind, level, pos), ContainerLevelAccess.create(level, pos));
        persistent = kind == Kind.CURSE && !level.isClientSide
                && level.getBlockEntity(pos) instanceof dev.espiral.arsenal.block.CurseBenchEntity;
    }

    private static SimpleContainer storage(Kind kind, Level level, BlockPos pos) {
        if (kind == Kind.CURSE && !level.isClientSide) {
            if (level.getBlockEntity(pos) instanceof dev.espiral.arsenal.block.CurseBenchEntity bench) return bench.items;
            if (level.getBlockState(pos).is(ModBlocks.CURSE_BENCH)) {
                var bench = new dev.espiral.arsenal.block.CurseBenchEntity(pos,level.getBlockState(pos));
                level.setBlockEntity(bench);
                return bench.items;
            }
        }
        return new SimpleContainer(3);
    }

    public UpgradeBenchMenu(int id, Inventory inventory, Kind kind, SimpleContainer inputs,
                            ContainerLevelAccess access) {
        super(menuType(kind), id);
        this.kind = kind;
        this.inputs = inputs;
        this.access = access;
        this.inputSlotCount = kind == Kind.CURSE ? 3 : 2;
        checkContainerSize(inputs, 3);
        inputs.startOpen(inventory.player);

        int weaponX = kind == Kind.CURSE ? 15 : 14;
        int weaponY = kind == Kind.CURSE ? 47 : 46;
        addSlot(new Slot(inputs, WEAPON_SLOT, weaponX, weaponY) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                if (kind == Kind.MELEE_MODIFICATION) return WeaponData.isMeleeWeapon(stack);
                if (UpgradeBenchMenu.this.kind == Kind.CURSE)
                    return WeaponData.isWeapon(stack)
                            || stack.getItem() instanceof net.minecraft.world.item.ArmorItem;
                return Arrays.stream(ModificationType.values())
                        .anyMatch(type -> WeaponData.isModificationTarget(stack, type));
            }

            @Override public int getMaxStackSize() { return 64; }
            @Override public int getMaxStackSize(ItemStack stack) {
                return dev.espiral.arsenal.item.AmmoModification.isAmmo(stack) ? 64 : 1;
            }
        });

        addSlot(new Slot(inputs, CATALYST_SLOT, kind == Kind.CURSE ? 34 : 34,
                kind == Kind.CURSE ? 47 : 46) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return switch (kind) {
                    case CURSE -> stack.is(ModItems.CURSED_PLATE);
                    case MELEE_MODIFICATION -> stack.is(ModItems.METAL_PLATE);
                    case MODIFICATION -> stack.is(ModItems.METAL_PLATE);
                };
            }
        });

        if (kind == Kind.CURSE) {
            addSlot(new Slot(inputs, FLASK_SLOT, 24, 25) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof ElementalFlaskItem flask
                            && flask.element() != ElementType.FEAR;
                }
            });
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9,
                        8 + column * 18, 83 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 141));
        }
    }

    private static MenuType<?> menuType(Kind kind) {
        return switch (kind) {
            case MODIFICATION -> ModMenus.MODIFICATION_BENCH;
            case MELEE_MODIFICATION -> ModMenus.MELEE_MODIFICATION_BENCH;
            case CURSE -> ModMenus.CURSE_BENCH;
        };
    }

    public Kind kind() { return kind; }

    public boolean isModificationBench() { return kind != Kind.CURSE; }

    public ItemStack weapon() { return inputs.getItem(WEAPON_SLOT); }

    public ItemStack catalyst() { return inputs.getItem(CATALYST_SLOT); }

    public ItemStack flask() {
        return kind == Kind.CURSE ? inputs.getItem(FLASK_SLOT) : ItemStack.EMPTY;
    }

    @Nullable
    public ElementType selectedElement() {
        return flask().getItem() instanceof ElementalFlaskItem elemental ? elemental.element() : null;
    }

    public List<CurseType> availableCurses() {
        ElementType element = selectedElement();
        if (element == null) return List.of();
        ItemStack target = weapon();
        return Arrays.stream(CurseType.values())
                .filter(type -> type.element() == element
                        && (target.isEmpty() || WeaponData.isCurseTarget(target, type)))
                .toList();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || !stillValid(player)) return false;
        boolean applied;
        if (isModificationBench()) {
            if (id < 0 || id >= ModificationType.values().length) return false;
            if (kind == Kind.MELEE_MODIFICATION && (!stillValid(player) || !WeaponData.isMeleeWeapon(weapon())))
                return false;
            applied = WeaponData.applyModification(
                    serverPlayer, inputs, WEAPON_SLOT, ModificationType.values()[id]);
        } else {
            if (id < 0 || id >= CurseType.values().length) return false;
            CurseType curse = CurseType.values()[id];
            if (selectedElement() != curse.element()) return false;
            applied = WeaponData.applyCurseFromBench(serverPlayer, weapon(), curse, inputs);
        }
        if (applied) {
            inputs.setChanged();
            slots.get(WEAPON_SLOT).setChanged();
            broadcastChanges();
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot source = slots.get(index);
        if (!source.hasItem()) return ItemStack.EMPTY;
        ItemStack original = source.getItem();
        ItemStack copy = original.copy();
        if (index < inputSlotCount) {
            if (!moveItemStackTo(original, inputSlotCount, slots.size(), true)) return ItemStack.EMPTY;
        } else if (slots.get(WEAPON_SLOT).mayPlace(original)) {
            if (!moveItemStackTo(original, WEAPON_SLOT, WEAPON_SLOT + 1, false)) return ItemStack.EMPTY;
        } else if (slots.get(CATALYST_SLOT).mayPlace(original)) {
            if (!moveItemStackTo(original, CATALYST_SLOT, CATALYST_SLOT + 1, false)) return ItemStack.EMPTY;
        } else if (kind == Kind.CURSE && slots.get(FLASK_SLOT).mayPlace(original)) {
            if (!moveItemStackTo(original, FLASK_SLOT, FLASK_SLOT + 1, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (original.isEmpty()) source.set(ItemStack.EMPTY); else source.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, expectedBlock(kind)) && (!persistent || access.evaluate((level,pos) ->
                level.getBlockEntity(pos) instanceof dev.espiral.arsenal.block.CurseBenchEntity bench && bench.items == inputs, false));
    }

    private static Block expectedBlock(Kind kind) {
        return switch (kind) {
            case MODIFICATION -> ModBlocks.MODIFICATION_BENCH;
            case MELEE_MODIFICATION -> ModBlocks.MELEE_MODIFICATION_BENCH;
            case CURSE -> ModBlocks.CURSE_BENCH;
        };
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        inputs.stopOpen(player);
        if (!persistent) clearContainer(player, inputs);
    }
}
