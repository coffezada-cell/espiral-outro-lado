package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.OrderNpcKind;
import dev.espiral.arsenal.item.MedicationItem;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.registry.ModItems;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import java.nio.file.*;
import java.util.*;

public final class Medications13ServerProbe implements ModInitializer {
 public void onInitialize() {
  ServerLifecycleEvents.SERVER_STARTED.register(server -> {
   String result;
   try {
    server.overworld().getChunkAt(new BlockPos(0,150,0));
    // Item properties, purchases and exact depletion, independent of dose accumulation.
    var offers=NpcTrades.create(OrderNpcKind.MARCELA,0,net.minecraft.util.RandomSource.create(1),false);
    Item[] items={ModItems.MELATONINA,ModItems.LISDEXANFETAMINA,ModItems.ANTIEMETICO};
    int[] uses={10,1,4};
    for(int n=0;n<items.length;n++) {
     Item item=items[n];var stack=new ItemStack(item);
     check(stack.getMaxDamage()==uses[n]&&stack.getMaxStackSize()==1,"durability and stack size "+item);
     check(item.getUseAnimation(stack)==UseAnim.BOW,"bow animation");
     check(offers.stream().anyMatch(o->o.getResult().is(item)&&o.getResult().getCount()==1
       &&o.getBaseCostA().is(ModItems.CREDITOS)&&o.getBaseCostA().getCount()==2),"Marcela two-credit price");
     for(int dose=1;dose<=uses[n];dose++) {
      var p=player(server);p.setItemInHand(InteractionHand.MAIN_HAND,stack);
      item.finishUsingItem(stack,p.level(),p);
      check(dose==uses[n]?stack.isEmpty():stack.getDamageValue()==dose,"one wear per completed use "+dose);
     }
    }
    var p=player(server);var lisdex=use(p,ModItems.LISDEXANFETAMINA);
    check(lisdex.isEmpty()&&EffortManager.getCurrent(p)==5,"lisdex immediate five");
    tick(p,19);check(EffortManager.getCurrent(p)==5,"no premature pulse");
    tick(p,1);check(EffortManager.getCurrent(p)==6,"first pulse at one second");
    tick(p,180);check(EffortManager.getCurrent(p)==15,"ten pulses in ten seconds");
    tick(p,40);check(EffortManager.getCurrent(p)==15,"stops after ten seconds");
    p=player(server);var anti=use(p,ModItems.ANTIEMETICO);
    check(anti.getDamageValue()==1&&EffortManager.getCurrent(p)==2,"anti immediate two and durability");
    tick(p,40);check(EffortManager.getCurrent(p)==4,"anti two timed pulses");
    tick(p,40);check(EffortManager.getCurrent(p)==4,"anti stops");
    p=player(server);use(p,ModItems.LISDEXANFETAMINA);use(p,ModItems.ANTIEMETICO);
    tick(p,200);check(EffortManager.getCurrent(p)==19,"different medicines recover independently");
    p=player(server);use(p,ModItems.LISDEXANFETAMINA);tick(p,20);use(p,ModItems.LISDEXANFETAMINA);
    tick(p,200);check(EffortManager.getCurrent(p)==21,"repeat dose refreshes without duplicate schedules");
    // Actual sleep hook: interrupted sleep retains the dose, complete sleep consumes it once.
    p=player(server);use(p,ModItems.MELATONINA);
    sleep(p,20);check(EffortManager.getCurrent(p)==0&&((AttachmentTarget)p).getAttachedOrCreate(ModAttachments.MELATONIN_PENDING),"interrupted sleep retains bonus");
    sleep(p,100);check(EffortManager.getCurrent(p)==35,"full sleep gains 25% plus 10%");
    EffortManager.set(p,0,100);sleep(p,100);check(EffortManager.getCurrent(p)==25,"bonus consumed once");
    p=player(server);((AttachmentTarget)p).setAttached(ModAttachments.NEX_V2_CLASS,"ocultista");
    EffortManager.set(p,0,100);use(p,ModItems.MELATONINA);sleep(p,100);
    check(EffortManager.getCurrent(p)==60,"occultist gets 50% plus 10%");
    p=player(server);EffortManager.set(p,99,100);use(p,ModItems.LISDEXANFETAMINA);tick(p,200);
    check(EffortManager.getCurrent(p)==100&&EffortManager.getMax(p)==100,"never exceeds or increases maximum");
    p=player(server);p.setGameMode(GameType.CREATIVE);var creative=use(p,ModItems.ANTIEMETICO);
    check(creative.getDamageValue()==0,"creative keeps durability");
    p=player(server);
    for(Item item:List.of(ModItems.MELATONINA,ModItems.LISDEXANFETAMINA,ModItems.ANTIEMETICO,ModItems.MELATONINA))use(p,item);
    use(p,ModItems.ADRENALINA);check(p.hasEffect(ModEffects.DEPENDENT),"fifth mixed dose triggers same dependence");
    use(p,ModItems.ANTIEMETICO);check(!p.hasEffect(ModEffects.DEPENDENT),"new dose relieves withdrawal");
    tick(p,399);AdrenalineManager.tick(p);check(!p.hasEffect(ModEffects.DEPENDENT),"relief lasts twenty seconds");
    tick(p,1);AdrenalineManager.tick(p);check(p.hasEffect(ModEffects.DEPENDENT),"withdrawal returns");
    for(int dose=7;dose<=10;dose++)use(p,ModItems.MELATONINA);
    check(!p.isAlive(),"ten mixed doses trigger existing overdose rule");
    var fresh=player(server);
    check(!((AttachmentTarget)fresh).getAttachedOrCreate(ModAttachments.MELATONIN_PENDING)
      &&((AttachmentTarget)fresh).getAttachedOrCreate(ModAttachments.LISDEX_RECOVERY).isEmpty(),"per-player isolation");
    result="PASS: 10/1/4 durability, bow use, Marcela prices; immediate and timed PE at exact second intervals, independent effects and refresh; actual interrupted/completed sleep hook, +10% normal/occultist, one-time bonus; max PE clamp, creative durability, shared dependence/relief/overdose and player isolation.";
   }catch(Throwable error){error.printStackTrace();result="FAIL: "+error;}
   try{Files.writeString(Path.of("result.txt"),result);}catch(Exception error){throw new RuntimeException(error);}
   System.out.println(result);server.halt(false);
  });
 }
 static ServerPlayer player(MinecraftServer server) {
  var p=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),"MedicineQA"));
  p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p);
  p.moveTo(.5,150,.5);p.setGameMode(GameType.SURVIVAL);EffortManager.set(p,0,100);return p;
 }
 static ItemStack use(ServerPlayer p,Item item) {
  var stack=new ItemStack(item);p.setItemInHand(InteractionHand.MAIN_HAND,stack);item.finishUsingItem(stack,p.level(),p);return stack;
 }
 static void tick(ServerPlayer p,int count) {
  for(int i=0;i<count;i++) {p.server.getWorldData().overworldData().setGameTime(p.level().getGameTime()+1);MedicationManager.tick(p);}
 }
 static void sleep(ServerPlayer p,int ticks) throws Exception {
  var pos=new BlockPos(0,150,0);p.serverLevel().setBlock(pos,Blocks.RED_BED.defaultBlockState(),3);
  p.startSleeping(pos);var f=Player.class.getDeclaredField("sleepCounter");f.setAccessible(true);f.setInt(p,ticks);
  p.stopSleepInBed(false,true);
 }
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
