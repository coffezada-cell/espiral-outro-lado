package dev.espiral.arsenal.client;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.item.*;
import dev.espiral.arsenal.network.AmmoProjectileVisuals;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.EffortManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Actual server fire -> packet -> animated world render, in a copied muted world. Never shipped. */
public final class AmmoProjectileClientProbe implements ClientModInitializer {
    record Case(Item item,int loaded,boolean aiming,int expected,String image,boolean wall) {}
    static AmmoProjectileClientProbe instance;
    final Path out=Path.of("/home/yuri/Documents/Codex/2026-08-25/car/outputs/testes-projeteis");
    final List<Case> cases=new ArrayList<>();
    final StringBuilder report=new StringBuilder();
    long started=System.nanoTime();int stage,ticks,index,packets,frameModels,ammoWeaponCount;boolean finished,shotCaptured;
    CompletableFuture<Void> action;
    ServerPlayer shooter;
    List<AmmoProjectileVisuals.Shot> shots;
    Throwable receiveError;

    public void onInitializeClient() {
        instance=this;
        for(Item item:BuiltInRegistries.ITEM)if(item instanceof CommonFirearmItem gun) {
            int expected=gun.shotgun()?(gun instanceof DoubleBarrelShotgunItem?8:7):1;
            cases.add(new Case(item,1,false,expected,item==ModItems.PISTOL?"01-pistola.png":null,false));
        }
        ammoWeaponCount=cases.size();
        cases.add(new Case(ModItems.SHOTGUN,2,false,7,"02-espingarda-7.png",false));
        cases.add(new Case(ModItems.DOUBLE_BARREL_SHOTGUN,2,false,16,"03-cano-duplo-16.png",false));
        cases.add(new Case(ModItems.DOUBLE_BARREL_SHOTGUN,2,true,8,"04-cano-duplo-mirando-8.png",false));
        cases.add(new Case(ModItems.SAWED_OFF_SHOTGUN,2,false,16,"05-serrada-16.png",false));
        cases.add(new Case(ModItems.SAWED_OFF_SHOTGUN,2,true,8,null,false));
        cases.add(new Case(ModItems.SHOTGUN,2,false,7,"06-colisao-parede.png",true));
        for(Item item:List.of(ModItems.ARCABUZ,ModItems.DOZE_ALHEIA,ModItems.DOZE_BORIS,ModItems.DOZE_SANGUE))
            cases.add(new Case(item,0,false,0,null,false));
        cases.add(new Case(ModItems.PISTOL,0,false,0,null,false));
        ClientLifecycleEvents.CLIENT_STARTED.register(c->{
            c.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0D);
            c.options.pauseOnLostFocus=false;GLFW.glfwHideWindow(c.getWindow().getWindow());
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(finished)return;
            try {
                if(System.nanoTime()-started>240_000_000_000L)throw new AssertionError("startup/test timed out stage="+stage+" index="+index);
                if(c.player==null||c.level==null||c.screen!=null||c.getOverlay()!=null)return;
                if(action!=null){if(!action.isDone())return;action.join();action=null;ticks=0;return;}
                c.gui.getChat().clearMessages(false);c.getToasts().clear();
                if(stage==0){prepare(c);stage=1;return;}
                if(stage==1){if(++ticks<100)return;checks(c);try(var image=Screenshot.takeScreenshot(c.getMainRenderTarget())){image.writeToFile(out.resolve("00-cenario.png"));}stage=2;ticks=0;return;}
                if(stage==2){
                    if(index==cases.size()){
                        require(activeCount()==0,"expired visuals removed");
                        finish(c,"PASS: "+cases.size()+" disparos reais por pacote, animação tiro, "+ammoWeaponCount+" armas com munição; espingardas 7/8/16, paredes, 4 armas sem munição excluídas e arma vazia sem projétil.\n"+report);return;
                    }
                    shots=null;packets=0;receiveError=null;shotCaptured=false;
                    Case test=cases.get(index);action=CompletableFuture.runAsync(()->fire(test),r->c.getSingleplayerServer().execute(r));stage=3;return;
                }
                if(stage==3){
                    if(receiveError!=null)throw new AssertionError(receiveError);
                    if(++ticks<25)return;
                    Case test=cases.get(index);
                    require(test.expected==0?packets==0:packets==1,"one packet per volley: "+test+" packets="+packets);
                    require(test.expected==0?shots==null:shots!=null&&shots.size()==test.expected,"exact visible pellet count "+test);
                    if(test.image!=null)require(shotCaptured,"frame captured "+test.image);
                    require(activeCount()==0,"no lingering visuals after volley "+test+" count="+activeCount());
                    report.append("PASS ").append(BuiltInRegistries.ITEM.getKey(test.item)).append(" loaded=").append(test.loaded)
                        .append(" aim=").append(test.aiming).append(" projectiles=").append(test.expected).append(" wall=").append(test.wall).append('\n');
                    Files.writeString(out.resolve("progresso.txt"),report);index++;stage=2;
                }
            } catch(Throwable error){error.printStackTrace();finish(c,"FAIL: "+error+"\n"+report);}
        });
    }
    void prepare(Minecraft c)throws Exception {
        Files.createDirectories(out);
        var id=c.player.getUUID();
        action=CompletableFuture.runAsync(()->{
            var server=c.getSingleplayerServer();var world=server.overworld();var player=server.getPlayerList().getPlayer(id);
            world.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);
            world.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
            world.setDayTime(6000);world.setWeatherParameters(12000,0,false,false);
            for(int x=-8;x<=8;x++)for(int z=-3;z<=35;z++){
                world.setBlockAndUpdate(new BlockPos(x,100,z),Blocks.WHITE_CONCRETE.defaultBlockState());
                for(int y=101;y<=107;y++)world.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
            }
            for(int x=-8;x<=8;x++)for(int y=101;y<=107;y++)world.setBlockAndUpdate(new BlockPos(x,y,35),Blocks.STONE.defaultBlockState());
            player.setGameMode(GameType.CREATIVE);player.getInventory().clearContent();
            player.teleportTo(world,-4,101,-3,-18,8);
            shooter=new ServerPlayer(server,world,new GameProfile(UUID.randomUUID(),"AmmoProbe"));
            shooter.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),shooter);
            shooter.moveTo(0.5,101,2,0,0);shooter.setYHeadRot(0);EffortManager.set(shooter,1000,1000);
        },r->c.getSingleplayerServer().execute(r));
    }
    void checks(Minecraft c)throws Exception {
        require(c.options.getSoundSourceOptionInstance(SoundSource.MASTER).get()==0,"muted client");
        require(!ClientAmmoProjectiles.validPath(new Vec3(Double.NaN,0,0),Vec3.ZERO),"NaN rejected");
        require(!ClientAmmoProjectiles.validPath(Vec3.ZERO,new Vec3(1025,0,0)),"excess range rejected");
        var model=new AmmoProjectileModel();model.animateFlight(0);float start=model.part("bone2").zRot;
        model.animateFlight(.25F);require(Math.abs(model.part("bone2").zRot-start)>1,"provided tiro rotation animates");
        model.animateFlight(.5F);require(Math.abs(model.part("bone2").zRot-start)<.001,"animation loops");
        List<AmmoProjectileVisuals.Path> stress=new ArrayList<>();
        for(int n=0;n<600;n++)stress.add(new AmmoProjectileVisuals.Path(Vec3.ZERO,new Vec3(0,0,1),new Vec3(0,0,10)));
        ClientAmmoProjectiles.add(c.level,AmmoProjectileVisuals.Style.RIFLE,stress);require(activeCount()==256,"bounded visuals");ClientAmmoProjectiles.clear();
        require(activeCount()==0,"clear removes visuals and level references");
        long[] nanos={0};var clock=new ProjectileVisualClock(()->nanos[0]);
        require(clock.now(false)==0,"clock starts at zero");nanos[0]=10_000_000;
        require(Math.abs(clock.now(false)-.01)<1E-8,"sub-frame time");nanos[0]=20_000_000;clock.now(true);
        nanos[0]=30_000_000;require(Math.abs(clock.now(true)-.01)<1E-8,"pause freezes clock");
        nanos[0]=40_000_000;require(Math.abs(clock.now(false)-.02)<1E-8,"resume excludes paused time");
        var path=new AmmoProjectileVisuals.Path(new Vec3(.3,1.4,.8),new Vec3(0,1.6,2.5),new Vec3(0,1.6,20));
        for(var style:AmmoProjectileVisuals.Style.values()){
            var flight=new AmmoProjectileFlight(path,style,0);
            require(flight.position(0).distanceTo(path.start())<1E-8,"starts at muzzle");
            require(flight.position(flight.duration).distanceTo(path.end())<1E-8,"ends at impact");
            require(flight.position(flight.duration*flight.firstLength/flight.length).distanceTo(path.join())<1E-8,"joins authoritative ray");
            require(flight.alpha(0)==0&&flight.alpha(flight.duration)==0,"smooth fade boundaries");
            require(flight.duration>=.075&&flight.duration<=.65,"bounded lifetime");
            require(flight.alpha(flight.duration*.5)>0.8,"visible mid-flight");
            for(int i=0;i<100;i++)require(Double.isFinite(flight.position(flight.duration*i/100D).lengthSqr()),"finite interpolation");
        }
        require(AmmoProjectileVisuals.Style.SHOTGUN.scale<AmmoProjectileVisuals.Style.RIFLE.scale,"smaller pellet models");
        report.append("PASS relógio subquadro/pausa, percurso cano-convergência-impacto, escala dos pellets, transparência e duração.\n");
        report.append("PASS animação original tiro e loop; limite 256; limpeza; NaN/alcance inválido rejeitados; som desligado.\n");
    }
    void fire(Case test) {
        var world=shooter.serverLevel();
        for(int x=-7;x<=7;x++)for(int y=101;y<=106;y++)world.setBlockAndUpdate(new BlockPos(x,y,8),test.wall?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState());
        shooter.stopUsingItem();shooter.getCooldowns().removeCooldown(test.item);shooter.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
        var weapon=new ItemStack(test.item);weapon.getOrCreateTag().putInt("EspiralLoadedAmmo",test.loaded);shooter.setItemInHand(InteractionHand.MAIN_HAND,weapon);
        if(test.aiming)test.item.use(world,shooter,InteractionHand.MAIN_HAND);
        FirearmController.fireMainHand(shooter);
        if(test.item instanceof CommonFirearmItem gun&&test.loaded>0){
            int used=gun instanceof DoubleBarrelShotgunItem&&!test.aiming&&test.loaded>=2?2:1;
            require(gun.getLoadedAmmo(weapon)==test.loaded-used,"ammo consumption");
            require(shooter.getCooldowns().isOnCooldown(test.item),"shot cooldown unchanged");
        }
    }
    public static void receivedPaths(List<AmmoProjectileVisuals.Path> paths) {
        var p=instance;if(p==null||p.stage!=3)return;
        try{
            for(var path:paths){
                require(path.start().z>2&&path.start().x<.5&&path.start().y<102.62,"muzzle forward/right/below eye");
                require(path.start().distanceTo(path.join())<4,"short safe muzzle segment");
            }
        }catch(Throwable error){p.receiveError=error;}
    }
    public static void received(List<AmmoProjectileVisuals.Shot> volley) {
        var p=instance;if(p==null||p.stage!=3)return;
        try {
            p.packets++;p.shots=List.copyOf(volley);var test=p.cases.get(p.index);
            if(test.wall)for(var shot:volley)require(shot.end().z<=8.00001,"projectile passes wall");
            if(volley.size()>1){long different=volley.stream().map(AmmoProjectileVisuals.Shot::end).distinct().count();require(different>1,"pellets actually spread");}
        }catch(Throwable error){p.receiveError=error;}
    }
    public static void beginFrame(){if(instance!=null)instance.frameModels=0;}
    public static void modelDrawn(){if(instance!=null)instance.frameModels++;}
    public static void captureFrame(){
        var p=instance;if(p==null||p.finished||p.stage!=3||p.shots==null||p.shotCaptured)return;
        var test=p.cases.get(p.index);if(test.image==null)return;
        try {
            if(activeCount()==0||p.frameModels==0)return;
            var c=Minecraft.getInstance();
            Field f=ClientAmmoProjectiles.class.getDeclaredField("model");f.setAccessible(true);
            if(f.get(null)==null)return;
            try(var image=Screenshot.takeScreenshot(c.getMainRenderTarget())){
                int gold=0;
                for(int y=40;y<500;y++)for(int x=0;x<1000;x++){
                    int color=image.getPixelRGBA(x,y);int red=color&255,green=(color>>8)&255,blue=(color>>16)&255;
                    if(red>175&&green>130&&blue<130)gold++;
                }
                if(gold<4)return;
                image.writeToFile(p.out.resolve(test.image));
            }
            p.shotCaptured=true;
        }catch(Throwable error){p.receiveError=error;}
    }
    static int activeCount()throws Exception {Field f=ClientAmmoProjectiles.class.getDeclaredField("FLIGHTS");f.setAccessible(true);return ((Collection<?>)f.get(null)).size();}
    static void require(boolean test,String reason){if(!test)throw new AssertionError(reason);}
    void finish(Minecraft c,String text){if(finished)return;finished=true;try{Files.writeString(out.resolve("resultado-cliente.txt"),text);}catch(Exception e){e.printStackTrace();}c.stop();}
}
