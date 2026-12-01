package dev.espiral.arsenal.client;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.item.CommonFirearmItem;
import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.registry.ModItems;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.lwjgl.glfw.GLFW;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Records the native framebuffer while real reload/fire packets operate the local player. Test-only. */
public final class ProjectileVideoClientProbe implements ClientModInitializer {
    record Segment(Item gun,String name,boolean lateral,boolean aiming,int interval,boolean automatic) {}
    static ProjectileVideoClientProbe instance;
    Segment[] segments={
        new Segment(ModItems.PISTOL,"Pistola",false,false,25,false),
        new Segment(ModItems.ASSAULT_RIFLE,"Fuzil",false,false,6,true),
        new Segment(ModItems.AK47,"AK-47",false,false,8,true),
        new Segment(ModItems.SHOTGUN,"Espingarda — 7 projéteis",false,false,30,false),
        new Segment(ModItems.SNIPER,"Sniper",false,false,45,false),
        new Segment(ModItems.DOUBLE_BARREL_SHOTGUN,"Cano duplo — 16 projéteis",false,false,45,false),
        new Segment(ModItems.SHOTGUN,"Espingarda — 7 projéteis",true,false,30,false),
        new Segment(ModItems.DOUBLE_BARREL_SHOTGUN,"Cano duplo — 16 projéteis",true,false,45,false),
        new Segment(ModItems.DOUBLE_BARREL_SHOTGUN,"Cano duplo mirando — 8 projéteis",true,true,45,false)
    };
    final Path out=Path.of(System.getProperty("espiral.video.output","/home/yuri/Documents/Codex/2026-08-25/car/outputs/video-projeteis"));
    final Path frames=Path.of(System.getProperty("espiral.video.frames","/tmp/espiral-projectile-video/frames"));
    final int fps=Integer.getInteger("espiral.video.fps",30);
    final ThreadPoolExecutor writer=new ThreadPoolExecutor(2,2,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(8));
    CompletableFuture<Void> action;
    long started=System.nanoTime(),recordStart,nextFrame;
    int stage,ticks,index,cameraId,captured,lastFrame=-1;
    boolean recording,finished;
    volatile Throwable writeError;
    String caption="";

