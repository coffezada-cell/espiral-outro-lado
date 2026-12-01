package dev.espiral.arsenal.tests;

import dev.espiral.arsenal.client.*;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.OrderNpcEntity;
import dev.espiral.arsenal.menu.NpcDialogueMenu;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.system.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.lwjgl.glfw.GLFW;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Real client/menu/network integration in an isolated muted world; excluded from the JAR. */
public final class ClassSelectionClientProbe implements ClientModInitializer {
    final Path out=Path.of("/home/yuri/Documents/Codex/2026-08-25/car/outputs/testes-menu-classes");
    final Path frames=Path.of("/tmp/espiral-class-menu/frames");
    final NexClass[] choices=NexClass.values();
    int stage,ticks,index,videoFrame,frameTicks; long started=System.nanoTime();
    CompletableFuture<Void> action;volatile OrderNpcEntity npc;
    String report="";
    public void onInitializeClient(){
        ClientLifecycleEvents.CLIENT_STARTED.register(c->{
            c.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0D);c.options.pauseOnLostFocus=false;
            GLFW.glfwHideWindow(c.getWindow().getWindow());
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(stage==99)return;
            try {
                if(System.nanoTime()-started>300_000_000_000L)throw new AssertionError("timeout stage "+stage);
                if(c.player==null||c.level==null||c.getOverlay()!=null)return;
                if(stage>=3&&stage<=10&&++frameTicks%2==0){
                    Files.createDirectories(frames);capture(c,frames.resolve(String.format("%04d.png",videoFrame++)));
                }
                if(++ticks<20)return;ticks=0;
                if(action!=null){if(!action.isDone())return;action.join();action=null;}
                run(c);
            }catch(Throwable error){error.printStackTrace();finish(c,"FAIL "+error+"\n"+report);}
        });
    }
    void run(Minecraft c)throws Exception {
        switch(stage){
            case 0 -> {
                Files.createDirectories(out);c.setScreen(null);c.options.guiScale().set(2);c.resizeDisplay();
                server(c,p->{
                    var l=p.serverLevel();l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,l.getServer());
                    l.getEntitiesOfClass(Mob.class,new AABB(-12,130,-12,12,150,12)).forEach(m->m.discard());
                    for(int x=-6;x<=6;x++)for(int z=-6;z<=4;z++){
                        l.setBlockAndUpdate(new BlockPos(x,139,z),Blocks.OAK_PLANKS.defaultBlockState());
                        for(int y=140;y<149;y++)l.setBlockAndUpdate(new BlockPos(x,y,z),z==3?Blocks.STONE_BRICKS.defaultBlockState():Blocks.AIR.defaultBlockState());
                    }
                    for(int y=140;y<144;y++)for(int x:new int[]{-3,3})l.setBlockAndUpdate(new BlockPos(x,y,2),Blocks.BOOKSHELF.defaultBlockState());
                    for(int x=-1;x<=1;x++)l.setBlockAndUpdate(new BlockPos(x,140,1),Blocks.DARK_OAK_SLAB.defaultBlockState());
                    for(int x:new int[]{-2,2})l.setBlockAndUpdate(new BlockPos(x,144,0),Blocks.GLOWSTONE.defaultBlockState());
                    p.getInventory().clearContent();p.inventoryMenu.broadcastFullState();p.removeAllEffects();p.setGameMode(GameType.SURVIVAL);p.teleportTo(l,.5,140,-2.5,0,0);
                    l.setDayTime(6000);l.setWeatherParameters(10000,0,false,false);
                    ((AttachmentTarget)p).setAttached(ModAttachments.COMPLETED_NPC_INTRODUCTIONS,List.of("verissimo"));
                    NexSystem.setClassForTesting(p,null);NexSystem.setNex(p,4);
                    npc=ModEntities.VERISSIMO.create(l);npc.moveTo(.5,140,.5,180,0);l.addFreshEntity(npc);
                    require(!NexSystem.beginTraining(p,npc),"NEX 4 cannot open class selection");
                    require(!NexSystem.chooseClass(p,"combatente"),"no unauthorized class purchase");
                    NexSystem.setNex(p,5);require(NexSystem.canTrain(p),"NEX 5 unlocks training");npc.interact(p,InteractionHand.MAIN_HAND);
                });stage=1;
            }
            case 1 -> {
                require(c.screen instanceof NpcDialogueScreen,"real Verissimo dialogue opens");
                shot(c,"01-verissimo-treinar.png");click(c,Component.translatable("menu.espiral_arsenal.train_with_order").getString());stage=2;
            }
            case 2 -> {
                require(c.screen instanceof NexClassSelectionScreen,"dialogue opens new class screen");bounds(c,3);
                cursor(c,0,0);stage=3;report+="PASS requisito NEX 5, sessão do Veríssimo e abertura pelo botão Treine com a Ordem.\n";
            }
            case 3 -> {shot(c,"02-selecao.png");hover(c,"Combatente");stage=4;}
            case 4 -> {shot(c,"03-hover-combatente.png");hover(c,"Especialista");stage=5;}
            case 5 -> {shot(c,"04-hover-especialista.png");hover(c,"Ocultista");stage=6;}
            case 6 -> {
                shot(c,"05-hover-ocultista.png");
                var seal=button(c,"Combatente");
                c.screen.mouseClicked(seal.getX()+1,seal.getY()+1,0);require(c.screen.children().size()==3,"transparent seal corner is not clickable");
                click(c,"Combatente");require(!button(c,"Confirmar classe").active,"transition blocks accidental confirmation");stage=7;
            }
            case 7 -> {bounds(c,2);cursor(c,0,0);shot(c,"06-detalhes-combatente.png");hover(c,"Confirmar classe");stage=8;}
            case 8 -> {shot(c,"07-confirmar-hover.png");click(c,"Voltar");stage=9;}
            case 9 -> {require(c.screen.children().size()==3,"back returns to all classes");click(c,"Especialista");stage=10;}
            case 10 -> {bounds(c,2);cursor(c,0,0);shot(c,"08-detalhes-especialista.png");c.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE,0,0);stage=11;}
            case 11 -> {require(c.screen.children().size()==3,"Escape returns to selection");click(c,"Ocultista");stage=12;}
            case 12 -> {cursor(c,0,0);shot(c,"09-detalhes-ocultista.png");click(c,"Voltar");c.options.guiScale().set(3);c.resizeDisplay();stage=13;}
            case 13 -> {bounds(c,3);hover(c,"Ocultista");shot(c,"10-escala-gui-3.png");c.getWindow().setWindowed(1920,720);stage=14;}
            case 14 -> {bounds(c,3);hover(c,"Especialista");shot(c,"11-ultrawide.png");c.getWindow().setWindowed(854,480);stage=15;}
            case 15 -> {bounds(c,3);hover(c,"Combatente");shot(c,"12-janela-menor.png");c.getWindow().setWindowed(1280,720);c.options.guiScale().set(2);c.resizeDisplay();stage=16;}
            case 16 -> {
                bounds(c,3);c.screen.keyPressed(GLFW.GLFW_KEY_TAB,0,0);require(c.screen.getFocused()!=null,"keyboard navigation available");
                cursor(c,0,0);click(c,Component.translatable("class.espiral_arsenal."+choices[index].id()).getString());stage=17;
                if(index==0)report+="PASS hover/selos, transição, confirmar/voltar, Escape, teclado e botões dentro da tela nas escalas 2 e 3, janela 854x480 e ultrawide 1920x720.\n";
            }
            case 17 -> {click(c,"Confirmar classe");stage=18;}
            case 18 -> {
                var expected=choices[index];
                server(c,p->{require(NexSystem.playerClass(p)==expected,"server confirmed "+expected);require(!NexSystem.canTrain(p),"class cannot be chosen twice");require(!NexSystem.chooseClass(p,"ocultista"),"repeated confirmation rejected");npc.interact(p,InteractionHand.MAIN_HAND);});stage=19;
            }
            case 19 -> {
                require(c.player.containerMenu instanceof NpcDialogueMenu menu&&!menu.trainingAvailable(),"Verissimo restores mission after choosing class");
                report+="PASS escolha "+choices[index].id()+" pelo botão e pacote reais, servidor confirmado, duplicata rejeitada, menu volta a Missão.\n";
                if(++index<3){
                    c.setScreen(null);server(c,p->{p.closeContainer();NexSystem.setClassForTesting(p,null);require(NexSystem.beginTraining(p,npc),"new isolated class test");});stage=16;
                }else{
                    shot(c,"13-verissimo-apos-escolha.png");finish(c,report+"PASS capturas reais no Minecraft, som desligado e janela oculta.\n");
                }
            }
        }
    }
    AbstractWidget button(Minecraft c,String label){return c.screen.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast).filter(b->b.getMessage().getString().equals(label)).findFirst().orElseThrow(()->new AssertionError("missing button "+label+" screen "+c.screen));}
    void hover(Minecraft c,String label)throws Exception{var b=button(c,label);cursor(c,b.getX()+b.getWidth()/2D,b.getY()+b.getHeight()/2D);}
    void click(Minecraft c,String label)throws Exception{var b=button(c,label);require(b.active,"button active "+label);double x=b.getX()+b.getWidth()/2D,y=b.getY()+b.getHeight()/2D;cursor(c,x,y);require(c.screen.mouseClicked(x,y,0),"click accepted "+label);}
    void cursor(Minecraft c,double x,double y)throws Exception{
        // Update only Minecraft's input state. The desktop mouse is never moved.
        for(var value:Map.of("xpos",x*c.getWindow().getScreenWidth()/c.getWindow().getGuiScaledWidth(),"ypos",y*c.getWindow().getScreenHeight()/c.getWindow().getGuiScaledHeight()).entrySet()){
            Field f=MouseHandler.class.getDeclaredField(value.getKey());f.setAccessible(true);f.setDouble(c.mouseHandler,value.getValue());
        }
        if(c.screen!=null)c.screen.mouseMoved(x,y);
    }
    void bounds(Minecraft c,int count){require(c.screen instanceof NexClassSelectionScreen,"class screen expected");require(c.screen.children().size()==count,"button count");for(var child:c.screen.children())if(child instanceof AbstractWidget b)require(b.getX()>=0&&b.getY()>=0&&b.getX()+b.getWidth()<=c.screen.width&&b.getY()+b.getHeight()<=c.screen.height,"button fits viewport");}
    void server(Minecraft c,Consumer<ServerPlayer> work){var id=c.player.getUUID();action=CompletableFuture.runAsync(()->work.accept(c.getSingleplayerServer().getPlayerList().getPlayer(id)),r->c.getSingleplayerServer().execute(r));}
    void shot(Minecraft c,String file)throws Exception{capture(c,out.resolve(file));}
    void capture(Minecraft c,Path p)throws Exception{try(var image=Screenshot.takeScreenshot(c.getMainRenderTarget())){image.writeToFile(p);}}
    void require(boolean value,String message){if(!value)throw new AssertionError(message);}
    void finish(Minecraft c,String text){try{Files.writeString(out.resolve("resultado-cliente.txt"),text);}catch(Exception error){error.printStackTrace();}stage=99;c.stop();}
}
