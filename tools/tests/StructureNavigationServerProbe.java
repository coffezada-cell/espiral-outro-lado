package dev.espiral.arsenal.worldgen;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.item.ElementalStructureMapItem;
import dev.espiral.arsenal.item.OrdoCompassItem;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.ElementalMapSearch;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public class StructureNavigationServerProbe implements ModInitializer {
    private static final Path RESULT = Path.of("/home/yuri/Documents/Codex/2026-08-25/car/outputs/testes-navegacao/resultado.txt");
    private boolean started, finished;
    private int elapsed, loadedBefore, chunksLoadedDuringSearch;
    private ProbePlayer realPlayer, ghostPlayer;
    private StructureStart real;
    private final List<CompletableFuture<?>> reads = new ArrayList<>();
    private record Fixture(StructureStart start, SurfaceTemplatePiece piece) {}

    public void onInitialize() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
            if (started && !finished) chunksLoadedDuringSearch++;
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            try { setup(server); started = true; }
            catch (Throwable error) { fail(server, error); }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!started || finished) return;
            try {
                elapsed++;
                if (elapsed > 1800) throw new AssertionError("Search timed out real="+realPlayer.messages+" ghost="+ghostPlayer.messages);
                boolean success = realPlayer.getMainHandItem().isEmpty();
                boolean exhausted = ghostPlayer.messages.stream().anyMatch(s -> s.contains("map_not_found"));
                if (!success || !exhausted || reads.stream().anyMatch(f -> !f.isDone())) return;
                check(!ghostPlayer.getMainHandItem().isEmpty(), "Rejected ghost consumes no map");
                check(ghostPlayer.messages.stream().noneMatch(s -> s.contains("map_coordinates")), "Ghost sends no coordinates");
                check(realPlayer.messages.stream().anyMatch(s -> s.contains("map_coordinates")), "Real structure sends coordinates");
                check(chunksLoadedDuringSearch == 0, "Search must not load/generate chunks: " + chunksLoadedDuringSearch);
                for (var read : reads) read.join();
                log("PASS concurrent map use: physical historic destination outside current spacing accepted, ghost rejected, map retained on failure");
                log("PASS no generation/load by map or compass; loaded chunks before=" + loadedBefore
                        + " after=" + server.overworld().getChunkSource().getLoadedChunksCount() + " new load events=" + chunksLoadedDuringSearch);
                log("PASS bounded asynchronous search completed in " + elapsed + " ticks");
                finished = true;
                server.halt(false);
            } catch (Throwable error) { fail(server, error); }
        });
    }

    private void setup(MinecraftServer server) throws Exception {
        Files.createDirectories(RESULT.getParent()); Files.writeString(RESULT, "");
        decodeChecks();
        var level = server.overworld();
        level.getDataStorage().set("espiral_structure_navigation", new StructureNavigationIndex());
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var realId = EspiralArsenal.id("energia/game_house");
        var ghostId = EspiralArsenal.id("energia/castelo");
        for (int x = -16; x <= 16; x++) for (int z = -16; z <= 16; z++) {
            var chunk = level.getChunkSource().getChunkNow(x, z);
            if (chunk != null) {chunk.setStartForStructure(registry.get(realId), StructureStart.INVALID_START);chunk.setStartForStructure(registry.get(ghostId), StructureStart.INVALID_START);}
        }
        var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(EspiralArsenal.id("marcos_elementais_extra"));
        var spread = (RandomSpreadStructurePlacement) set.placement();
        var potential = spread.getPotentialStructureChunk(level.getSeed(), 0, 0);
        var realChunk = new ChunkPos(potential.x + 3, potential.z + 3);
        check(!spread.getPotentialStructureChunk(level.getSeed(), realChunk.x, realChunk.z).equals(realChunk), "Historical fixture is outside current placement grid");
        var ghostChunk = spread.getPotentialStructureChunk(level.getSeed(), spread.spacing() * 3, 0);
        var fixture = fixture(level, realId, "worldgen/energia/game_house", realChunk, Rotation.CLOCKWISE_90, false);
        real = fixture.start;
        var ghost = fixture(level, ghostId, "worldgen/energia/castelo", ghostChunk, Rotation.NONE, false);
        check(StructurePresence.verify(level, real).join().isEmpty(), "FULL metadata before placement is not a building");
        place(level, fixture, "worldgen/energia/game_house", Rotation.CLOCKWISE_90);
        check(StructurePresence.verify(level, real).join().isPresent(), "Rotated physically placed building accepted");
        check(StructurePresence.verify(level, ghost.start).join().isEmpty(), "Ghost rejected");
        var serialized = ChunkSerializer.write(level, level.getChunk(realChunk.x, realChunk.z));
        check(StructurePresence.savedStart(level, serialized, realId, realChunk) != null, "Saved start decoding");
        for (var sample : fixture.piece.navigationSamples()) {
            var saved = ChunkSerializer.write(level, level.getChunk(sample.position()));
            check(sample.block().equals(StructurePresence.savedBlock(saved, sample.position())), "Real packed section matches loaded blocks");
        }
        serialized.putString("Status", "minecraft:structure_starts");
        check(StructurePresence.savedStart(level, serialized, realId, realChunk) == null, "Partial chunks rejected");
        log("PASS missing, FULL ghost, physical rotated template, saved palette and partial-chunk regression cases");

        // An old start record on disk with no corresponding terrain must also be rejected.
        var absentChunk = new ChunkPos(1400, 1400);
        var absentTag = new CompoundTag();absentTag.putString("Status", "minecraft:full");absentTag.putInt("xPos", absentChunk.x);absentTag.putInt("zPos", absentChunk.z);
        level.getChunkSource().chunkMap.write(absentChunk, absentTag);
        reads.add(StructurePresence.confirm(level, realId, absentChunk).thenAccept(found -> check(found.isEmpty(), "Saved empty chunk rejected")));

        var plannedGhost = fixture(level, EspiralArsenal.id("ordo_realitas"), "worldgen/ordo_realitas", new ChunkPos(42,42), Rotation.NONE, false);
        var actualBase = fixture(level, EspiralArsenal.id("ordo_realitas"), "worldgen/ordo_realitas", new ChunkPos(50,42), Rotation.COUNTERCLOCKWISE_90, true);
        level.getDataStorage().set("espiral_structure_navigation", new StructureNavigationIndex());
        var load = OrdoWorldLayout.class.getDeclaredMethod("load", CompoundTag.class);load.setAccessible(true);
        var tag = new CompoundTag();tag.putLongArray("Sites", new long[]{plannedGhost.start.getChunkPos().toLong(), actualBase.start.getChunkPos().toLong()});
        level.getDataStorage().set("espiral_ordo_layout", (OrdoWorldLayout) load.invoke(null,tag));
        var compassHolder = new ProbePlayer(server,"CompassProbe");compassHolder.moveTo(plannedGhost.start.getChunkPos().getMiddleBlockX(),64,plannedGhost.start.getChunkPos().getMiddleBlockZ(),0,0);
        var compass = new ItemStack(ModItems.BUSSOLA_DA_ORDEM);
        OrdoCompassItem.updateTarget(compass,level,compassHolder);
        check(NbtUtils.readBlockPos(compass.getTag().getCompound("LodestonePos")).equals(actualBase.start.getBoundingBox().getCenter()), "Compass skips nearer planned ghost");
        var onlyGhost = new CompoundTag();onlyGhost.putLongArray("Sites",new long[]{plannedGhost.start.getChunkPos().toLong()});
        level.getDataStorage().set("espiral_ordo_layout",(OrdoWorldLayout)load.invoke(null,onlyGhost));
        OrdoCompassItem.updateTarget(compass,level,compassHolder);
        check(!compass.getTag().contains("LodestonePos"), "Old ghost compass destination removed");
        log("PASS compass chooses existing base, ignores nearer planned ghost and clears stale target");
        StructureNavigationIndex.record(level, EspiralArsenal.id("ordo_realitas"), actualBase.start.getChunkPos());
        level.getDataStorage().set("espiral_ordo_layout",(OrdoWorldLayout)load.invoke(null,onlyGhost));
        OrdoCompassItem.updateTarget(compass,level,compassHolder);
        check(compass.getTag().contains("LodestonePos"), "Previously generated base outside planned sites is discoverable");
        log("PASS historic base outside planned positions discovered through saved-start index");
        // Restore the valid layout for normal server cleanup.
        level.getDataStorage().set("espiral_ordo_layout", (OrdoWorldLayout)load.invoke(null,tag));

        // Isolate both map types from naturally generated fixtures elsewhere in this test save.
        for(int x=-16;x<=128;x++)for(int z=-16;z<=80;z++){
            var chunk=level.getChunkSource().getChunkNow(x,z);
            if(chunk!=null){chunk.setStartForStructure(registry.get(realId),StructureStart.INVALID_START);chunk.setStartForStructure(registry.get(ghostId),StructureStart.INVALID_START);}
        }
        level.getChunk(realChunk.x,realChunk.z).setStartForStructure(real.getStructure(),real);
        level.getChunk(ghostChunk.x,ghostChunk.z).setStartForStructure(ghost.start.getStructure(),ghost.start);
        realPlayer = new ProbePlayer(server,"RealMapProbe"); ghostPlayer = new ProbePlayer(server,"GhostMapProbe");
        var byUUID = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");byUUID.setAccessible(true);
        @SuppressWarnings("unchecked") var players = (Map<UUID,ServerPlayer>)byUUID.get(server.getPlayerList());
        for (var p:List.of(realPlayer,ghostPlayer)){server.getPlayerList().getPlayers().add(p);players.put(p.getUUID(),p);}
        StructureNavigationIndex.record(level, realId, realChunk);
        StructureNavigationIndex.record(level, ghostId, ghostChunk);
        map(level,realPlayer,realId,realChunk);
        map(level,ghostPlayer,ghostId,ghostChunk);
        loadedBefore = level.getChunkSource().getLoadedChunksCount();
    }

    private void map(ServerLevel level, ProbePlayer player, net.minecraft.resources.ResourceLocation id, ChunkPos target) {
        player.moveTo(target.getMiddleBlockX()+100,64,target.getMiddleBlockZ(),0,0);
        var map = new ItemStack(ModItems.MAPA_ENERGIA);
        var tag = map.getOrCreateTag();tag.putString(ElementalStructureMapItem.REQUESTED_STRUCTURE_TAG,id.toString());
        tag.putBoolean("EspiralMapConfirmed",true);tag.putLong("EspiralMapWorldSeed",level.getSeed());
        tag.putString("EspiralMapStructure",id.toString());tag.putInt("EspiralMapTargetX",123456);tag.putInt("EspiralMapTargetY",64);tag.putInt("EspiralMapTargetZ",123456);
        player.setItemInHand(InteractionHand.MAIN_HAND,map);
        ((ElementalStructureMapItem)map.getItem()).use(level,player,InteractionHand.MAIN_HAND);
        check(player.messages.stream().noneMatch(s->s.contains("map_coordinates")),"Old cached coordinates must never be sent immediately");
    }

    private Fixture fixture(ServerLevel level, net.minecraft.resources.ResourceLocation id, String template, ChunkPos chunk, Rotation rotation, boolean place) {
        var origin = new BlockPos(chunk.getMiddleBlockX(),52,chunk.getMiddleBlockZ());
        var piece = new SurfaceTemplatePiece(level.getStructureManager(),EspiralArsenal.id(template),origin,rotation,12,3,false);
        var start = new StructureStart(level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id),chunk,0,new PiecesContainer(List.of(piece)));
        for (var sample:piece.navigationSamples()) {level.getChunk(sample.position());level.setBlock(sample.position(),Blocks.AIR.defaultBlockState(),2);}
        level.getChunk(chunk.x,chunk.z).setStartForStructure(start.getStructure(),start);
        var fixture = new Fixture(start,piece);
        if(place)place(level,fixture,template,rotation);
        return fixture;
    }

    private void place(ServerLevel level, Fixture fixture, String template, Rotation rotation) {
        var source = level.getStructureManager().getOrCreate(EspiralArsenal.id(template));
        var settings = new StructurePlaceSettings().setRotation(rotation).setIgnoreEntities(true)
                .addProcessor(new BlockIgnoreProcessor(List.of(Blocks.STRUCTURE_VOID,Blocks.STRUCTURE_BLOCK)));
        var bounds=fixture.start.getBoundingBox();
        for(int x=bounds.minX()>>4;x<=bounds.maxX()>>4;x++)for(int z=bounds.minZ()>>4;z<=bounds.maxZ()>>4;z++)level.getChunk(x,z);
        check(source.placeInWorld(level,fixture.piece.templatePosition(),fixture.piece.templatePosition(),settings,level.random,2),"Template placement");
    }

    private void decodeChecks() {
        CompoundTag chunk=new CompoundTag();var section=new CompoundTag();section.putByte("Y",(byte)-1);var states=new CompoundTag();var palette=new ListTag();
        for(int i=0;i<17;i++){var p=new CompoundTag();p.putString("Name","minecraft:test_"+i);palette.add(p);}states.put("palette",palette);
        long[] packed=new long[342];int index=4095;packed[index/12]=16L<<((index%12)*5);states.putLongArray("data",packed);section.put("block_states",states);var sections=new ListTag();sections.add(section);chunk.put("sections",sections);
        check(StructurePresence.savedBlock(chunk,new BlockPos(-17,-1,-33)).toString().equals("minecraft:test_16"),"Negative positions and padded 5-bit palette");
        states.putLongArray("data",new long[0]);check(StructurePresence.savedBlock(chunk,new BlockPos(-17,-1,-33))==null,"Truncated palette rejected");
    }

    private static class ProbePlayer extends ServerPlayer {
        final List<String> messages=new ArrayList<>();
        ProbePlayer(MinecraftServer server,String name){super(server,server.overworld(),new GameProfile(UUID.randomUUID(),name));connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),this);}
        @Override public void sendSystemMessage(Component component){messages.add(component.toString());}
        @Override public void displayClientMessage(Component component, boolean overlay){messages.add(component.toString());}
    }
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static void log(String message){try{Files.writeString(RESULT,message+"\n",StandardOpenOption.APPEND);}catch(Exception e){throw new RuntimeException(e);}}
    private void fail(MinecraftServer server,Throwable error){error.printStackTrace();log("FAIL "+error);finished=true;server.halt(false);}
}