    @Override public void onInitializeClient(){
        instance=this;
        if(Boolean.getBoolean("espiral.video.short"))segments=java.util.stream.IntStream.of(0,1,3,4,5,7,8).mapToObj(i->segments[i]).toArray(Segment[]::new);
        ClientLifecycleEvents.CLIENT_STARTED.register(c->{
            c.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0D);
            c.options.pauseOnLostFocus=false;c.options.framerateLimit().set(60);
            c.options.setCameraType(CameraType.FIRST_PERSON);
            GLFW.glfwHideWindow(c.getWindow().getWindow());
        });
        HudRenderCallback.EVENT.register((g,partial)->{
            if(!recording||finished)return;
            var c=Minecraft.getInstance();
            String view=segments[index].lateral?"Vista lateral":"Primeira pessoa";
            String title=caption+"  |  "+view;
            int w=c.font.width(title),x=(g.guiWidth()-w)/2;
            g.fill(x-8,8,x+w+8,34,0xBB101018);
            g.drawString(c.font,title,x,13,0xFFFFFFFF,false);
            g.drawCenteredString(c.font,Component.literal("Gravação no Minecraft — velocidade normal"),g.guiWidth()/2,25,0xFFE0DCEB);
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(finished)return;
            try{
                if(System.nanoTime()-started>240_000_000_000L)throw new AssertionError("video timed out stage="+stage);
                if(writeError!=null)throw new AssertionError("recording writer",writeError);
                if(c.player==null||c.level==null||c.screen!=null||c.getOverlay()!=null)return;
                c.gui.getChat().clearMessages(false);c.getToasts().clear();
                if(action!=null){if(!action.isDone())return;action.join();action=null;ticks=0;return;}
                if(stage==0){prepare(c);stage=1;return;}
                if(stage==1){if(++ticks<100)return;stage=2;ticks=0;}
                if(stage==2){
                    if(index>=segments.length){finish(c,"PASS");return;}
                    equip(c);stage=3;ticks=0;return;
                }
                if(stage==3){
                    if(++ticks<8)return;
                    Segment part=segments[index];
                    if(c.player.getMainHandItem().getItem()!=part.gun)return;
                    if(part.lateral){var entity=c.level.getEntity(cameraId);if(entity==null)return;c.setCameraEntity(entity);}
                    else c.setCameraEntity(c.player);
                    caption=part.name;
                    if(recordStart==0){recordStart=System.nanoTime();nextFrame=recordStart;}
                    recording=true;stage=4;ticks=0;return;
                }
                if(stage==4){
                    Segment part=segments[index];
                    c.player.setYRot(Mth.lerp(.20F,c.player.getYRot(),0));
                    c.player.setXRot(Mth.lerp(.20F,c.player.getXRot(),4.5F));
                    int t=++ticks;
                    if(t>=10&&t<=70&&(t-10)%part.interval==0){
                        if(part.aiming)c.gameMode.useItem(c.player,InteractionHand.MAIN_HAND);
                        ClientPlayNetworking.send(ModNetworking.FIRE_GUN,PacketByteBufs.empty());
                    }
                    // A real reload after the two-shell volley; ammunition is consumed by the server.
                    if(part.gun==ModItems.DOUBLE_BARREL_SHOTGUN&&t==17)
                        ClientPlayNetworking.send(ModNetworking.RELOAD_GUN,PacketByteBufs.empty());
                    if(t>=80){index++;stage=2;ticks=0;if(index>=segments.length){recording=false;finish(c,"PASS");}}
                }
            }catch(Throwable error){error.printStackTrace();finish(c,"FAIL "+error);}
        });
    }
    void prepare(Minecraft c)throws Exception{
        Files.createDirectories(out);Files.createDirectories(frames);
        var id=c.player.getUUID();
        action=CompletableFuture.runAsync(()->{
            var server=c.getSingleplayerServer();var world=server.overworld();var p=server.getPlayerList().getPlayer(id);
            world.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);
            world.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
            world.setDayTime(6000);world.setWeatherParameters(12000,0,false,false);
            for(var e:world.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,new AABB(-15,98,-10,15,110,40)))e.discard();
            for(int x=-8;x<=8;x++)for(int z=-4;z<=35;z++){
                world.setBlockAndUpdate(new BlockPos(x,100,z),Blocks.WHITE_CONCRETE.defaultBlockState());
                for(int y=101;y<=107;y++)world.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
            }
            for(int x=-8;x<=8;x++)for(int y=101;y<=106;y++)
                world.setBlockAndUpdate(new BlockPos(x,y,22),Math.abs(x)<=1&&y>=102&&y<=104?Blocks.RED_WOOL.defaultBlockState():Blocks.STONE.defaultBlockState());
            for(int x=-2;x<=2;x+=2){
                var cow=EntityType.COW.create(world);cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000);
                cow.setHealth(5000);cow.setNoAi(true);cow.moveTo(x+.5,101,15,180,0);world.addFreshEntity(cow);
            }
            var camera=EntityType.ARMOR_STAND.create(world);camera.moveTo(-5.5,102,-3,-25,4);
            camera.setInvisible(true);camera.setNoGravity(true);camera.setSilent(true);world.addFreshEntity(camera);cameraId=camera.getId();
            p.setGameMode(GameType.SURVIVAL);p.getAbilities().invulnerable=true;
            p.getInventory().clearContent();p.getInventory().selected=0;
            p.getInventory().setItem(9,new ItemStack(ModItems.SHORT_AMMO,64));
            p.getInventory().setItem(10,new ItemStack(ModItems.LONG_AMMO,64));
            p.getInventory().setItem(11,new ItemStack(ModItems.SHELL,64));
            p.teleportTo(world,.5,101,2,0,4.5F);
        },r->c.getSingleplayerServer().execute(r));
    }
    void equip(Minecraft c){
        Segment part=segments[index];var id=c.player.getUUID();
        action=CompletableFuture.runAsync(()->{
            var p=c.getSingleplayerServer().getPlayerList().getPlayer(id);p.stopUsingItem();
            p.getCooldowns().removeCooldown(part.gun);
            var stack=new ItemStack(part.gun);var gun=(CommonFirearmItem)part.gun;
            stack.getOrCreateTag().putInt("EspiralLoadedAmmo",gun.magazineSize(stack));
            p.setItemInHand(InteractionHand.MAIN_HAND,stack);p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            p.getInventory().setChanged();p.containerMenu.broadcastChanges();
        },r->c.getSingleplayerServer().execute(r));
    }
    public static void captureFrame(){
        var p=instance;if(p==null||p.finished||!p.recording)return;
        long now=System.nanoTime();if(now<p.nextFrame)return;
        int frame=(int)((now-p.recordStart)*p.fps/1_000_000_000L);
        p.nextFrame=p.recordStart+(frame+1)*1_000_000_000L/p.fps;
        if(p.writer.getQueue().remainingCapacity()==0)return;
        var image=Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget());
        try{
            p.writer.execute(()->{
                try(image){image.writeToFile(p.frames.resolve(String.format("%05d.png",frame)));}
                catch(Throwable error){p.writeError=error;}
            });
            p.captured++;p.lastFrame=frame;
        }catch(RejectedExecutionException rejected){image.close();}
    }
    void finish(Minecraft c,String result){
        if(finished)return;recording=false;finished=true;
        writer.shutdown();try{writer.awaitTermination(30,TimeUnit.SECONDS);
            Files.writeString(out.resolve("gravacao.txt"),result+"\nFrames reais: "+captured+"\nÚltimo frame a "+fps+" fps: "+lastFrame+"\nSem alterações no mod oficial; mundo de testes isolado, master=0.\n");
        }catch(Exception error){error.printStackTrace();}c.stop();
    }
}
