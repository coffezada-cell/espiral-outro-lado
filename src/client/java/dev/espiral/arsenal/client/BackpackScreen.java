package dev.espiral.arsenal.client;

import dev.espiral.arsenal.menu.BackpackMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class BackpackScreen extends AbstractContainerScreen<BackpackMenu> {
    private static final ResourceLocation CHEST = new ResourceLocation("textures/gui/container/generic_54.png");
    public BackpackScreen(BackpackMenu menu, Inventory inventory, Component title) {
        super(menu,inventory,title);
        imageHeight = 114 + menu.rows * 18;
        inventoryLabelY = imageHeight - 94;
    }
    protected void renderBg(GuiGraphics g,float partial,int x,int y) {
        int h = 17 + menu.rows*18;
        g.blit(CHEST,leftPos,topPos,0,0,176,h);
        g.blit(CHEST,leftPos,topPos+h,0,126,176,96);
        for (int i=menu.capacity;i<menu.rows*9;i++) {
            int sx=leftPos+7+i%9*18, sy=topPos+17+i/9*18;
            g.fill(sx,sy,sx+18,sy+18,0xffc6c6c6);
        }
    }
    public void render(GuiGraphics g,int x,int y,float t) {
        renderBackground(g);
        super.render(g,x,y,t);
        renderTooltip(g,x,y);
    }
}
