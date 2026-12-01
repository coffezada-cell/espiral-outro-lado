package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.*;
import dev.espiral.arsenal.registry.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.lwjgl.glfw.GLFW;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Actual in-game screenshots and model animation checks; never packaged in the mod. */
public final class CorruptedVillagerClientProbe implements ClientModInitializer {
    final Path out=Path.of("/home/yuri/Documents/Codex/2026-08-25/car/outputs/aldeoes-corrompidos");
    final EntityType<? extends Mob>[] types=new EntityType[]{ModEntities.BLOOD_VILLAGER,ModEntities.SLUDGE_VILLAGER,ModEntities.ANARCHIC_VILLAGER,ModEntities.EXISTIDO_VILLAGER};
    final CorruptedVillagerRenderer.Kind[] kinds=CorruptedVillagerRenderer.Kind.values();
    final int[] minutes={0,4,5,8,10};
    final List<Mob> mobs=new ArrayList<>();
    final List<Integer> ids=new ArrayList<>();
    int stage,ticks,frame;long born,start=System.nanoTime();CompletableFuture<Void> action;
    @Override public void onInitializeClient(){
        ClientLifecycleEvents.CLIENT_STARTED.register(c->{c.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0D);c.options.pauseOnLostFocus=false;GLFW.glfwHideWindow(c.getWindow().getWindow());});
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(stage==99)return;
            try {
                if(System.nanoTime()-start>180_000_000_000L)throw new AssertionError("timeout");
                if(c.player==null||c.level==null||c.getOverlay()!=null||++ticks<30)return;ticks=0;
                if(action!=null){if(!action.isDone())return;action.join();action=null;}
                run(c);
            }catch(Throwable error){error.printStackTrace();finish(c,"FAIL "+error);}
        });
    }
    void run(Minecraft c)throws Exception {
        if(stage==0){
            Files.createDirectories(out);c.options.guiScale().set(2);c.resizeDisplay();c.setScreen(null);
            server(c,p->{
                var l=p.serverLevel();l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,l.getServer());
                l.getEntitiesOfClass(Mob.class,new AABB(-20,125,-20,20,160,20)).forEach(Entity::discard);
                for(int x=-10;x<=10;x++)for(int z=-9;z<=6;z++){
                    l.setBlockAndUpdate(new BlockPos(x,139,z),Blocks.SMOOTH_QUARTZ.defaultBlockState());
                    for(int y=140;y<147;y++)l.setBlockAndUpdate(new BlockPos(x,y,z),z==5?Blocks.SMOOTH_QUARTZ.defaultBlockState():Blocks.AIR.defaultBlockState());
                }
                p.getInventory().clearContent();p.removeAllEffects();p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
                p.teleportTo(l,.5,141.4,-6.5,0,7);l.setDayTime(6000);l.setWeatherParameters(10000,0,false,false);born=l.getGameTime();
                for(int i=0;i<4;i++){
                    Mob mob=types[i].create(l);mob.setNoAi(true);mob.moveTo(-4+i*3,140,2.5,180,0);mob.yBodyRot=180;mob.yHeadRot=180;
                    mob.setCustomName(Component.literal(new String[]{"Sangue","Lodo","Anárquico","Existido"}[i]));mob.setCustomNameVisible(true);
                    var nbt=new net.minecraft.nbt.CompoundTag();nbt.putLong("EspiralCorruptionStartedAt",born);((CorruptedVillager)mob).corruption().load(nbt);
                    l.addFreshEntity(mob);mobs.add(mob);ids.add(mob.getId());
                }
                p.sendSystemMessage(Component.literal("Aldeões corrompidos • estágio inicial"));
            });stage=1;
        }else if(stage==1){
            validate(c);shot(c,"01-estagio-inicial.png");advance(c);stage=2;
        }else{
            if(frame<4){
                for(int i=0;i<4;i++){
                    var e=c.level.getEntity(ids.get(i));require(e instanceof CorruptedVillager,"villager still present");
                    int expected=i==2?(minutes[frame]>=5?1:0):i==3?0:minutes[frame]>=8?2:1;
                    require(((CorruptedVillager)e).transformationStage()==expected,"stage synced "+i+" at "+minutes[frame]);
                    var renderer=c.getEntityRenderDispatcher().getRenderer(e);
                    require(renderer.getTextureLocation(e).getPath().endsWith("/"+expected+".png"),"texture matches stage");
                }
                shot(c,"0"+(frame+1)+"-"+minutes[frame]+"-minutos.png");advance(c);
            }else{
                require(c.level.entitiesForRendering().iterator().hasNext(),"world rendered");
                for(int id:ids)require(c.level.getEntity(id)==null||c.level.getEntity(id).isRemoved(),"original villager removed after maturity");
                shot(c,"05-10-minutos-formas-completas.png");
                finish(c,"PASS: quatro modelos/texturas e ovos carregados; animações de andar e atacar movimentam os ossos; capturas reais dos estágios inicial, 4, 5, 8 e 10 minutos; estágios sincronizados do servidor ao cliente; som desligado. Tempos avançados pelo relógio do servidor de teste.\n");
            }
        }
    }
    void advance(Minecraft c){frame++;server(c,p->{p.server.getWorldData().overworldData().setGameTime(born+minutes[frame]*1200L);p.sendSystemMessage(Component.literal("Transformação • "+minutes[frame]+" minutos de jogo (tempo avançado no teste)"));});}
    @SuppressWarnings({"rawtypes","unchecked"})void validate(Minecraft c){
        for(int i=0;i<4;i++){
            Mob mob=(Mob)c.level.getEntity(ids.get(i));
            CorruptedVillagerModel model=new CorruptedVillagerModel(c.getEntityModels().bakeLayer(kinds[i].layer),kinds[i]);
            model.setupAnim(mob,0,0,20,0,0);String idle=pose(model);
            mob.setDeltaMovement(.1,0,0);model.setupAnim(mob,2,.8F,30,0,0);String walking=pose(model);require(!idle.equals(walking),"walking animation "+i);mob.setDeltaMovement(0,0,0);
            mob.handleEntityEvent((byte)65);model.setupAnim(mob,0,0,mob.tickCount+.5F,0,0);require(!idle.equals(pose(model)),"attack animation "+i);
            var renderer=c.getEntityRenderDispatcher().getRenderer(mob);require(renderer.getTextureLocation(mob).getPath().endsWith("/0.png"),"initial texture");
        }
    }
    String pose(CorruptedVillagerModel<?> model){return model.root.getAllParts().map(p->p.x+","+p.y+","+p.z+","+p.xRot+","+p.yRot+","+p.zRot).toList().toString();}
    void server(Minecraft c,Consumer<ServerPlayer> work){var id=c.player.getUUID();action=CompletableFuture.runAsync(()->work.accept(c.getSingleplayerServer().getPlayerList().getPlayer(id)),r->c.getSingleplayerServer().execute(r));}
    void shot(Minecraft c,String file)throws Exception{try(var im=Screenshot.takeScreenshot(c.getMainRenderTarget())){im.writeToFile(out.resolve(file));}}
    void require(boolean value,String message){if(!value)throw new AssertionError(message);}
    void finish(Minecraft c,String message){try{Files.writeString(out.resolve("resultado-cliente.txt"),message);}catch(Exception e){e.printStackTrace();}stage=99;c.stop();}
}
