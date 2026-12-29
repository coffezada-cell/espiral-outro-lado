package dev.espiral.arsenal.menu;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.item.Protection;
import dev.espiral.arsenal.system.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import java.util.*;

/** Each equipped piece owns its contents. Skill pockets are separate and never migrate between pieces. */
public final class BackpackMenu extends AbstractContainerMenu {
    public static final String KEY = "EspiralPockets";
    private static final AttachmentType<CompoundTag> EXTRA = AttachmentRegistry.<CompoundTag>builder()
            .initializer(CompoundTag::new).persistent(CompoundTag.CODEC).copyOnDeath()
            .buildAndRegister(EspiralArsenal.id("pockets"));
    public static final MenuType<BackpackMenu> TYPE = Registry.register(BuiltInRegistries.MENU,
            EspiralArsenal.id("mochila"), new ExtendedScreenHandlerType<>((id, inv, buf) ->
                    new BackpackMenu(id, inv, buf.readVarInt(), null)));
    private record Pocket(ItemStack owner, String slot) {}
    private final List<Pocket> bindings;
    public final int rows, capacity;
    private static List<Pocket> layout(ServerPlayer player) {
        List<Pocket> list = new ArrayList<>();
        int equipped = 0;
        for (ItemStack piece : player.getArmorSlots()) {
            if (!(piece.getItem() instanceof ArmorItem)) continue;
            equipped++;
            var p = Protection.of(piece);
            int size = (p == null ? 0 : p.slots) + (WeaponData.has(piece, ModificationType.SPACIOUS) ? 2 : 0);
            for (int i=0; i<size; i++) list.add(new Pocket(piece, "p"+i));
        }
        if (SkillManager.has(player, SkillDefinition.ORGANIZED))
            for (int i=0; i<equipped; i++) list.add(new Pocket(null, "a"+i));
        if (SkillManager.has(player, SkillDefinition.WIDE_POCKETS))
            for (int i=0; i<3; i++) list.add(new Pocket(null, "b"+i));
        if (NexSystem.playerClass(player) == NexClass.ESPECIALISTA) {
            int bonus = NexSystem.nex(player) / 16;
            for (int i=0; i<bonus; i++) list.add(new Pocket(null, "n"+i));
        }
        return list;
    }

    public static void reconcile(ServerPlayer player) {
        var data = (AttachmentTarget)player;
        var old = data.getAttached(EXTRA);
        if (old == null || old.isEmpty()) return;
        var valid = layout(player);
        var next = old.copy();
        for (String key : old.getAllKeys()) {
            if (valid.contains(new Pocket(null, key))) continue;
            next.remove(key);
            player.drop(ItemStack.of(old.getCompound(key).copy()), false);
        }
        if (next.size() != old.size()) data.setAttached(EXTRA, next);
    }

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(EspiralArsenal.id("mochila"), (server, player, handler, buf, sender) ->
            server.execute(() -> {
                if (!player.isAlive() || player.isSpectator() || player.containerMenu != player.inventoryMenu) return;
                reconcile(player);
                var pockets = layout(player);
                player.openMenu(new ExtendedScreenHandlerFactory() {
                    public Component getDisplayName() { return Component.literal("Mochila (" + pockets.size() + " espaços)"); }
                    public void writeScreenOpeningData(ServerPlayer p, FriendlyByteBuf b) { b.writeVarInt(pockets.size()); }
                    public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
                        return new BackpackMenu(id, inv, pockets.size(), pockets);
                    }
                });
            }));
    }

    private BackpackMenu(int id, Inventory inv, int size, List<Pocket> pockets) {
        super(TYPE, id);
        bindings = pockets;
        capacity = size;
        rows = Math.max(1, (size+8)/9);
        var storage = new SimpleContainer(rows*9);
        for (int i=0; i<rows*9; i++) {
            boolean open = i < size;
            if (open && pockets != null) {
                var p = pockets.get(i);
                var nbt = p.owner == null ? ((AttachmentTarget)inv.player).getAttachedOrCreate(EXTRA) : p.owner.getTagElement(KEY);
                if (nbt != null && nbt.contains(p.slot)) storage.setItem(i, ItemStack.of(nbt.getCompound(p.slot).copy()));
            }
            addSlot(new Slot(storage,i,8+i%9*18,18+i/9*18) {
                public boolean isActive() { return open; }
                public boolean mayPickup(Player player) { return open && stillValid(player); }
                public boolean mayPlace(ItemStack stack) {
                    return open && stillValid(inv.player) && stack.getTagElement(KEY) == null
                            && stack.getItem().canFitInsideContainerItems() && !stack.is(Items.BUNDLE);
                }
            });
        }
        if (pockets != null) storage.addListener(container -> {
            if (!stillValid(inv.player)) return;
            var data = (AttachmentTarget)inv.player;
            var extra = new CompoundTag();
            for (int i=0;i<size;i++) {
                var p = pockets.get(i);
                var tag = p.owner == null ? extra : p.owner.getOrCreateTagElement(KEY);
                var stack = container.getItem(i);
                if (stack.isEmpty()) tag.remove(p.slot);
                else tag.put(p.slot, stack.save(new CompoundTag()));
                if (p.owner != null && tag.isEmpty()) p.owner.removeTagKey(KEY);
            }
            data.setAttached(EXTRA,extra);
            inv.setChanged();
        });
        for (int i=0;i<27;i++) addSlot(new Slot(inv,i+9,8+i%9*18,31+rows*18+i/9*18));
        for (int i=0;i<9;i++) addSlot(new Slot(inv,i,8+i*18,89+rows*18));
    }

    @Override public boolean stillValid(Player player) {
        return bindings == null || (player instanceof ServerPlayer sp && sp.isAlive() && layout(sp).equals(bindings));
    }

    @Override public ItemStack quickMoveStack(Player player,int index) {
        if (!stillValid(player) || index<0 || index>=slots.size()) return ItemStack.EMPTY;
        var slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var original = stack.copy();
        if (index < rows*9 ? !moveItemStackTo(stack,rows*9,slots.size(),true)
                : capacity==0 || !slots.get(0).mayPlace(stack) || !moveItemStackTo(stack,0,capacity,false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }
}
