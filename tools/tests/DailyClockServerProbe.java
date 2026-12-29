package dev.espiral.arsenal.tests;

import dev.espiral.arsenal.registry.*;
import dev.espiral.arsenal.system.*;
import dev.espiral.arsenal.entity.OrderNpcKind;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.*;
import java.nio.file.*;
import java.util.List;

public final class DailyClockServerProbe implements ModInitializer {
 public void onInitialize(){ServerLifecycleEvents.SERVER_STARTED.register(server->{
  String result;
  try {
   long period=10_800_000L;
   for(long cycle:new long[]{0,1,1_000,100_000_000}) {
    long start=cycle*period;
    require(DailyQuests.millisUntilNextCycle(start)==period,"new cycle has full duration");
    require(DailyQuests.millisUntilNextCycle(start+1)==period-1,"cycle elapsed time");
    require(DailyQuests.millisUntilNextCycle(start+period-1)==1,"last millisecond");
    require(DailyQuests.millisUntilNextCycle(start+period)==period,"cycle rollover");
   }
   var catalog=NpcTrades.create(OrderNpcKind.MARCELA,0,net.minecraft.util.RandomSource.create(),false);
   checkPrices(catalog);
   var marcela=ModEntities.MARCELA.create(server.overworld());
   var saved=new CompoundTag();marcela.addAdditionalSaveData(saved);
   var legacy=new MerchantOffers();
   for(Item medicine:List.of(ModItems.MELATONINA,ModItems.LISDEXANFETAMINA,ModItems.ANTIEMETICO))
    legacy.add(new MerchantOffer(new ItemStack(ModItems.CREDITOS),new ItemStack(medicine),999,0,0));
   saved.putInt("EspiralNpcShopVersion",10);saved.put("EspiralShop0",legacy.createTag());
   marcela.readAdditionalSaveData(saved);checkPrices(marcela.getOffers());
   require(marcela.getOffers().stream().anyMatch(o->o.getResult().is(ModItems.CICATRIZANTE)&&o.getBaseCostA().getCount()==1),"old healing price retained");
   require(marcela.getOffers().stream().anyMatch(o->o.getResult().is(ModItems.ADRENALINA)&&o.getBaseCostA().getCount()==3),"adrenaline price retained");
   var current=new CompoundTag();marcela.addAdditionalSaveData(current);
   require(current.getInt("EspiralNpcShopVersion")==11,"saved catalog version upgraded");
   var reloaded=ModEntities.MARCELA.create(server.overworld());reloaded.readAdditionalSaveData(current);checkPrices(reloaded.getOffers());
   result="PASS: three new medicines cost two credits, saved Marcela catalogs migrate and persist, existing medicines retain prices; three-hour countdown boundaries and rollover.";
  }catch(Throwable error){error.printStackTrace();result="FAIL: "+error;}
  try{Files.writeString(Path.of("result.txt"),result);}catch(Exception error){throw new RuntimeException(error);}
  System.out.println(result);server.halt(false);
 });}
 static void checkPrices(MerchantOffers catalog){
  for(Item item:List.of(ModItems.MELATONINA,ModItems.LISDEXANFETAMINA,ModItems.ANTIEMETICO))
   require(catalog.stream().anyMatch(o->o.getResult().is(item)&&o.getResult().getCount()==1
      &&o.getBaseCostA().is(ModItems.CREDITOS)&&o.getBaseCostA().getCount()==2),"two-credit price for "+item);
 }
 static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
