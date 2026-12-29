package dev.espiral.arsenal.client;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.registry.*;
import dev.espiral.arsenal.system.DailyQuests;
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

/** Hidden/muted integrated-server screenshots and real packet/UI checks at three GUI scales. */
public final class DailyClockClientProbe implements ClientModInitializer {
 int ticks,wait;volatile boolean prepared;volatile long serverRemaining;long initialRemaining;
 Path out=Path.of("/home/yuri/Documents/Codex/2026-08-25/car/outputs/testes-relogio-diarias");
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
   if(!prepared){if(ticks!=0)return;ticks=-1;
    var id=c.player.getUUID();var server=c.getSingleplayerServer();server.execute(()->{
     var p=server.getPlayerList().getPlayer(id);p.setGameMode(GameType.CREATIVE);
     p.serverLevel().setBlockAndUpdate(new BlockPos(0,139,0),Blocks.STONE.defaultBlockState());
     p.teleportTo(p.serverLevel(),.5,140,.5,0,0);
     ((AttachmentTarget)p).setAttached(ModAttachments.COMPLETED_NPC_INTRODUCTIONS,List.of("marcela","aaron"));
     var marcela=ModEntities.MARCELA.create(p.serverLevel());marcela.moveTo(1.5,140,1.5);p.serverLevel().addFreshEntity(marcela);
     marcela.select(p,0);prepared=true;ticks=0;
    });return;
   }
   ticks++;
   if(ticks==25){
    require(c.screen instanceof MerchantScreen,"Marcela shop");var menu=(net.minecraft.world.inventory.MerchantMenu)c.player.containerMenu;
    for(var item:List.of(ModItems.MELATONINA,ModItems.LISDEXANFETAMINA,ModItems.ANTIEMETICO))
     require(menu.getOffers().stream().anyMatch(o->o.getResult().is(item)&&o.getBaseCostA().getCount()==2),"client sees two-credit medicine prices");
    shot(c,"marcela-precos.png");c.player.closeContainer();
    var id=c.player.getUUID();var server=c.getSingleplayerServer();server.execute(()->{
     serverRemaining=DailyQuests.millisUntilNextCycle();
     dev.espiral.arsenal.network.ModNetworking.openDailyQuests(server.getPlayerList().getPlayer(id));
    });
   }
   if(ticks==40){
    require(c.screen instanceof DailyQuestScreen,"daily quest packet opened screen");
    var screen=(DailyQuestScreen)c.screen;initialRemaining=screen.remainingCycleMillis();
    require(initialRemaining>0&&initialRemaining<=serverRemaining&&serverRemaining-initialRemaining<5000,"server countdown synchronized");
    hover(c);
   }
   if(ticks==50){shot(c,"diarias-relogio-escala2.png");require(((DailyQuestScreen)c.screen).remainingCycleMillis()<initialRemaining,"countdown decreases");c.options.guiScale().set(1);c.resizeDisplay();hover(c);}
   if(ticks==60){shot(c,"diarias-relogio-escala1.png");c.options.guiScale().set(3);c.resizeDisplay();hover(c);}
   if(ticks==70){shot(c,"diarias-relogio-escala3.png");c.options.guiScale().set(2);c.resizeDisplay();
    c.setScreen(new DailyQuestScreen(List.of(new DailyQuestScreen.Entry("Teste: novo ciclo disponível",1,1)),0));hover(c);
   }
   if(ticks==80){
    require(((DailyQuestScreen)c.screen).remainingCycleMillis()==0,"expired timer clamped to zero");shot(c,"diarias-ciclo-renovado.png");
    Files.writeString(out.resolve("resultado.txt"),"PASS real Minecraft: Marcela medicine prices received as 2 credits, server-synchronized decreasing countdown, clock hover screenshots at GUI scales 1/2/3 and completed-cycle tooltip.");
    System.out.println("DAILY_CLOCK_CLIENT_PASS");c.stop();
   }
  }catch(Throwable e){e.printStackTrace();try{Files.writeString(out.resolve("resultado.txt"),"FAIL "+e);}catch(Exception ignored){}c.stop();}});
 }
 void hover(Minecraft c)throws Exception{
  var left=DailyQuestScreen.class.getDeclaredField("left");var top=DailyQuestScreen.class.getDeclaredField("top");var scale=DailyQuestScreen.class.getDeclaredField("scale");
  left.setAccessible(true);top.setAccessible(true);scale.setAccessible(true);
  double x=left.getInt(c.screen)+250*scale.getFloat(c.screen),y=top.getInt(c.screen)+59*scale.getFloat(c.screen);
  var fx=c.mouseHandler.getClass().getDeclaredField("xpos");var fy=c.mouseHandler.getClass().getDeclaredField("ypos");fx.setAccessible(true);fy.setAccessible(true);
  fx.setDouble(c.mouseHandler,x*c.getWindow().getScreenWidth()/c.getWindow().getGuiScaledWidth());
  fy.setDouble(c.mouseHandler,y*c.getWindow().getScreenHeight()/c.getWindow().getGuiScaledHeight());
 }
 void shot(Minecraft c,String name)throws Exception{try(var image=Screenshot.takeScreenshot(c.getMainRenderTarget())){image.writeToFile(out.resolve(name));}}
 void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
