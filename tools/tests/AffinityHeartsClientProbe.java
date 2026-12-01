package dev.espiral.arsenal.tests;

import dev.espiral.arsenal.client.ClientAffinityHearts;
import dev.espiral.arsenal.client.ClientNexHud;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.OrderNpcEntity;
import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.registry.*;
import dev.espiral.arsenal.system.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.lwjgl.glfw.GLFW;

import java.nio.file.*;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Muted isolated client integration probe. Not included in the release JAR. */
public final class AffinityHeartsClientProbe implements ClientModInitializer {
    final Path out=Path.of("/home/yuri/Documents/Codex/2026-08-25/car/outputs/coracoes-afinidade");
    final Path marker=Path.of("affinity-tested.txt");
    final ElementType[] elements={ElementType.BLOOD,ElementType.DEATH,ElementType.ENERGY,ElementType.KNOWLEDGE};
    int stage,ticks,index; long start=System.nanoTime(); CompletableFuture<Void> action;
    volatile OrderNpcEntity agatha; volatile ElementType confirmed;
    String report="";

    public void onInitializeClient(){
        ClientLifecycleEvents.CLIENT_STARTED.register(c->{
            c.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0D);
            c.options.pauseOnLostFocus=false;GLFW.glfwHideWindow(c.getWindow().getWindow());
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,c)->{
            require(ClientAffinityHearts.affinity()==null,"affinity cache cleared on disconnect");
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(stage==99)return;
            try {
                if(System.nanoTime()-start>240_000_000_000L)throw new AssertionError("timeout stage "+stage);
                if(c.player==null||c.level==null||c.getOverlay()!=null||++ticks<30)return;ticks=0;
                if(action!=null){if(!action.isDone())return;action.join();action=null;}
                run(c);
            }catch(Throwable error){error.printStackTrace();finish(c,"FAIL "+error);}
        });
    }
    void run(Minecraft c)throws Exception {
        switch(stage){
            case 0 -> {
                Files.createDirectories(out);c.setScreen(null);
                if(Files.exists(marker)){
                    require(ClientAffinityHearts.affinity()==ElementType.KNOWLEDGE,"affinity synchronized on real reconnect");
                    server(c,p->require(NexSystem.affinity(p)==ElementType.KNOWLEDGE,"saved server affinity on reconnect"));stage=30;return;
                }
                server(c,p->{
                    var l=p.serverLevel();
                    l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,l.getServer());
                    l.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,l.getServer());
                    l.getEntitiesOfClass(Mob.class,new AABB(-8,135,-8,8,150,8)).forEach(m->m.discard());
                    for(int x=-6;x<=6;x++)for(int z=-6;z<=6;z++){
                        l.setBlockAndUpdate(new BlockPos(x,139,z),Blocks.STONE_BRICKS.defaultBlockState());
                        for(int y=140;y<145;y++)l.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
                    }
                    p.getInventory().clearContent();p.removeAllEffects();
                    ((AttachmentTarget)p).setAttached(ModAttachments.ACTIVE_SKILLS,List.of());
                    ((AttachmentTarget)p).setAttached(ModAttachments.PERMANENT_SKILLS,List.of());
                    ((AttachmentTarget)p).setAttached(ModAttachments.PARANORMAL_POWERS,List.of());
                    NexSystem.setClassForTesting(p,null);NexSystem.setAffinityForTesting(p,null);NexSystem.setNex(p,50);
                    p.getAttribute(Attributes.MAX_HEALTH).removeModifiers();p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
                    p.setHealth(15);p.setAbsorptionAmount(0);EffortManager.set(p,100,100);
                    p.setGameMode(GameType.SURVIVAL);p.teleportTo(l,0.5,140,-2.5,0,0);
                    p.setRespawnPosition(l.dimension(),new BlockPos(0,140,-2),0,true,false);
                    agatha=ModEntities.AGATHA.create(l);agatha.moveTo(0.5,140,0.5,180,0);l.addFreshEntity(agatha);
                    l.setDayTime(6000);l.setWeatherParameters(10000,0,false,false);
                    say(p,"Sem afinidade • vida 15/20 (7 corações e meio)");
                });scale(c,3);stage=1;
            }
            case 1 -> {
                ClientNexHud.clear();require(ClientAffinityHearts.affinity()==null,"no affinity uses vanilla hearts");
                shot(c,"01-sem-afinidade.png");report+="PASS sem afinidade: corações vanilla.\n";
                prepare(c);stage=2;
            }
            case 2 -> {
                // Same packet sent by the real affinity confirmation button, without replacing its receiver.
                var buffer=PacketByteBufs.create();buffer.writeUtf(elements[index].id(),24);
                ClientPlayNetworking.send(ModNetworking.CHOOSE_NEX_AFFINITY,buffer);stage=3;
            }
            case 3 -> {
                c.setScreen(null);ClientNexHud.clear();
                require(ClientAffinityHearts.affinity()==elements[index],"Agatha selection synchronized "+elements[index]);
                server(c,p->{confirmed=NexSystem.affinity(p);say(p,"Afinidade: "+elements[index].id()+" • vida 15/20 (coração inteiro e metade)");});stage=4;
            }
            case 4 -> {
                require(confirmed==elements[index],"server confirms chosen affinity");
                require(c.player.getHealth()==15,"half-heart health preserved");
                require(ClientAffinityHearts.texture(false).getPath().contains(elements[index].id()+"_full"),"full texture");
                require(ClientAffinityHearts.texture(true).getPath().contains(elements[index].id()+"_half"),"half texture");
                shot(c,"0"+(index+2)+"-"+elements[index].id()+".png");
                report+="PASS "+elements[index].id()+": escolha pela rede da Agatha, estado confirmado pelo servidor, 15/20 PV, texturas inteira e metade.\n";
                index++;
                if(index<4){prepare(c);stage=2;}else{
                    server(c,p->{p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,2000,0));say(p,"Afinidade Conhecimento + Absorção • corações extras preservados");});stage=5;
                }
            }
            case 5 -> {
                require(c.player.getAbsorptionAmount()>0,"absorption retained");shot(c,"06-absorcao.png");
                server(c,p->{p.removeEffect(MobEffects.ABSORPTION);p.addEffect(new MobEffectInstance(MobEffects.POISON,2000,0));say(p,"Veneno • indicador vanilla preservado");});stage=6;
            }
            case 6 -> {
                require(c.player.hasEffect(MobEffects.POISON),"poison status");shot(c,"07-veneno.png");
                server(c,p->{p.removeAllEffects();p.setHealth(15);p.addEffect(new MobEffectInstance(MobEffects.WITHER,2000,0));say(p,"Wither • indicador vanilla preservado");});stage=7;
            }
            case 7 -> {
                require(c.player.hasEffect(MobEffects.WITHER),"wither status");shot(c,"08-wither.png");
                server(c,p->{p.removeAllEffects();p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(80);p.setHealth(65);say(p,"Afinidade Conhecimento • 65/80 PV em várias linhas");});scale(c,2);stage=8;
            }
            case 8 -> {
                require(c.player.getMaxHealth()==80,"multiple health rows");shot(c,"09-varias-linhas.png");
                report+="PASS absorção, veneno, Wither e várias linhas de vida, escalas de GUI 2 e 3.\n";
                server(c,p->{p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);p.setHealth(15);NexSystem.setAffinityForTesting(p,null);say(p,"Afinidade removida • visual vanilla restaurado");});scale(c,3);stage=9;
            }
            case 9 -> {
                require(ClientAffinityHearts.affinity()==null,"reset updates hearts immediately");shot(c,"10-afinidade-removida.png");
                report+="PASS remoção de afinidade restaura os corações vanilla.\n";
                server(c,p->{NexSystem.setAffinityForTesting(p,ElementType.KNOWLEDGE);p.hurt(p.damageSources().genericKill(),Float.MAX_VALUE);});stage=10;
            }
            case 10 -> {
                require(c.player.isDeadOrDying(),"real player death");c.player.respawn();stage=11;
            }
            case 11 -> {
                if(!c.player.isAlive())return;c.setScreen(null);
                require(ClientAffinityHearts.affinity()==ElementType.KNOWLEDGE,"affinity retained after real respawn");
                server(c,p->{require(NexSystem.affinity(p)==ElementType.KNOWLEDGE,"server respawn copy");p.setHealth(15);say(p,"Após morrer e renascer • afinidade Conhecimento preservada");});stage=12;
            }
            case 12 -> {
                shot(c,"11-apos-renascer.png");report+="PASS morte/renascimento real preserva e sincroniza a afinidade.\n";
                Files.writeString(marker,"done");finish(c,report);stage=99;
            }
            case 30 -> {shot(c,"12-apos-reconectar.png");finish(c,Files.readString(out.resolve("resultado-cliente.txt"))+"PASS reinicialização e reconexão reais: afinidade carregada do save e sincronizada ao entrar.\n");}
        }
    }
    void prepare(Minecraft c){
        server(c,p->{NexSystem.setAffinityForTesting(p,null);require(NexSystem.beginTranscend(p,agatha),"Agatha opens transcend session");});
    }
    void server(Minecraft c,Consumer<ServerPlayer> work){
        var id=c.player.getUUID();action=CompletableFuture.runAsync(()->work.accept(c.getSingleplayerServer().getPlayerList().getPlayer(id)),r->c.getSingleplayerServer().execute(r));
    }
    void say(ServerPlayer p,String text){p.displayClientMessage(Component.literal(text),true);}
    void scale(Minecraft c,int n){c.options.guiScale().set(n);c.resizeDisplay();}
    void shot(Minecraft c,String name)throws Exception{try(var image=Screenshot.takeScreenshot(c.getMainRenderTarget())){image.writeToFile(out.resolve(name));}}
    void require(boolean value,String message){if(!value)throw new AssertionError(message);}
    void finish(Minecraft c,String text){try{Files.writeString(out.resolve("resultado-cliente.txt"),text);}catch(Exception error){error.printStackTrace();}stage=99;c.stop();}
}
