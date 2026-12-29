package dev.espiral.arsenal.client;

import dev.espiral.arsenal.network.ModNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.Locale;

/** Only the current merchant window is tracked. World ticks match each NPC's actual restock clock. */
public final class ClientNpcShopCycle {
    private record Cycle(int containerId, long refreshTick) {}
    private static final ItemStack CLOCK = new ItemStack(Items.CLOCK);
    private static Cycle current;
    private ClientNpcShopCycle() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SYNC_NPC_SHOP_CYCLE,
                (client, handler, packet, sender) -> {
                    int id = packet.readVarInt();
                    long deadline = packet.readLong();
                    client.execute(() -> {
                        if (client.getConnection() == handler && client.player != null
                                && client.player.containerMenu instanceof MerchantMenu
                                && client.player.containerMenu.containerId == id)
                            current = new Cycle(id, deadline);
                    });
                });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (current != null && (client.player == null || client.level == null
                    || !(client.player.containerMenu instanceof MerchantMenu)
                    || client.player.containerMenu.containerId != current.containerId)) current = null;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> current = null);
    }

    public static boolean activeFor(int containerId) {
        return current != null && current.containerId == containerId;
    }

    public static void render(GuiGraphics graphics, int containerId, int left, int top, int width,
                              int mouseX, int mouseY) {
        Minecraft client = Minecraft.getInstance();
        if (!activeFor(containerId) || client.level == null) return;
        // Keep the icon above the window so long shop titles remain fully visible.
        int x = left + width / 2 - 8, y = Math.max(1, top - 20);
        graphics.renderItem(CLOCK, x, y);
        if (mouseX < x || mouseX >= x + 16 || mouseY < y || mouseY >= y + 16) return;
        Component tooltip;
        if (current.refreshTick < 0) tooltip = Component.translatable("gui.espiral_arsenal.shop_cycle_fixed");
        else {
            long seconds = (Math.max(0, current.refreshTick - client.level.getGameTime()) + 19) / 20;
            tooltip = seconds == 0 ? Component.translatable("gui.espiral_arsenal.shop_cycle_ready")
                    : Component.translatable("gui.espiral_arsenal.shop_cycle_remaining",
                            String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60));
        }
        graphics.renderTooltip(client.font, tooltip, mouseX, mouseY);
    }
}
