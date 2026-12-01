package dev.espiral.arsenal.menu;

import dev.espiral.arsenal.entity.OrderNpcEntity;
import dev.espiral.arsenal.entity.OrderNpcKind;
import dev.espiral.arsenal.registry.ModMenus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public final class NpcDialogueMenu extends AbstractContainerMenu {
    private final int entityId;
    private final OrderNpcKind kind;
    private final boolean introduced;
    private final boolean missionAvailable;
    private final boolean trainingAvailable;
    private final boolean affinityAvailable;

    public NpcDialogueMenu(int id, Inventory inventory, int entityId, OrderNpcKind kind,
                           boolean introduced, boolean missionAvailable, boolean trainingAvailable,
                           boolean affinityAvailable) {
        super(ModMenus.NPC_DIALOGUE, id);
        this.entityId = entityId;
        this.kind = kind;
        this.introduced = introduced;
        this.missionAvailable = missionAvailable;
        this.trainingAvailable = trainingAvailable;
        this.affinityAvailable = affinityAvailable;
    }

    public OrderNpcKind kind() { return kind; }
    public boolean introduced() { return introduced; }
    public boolean missionAvailable() { return missionAvailable; }
    public boolean trainingAvailable() { return trainingAvailable; }
    public boolean affinityAvailable() { return affinityAvailable; }

    @Override
    public boolean stillValid(Player player) {
        Entity entity = player.level().getEntity(entityId);
        return entity instanceof OrderNpcEntity npc && npc.kind() == kind && npc.isAlive()
                && player.distanceToSqr(entity) <= 64.0D;
    }

    @Override
    public boolean clickMenuButton(Player player, int choice) {
        if (!(player instanceof ServerPlayer serverPlayer) || !stillValid(player)) return false;
        return ((OrderNpcEntity) player.level().getEntity(entityId)).select(serverPlayer, choice);
    }

    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
