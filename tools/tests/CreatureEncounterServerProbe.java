package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.block.*;
import dev.espiral.arsenal.entity.*;
import dev.espiral.arsenal.registry.*;
import dev.espiral.arsenal.system.*;
import dev.espiral.arsenal.worldgen.SurfaceTemplatePiece;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraft.world.phys.*;
import java.nio.file.*;
import java.util.*;

/** Runs production AI ticks, template entity placement and real mission-key interactions. */
public final class CreatureEncounterServerProbe implements ModInitializer {
    @Override public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            String result;
            try { run(server); result="PASS: 20-tick Anarchic windup and dodging; half-NEX dungeon health/damage; full-NEX mission-key health/damage; save/reload; no duplicate scaling or leaked placement context."; }
            catch(Throwable error) { error.printStackTrace();result="FAIL: "+error; }
            try { Files.writeString(Path.of("result.txt"),result); } catch(Exception error) { throw new RuntimeException(error); }
            System.out.println(result);server.halt(false);
        });
    }
    static void run(MinecraftServer server) throws Exception {
        var level=server.overworld();level.getChunk(0,0);
        var cow=EntityType.COW.create(level);
        for(var type:List.of(ModEntities.BLOOD_ZOMBIE,ModEntities.SLUDGE_SKELETON,ModEntities.ROOTED,
                ModEntities.ANARCHIC,ModEntities.UNCONTROLLED_ANARCHIC,ModEntities.CARNICAL,ModEntities.ARACNASITA)) {
            for(int nex:List.of(0,1,60,99)) {
                Mob mob=type.create(level);double base=mob.getAttributeBaseValue(Attributes.MAX_HEALTH);
                StructureMobScaling.applyDungeonRespawn(mob,nex);
                checkStats(mob,base,1+nex/200D,"dungeon "+type+" NEX "+nex,cow);
                StructureMobScaling.applyDungeonRespawn(mob,nex);
                checkStats(mob,base,1+nex/200D,"idempotent dungeon",cow);
                StructureMobScaling.applyMission(mob,nex);
                checkStats(mob,base,1+nex/100D,"mission "+type+" NEX "+nex,cow);
                var nbt=mob.saveWithoutId(new CompoundTag());nbt.putString("id",BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
                Mob loaded=(Mob)EntityType.create(nbt,level).orElseThrow();
                checkStats(loaded,base,1+nex/100D,"save/reload "+type,cow);
                close(loaded.getHealth(),loaded.getMaxHealth(),"reload full health");
            }
        }
        var legacy=ModEntities.BLOOD_ZOMBIE.create(level);legacy.addTag("EspiralRevisitNex:60");
        close(StructureMobScaling.damageMultiplier(legacy),1.6,"legacy creatures keep their old damage bonus");
        log("PASS seven creature types at NEX 0/1/60/99; exact half percentages, real health, damage and NBT persistence");
        anarchics(level);
        var player=player(server);
        for(String mission:List.of("sanatorio","carnical")) mission(server,player,mission);
        var pos=new BlockPos(256,151,0);floor(level,pos.offset(-8,-1,-8),24);
        player.moveTo(257,151,2,0,0);NexSystem.setNex(player,99);
        var totem=ModBlocks.ARACNASITA_TOTEM;
        var state=totem.defaultBlockState();level.setBlock(pos,state,3);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.CHAVE_ARACNASITA));
        state.use(level,player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
        var spiders=level.getEntitiesOfClass(AracnasitaEntity.class,new AABB(pos).inflate(20),Entity::isAlive);
        check(spiders.size()==1,"spider key spawns exactly one boss");
        close(spiders.get(0).getMaxHealth(),600*1.99,"spider key uses activating player's NEX");
        check(player.getMainHandItem().isEmpty(),"spider key consumed");
        log("PASS actual Sanatorium, Carnical and Aracnasita key interactions, chests preserved and existing mobs untouched");
        // The real queued dungeon spawn path, not just its shared scaling helper.
        var spawnClass=Arrays.stream(StructureMobEntries.class.getDeclaredClasses()).filter(c->c.getSimpleName().equals("MobSpawn")).findFirst().orElseThrow();
        var constructor=spawnClass.getDeclaredConstructors()[0];constructor.setAccessible(true);
        var spawn=StructureMobEntries.class.getDeclaredMethod("spawn",ServerLevel.class,spawnClass,BoundingBox.class,int.class);spawn.setAccessible(true);
        var nbt=new CompoundTag();nbt.putString("id",BuiltInRegistries.ENTITY_TYPE.getKey(ModEntities.BLOOD_ZOMBIE).toString());
        var location=new Vec3(288.5,151,3.5);floor(level,new BlockPos(284,150,0),16);
        spawn.invoke(null,level,constructor.newInstance(ModEntities.BLOOD_ZOMBIE,nbt,location),new BoundingBox(284,150,0,299,160,15),99);
        var spawned=level.getEntitiesOfClass(BloodZombieEntity.class,new AABB(284,150,0,300,161,16)).get(0);
        checkStats(spawned,ModEntities.BLOOD_ZOMBIE.create(level).getAttributeBaseValue(Attributes.MAX_HEALTH),1.495,"actual dungeon spawn",cow);
        // An exception and a normal completion must both clear the mission-only context.
        try { StructureMobScaling.duringMission(99,()->{throw new IllegalStateException("fixture");}); }
        catch(IllegalStateException expected) { check(expected.getMessage().equals("fixture"),"expected fixture failure"); }
        var normal=ModEntities.BLOOD_ZOMBIE.create(level);StructureMobScaling.applyMissionTemplateEntity(normal);
        close(StructureMobScaling.damageMultiplier(normal),1,"no mission context leaked to unrelated entity");
        log("PASS real dungeon spawn and context cleanup on completion and exception");
        server.getPlayerList().getPlayers().remove(player);
    }
    static void checkStats(Mob mob,double base,double factor,String label,LivingEntity victim) {
        close(mob.getAttributeBaseValue(Attributes.MAX_HEALTH),base*factor,label+" base health");
        close(mob.getMaxHealth(),base*factor,label+" actual health");
        close(DamageSystem.adjust(victim,mob.damageSources().mobAttack(mob),10),10*factor,label+" outgoing damage");
    }
    static void anarchics(ServerLevel level) throws Exception {
        floor(level,new BlockPos(16,159,16),32);
        var start=AnarchicEntity.class.getDeclaredMethod("startRitual",RitualDefinition.class);start.setAccessible(true);
        var pending=AnarchicEntity.class.getDeclaredField("pendingRitual");pending.setAccessible(true);
        for(var type:List.of(ModEntities.ANARCHIC,ModEntities.UNCONTROLLED_ANARCHIC)) {
            for(var ritual:List.of(RitualDefinition.DEFLAGRATION,RitualDefinition.SHOCKWAVE)) {
                for(boolean dodge:List.of(false,true)) {
                    var mob=type.create(level);mob.setNoAi(true);mob.moveTo(24.5,160,24.5,0,0);level.addFreshEntity(mob);
                    var target=EntityType.COW.create(level);target.setNoAi(true);target.moveTo(26.5,160,24.5,0,0);
                    target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);target.setHealth(1000);level.addFreshEntity(target);
                    mob.setTarget(target);start.invoke(mob,ritual);
                    float before=target.getHealth();
                    for(int tick=0;tick<19;tick++){mob.tickCount++;mob.tick();close(target.getHealth(),before,"no early ritual damage");}
                    check(pending.get(mob)==ritual,"ritual pending on tick 19");
                    if(dodge)target.moveTo(30.5,160,24.5,0,0);
                    mob.tickCount++;mob.tick();check(pending.get(mob)==null,"ritual finishes on tick 20");
                    check(dodge?target.getHealth()==before:target.getHealth()<before,"ritual dodge/hit "+type+" "+ritual+" dodge="+dodge);
                    mob.discard();target.discard();
                }
            }
        }
        log("PASS both Anarchics and both rituals: no damage before tick 20, stationary target hit and moving target dodges");
    }
    static void mission(MinecraftServer server,ServerPlayer player,String mission) throws Exception {
        var level=server.overworld();int x=mission.equals("sanatorio")?64:128;
        var origin=new BlockPos(x,151,0);floor(level,origin.below(),16);
        var templateName=mission.equals("carnical")?"casa_carnical":mission;
        var id=EspiralArsenal.id("missions/"+templateName);
        CompoundTag tag=new CompoundTag();tag.put("size",ints(16,8,16));
        ListTag palette=new ListTag();CompoundTag air=new CompoundTag();air.putString("Name","minecraft:air");palette.add(air);
        tag.put("palette",palette);tag.put("blocks",new ListTag());tag.put("entities",new ListTag());
        server.getStructureManager().getOrCreate(id).load(level.holderLookup(Registries.BLOCK),tag);
        ListTag entities=new ListTag();
        var boss=mission.equals("carnical")?ModEntities.CARNICAL:ModEntities.LURDETE_E_ANINHA;
        for(var type:List.of(boss,ModEntities.BLOOD_ZOMBIE)) {
            double offset=type==boss?6.5:10.5;
            CompoundTag entity=new CompoundTag();entity.put("pos",doubles(offset,0,6.5));entity.put("blockPos",ints((int)offset,0,6));
            CompoundTag data=new CompoundTag();data.putString("id",BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
            entity.put("nbt",data);entities.add(entity);
        }
        tag.put("entities",entities);server.getStructureManager().getOrCreate(EspiralArsenal.id("missions/"+templateName+"_missao")).load(level.holderLookup(Registries.BLOCK),tag);
        var registry=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var structure=registry.entrySet().stream().filter(e->e.getKey().location().getNamespace().equals("espiral_arsenal")).findFirst().orElseThrow().getValue();
        var piece=new SurfaceTemplatePiece(server.getStructureManager(),id,origin,Rotation.NONE,151,0,false);
        var chunk=level.getChunk(origin);chunk.setStartForStructure(structure,new StructureStart(structure,chunk.getPos(),0,new PiecesContainer(List.of(piece))));
        chunk.addReferenceForStructure(structure,chunk.getPos().toLong());
        var pos=origin.offset(1,0,1);var totem=mission.equals("sanatorio")?ModBlocks.TOTEM_SANATORIO:ModBlocks.TOTEM_CARNICAL;
        level.setBlock(pos,totem.defaultBlockState(),3);
        var chest=origin.offset(2,0,2);level.setBlock(chest,Blocks.CHEST.defaultBlockState(),3);
        ((net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(chest)).setItem(0,new ItemStack(Items.DIAMOND,7));
        var existing=ModEntities.BLOOD_ZOMBIE.create(level);existing.moveTo(x+3.5,151,3.5,0,0);level.addFreshEntity(existing);
        double original=existing.getMaxHealth();NexSystem.setNex(player,60);player.moveTo(x+1,151,2,0,0);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(MissionProgress.keyFor(mission)));
        level.getBlockState(pos).use(level,player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
        check(player.getMainHandItem().isEmpty(),"mission key consumed "+mission);
        check(level.getBlockState(pos).getValue(MissionTotemBlock.ACTIVE),"mission totem active "+mission);
        var mobs=level.getEntitiesOfClass(Mob.class,new AABB(x,151,0,x+16,159,16),e->e!=existing&&e.isAlive());
        check(mobs.size()==2,"exact authored creature count "+mission+": "+mobs.size());
        for(var mob:mobs)checkStats(mob,((Mob)mob.getType().create(level)).getAttributeBaseValue(Attributes.MAX_HEALTH),1.6,"key "+mission,EntityType.COW.create(level));
        close(existing.getMaxHealth(),original,"existing mob unmodified");
        check(((net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(chest)).getItem(0).getCount()==7,"chest inventory preserved");
    }
    static ServerPlayer player(MinecraftServer server) {
        var p=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),"EncounterQA"));
        p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p){@Override public void send(Packet<?> packet){}};
        server.overworld().addNewPlayer(p);server.getPlayerList().getPlayers().add(p);p.setGameMode(GameType.SURVIVAL);return p;
    }
    static void floor(ServerLevel level,BlockPos origin,int size) {
        for(int x=0;x<size;x++)for(int z=0;z<size;z++)level.setBlock(origin.offset(x,0,z),Blocks.STONE.defaultBlockState(),2);
    }
    static ListTag ints(int... values){var t=new ListTag();for(int n:values)t.add(IntTag.valueOf(n));return t;}
    static ListTag doubles(double... values){var t=new ListTag();for(double n:values)t.add(DoubleTag.valueOf(n));return t;}
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void close(double actual,double expected,String message){check(Math.abs(actual-expected)<0.002,message+": expected "+expected+", got "+actual);}
    static void log(String message){System.out.println("[CreatureEncounter] "+message);}
}
