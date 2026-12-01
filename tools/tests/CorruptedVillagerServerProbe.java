package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.*;
import dev.espiral.arsenal.registry.*;
import dev.espiral.arsenal.system.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import java.nio.file.*;
import java.util.*;

/** Real server integration, with controlled game time rather than waiting ten minutes per mob. */
public final class CorruptedVillagerServerProbe implements ModInitializer {
    static final EntityType<? extends Mob>[] TYPES=new EntityType[]{ModEntities.BLOOD_VILLAGER,ModEntities.SLUDGE_VILLAGER,ModEntities.ANARCHIC_VILLAGER,ModEntities.EXISTIDO_VILLAGER};
    static final EntityType<? extends Mob>[] MATURE=new EntityType[]{ModEntities.BLOOD_ZOMBIE,ModEntities.SLUDGE_SKELETON,ModEntities.ANARCHIC,ModEntities.EXISTIDO};
    static final AABB AREA=new AABB(-12,130,-12,24,160,24);
    static long conversionTime;
    @Override public void onInitialize(){ServerLifecycleEvents.SERVER_STARTED.register(server->{
        String result;
        try {
            var l=server.overworld();conversionTime=l.getGameTime()+200000;server.setDifficulty(Difficulty.NORMAL,true);var p=player(server);
            for(int x=-6;x<=20;x++)for(int z=-6;z<=20;z++)l.setBlockAndUpdate(new BlockPos(x,139,z),Blocks.STONE.defaultBlockState());
            checkStatsDamage(l);checkStages(server);checkDeathLoot(l);checkBudget(p);checkConversion(server,p);
            result="PASS: four eggs/entities; half health, damage and unchanged armor/speed; melee and ritual damage; "
                    +"4/8-minute and 5-minute texture boundaries, saved timer/health; 10-minute maturity preserves health ratio, name, equipment and effects without death loot; "
                    +"sludge villager dies without corpse; shared lifetime NEX limit 10 including mature lineage; "
                    +"fragile-membrane 38% gate, dominant element and tie randomization; no duplicate vanilla zombie villager.";
        }catch(Throwable error){error.printStackTrace();result="FAIL "+error;}
        try{Files.writeString(Path.of("result.txt"),result);}catch(Exception e){throw new RuntimeException(e);}System.out.println(result);server.halt(false);
    });}
    static void checkStatsDamage(ServerLevel l)throws Exception {
        for(int i=0;i<4;i++){
            Mob ordinary=MATURE[i].create(l),variant=TYPES[i].create(l);
            require(Math.abs(variant.getMaxHealth()*2-ordinary.getMaxHealth())<.001,"half HP "+i);
            for(var attribute:List.of(Attributes.ARMOR,Attributes.MOVEMENT_SPEED))require(variant.getAttributeValue(attribute)==ordinary.getAttributeValue(attribute),"same stats "+i);
            Cow a=target(l),b=target(l);ordinary.getRandom().setSeed(123);variant.getRandom().setSeed(123);
            require(ordinary.doHurtTarget(a)&&variant.doHurtTarget(b),"attack succeeds "+i);
            float damage=1000-a.getHealth(),half=1000-b.getHealth();require(Math.abs(damage*.5-half)<.001,"half melee damage "+i+" "+damage+"/"+half);
            if(i==2){
                var method=AnarchicEntity.class.getDeclaredMethod("damageWithRitual",LivingEntity.class,float.class);method.setAccessible(true);
                a=target(l);b=target(l);method.invoke(ordinary,a,20F);method.invoke(variant,b,20F);
                require(Math.abs((1000-a.getHealth())*.5-(1000-b.getHealth()))<.001,"half anarchic ritual");
            }
            if(i==3){
                var method=ExistidoEntity.class.getDeclaredMethod("castUnmakeSynapse",LivingEntity.class);method.setAccessible(true);
                a=target(l);b=target(l);method.invoke(ordinary,a);method.invoke(variant,b);
                require(Math.abs((1000-a.getHealth())*.5-(1000-b.getHealth()))<.001,"half knowledge ritual");
            }
        }
    }
    static void checkStages(MinecraftServer server){
        var l=server.overworld();
        for(int i=0;i<4;i++){
            clear(l);time(server,100);Mob mob=TYPES[i].create(l);mob.moveTo(5,140,5,0,0);mob.setNoAi(true);
            mob.setCustomName(Component.literal("CorruptionProbe"));mob.setHealth(mob.getMaxHealth()*.5F);
            mob.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.STICK));mob.addEffect(new MobEffectInstance(MobEffects.GLOWING,10000));l.addFreshEntity(mob);
            var variant=(CorruptedVillager)mob;variant.corruption().tick(mob);
            time(server,4899);variant.corruption().tick(mob);require(variant.transformationStage()==0,"before 4 minutes");
            time(server,4900);variant.corruption().tick(mob);require(variant.transformationStage()==(i<2?1:0),"4 minute stage");
            time(server,6100);variant.corruption().tick(mob);require(variant.transformationStage()==(i==3?0:1),"5 minute stage");
            time(server,9700);variant.corruption().tick(mob);require(variant.transformationStage()==(i<2?2:i==2?1:0),"8 minute stage");
            var tag=new CompoundTag();mob.saveWithoutId(tag);mob.discard();Mob loaded=TYPES[i].create(l);loaded.load(tag);l.addFreshEntity(loaded);
            require(Math.abs(loaded.getHealth()-loaded.getMaxHealth()*.5F)<.001,"saved half health not migrated upward");
            time(server,12099);((CorruptedVillager)loaded).corruption().tick(loaded);require(!loaded.isRemoved(),"not mature early");
            int items=l.getEntitiesOfClass(ItemEntity.class,AREA).size();
            loaded.yBodyRot=30;loaded.yHeadRot=45;
            time(server,12100);((CorruptedVillager)loaded).corruption().tick(loaded);require(loaded.isRemoved(),"mature after 10 minutes");
            var matureType=MATURE[i];
            var mature=l.getEntitiesOfClass(Mob.class,AREA,m->m.getType()==matureType).stream().findFirst().orElseThrow();
            require(Math.abs(mature.getHealth()-mature.getMaxHealth()*.5F)<.001,"preserves damage fraction");
            require(mature.yBodyRot==30&&mature.yHeadRot==45,"body and head orientation preserved");
            require(mature.getTags().contains(VillagerCorruptionProgress.ORIGIN_TAG)&&mature.hasEffect(MobEffects.GLOWING),"origin and status copied");
            require(mature.getMainHandItem().is(Items.STICK)&&"CorruptionProbe".equals(mature.getName().getString()),"gear and name copied");
            require(l.getEntitiesOfClass(ItemEntity.class,AREA).size()==items,"no transformation loot");
        }
    }
    static void checkDeathLoot(ServerLevel l){
        clear(l);var mob=ModEntities.SLUDGE_VILLAGER.create(l);mob.moveTo(4,140,4,0,0);l.addFreshEntity(mob);
        mob.hurt(l.damageSources().genericKill(),Float.MAX_VALUE);
        require(l.getEntitiesOfClass(DeadSludgeSkeletonEntity.class,AREA).isEmpty(),"no dead sludge villager");
        require(l.getEntitiesOfClass(ItemEntity.class,AREA).stream().anyMatch(item->item.getItem().is(ModItems.CHAVE_MORTE)),"sludge loot remains identical");
    }
    static void checkBudget(ServerPlayer p){
        var d=(AttachmentTarget)p;NexSystem.setNex(p,0);d.setAttached(ModAttachments.CORRUPTED_VILLAGER_NEX_KILLS,0);
        for(int i=0;i<12;i++)NexSystem.recordParanormalKill(p,TYPES[i%4].create(p.level()));
        require(d.getAttachedOrCreate(ModAttachments.CORRUPTED_VILLAGER_NEX_KILLS)==10,"ten shared kills");
        require(d.getAttachedOrCreate(ModAttachments.NEX_V2_KILLS)==10,"only ten NEX awards");
        Mob mature=ModEntities.ANARCHIC.create(p.level());mature.addTag(VillagerCorruptionProgress.ORIGIN_TAG);NexSystem.recordParanormalKill(p,mature);
        require(d.getAttachedOrCreate(ModAttachments.NEX_V2_KILLS)==10,"mature form cannot bypass cap");
    }
    static void checkConversion(MinecraftServer server,ServerPlayer p)throws Exception{
        var l=server.overworld();clear(l);time(server,conversionTime);
        var update=MembraneManager.class.getDeclaredMethod("updateLevel",ServerLevel.class);update.setAccessible(true);update.invoke(null,l);
        var seedYes=seed(true);var seedNo=seed(false);
        var healthy=EntityType.VILLAGER.create(l);healthy.moveTo(5,140,5,0,0);l.addFreshEntity(healthy);l.random.setSeed(seedYes);healthy.hurt(l.damageSources().genericKill(),Float.MAX_VALUE);
        require(l.getEntitiesOfClass(Mob.class,AREA,m->m instanceof CorruptedVillager).isEmpty(),"no conversion in intact membrane");clear(l);
        for(int i=0;i<4;i++){var m=ModEntities.BLOOD_ZOMBIE.create(l);m.setNoAi(true);m.moveTo(4+i,140,4,0,0);l.addFreshEntity(m);}
        for(int i=0;i<2;i++){var m=ModEntities.SLUDGE_SKELETON.create(l);m.setNoAi(true);m.moveTo(4+i,140,6,0,0);l.addFreshEntity(m);}
        update.invoke(null,l);require(MembraneManager.stageAt(l,p.position())>0,"fragile membrane test region");
        for(int i=0;i<2;i++){
            var v=EntityType.VILLAGER.create(l);v.moveTo(5,140,5,0,0);l.addFreshEntity(v);
            require(VillagerCorruptionEvents.dominantElement(l,v)==ElementType.BLOOD,"4 blood dominate 2 death");
            l.random.setSeed(i==0?seedNo:seedYes);v.hurt(l.damageSources().genericKill(),Float.MAX_VALUE);
        }
        require(l.getEntitiesOfClass(Mob.class,AREA,m->m instanceof CorruptedVillager).size()==1,"38 percent random gate");
        require(l.getEntitiesOfClass(BloodVillagerEntity.class,AREA).size()==1,"dominant blood chosen");
        // Ties select only tied elements, not a third element.
        clear(l);var center=EntityType.VILLAGER.create(l);center.moveTo(5,140,5,0,0);
        for(int i=0;i<3;i++)for(var type:List.of(ModEntities.SLUDGE_SKELETON,ModEntities.ANARCHIC)){
            var m=type.create(l);m.setNoAi(true);m.moveTo(4+i,140,4,0,0);l.addFreshEntity(m);
        }
        var choices=EnumSet.noneOf(ElementType.class);for(int i=0;i<100;i++)choices.add(VillagerCorruptionEvents.dominantElement(l,center));
        require(choices.equals(EnumSet.of(ElementType.DEATH,ElementType.ENERGY)),"ties randomized among leaders");
        update.invoke(null,l);server.setDifficulty(Difficulty.HARD,true);
        var zombie=EntityType.ZOMBIE.create(l);zombie.moveTo(5,140,5,0,0);l.addFreshEntity(zombie);
        var victim=EntityType.VILLAGER.create(l);victim.moveTo(5,140,5,0,0);l.addFreshEntity(victim);l.random.setSeed(seedYes);
        victim.hurt(l.damageSources().mobAttack(zombie),Float.MAX_VALUE);
        require(l.getEntitiesOfClass(net.minecraft.world.entity.monster.ZombieVillager.class,AREA).isEmpty(),"no duplicate vanilla zombie villager");
        require(l.getEntitiesOfClass(Mob.class,AREA,m->m instanceof CorruptedVillager).size()==1,"one elemental conversion on zombie kill");
    }
    static long seed(boolean success){for(long s=0;s<100000;s++)if((RandomSource.create(s).nextFloat()<.38F)==success)return s;throw new AssertionError();}
    static Cow target(ServerLevel l){var cow=EntityType.COW.create(l);cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);cow.setHealth(1000);return cow;}
    static void clear(ServerLevel l){l.getEntitiesOfClass(Mob.class,AREA).forEach(Entity::discard);l.getEntitiesOfClass(ItemEntity.class,AREA).forEach(Entity::discard);}
    static void time(MinecraftServer s,long now){s.getWorldData().overworldData().setGameTime(now);}
    @SuppressWarnings("unchecked")static ServerPlayer player(MinecraftServer s)throws Exception{
        var p=new ServerPlayer(s,s.overworld(),new GameProfile(UUID.randomUUID(),"VillagerProbe"));p.connection=new ServerGamePacketListenerImpl(s,new Connection(PacketFlow.SERVERBOUND),p);p.moveTo(5,140,5,0,0);s.overworld().addNewPlayer(p);s.getPlayerList().getPlayers().add(p);
        var f=net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");f.setAccessible(true);((Map<UUID,ServerPlayer>)f.get(s.getPlayerList())).put(p.getUUID(),p);return p;
    }
    static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
}
