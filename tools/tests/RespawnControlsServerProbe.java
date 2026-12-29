package dev.espiral.arsenal.tests;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.registry.*;
import dev.espiral.arsenal.system.*;
import dev.espiral.arsenal.worldgen.SurfaceTemplatePiece;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import java.nio.file.*;
import java.util.*;

/** Real command dispatch, structure waves and block breaking in a disposable dedicated server. */
public final class RespawnControlsServerProbe implements ModInitializer {
    private static final Path MARKER = Path.of("respawn-controls-saved.txt");
    @Override public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            try {
                if (Files.exists(MARKER)) {
                    check(!StructureRespawnSettings.enabled(server), "off survives process restart");
                    check(StructureRespawnSettings.intervalMinutes(server)==7,"minutes survive process restart");
                    command(server,"espiral respawn");
                    log("PASS real process restart preserved off and seven-minute interval");
                    Files.writeString(Path.of("PASS-restart.txt"),"PASS persistent respawn controls\n");
                } else {
                    run(server);
                    command(server,"espiral respawn time 7");
                    command(server,"espiral respawn off");
                    server.saveEverything(true,true,true);
                    Files.writeString(MARKER,"7 off\n");
                    Files.writeString(Path.of("PASS-first.txt"),"PASS permissions, ranges, waves, timer, flame, Ordo breaking\n");
                }
            } catch(Throwable error) {
                error.printStackTrace();
                try { Files.writeString(Path.of("FAIL.txt"),error.toString()); } catch(Exception ignored) {}
            }
            server.halt(false);
        });
    }

    private static void run(MinecraftServer server) throws Exception {
        check(StructureRespawnSettings.enabled(server),"default on");
        check(StructureRespawnSettings.intervalMinutes(server)==120,"default interval preserved");
        ConsumingFlameServerProbe.run(server);
        log("PASS existing flame behavior, no early refill, single miniboss and no chunk generation");
        var level=server.overworld();var data=(AttachmentTarget)level;
        var commands=server.getCommands().getDispatcher();
        for(String denied:List.of("espiral respawn off","espiral respawn time 1")) {
            try { commands.execute(denied,server.createCommandSourceStack().withPermission(0));throw new AssertionError("Unauthorized command accepted"); }
            catch(CommandSyntaxException expected) {}
        }
        for(String invalid:List.of("0","-1","1.5")) {
            try { command(server,"espiral respawn time "+invalid);throw new AssertionError("Invalid interval accepted"); }
            catch(CommandSyntaxException expected) {}
        }
        command(server,"espiral respawn time 2147483647");
        check(StructureRespawnSettings.intervalTicks(server)==2147483647L*1200L,"long conversion cannot overflow int");
        command(server,"espiral respawn time 1");
        command(server,"espiral respawn");
        var p=ConsumingFlameServerProbe.player(server,"RespawnOp");
        p.setGameMode(GameType.SURVIVAL);
        check(commands.execute("espiral respawn off",p.createCommandSourceStack().withPermission(2))==1,"OP survival can configure");
        p.setGameMode(GameType.CREATIVE);
        try { commands.execute("espiral respawn on",p.createCommandSourceStack().withPermission(0));throw new AssertionError("Creative bypassed OP requirement"); }
        catch(CommandSyntaxException expected) {}
        p.setGameMode(GameType.SURVIVAL);
        log("PASS console and survival OP accepted, non-OP creative denied, invalid minutes rejected, overflow prevented");

        // Remove the old flame and protection only in this disposable fixture.
        level.removeBlock(ConsumingFlameServerProbe.FLAME,false);
        level.removeBlock(ConsumingFlameServerProbe.PROTECTION,false);
        data.setAttached(ModAttachments.SUPPRESSED_STRUCTURE_MOBS,List.of());
        level.getEntitiesOfClass(Mob.class,ConsumingFlameServerProbe.AREA).forEach(Entity::discard);
        ConsumingFlameServerProbe.flush(server);
        check(mobs(server)==0,"off blocks a new visitor's wave");
        command(server,"espiral respawn on");
        tick(server);
        check(mobs(server)==2,"first tick spawns only the existing two-entity job budget");
        command(server,"espiral respawn off");
        ConsumingFlameServerProbe.flush(server);
        check(mobs(server)==2,"off pauses a partly spawned job immediately");
        command(server,"espiral respawn on");
        ConsumingFlameServerProbe.flush(server);
        check(mobs(server)==4,"on resumes remaining wave exactly once");
        check(ConsumingFlameServerProbe.count(level,ModEntities.CARNICAL)==1,"one miniboss still enforced");
        String key=StructureMobEntries.structureKeyAt(level,p.blockPosition());
        long last=level.getGameTime();
        level.getEntitiesOfClass(Mob.class,ConsumingFlameServerProbe.AREA).forEach(Entity::discard);
        p.moveTo(40,140,40,0,0);tick(server);
        ConsumingFlameServerProbe.time(server,last+1199);
        p.moveTo(8,140,8,0,0);ConsumingFlameServerProbe.flush(server);
        check(mobs(server)==0,"no revisit before configured minute");
        ConsumingFlameServerProbe.time(server,last+1200);ConsumingFlameServerProbe.flush(server);
        check(mobs(server)==0,"remaining inside does not farm new waves");
        p.moveTo(40,140,40,0,0);tick(server);p.moveTo(8,140,8,0,0);
        ConsumingFlameServerProbe.flush(server);
        check(mobs(server)==4,"revisit refills after exactly one minute");
        log("PASS off blocks new and queued waves, on resumes once, configured revisit timer and miniboss budget preserved");

        level.getEntitiesOfClass(Mob.class,ConsumingFlameServerProbe.AREA).forEach(Entity::discard);
        level.setBlockAndUpdate(ConsumingFlameServerProbe.FLAME,ModBlocks.CONSUMING_FLAME.defaultBlockState());
        long start=level.getGameTime();
        check(data.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES).get(key)==start+1200,"new flame uses one minute");
        command(server,"espiral respawn time 2");
        check(data.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES).get(key)==start+2400,"existing flame deadline updated immediately");
        command(server,"espiral respawn off");
        ConsumingFlameServerProbe.time(server,start+2400);
        ConsumingFlames.update(level,ConsumingFlameServerProbe.FLAME);ConsumingFlameServerProbe.flush(server);
        check(mobs(server)==0,"off blocks due flame refill");
        command(server,"espiral respawn on");
        ConsumingFlames.update(level,ConsumingFlameServerProbe.FLAME);ConsumingFlameServerProbe.flush(server);
        check(mobs(server)==4,"on permits due flame refill");
        check(data.getAttachedOrCreate(ModAttachments.CONSUMING_STRUCTURE_TIMES).get(key)==start+4800,"next flame interval uses current setting");
        log("PASS consuming flames honor off/on and interval changes update saved deadlines");

        var ordo=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(EspiralArsenal.id("ordo_realitas"));
        var piece=new SurfaceTemplatePiece(server.getStructureManager(),EspiralArsenal.id("tests/consuming_flame"),
                new BlockPos(0,140,0),Rotation.NONE,140,0,false);
        level.getChunk(0,0).setStartForStructure(ordo,new StructureStart(ordo,new ChunkPos(0,0),0,new PiecesContainer(List.of(piece))));
        BlockPos block=new BlockPos(8,142,8);
        level.setBlockAndUpdate(block,Blocks.STONE.defaultBlockState());
        check(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"normal survival player");
        check(p.gameMode.destroyBlock(block)&&level.getBlockState(block).isAir(),"survival can break an ordinary block inside Ordo");
        log("PASS real survival destroyBlock inside registered Ordo structure");
    }

    private static long mobs(MinecraftServer server) {return server.overworld().getEntitiesOfClass(Mob.class,ConsumingFlameServerProbe.AREA,Entity::isAlive).size();}
    private static void command(MinecraftServer server,String command)throws Exception {check(server.getCommands().getDispatcher().execute(command,server.createCommandSourceStack())==1,command);}
    private static void tick(MinecraftServer server)throws Exception {var m=StructureMobEntries.class.getDeclaredMethod("tick",MinecraftServer.class);m.setAccessible(true);m.invoke(null,server);}
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void log(String message){System.out.println("[RespawnControls] "+message);}
}
