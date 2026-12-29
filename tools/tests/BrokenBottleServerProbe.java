package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.registry.*;
import dev.espiral.arsenal.system.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import java.nio.file.*;
import java.util.*;

public final class BrokenBottleServerProbe implements ModInitializer {
 private static final BlockPos POS=new BlockPos(0,150,0);
 private static boolean cancelBreak;
 public void onInitialize(){
  PlayerBlockBreakEvents.BEFORE.register((level,player,pos,state,entity)->!cancelBreak);
  ServerLifecycleEvents.SERVER_STARTED.register(server->{
   String result;
   try{
    var l=server.overworld();l.getChunkAt(POS);
    var p=player(server,"BottleQA");p.moveTo(.5,150,-.5);
    var bottle=new ItemStack(ModItems.BROKEN_BOTTLE);
    check(bottle.getMaxDamage()==15&&bottle.getMaxStackSize()==1,"durability and stack size");
    var diamond=new ItemStack(Items.DIAMOND_SWORD);
    for(var attr:List.of(Attributes.ATTACK_DAMAGE,Attributes.ATTACK_SPEED)){
     double a=bottle.getAttributeModifiers(EquipmentSlot.MAINHAND).get(attr).stream().mapToDouble(m->m.getAmount()).sum();
     double b=diamond.getAttributeModifiers(EquipmentSlot.MAINHAND).get(attr).stream().mapToDouble(m->m.getAmount()).sum();
     check(a==b,"diamond sword attributes "+attr);
    }
    check(!ModItems.rewardableWeapons().contains(ModItems.BROKEN_BOTTLE),"obtained by breaking drink, excluded from random rewards");
    check(WeaponData.isWeapon(bottle)&&WeaponData.element(bottle)==null&&WeaponData.category(bottle)==0,"ordinary improvised weapon");
    for(var mode:List.of(GameType.SURVIVAL,GameType.CREATIVE)){
     p.getInventory().clearContent();p.setGameMode(mode);
     var drink=new ItemStack(ModItems.DESERTICA,3);drink.setHoverName(net.minecraft.network.chat.Component.literal("Reserva"));
     p.setItemInHand(InteractionHand.MAIN_HAND,drink);
     l.setBlock(POS,Blocks.DIRT.defaultBlockState(),3);
     check(p.gameMode.destroyBlock(POS)&&l.isEmptyBlock(POS),"real block break "+mode);
     checkFresh(p);
     check(p.getInventory().countItem(ModItems.DESERTICA)==2,"only one consumed "+mode);
     ImprovisedBottle.breakHeldBottle(p,drink);
     check(p.getInventory().countItem(ModItems.BROKEN_BOTTLE)==1,"no repeated conversion");
    }
    p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();
    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.DESERTICA));
    l.setBlock(POS,Blocks.DIRT.defaultBlockState(),3);cancelBreak=true;
    check(!p.gameMode.destroyBlock(POS)&&p.getMainHandItem().is(ModItems.DESERTICA),"canceled break");
    cancelBreak=false;
    var other=player(server,"BottleVictim");other.moveTo(1,150,1);
    var cow=EntityType.COW.create(l);cow.moveTo(1,150,1);
    var zombie=ModEntities.BLOOD_ZOMBIE.create(l);zombie.moveTo(1,150,1);
    for(var target:List.of(cow,zombie,other)){
     p.getInventory().clearContent();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.DESERTICA,2));
     target.invulnerableTime=0;p.attack(target);
     checkFresh(p);
     check(p.getInventory().countItem(ModItems.DESERTICA)==1,"one converted after hitting "+target.getType());
    }
    p.getInventory().clearContent();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.DESERTICA));
    cow.setInvulnerable(true);p.attack(cow);
    check(p.getMainHandItem().is(ModItems.DESERTICA),"rejected damage does not convert");cow.setInvulnerable(false);
    p.getInventory().clearContent();
    for(int i=0;i<36;i++)p.getInventory().setItem(i,new ItemStack(Items.STONE,64));
    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.DESERTICA,2));
    l.setBlock(POS,Blocks.DIRT.defaultBlockState(),3);p.gameMode.destroyBlock(POS);checkFresh(p);
    int dropped=l.getEntitiesOfClass(ItemEntity.class,new AABB(POS).inflate(6),e->e.getItem().is(ModItems.DESERTICA))
      .stream().mapToInt(e->e.getItem().getCount()).sum();
    check(dropped==1,"full inventory preserves remaining drink as drop");
    p.getInventory().clearContent();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.BROKEN_BOTTLE));
    cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);cow.setHealth(200);
    for(int hit=1;hit<=15;hit++){
     cow.invulnerableTime=0;p.attack(cow);
     if(hit<15)check(p.getMainHandItem().is(ModItems.BROKEN_BOTTLE)&&p.getMainHandItem().getDamageValue()==hit,"wear on hit "+hit);
    }
    check(p.getMainHandItem().isEmpty(),"breaks on fifteenth accepted hit");
    result="PASS: diamond sword damage/speed, 15 durability; real survival/creative mining, canceled block break; cow, paranormal mob and player hits; rejected hit; stacked drinks, full inventory and no duplication; fifteen-hit break";
   }catch(Throwable e){e.printStackTrace();result="FAIL: "+e;}
   try{Files.writeString(Path.of("result.txt"),result);}catch(Exception e){throw new RuntimeException(e);}
   System.out.println(result);server.halt(false);
  });
 }
 static ServerPlayer player(MinecraftServer server,String name){
  var p=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),name));
  p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p);
  try{var f=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");f.setAccessible(true);f.setInt(p,0);}
  catch(Exception e){throw new RuntimeException(e);}
  return p;
 }
 static void checkFresh(ServerPlayer p){check(p.getMainHandItem().is(ModItems.BROKEN_BOTTLE)&&p.getMainHandItem().getDamageValue()==0,"fresh broken bottle in hand");}
 static void check(boolean ok,String text){if(!ok)throw new AssertionError(text);}
}
