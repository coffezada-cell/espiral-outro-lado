package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.block.ProtectiveLightBehavior;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.registry.*;
import dev.espiral.arsenal.system.*;
import dev.espiral.arsenal.worldgen.SurfaceTemplatePiece;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.phys.AABB;
import java.nio.file.*;
import java.util.*;

/** Isolated integration probe, excluded from the distributed mod. */
public final class ConsumingFlameServerProbe implements ModInitializer {
    static final BlockPos FLAME = new BlockPos(2,140,1), SECOND = new BlockPos(3,140,1), PROTECTION = new BlockPos(1,140,1);
    static final AABB AREA = new AABB(0,140,0,16,148,16);
    static final Path MARKER = Path.of("phase-one.txt");

    @Override public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            String result;
            try {
                if(Files.exists(MARKER)) {
                    var level=server.overworld();level.getChunk(0,0);
                    var expected=Files.readString(MARKER).split("\\n");
                    String key=expected[0];long deadline=Long.parseLong(expected[1]);
                    var data=(AttachmentTarget)level;
                    require(data.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES).get(key)==deadline,"deadline survives restart");
                    require(ConsumingFlames.hasFlame(level,key),"source survives restart");
                    require(ConsumingFlames.negatesProtection(level,PROTECTION),"protection still negated after restart");
                    require(level.getBlockTicks().hasScheduledTick(FLAME,ModBlocks.CONSUMING_FLAME),"scheduled tick survives restart");
                    ConsumingFlames.update(level,FLAME);
                    require(data.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES).get(key)==deadline,"restart does not reset clock");
                    result="PASS restart: saved deadline, source, suppression override and pending scheduled tick.";
                } else {
                    run(server);
                    result="PASS integration: protective fear and fire disabled; two flames share 144000-tick timer; no early wave; "
                            +"two players restore one baseline (3 creatures and 1 miniboss); no duplicate miniboss or catch-up burst; "
                            +"no extra loaded chunks; removing last flame restores protection and cancels refill; no visitor defers refill.";
                }
            }catch(Throwable error){error.printStackTrace();result="FAIL: "+error;}
            try{Files.writeString(Path.of(Files.exists(MARKER)?"result.txt":"failure.txt"),result);}catch(Exception error){throw new RuntimeException(error);}
            System.out.println(result);server.halt(false);
        });
    }

    static void run(MinecraftServer server)throws Exception {
        var level=server.overworld();var data=(AttachmentTarget)level;
        level.getChunk(0,0);
        level.getEntitiesOfClass(Mob.class,AREA.inflate(8)).forEach(Entity::discard);
        for(int x=0;x<16;x++)for(int z=0;z<16;z++) {
            level.setBlockAndUpdate(new BlockPos(x,139,z),Blocks.STONE.defaultBlockState());
            for(int y=140;y<148;y++)level.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
        }
        data.setAttached(ModAttachments.CONSUMING_STRUCTURE_FLAMES,Map.of());
        data.setAttached(ModAttachments.CONSUMING_STRUCTURE_TIMES,Map.of());
        var registry=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var structure=registry.entrySet().stream().filter(e->e.getKey().location().getNamespace().equals("espiral_arsenal"))
                .findFirst().orElseThrow().getValue();
        var templateId=dev.espiral.arsenal.EspiralArsenal.id("tests/consuming_flame");
        var template=server.getStructureManager().getOrCreate(templateId);
        var tag=new CompoundTag();tag.put("size",ints(16,8,16));
        var palette=new ListTag();var air=new CompoundTag();air.putString("Name","minecraft:air");palette.add(air);tag.put("palette",palette);
        tag.put("blocks",new ListTag());var entities=new ListTag();
        for(int i=0;i<4;i++) {
            var info=new CompoundTag();info.put("pos",doubles(5.5+i*2,140-140,6.5));info.put("blockPos",ints(5+i*2,0,6));
            var nbt=new CompoundTag();nbt.putString("id",BuiltInRegistries.ENTITY_TYPE.getKey(i==3?ModEntities.CARNICAL:ModEntities.BLOOD_ZOMBIE).toString());
            nbt.putBoolean("NoAI",true);nbt.putBoolean("PersistenceRequired",true);info.put("nbt",nbt);entities.add(info);
        }
        tag.put("entities",entities);template.load(level.holderLookup(Registries.BLOCK),tag);server.getStructureManager().save(templateId);
        var piece=new SurfaceTemplatePiece(server.getStructureManager(),templateId,new BlockPos(0,140,0),Rotation.NONE,140,0,false);
        var start=new StructureStart(structure,new ChunkPos(0,0),0,new PiecesContainer(List.of(piece)));
        level.getChunk(0,0).setStartForStructure(structure,start);
        String key=StructureMobEntries.structureKeyAt(level,FLAME);require(key!=null,"registered structure found");
        var p=player(server,"ConsumerOne");var p2=player(server,"ConsumerTwo");
        for(var player:List.of(p,p2)) {
            ((AttachmentTarget)player).setAttached(ModAttachments.ENTERED_STRUCTURE_MOBS,List.of(key));
            ((AttachmentTarget)player).setAttached(ModAttachments.STRUCTURE_VISIT_TIMES,List.of(key+"="+level.getGameTime()));
        }
        var mob=ModEntities.BLOOD_ZOMBIE.create(level);mob.setNoAi(true);mob.moveTo(2.5,140,2.5,0,0);level.addFreshEntity(mob);
        level.setBlockAndUpdate(PROTECTION,ModBlocks.PROTECTIVE_FLAME.defaultBlockState());
        require(data.getAttachedOrCreate(ModAttachments.SUPPRESSED_STRUCTURE_MOBS).contains(key),"protection suppresses structure");
        ProtectiveLightBehavior.tick(level.getBlockState(PROTECTION),level,PROTECTION);
        require(mob.hasEffect(ModEffects.FRIGHTENED),"normal protection frightens");mob.removeAllEffects();
        level.setBlockAndUpdate(FLAME,ModBlocks.CONSUMING_FLAME.defaultBlockState());
        require(ConsumingFlames.negatesProtection(level,PROTECTION),"flame overrides structure protection");
        ProtectiveLightBehavior.tick(level.getBlockState(PROTECTION),level,PROTECTION);
        require(!mob.hasEffect(ModEffects.FRIGHTENED),"fear negated");
        mob.tickCount=20;ProtectiveLightBehavior.burn(level,PROTECTION,mob);require(!mob.isOnFire(),"protective fire negated");
        long deadline=data.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES).get(key);
        require(deadline-level.getGameTime()==144000,"two game hours");
        time(server,level.getGameTime()+40);level.setBlockAndUpdate(SECOND,ModBlocks.CONSUMING_FLAME.defaultBlockState());
        require(data.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES).get(key)==deadline,"second flame preserves timer");
        time(server,deadline-1);ConsumingFlames.update(level,FLAME);flush(server);
        require(count(level,ModEntities.BLOOD_ZOMBIE)==1&&count(level,ModEntities.CARNICAL)==0,"not before two hours");
        int chunks=level.getChunkSource().getLoadedChunksCount();
        time(server,deadline);ConsumingFlames.update(level,FLAME);ConsumingFlames.update(level,SECOND);flush(server);
        require(count(level,ModEntities.BLOOD_ZOMBIE)==3,"one baseline regardless of two players");
        require(count(level,ModEntities.CARNICAL)==1,"one miniboss");
        require(level.getChunkSource().getLoadedChunksCount()==chunks,"no chunk generation");
        long next=data.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES).get(key);
        require(next==deadline+144000,"next interval reserved once");
        time(server,next);ConsumingFlames.update(level,FLAME);flush(server);
        require(count(level,ModEntities.BLOOD_ZOMBIE)==3&&count(level,ModEntities.CARNICAL)==1,"no accumulation of living mobs");
        level.removeBlock(SECOND,false);require(ConsumingFlames.hasFlame(level,key),"first flame still active");
        long third=data.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES).get(key);
        level.getEntitiesOfClass(Mob.class,AREA,m->m.getType()==ModEntities.BLOOD_ZOMBIE).forEach(Entity::discard);
        time(server,third);ConsumingFlames.update(level,FLAME);level.removeBlock(FLAME,false);flush(server);
        require(count(level,ModEntities.BLOOD_ZOMBIE)==0,"breaking last flame cancels pending refill");
        require(!ConsumingFlames.hasFlame(level,key)&&!data.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES).containsKey(key),"last removal clears timer");
        mob=ModEntities.BLOOD_ZOMBIE.create(level);mob.setNoAi(true);mob.moveTo(2.5,140,2.5,0,0);level.addFreshEntity(mob);
        ProtectiveLightBehavior.tick(level.getBlockState(PROTECTION),level,PROTECTION);
        require(mob.hasEffect(ModEffects.FRIGHTENED),"protection restored");
        level.setBlockAndUpdate(FLAME,ModBlocks.CONSUMING_FLAME.defaultBlockState());
        long restartDeadline=data.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES).get(key);
        p.moveTo(40,140,40,0,0);p2.moveTo(40,140,40,0,0);
        time(server,restartDeadline);ConsumingFlames.update(level,FLAME);flush(server);
        require(count(level,ModEntities.BLOOD_ZOMBIE)==1,"unoccupied structure defers wave");
        require(data.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES).get(key)==restartDeadline,"deferred timer remains due");
        // Save while still pending, then verify this state in a second real server process.
        Files.writeString(MARKER,key+"\n"+restartDeadline);
        require(Block.getDrops(ModBlocks.CONSUMING_FLAME.defaultBlockState(),level,FLAME,null).stream()
                .anyMatch(stack->stack.is(ModBlocks.CONSUMING_FLAME.asItem())),"block self drop");
    }
    static void time(MinecraftServer server,long now){server.getWorldData().overworldData().setGameTime(now);}
    static long count(ServerLevel level,EntityType<?> type){return level.getEntitiesOfClass(Mob.class,AREA,m->m.isAlive()&&m.getType()==type).size();}
    static void flush(MinecraftServer server)throws Exception {
        var tick=StructureMobEntries.class.getDeclaredMethod("tick",MinecraftServer.class);tick.setAccessible(true);
        for(int i=0;i<5;i++)tick.invoke(null,server);
    }
    @SuppressWarnings("unchecked") static ServerPlayer player(MinecraftServer server,String name)throws Exception {
        var p=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),name));
        p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p);p.moveTo(8,140,8,0,0);
        server.overworld().addNewPlayer(p);server.getPlayerList().getPlayers().add(p);
        var f=net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");f.setAccessible(true);
        ((Map<UUID,ServerPlayer>)f.get(server.getPlayerList())).put(p.getUUID(),p);return p;
    }
    static ListTag ints(int... values){var tag=new ListTag();for(int n:values)tag.add(IntTag.valueOf(n));return tag;}
    static ListTag doubles(double... values){var tag=new ListTag();for(double n:values)tag.add(DoubleTag.valueOf(n));return tag;}
    static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
}
