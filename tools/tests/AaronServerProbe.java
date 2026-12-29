package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.*;
import dev.espiral.arsenal.item.*;
import dev.espiral.arsenal.menu.*;
import dev.espiral.arsenal.registry.*;
import dev.espiral.arsenal.system.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;
import java.util.*;

public final class AaronServerProbe implements ModInitializer {
 public void onInitialize() {
  ServerLifecycleEvents.SERVER_STARTED.register(server->{
   String result;
   try {
    var level=server.overworld();level.getChunkAt(new BlockPos(0,150,0));
    var aaron=ModEntities.AARON.create(level);aaron.moveTo(0,150,0);level.addFreshEntity(aaron);
    check(aaron.kind()==OrderNpcKind.AARON&&aaron.isNoAi()&&aaron.isNoGravity(),"Aaron identity and stationary flags");
    Vec3 before=aaron.position();aaron.push(1,1,1);aaron.travel(new Vec3(1,0,0));aaron.knockback(4,1,1);
    check(before.equals(aaron.position())&&aaron.getDeltaMovement().equals(Vec3.ZERO),"stationary NPC");
    check(aaron.getName().getStyle().getColor().getValue()==0xFF5555,"light red NPC name");
    check(NpcDialogueData.introduction(OrderNpcKind.AARON).size()==5&&NpcDialogueData.smallTalk(OrderNpcKind.AARON).size()==5,"all supplied dialogue lines");
    var styled=NpcDialogueManager.class.getDeclaredMethod("styledLine",OrderNpcKind.class,String.class);styled.setAccessible(true);
    var line=(net.minecraft.network.chat.Component)styled.invoke(null,OrderNpcKind.AARON,"<Aaron> ...");
    check(line.getSiblings().get(0).getStyle().getColor().getValue()==0xFF5555
      &&line.getSiblings().get(1).getStyle().getColor().getValue()==0xFFFFFF,"only speaker name is red");
    var offers=NpcTrades.aaronSkills(0,false);check(offers.size()==19,"nineteen skill offers");
    int[] prices={11,13,9,16,14,10,9,10,10,10,14,14,9,9,16,16,16,18,14};
    Item[] extras={Items.POTION,Items.IRON_CHESTPLATE,Items.POTION,Items.IRON_SWORD,ModItems.LONG_AMMO,Items.SHIELD,
      ModItems.SHELL,Items.IRON_SWORD,Items.ENCHANTED_GOLDEN_APPLE,Items.CHORUS_FRUIT,Items.GOLDEN_PICKAXE,
      Items.DIAMOND_SWORD,Items.GOLD_NUGGET,Items.AIR,Items.EMERALD,Items.ARROW,ModItems.KIT_MEDICO,Items.GOLDEN_APPLE,Items.EMERALD};
    int[] amounts={1,1,1,1,2,1,3,1,1,4,1,1,16,0,16,10,1,1,18};
    for(int n=0;n<19;n++) {
     var offer=offers.get(n);check(offer.getBaseCostA().is(ModItems.CREDITOS)&&offer.getBaseCostA().getCount()==prices[n],"unchanged credit price "+n);
     check(amounts[n]==0?offer.getCostB().isEmpty():offer.getCostB().is(extras[n])&&offer.getCostB().getCount()==amounts[n],"extra item "+n);
     for(int done=1;done<=4;done++) {
      var discounted=NpcTrades.aaronSkills(done,done==4).get(n);
      check(discounted.getBaseCostA().getCount()==prices[n]-done,"per-quest discount "+n);
      if(done==4)check(discounted.getCostB().isEmpty(),"all dailies waive extra item "+n);
     }
    }
    check(PotionUtils.getPotion(offers.get(0).getCostB())==Potions.SWIFTNESS
      &&PotionUtils.getPotion(offers.get(2).getCostB())==Potions.STRENGTH,"exact potion requirements");
    check(!offers.get(0).satisfiedBy(new ItemStack(ModItems.CREDITOS,11),PotionUtils.setPotion(new ItemStack(Items.POTION),Potions.WATER)),"wrong potion rejected");
    var one=player(server,"AaronBuyer1");var two=player(server,"AaronBuyer2");
    completed(two,1,false);
    check(aaron.select(one,0)&&one.containerMenu instanceof MerchantMenu,"Aaron shop opens");
    var menu1=(MerchantMenu)one.containerMenu;
    check(aaron.select(two,0)&&two.containerMenu instanceof MerchantMenu,"simultaneous second buyer");
    var menu2=(MerchantMenu)two.containerMenu;
    check(menu1.getOffers().get(0).getBaseCostA().getCount()==11&&menu2.getOffers().get(0).getBaseCostA().getCount()==10,"independent prices");
    menu1.setSelectionHint(0);menu1.getSlot(0).set(new ItemStack(ModItems.CREDITOS,11));
    menu1.getSlot(1).set(PotionUtils.setPotion(new ItemStack(Items.POTION),Potions.SWIFTNESS));
    check(!menu1.getSlot(2).getItem().isEmpty(),"paid recipe provides result");
    menu1.quickMoveStack(one,2);
    check(one.getInventory().countItem(ModItems.skillPaper(SkillDefinition.HIGH_SPEED))==1
      &&menu1.getSlot(0).getItem().isEmpty()&&menu1.getSlot(1).getItem().isEmpty(),"shift trade charges both costs exactly once");
    completed(two,2,false);check(!menu2.stillValid(two),"completion invalidates stale catalog");
    completed(one,4,false);check(DailyQuests.discountState(one).allCompleted(),"all-completed state");
    check(aaron.select(one,0)&&((MerchantMenu)one.containerMenu).getOffers().get(0).getCostB().isEmpty(),"waived extra in real session");
    var discounted=one.containerMenu;completed(one,4,true);
    check(!discounted.stillValid(one)&&DailyQuests.discountState(one).completed()==0,"rotation clears discount and invalidates session");
    check(aaron.select(one,3)&&one.containerMenu instanceof PlayerLinkedMenu,"equip skills from Aaron");
    var skills=(PlayerLinkedMenu)one.containerMenu;check(skills.stillValid(one),"no physical training bench required");
    skills.getSlot(0).set(new ItemStack(ModItems.skillPaper(SkillDefinition.HIGH_SPEED)));
    check(SkillManager.has(one,SkillDefinition.HIGH_SPEED)&&!SkillManager.has(two,SkillDefinition.HIGH_SPEED),"personal loadout state");
    one.moveTo(30,150,0);check(!skills.stillValid(one),"loadout closes when out of reach");one.moveTo(.5,150,1.5);
    one.closeContainer();check(aaron.select(one,1),"daily quests open from Aaron");
    var ivete=ModEntities.IVETE.create(level);ivete.moveTo(0,150,0);
    var verissimo=ModEntities.VERISSIMO.create(level);verissimo.moveTo(0,150,0);
    check(!ivete.select(one,0)&&!verissimo.select(one,3),"old skill/daily choices rejected server-side");
    check(NpcTrades.create(OrderNpcKind.IVETE,0,level.random,false).isEmpty(),"Ivete no longer sells skills");
    var gun=(CommonFirearmItem)ModItems.SNIPER;
    var sniper=new ItemStack(gun);
    check(WeaponData.category(sniper)==3&&WeaponData.element(sniper)==null,"sniper category and normal damage");
    one.setItemInHand(InteractionHand.MAIN_HAND,sniper);EffortManager.set(one,50,50);WeaponAbility.activate(one);
    check(WeaponAbility.SNIPER.stacks(sniper,level.getGameTime())==1,"same critical ability");
    var cow=EntityType.COW.create(level);cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);cow.setHealth(500);
    level.getChunkAt(new BlockPos(20,150,20));
    one.moveTo(20.5,150,20.5,0,0);cow.moveTo(20.5,150.6,21.3,0,0);level.addFreshEntity(cow);
    sniper.getOrCreateTag().putInt("EspiralLoadedAmmo",1);gun.fire(one,InteractionHand.MAIN_HAND,sniper);
    float damage=500-cow.getHealth();check(Math.abs(damage-30)<.02||Math.abs(damage-45)<.02,"standard sniper shot "+damage);
    check(gun.getLoadedAmmo(sniper)==0&&WeaponAbility.SNIPER.stacks(sniper,level.getGameTime())==0,"charge and ammo consumed");
    var outfit=(ArmorItem)ModItems.AARON_OUTFIT;check(outfit.getDefense()==0&&outfit.getToughness()==0,"cosmetic outfit");
    result="PASS: Aaron registration/immobility/red name/dialogues; all nineteen prices and required items/potions, four discount levels and reset, simultaneous player sessions, charged shift-trade; Aaron loadout and personal state/range, transferred menu actions; sniper attributes/ability/live damage, cosmetic armor.";
   }catch(Throwable error){error.printStackTrace();result="FAIL: "+error;}
   try{Files.writeString(Path.of("result.txt"),result);}catch(Exception error){throw new RuntimeException(error);}
   System.out.println(result);server.halt(false);
  });
 }
 static ServerPlayer player(MinecraftServer server,String name) {
  var p=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),name));
  p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p);
  p.moveTo(.5,150,1.5);
  ((AttachmentTarget)p).setAttached(ModAttachments.COMPLETED_NPC_INTRODUCTIONS,Arrays.stream(OrderNpcKind.values()).map(OrderNpcKind::id).toList());
  return p;
 }
 static void completed(ServerPlayer p,int number,boolean old) throws Exception {
  long window=DailyQuests.discountState(p).rotation()-(old?1:0);
  var selected=DailyQuests.class.getDeclaredMethod("selected",ServerPlayer.class);selected.setAccessible(true);
  List<?> quests=(List<?>)selected.invoke(null,p);var rows=new ArrayList<String>();
  for(int i=0;i<number;i++) {
   var q=quests.get(i);var key=q.getClass().getDeclaredMethod("key");var target=q.getClass().getDeclaredMethod("target");key.setAccessible(true);target.setAccessible(true);
   rows.add(window+"|"+key.invoke(q)+"|"+target.invoke(q));
  }
  ((AttachmentTarget)p).setAttached(ModAttachments.DAILY_QUEST_PROGRESS,List.copyOf(rows));
 }
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
