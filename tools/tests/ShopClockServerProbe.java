package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.*;
import dev.espiral.arsenal.registry.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.nbt.CompoundTag;
import java.nio.file.*;
import java.util.*;

public final class ShopClockServerProbe implements ModInitializer {
 public void onInitialize(){ServerLifecycleEvents.SERVER_STARTED.register(server->{
  String result;
  try {
   var level=server.overworld();level.getChunkAt(new BlockPos(0,150,0));
   var one=player(server,"ClockOne");var two=player(server,"ClockTwo");
   for(var type:List.of(ModEntities.AGATHA,ModEntities.VERISSIMO)) {
    var npc=type.create(level);npc.moveTo(0,150,0);level.addFreshEntity(npc);
    int shop=type==ModEntities.AGATHA?0:1;
    long now=level.getGameTime();require(npc.select(one,shop),"shop opens");
    long deadline=npc.shopRefreshDeadline(shop);
    require(deadline==now+OrderNpcEntity.MISSION_REFRESH_TICKS,"exact twenty-minute game-time deadline");
    server.getWorldData().overworldData().setGameTime(now+17);
    require(npc.select(two,shop)&&npc.shopRefreshDeadline(shop)==deadline,"second buyer does not restart timer");
    require(one.containerMenu.stillValid(one)&&two.containerMenu.stillValid(two),"simultaneous sessions stay valid");
    var tag=new CompoundTag();npc.addAdditionalSaveData(tag);var restored=type.create(level);restored.readAdditionalSaveData(tag);
    require(restored.shopRefreshDeadline(shop)==deadline,"deadline persisted across load");
    if(type==ModEntities.AGATHA) {
     require(npc.select(one,1)&&npc.shopRefreshDeadline(1)<0,"fixed items explicitly identified");
     require(npc.shopRefreshDeadline(0)==deadline,"fixed shop leaves ritual deadline intact");
    }
    server.getWorldData().overworldData().setGameTime(deadline-1);npc.tick();
    require(npc.select(one,shop)&&npc.shopRefreshDeadline(shop)==deadline,"no premature refresh");
    server.getWorldData().overworldData().setGameTime(deadline);npc.tick();
    require(npc.select(one,shop)&&npc.shopRefreshDeadline(shop)==deadline+OrderNpcEntity.MISSION_REFRESH_TICKS,"reopening at expiry starts renewed catalog");
    one.closeContainer();two.closeContainer();npc.discard();
   }
   result="PASS: Agatha and Verissimo use their real twenty-minute catalog deadlines; second buyers do not restart them, saves preserve them, fixed Agatha items are marked fixed, and catalog expiry/reopening renews the clock.";
  }catch(Throwable error){error.printStackTrace();result="FAIL: "+error;}
  try{Files.writeString(Path.of("result.txt"),result);}catch(Exception e){throw new RuntimeException(e);}
  System.out.println(result);server.halt(false);
 });}
 static ServerPlayer player(MinecraftServer server,String name){
  var p=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),name));
  p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p);p.moveTo(.5,150,1.5);
  ((AttachmentTarget)p).setAttached(ModAttachments.COMPLETED_NPC_INTRODUCTIONS,List.of("agatha","verissimo"));return p;
 }
 static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
