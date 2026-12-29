package dev.espiral.arsenal.client;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.OrderNpcEntity;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.mixin.client.ContainerScreenPositionAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import org.lwjgl.glfw.GLFW;
import java.nio.file.*;
import java.util.List;

public final class ShopClockClientProbe implements ClientModInitializer {
 int ticks,wait;volatile boolean prepared;OrderNpcEntity agatha,verissimo,marcela;
 Path out=Path.of("/home/yuri/Documents/Codex/2026-08-25/car/outputs/testes-relogios-lojas");
 public void onInitializeClient(){
  ClientLifecycleEvents.CLIENT_STARTED.register(c->{
   c.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0D);c.options.pauseOnLostFocus=false;
   c.options.guiScale().set(2);GLFW.glfwHideWindow(c.getWindow().getWindow());
   try{Files.createDirectories(out);}catch(Exception e){throw new RuntimeException(e);}
  });
  ClientTickEvents.END_CLIENT_TICK.register(c->{try{
   if(++wait>2400)throw new AssertionError("client timeout");
   if(c.player==null||c.level==null||c.getSingleplayerServer()==null)return;
   if(c.screen instanceof net.minecraft.client.gui.screens.PauseScreen)c.setScreen(null);
   if(!prepared){if(ticks!=0)return;ticks=-1;var id=c.player.getUUID();var s=c.getSingleplayerServer();
    s.execute(()->{
     var p=s.getPlayerList().getPlayer(id);p.setGameMode(GameType.CREATIVE);
     p.serverLevel().setBlockAndUpdate(new BlockPos(0,139,0),Blocks.STONE.defaultBlockState());p.teleportTo(p.serverLevel(),.5,140,.5,0,0);
     ((AttachmentTarget)p).setAttached(ModAttachments.COMPLETED_NPC_INTRODUCTIONS,List.of("agatha","verissimo","marcela"));
     agatha=ModEntities.AGATHA.create(p.serverLevel());agatha.moveTo(1.5,140,1.5);p.serverLevel().addFreshEntity(agatha);
     verissimo=ModEntities.VERISSIMO.create(p.serverLevel());verissimo.moveTo(-1.5,140,1.5);p.serverLevel().addFreshEntity(verissimo);
     marcela=ModEntities.MARCELA.create(p.serverLevel());marcela.moveTo(.5,140,2.5);p.serverLevel().addFreshEntity(marcela);
     agatha.select(p,0);prepared=true;ticks=0;
    });return;
   }
   ticks++;
   if(ticks==30){check(c);require(deadline()>c.level.getGameTime(),"Agatha ritual clock deadline");hover(c);}
   if(ticks==40){shot(c,"agatha-rituais-relogio.png");open(c,agatha,1);}
   if(ticks==55){check(c);require(deadline()<0,"fixed Agatha catalog status");hover(c);}
   if(ticks==65){shot(c,"agatha-itens-relogio.png");open(c,verissimo,1);}
   if(ticks==80){check(c);require(deadline()>c.level.getGameTime(),"Verissimo restock deadline");hover(c);}
   if(ticks==90){shot(c,"verissimo-relogio.png");c.options.guiScale().set(3);c.resizeDisplay();hover(c);}
   if(ticks==100){shot(c,"verissimo-relogio-escala3.png");c.options.guiScale().set(2);c.resizeDisplay();open(c,marcela,0);}
   if(ticks==115){
    require(c.screen instanceof MerchantScreen,"Marcela menu");require(!ClientNpcShopCycle.activeFor(c.player.containerMenu.containerId),"clock does not leak into another merchant");
    Files.writeString(out.resolve("resultado.txt"),"PASS real Minecraft: Agatha ritual countdown, fixed-item catalog tooltip, Verissimo countdown and GUI scale 3, no timer leaking to Marcela; muted hidden-window screenshots captured.");
    System.out.println("SHOP_CLOCK_CLIENT_PASS");c.stop();
   }
  }catch(Throwable e){e.printStackTrace();try{Files.writeString(out.resolve("resultado.txt"),"FAIL "+e);}catch(Exception ignored){}c.stop();}});
 }
 void open(Minecraft c,OrderNpcEntity npc,int shop){c.player.closeContainer();var id=c.player.getUUID();var s=c.getSingleplayerServer();s.execute(()->npc.select(s.getPlayerList().getPlayer(id),shop));}
 void check(Minecraft c){require(c.screen instanceof MerchantScreen&&ClientNpcShopCycle.activeFor(c.player.containerMenu.containerId),"shop-cycle packet and screen binding");}
 long deadline()throws Exception{var f=ClientNpcShopCycle.class.getDeclaredField("current");f.setAccessible(true);var state=f.get(null);var m=state.getClass().getDeclaredMethod("refreshTick");m.setAccessible(true);return (long)m.invoke(state);}
 void hover(Minecraft c)throws Exception{
  var pos=(ContainerScreenPositionAccessor)c.screen;
  double x=pos.espiral$getLeftPos()+276/2D,y=Math.max(1,pos.espiral$getTopPos()-20)+8;
  var fx=c.mouseHandler.getClass().getDeclaredField("xpos");var fy=c.mouseHandler.getClass().getDeclaredField("ypos");fx.setAccessible(true);fy.setAccessible(true);
  fx.setDouble(c.mouseHandler,x*c.getWindow().getScreenWidth()/c.getWindow().getGuiScaledWidth());fy.setDouble(c.mouseHandler,y*c.getWindow().getScreenHeight()/c.getWindow().getGuiScaledHeight());
 }
 void shot(Minecraft c,String name)throws Exception{try(var image=Screenshot.takeScreenshot(c.getMainRenderTarget())){image.writeToFile(out.resolve(name));}}
 void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
