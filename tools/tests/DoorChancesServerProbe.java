package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.entity.AggressiveBreakDoorGoal;
import dev.espiral.arsenal.registry.ModEntities;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import java.nio.file.*;
import java.util.*;

public final class DoorChancesServerProbe implements ModInitializer {
 private static final BlockPos DOOR=new BlockPos(0,150,1);
 private static final Map<Integer,Long> SEEDS=new HashMap<>();
 private static int breakSounds;
 public void onInitialize(){
  ServerLifecycleEvents.SERVER_STARTED.register(server->{
   String result;ServerPlayer p=null;
   try{
    var l=server.overworld();
    p=new ServerPlayer(server,l,new GameProfile(UUID.randomUUID(),"DoorQA"));
    p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p){
     @Override public void send(Packet<?> packet){
      if(packet instanceof ClientboundSoundPacket sound && sound.getSound().value()==SoundEvents.ITEM_BREAK)breakSounds++;
     }
    };
    server.getPlayerList().getPlayers().add(p);p.moveTo(.5,150,3.5);
    var mob=ModEntities.BLOOD_ZOMBIE.create(l);mob.moveTo(.5,150,.65);mob.setTarget(p);
    var ctor=AggressiveBreakDoorGoal.class.getDeclaredConstructor(Mob.class);ctor.setAccessible(true);
    for(Block block:List.of(Blocks.OAK_DOOR,Blocks.IRON_DOOR,Blocks.OAK_TRAPDOOR,Blocks.IRON_TRAPDOOR)){
     boolean iron=block==Blocks.IRON_DOOR||block==Blocks.IRON_TRAPDOOR;
     int threshold=iron?20:100, step=iron?5:50;
     var goal=ctor.newInstance(mob);
     place(l,block);
     int sounds=breakSounds;
     roll(mob,threshold);goal.tick();
     check(l.getBlockState(DOOR).is(block)&&breakSounds==sounds+1,"initial chance and sound "+block);
     roll(mob,0);goal.tick();
     check(l.getBlockState(DOOR).is(block)&&breakSounds==sounds+1,"one attempt per second and no upper-half duplicate");
     advance(l,19);goal.tick();check(l.getBlockState(DOOR).is(block),"nineteen ticks wait");
     advance(l,1);roll(mob,threshold+step-1);goal.tick();
     check(l.isEmptyBlock(DOOR),"second attempt increased chance "+block);
     if(block instanceof DoorBlock)check(l.isEmptyBlock(DOOR.above()),"both halves removed");
     // Deliberately fail every non-guaranteed chance and verify the eventual 100% attempt.
     goal=ctor.newInstance(mob);place(l,block);sounds=breakSounds;
     int failures=(1000-threshold)/step;
     for(int i=0;i<failures;i++){
      roll(mob,999);goal.tick();check(l.getBlockState(DOOR).is(block),"progressive failed attempt "+i);
      advance(l,20);
     }
     roll(mob,999);goal.tick();
     check(l.isEmptyBlock(DOOR)&&breakSounds==sounds+failures,"guaranteed attempt and one sound per failure "+block);
    }
    var goal=ctor.newInstance(mob);place(l,Blocks.OAK_DOOR);roll(mob,100);goal.tick();
    mob.setTarget(null);advance(l,20);goal.tick();
    mob.setTarget(p);roll(mob,100);goal.tick();
    check(l.getBlockState(DOOR).is(Blocks.OAK_DOOR),"losing aggro resets chance");
    l.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false,server);
    int sounds=breakSounds;advance(l,20);roll(mob,0);goal.tick();
    check(l.getBlockState(DOOR).is(Blocks.OAK_DOOR)&&breakSounds==sounds,"mobGriefing");
    l.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true,server);
    // A different creature and a changed door material start at their initial chance.
    var other=ctor.newInstance(mob);advance(l,20);roll(mob,100);other.tick();
    check(l.getBlockState(DOOR).is(Blocks.OAK_DOOR),"creature-local attempts");
    place(l,Blocks.IRON_DOOR);roll(mob,20);other.tick();
    check(l.getBlockState(DOOR).is(Blocks.IRON_DOOR),"material switch resets chance");
    sounds=breakSounds;roll(mob,0);other.tick();
    check(l.getBlockState(DOOR).is(Blocks.IRON_DOOR)&&breakSounds==sounds,"changing door cannot bypass cooldown");
    advance(l,20);roll(mob,20);other.tick();
    check(l.getBlockState(DOOR).is(Blocks.IRON_DOOR)&&breakSounds==sounds+1,"iron starts at 2% after cooldown");
    // A real combat target must be a survival/adventure player, never another creature.
    place(l,Blocks.OAK_DOOR);goal=ctor.newInstance(mob);
    var cow=net.minecraft.world.entity.EntityType.COW.create(l);cow.moveTo(.5,150,3.5);
    mob.setTarget(cow);sounds=breakSounds;advance(l,20);roll(mob,0);goal.tick();
    check(l.getBlockState(DOOR).is(Blocks.OAK_DOOR)&&breakSounds==sounds,"mob target cannot break a door");
    for(var mode:List.of(net.minecraft.world.level.GameType.CREATIVE,net.minecraft.world.level.GameType.SPECTATOR)){
     p.setGameMode(mode);mob.setTarget(p);advance(l,20);roll(mob,0);goal.tick();
     check(l.getBlockState(DOOR).is(Blocks.OAK_DOOR)&&breakSounds==sounds,"noncombat player target cannot break a door");
    }
    p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);mob.setTarget(p);
    advance(l,20);roll(mob,0);goal.tick();
    check(l.isEmptyBlock(DOOR),"survival player target permits break");
    result="PASS: player-only aggro; wood 10%/+5pp and iron 2%/+0.5pp at exact RNG boundaries; doors and trapdoors; 20-tick interval; both door halves; guaranteed 100%; one ITEM_BREAK packet per failed attempt; aggro, material and per-creature resets; mobGriefing respected. Sound packets="+breakSounds;
   }catch(Throwable e){e.printStackTrace();result="FAIL: "+e;}
   finally{if(p!=null)server.getPlayerList().getPlayers().remove(p);}
   try{Files.writeString(Path.of("result.txt"),result);}catch(Exception e){throw new RuntimeException(e);}
   System.out.println(result);server.halt(false);
  });
 }
 static void place(ServerLevel l,Block b){
  l.removeBlock(DOOR.above(),false);l.removeBlock(DOOR,false);
  l.setBlock(DOOR.below(),Blocks.STONE.defaultBlockState(),2);
  l.setBlock(DOOR,b.defaultBlockState(),2);
  if(b instanceof DoorBlock)l.setBlock(DOOR.above(),b.defaultBlockState().setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER),2);
 }
 static void advance(ServerLevel l,int ticks){l.getServer().getWorldData().overworldData().setGameTime(l.getGameTime()+ticks);}
 static void roll(Mob mob,int value){
  long seed=SEEDS.computeIfAbsent(value,v->{
   for(long i=0;i<100000;i++)if(RandomSource.create(i).nextInt(1000)==v)return i;
   throw new AssertionError("seed "+v);
  });
  mob.getRandom().setSeed(seed);
 }
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
