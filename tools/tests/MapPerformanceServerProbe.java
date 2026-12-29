package dev.espiral.arsenal.worldgen;

import com.google.gson.GsonBuilder;
import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.item.ElementalStructureMapItem;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.ElementalMapSearch;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;

import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;

/** Isolated dedicated-server workload. Never shipped in the production JAR. */
public final class MapPerformanceServerProbe implements ModInitializer {
    private static final boolean MISSION_MODE = Boolean.getBoolean("espiral.mapPerfMission");
    private static final String TEMPLATE = MISSION_MODE ? "missions/casa_carnical" : "worldgen/energia/game_house";
    private static final Path OUTPUT = Path.of(System.getProperty("espiral.mapPerfOutput",
            "/home/yuri/Documents/Codex/2026-08-25/car/outputs/testes-desempenho-mapas" + (MISSION_MODE ? "-missao" : "")));
    private static final ResourceLocation REAL = EspiralArsenal.id(MISSION_MODE ? "missions/carnical" : "energia/game_house");
    private static final ResourceLocation MISSING = EspiralArsenal.id("energia/castelo");
    private static final ChunkPos SITE = new ChunkPos(100, 100);
    private static MapPerformanceServerProbe instance;
    private final List<ProbePlayer> players = new ArrayList<>();
    private final List<Phase> results = new ArrayList<>();
    private final List<ChunkPos> forced = new ArrayList<>();
    private final List<String> csv = new ArrayList<>(List.of("scenario,tick,work_ms,interval_ms,server_thread_cpu_ms,jobs,read_queue"));
    private Field jobsField, queueField, activeField;
    private Phase current;
    private String pending;
    private long headNs, previousHeadNs, previousCpuNs;
    private int ticks, phaseTicks, warmup = 400, chunkLoads, maxJobs, maxQueue;
    private boolean ready, finished, timing, endSeen;
    private int expectedCoordinates, expectedFailures;

    public void onInitialize() {
        instance = this;
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            try { setup(server); ready = true; }
            catch (Throwable error) { fail(server, error); }
        });
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
            if (current != null) { chunkLoads++; current.chunkLoads++; }
        });
        ServerTickEvents.START_SERVER_TICK.register(server -> {
            if (!ready || finished) return;
            try { check(timing, "Timing hook must precede Fabric START callbacks"); act(server); }
            catch (Throwable error) { fail(server, error); }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> endSeen = true);
    }

    // Hooks surround the actual server tick, including Fabric's END_SERVER_TICK handlers.
    public static void tickHead(MinecraftServer server) {
        var self = instance;
        if (self == null || !self.ready || self.finished) return;
        long now = System.nanoTime();
        long cpu = ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
        if (self.current != null && self.previousHeadNs != 0) {
            self.current.intervals.add((now - self.previousHeadNs) / 1e6);
            if (self.previousCpuNs != 0) self.current.cpu.add((cpu - self.previousCpuNs) / 1e6);
        }
        self.previousHeadNs = now;
        self.previousCpuNs = cpu;
        self.headNs = now;
        self.timing = true;
        self.endSeen = false;
    }

    public static void tickTail(MinecraftServer server) {
        var self = instance;
        if (self == null || !self.timing || self.finished) return;
        self.timing = false;
        try {
            check(self.endSeen, "Timing hook must follow Fabric END callbacks");
            if (self.current != null) {
                int jobs = ((Map<?, ?>) self.jobsField.get(null)).size();
                int queue = ((Collection<?>) self.queueField.get(null)).size();
                self.maxJobs = Math.max(self.maxJobs, jobs);
                self.maxQueue = Math.max(self.maxQueue, queue);
                self.current.maxJobs = Math.max(self.current.maxJobs, jobs);
                self.current.maxQueue = Math.max(self.current.maxQueue, queue);
                double ms = (System.nanoTime() - self.headNs) / 1e6;
                self.current.work.add(ms);
                double interval = self.current.intervals.isEmpty() ? 0 : self.current.intervals.get(self.current.intervals.size()-1);
                double cpu = self.current.cpu.isEmpty() ? 0 : self.current.cpu.get(self.current.cpu.size()-1);
                self.csv.add(String.format(Locale.ROOT, "%s,%d,%.6f,%.6f,%.6f,%d,%d",
                        self.current.name, server.getTickCount(), ms, interval, cpu, jobs, queue));
                check(jobs <= 4, "More than four accepted searches");
                check(queue <= 128, "Unbounded disk queue");
            }
            if (self.pending != null) {
                String next = self.pending;
                self.pending = null;
                self.transition(server, next);
            }
        } catch (Throwable error) { self.fail(server, error); }
    }

    private void setup(MinecraftServer server) throws Exception {
        Files.createDirectories(OUTPUT);
        Files.deleteIfExists(OUTPUT.resolve("failure.txt"));
        jobsField = field(ElementalMapSearch.class, "JOBS");
        queueField = field(StructurePresence.class, "READS");
        activeField = field(StructurePresence.class, "active");
        var level = server.overworld();
        check(level.getChunkSource().getGeneratorState().possibleStructureSets().stream()
                .anyMatch(set -> set.value().structures().stream().anyMatch(entry ->
                        level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(entry.structure().value()).equals(REAL))),
                "Test world must retain the real structure-placement search path");
        level.getDataStorage().set("espiral_structure_navigation", new StructureNavigationIndex());
        var piece = new SurfaceTemplatePiece(level.getStructureManager(),
                EspiralArsenal.id(TEMPLATE),
                new BlockPos(SITE.getMiddleBlockX(), 52, SITE.getMiddleBlockZ()), Rotation.CLOCKWISE_90, 12, 3, false);
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(REAL);
        var start = new StructureStart(structure, SITE, 0, new PiecesContainer(List.of(piece)));
        var bounds = start.getBoundingBox();
        for (int x = (bounds.minX() >> 4)-1; x <= (bounds.maxX() >> 4)+1; x++) {
            for (int z = (bounds.minZ() >> 4)-1; z <= (bounds.maxZ() >> 4)+1; z++) {
                level.getChunk(x, z);
                level.setChunkForced(x, z, true);
                forced.add(new ChunkPos(x, z));
            }
        }
        var settings = new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90).setIgnoreEntities(true)
                .addProcessor(new BlockIgnoreProcessor(List.of(Blocks.STRUCTURE_VOID, Blocks.STRUCTURE_BLOCK)));
        check(level.getStructureManager().getOrCreate(EspiralArsenal.id(TEMPLATE))
                .placeInWorld(level, piece.templatePosition(), piece.templatePosition(), settings, level.random, 2), "Placement");
        level.getChunk(SITE.x, SITE.z).setStartForStructure(structure, start);
        StructureNavigationIndex.record(level, REAL, SITE);
        check(StructurePresence.verify(level, start).join().isPresent(), "Physical building confirmation");
        var byId = field(net.minecraft.server.players.PlayerList.class, "playersByUUID");
        @SuppressWarnings("unchecked") var lookup = (Map<UUID, ServerPlayer>) byId.get(server.getPlayerList());
        for (int i = 0; i < 20; i++) {
            var p = new ProbePlayer(server, "MapLoadTest" + i);
            p.moveTo(SITE.getMiddleBlockX()+100, 64, SITE.getMiddleBlockZ(), 0, 0);
            players.add(p);
            server.getPlayerList().getPlayers().add(p);
            lookup.put(p.getUUID(), p);
        }
        server.saveEverything(true, true, true);
        log("Fixture ready. Warmup with 20 synthetic players, no real client connections.");
    }

    private void act(MinecraftServer server) throws Exception {
        ticks++;
        if (ticks > 14000) throw new AssertionError("Overall timeout");
        if (current == null) {
            if (--warmup == 0) pending = results.isEmpty() ? "baseline" : "single_saved";
            return;
        }
        phaseTicks++;
        switch (current.name) {
            case "baseline" -> { if (phaseTicks >= 240) pending = "single_loaded"; }
            case "single_loaded" -> {
                if (phaseTicks == 1) click(server, players.get(0), REAL, true);
                recordCompletion();
                if (phaseTicks >= 200 && coordinates() == expectedCoordinates) pending = "four_loaded";
            }
            case "four_loaded" -> {
                if (phaseTicks == 1) for (int i=0;i<4;i++) click(server, players.get(i), REAL, true);
                recordCompletion();
                if (phaseTicks >= 200 && coordinates() == expectedCoordinates) pending = "unload";
            }
            case "single_saved" -> {
                if (phaseTicks == 1) {
                    check(server.overworld().getChunkSource().getChunkNow(SITE.x,SITE.z)==null, "Saved fixture must be unloaded");
                    // Reproduce a first search after restart, without a cached template/palette.
                    if (MISSION_MODE) {
                        server.overworld().getStructureManager().remove(EspiralArsenal.id(TEMPLATE));
                        ((Map<?,?>)field(StructurePresence.class,"SAMPLES").get(null)).clear();
                    }
                    click(server, players.get(0), REAL, true);
                }
                recordCompletion();
                if (phaseTicks >= 200 && coordinates() == expectedCoordinates) pending = MISSION_MODE ? "finish" : "single_missing";
            }
            case "single_missing" -> {
                if (phaseTicks == 1) click(server, players.get(0), MISSING, true);
                recordCompletion();
                if (failures() == expectedFailures) pending = "four_missing";
            }
            case "four_missing" -> {
                if (phaseTicks == 1) for (int i=0;i<4;i++) click(server, players.get(i), MISSING, true);
                recordCompletion();
                if (failures() == expectedFailures) pending = "spam_20_players";
            }
            case "spam_20_players" -> {
                if (phaseTicks <= 200) {
                    for (var p : players) for (int n=0;n<10;n++) click(server, p, MISSING, false);
                }
                if (phaseTicks == 201) for(var p:players) p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                if (phaseTicks >= 240 && ((Map<?,?>)jobsField.get(null)).isEmpty()
                        && ((Collection<?>)queueField.get(null)).isEmpty() && activeField.get(null)==null) pending="cooldown";
            }
            case "cooldown" -> {
                if(phaseTicks==1) {
                    click(server,players.get(0),MISSING,true);
                    players.get(0).setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                }
                if(phaseTicks==3) click(server,players.get(0),MISSING,true);
                if(phaseTicks==5) players.get(0).setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                if(phaseTicks>=200) pending="finish";
            }
            default -> throw new IllegalStateException(current.name);
        }
        if (phaseTicks > 7000) throw new AssertionError("Phase timeout " + current.name);
    }

    private void recordCompletion() {
        if(current.responseTicks==0 && (coordinates()==expectedCoordinates && expectedCoordinates>current.beforeCoordinates
                || failures()==expectedFailures && expectedFailures>current.beforeFailures)) current.responseTicks=phaseTicks;
    }

    private void transition(MinecraftServer server, String name) throws Exception {
        if(current!=null) {
            current.coordinates = coordinates()-current.beforeCoordinates;
            current.notFound = failures()-current.beforeFailures;
            current.busy = players.stream().mapToInt(p->p.busy).sum()-current.beforeBusy;
            current.searching = players.stream().mapToInt(p->p.searching).sum()-current.beforeSearching;
            current.cooldowns = players.stream().mapToInt(p->p.cooldown).sum()-current.beforeCooldown;
            log(current.name + " ticks=" + current.work.size()+" p95_ms="+percentile(current.work,.95)
                    + " max_ms="+percentile(current.work,1)+" result_ticks="+current.responseTicks
                    + " clicks="+current.clicks.size()+" chunks_loaded="+current.chunkLoads);
            results.add(current);
            check(current.chunkLoads==0,"Map activity loaded chunks in "+current.name);
            current=null;
        }
        if(name.equals("unload")) {
            server.saveEverything(true,true,true);
            for(var c:forced) server.overworld().setChunkForced(c.x,c.z,false);
            warmup=450;
            previousHeadNs=previousCpuNs=0;
            log("Waiting for saved fixture chunks to unload before disk-only check.");
            return;
        }
        if(name.equals("finish")) { finish(server);return; }
        for(var p:players) p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        current=new Phase(name);
        if (name.equals("single_missing") || name.equals("four_missing") || name.equals("spam_20_players")) {
            for (int i=0;i<players.size();i++) players.get(i).moveTo(1_000_000+i*12_000,64,1_000_000+i*12_000,0,0);
        }
        current.beforeCoordinates=coordinates();current.beforeFailures=failures();
        current.beforeBusy=players.stream().mapToInt(p->p.busy).sum();
        current.beforeSearching=players.stream().mapToInt(p->p.searching).sum();
        current.beforeCooldown=players.stream().mapToInt(p->p.cooldown).sum();
        expectedCoordinates=coordinates()+(name.equals("four_loaded")?4:name.startsWith("single_")&&!name.equals("single_missing")?1:0);
        expectedFailures=failures()+(name.equals("four_missing")?4:name.equals("single_missing")?1:0);
        phaseTicks=0;
        previousHeadNs=previousCpuNs=0;
        log("Starting "+name);
    }

    private void click(MinecraftServer server, ProbePlayer p, ResourceLocation target, boolean replace) {
        if(replace || p.getMainHandItem().isEmpty()) {
            var map=new ItemStack(MISSION_MODE ? ModItems.MAPA_MISSAO_CARNICAL : ModItems.MAPA_ENERGIA);
            map.getOrCreateTag().putString(ElementalStructureMapItem.REQUESTED_STRUCTURE_TAG,target.toString());
            p.setItemInHand(InteractionHand.MAIN_HAND,map);
        }
        long start=System.nanoTime();
        p.getMainHandItem().getItem().use(server.overworld(),p,InteractionHand.MAIN_HAND);
        current.clicks.add((System.nanoTime()-start)/1e6);
    }

    private void finish(MinecraftServer server) throws Exception {
        check(results.stream().filter(p->p.name.equals("single_loaded")||p.name.equals("single_saved")).allMatch(p->p.coordinates==1),"Successful individual maps");
        check(results.stream().filter(p->p.name.equals("four_loaded")).allMatch(p->p.coordinates==4),"Four simultaneous physical confirmations");
        check(results.stream().filter(p->p.name.equals("single_missing")).allMatch(p->p.notFound==1),"One missing destination");
        check(results.stream().filter(p->p.name.equals("four_missing")).allMatch(p->p.notFound==4),"Four missing destinations");
        check(results.stream().filter(p->p.name.equals("single_missing")).allMatch(p->p.responseTicks>=512),"Missing search must exhaust real candidates");
        check(results.stream().filter(p->p.name.equals("spam_20_players")).allMatch(p->p.maxJobs==4&&p.busy>0),"Spam must exercise the concurrent-search limit");
        check(results.stream().filter(p->p.name.equals("cooldown")).allMatch(p->p.cooldowns>0),"Request cooldown");
        var report=new LinkedHashMap<String,Object>();
        report.put("environment","Local Fabric 1.20.1 dedicated server, 20 synthetic players, flat saved world, view/simulation distance 2. No real network clients.");
        report.put("mission_mode",MISSION_MODE);
        report.put("maxJobs",maxJobs);report.put("maxReadQueue",maxQueue);report.put("chunksLoadedDuringMeasuredPhases",chunkLoads);
        var summaries=new ArrayList<Map<String,Object>>();
        for(var p:results) {
            var s=new LinkedHashMap<String,Object>();s.put("scenario",p.name);s.put("ticks",p.work.size());
            s.put("work_ms",stats(p.work));s.put("interval_ms",stats(p.intervals));s.put("server_thread_cpu_ms",stats(p.cpu));
            s.put("click_ms",stats(p.clicks));s.put("response_ticks",p.responseTicks);s.put("response_seconds_nominal",p.responseTicks/20.0);
            s.put("coordinates",p.coordinates);s.put("not_found",p.notFound);s.put("busy_messages",p.busy);s.put("searching_messages",p.searching);s.put("cooldown_messages",p.cooldowns);
            s.put("max_jobs",p.maxJobs);s.put("max_read_queue",p.maxQueue);s.put("chunk_load_events",p.chunkLoads);summaries.add(s);
        }
        report.put("scenarios",summaries);
        Files.writeString(OUTPUT.resolve("results.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));
        Files.write(OUTPUT.resolve("ticks.csv"),csv);
        Files.writeString(OUTPUT.resolve("PASS.txt"),"All correctness and load bounds passed. Timing metrics are observational, not portable host performance guarantees.\n");
        log("PASS all scenarios. Total measured new chunk load events="+chunkLoads);
        finished=true;server.halt(false);
    }

    private static Map<String,Object> stats(List<Double> values) {
        var result=new LinkedHashMap<String,Object>();result.put("samples",values.size());
        result.put("mean",values.stream().mapToDouble(Double::doubleValue).average().orElse(0));
        result.put("p50",percentile(values,.5));result.put("p95",percentile(values,.95));result.put("p99",percentile(values,.99));result.put("max",percentile(values,1));
        result.put("over_50_ms",values.stream().filter(v->v>50).count());result.put("over_100_ms",values.stream().filter(v->v>100).count());return result;
    }
    private static double percentile(List<Double> values,double p) { if(values.isEmpty())return 0;var a=values.stream().mapToDouble(Double::doubleValue).sorted().toArray();return a[Math.min(a.length-1,(int)Math.ceil(a.length*p)-1)]; }
    private int coordinates(){return players.stream().mapToInt(p->p.coordinates).sum();}
    private int failures(){return players.stream().mapToInt(p->p.notFound).sum();}
    private static Field field(Class<?> type,String name)throws Exception{var f=type.getDeclaredField(name);f.setAccessible(true);return f;}
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void log(String message){System.out.println("[MapPerformance] "+message);}
    private void fail(MinecraftServer server,Throwable error){error.printStackTrace();try{Files.writeString(OUTPUT.resolve("failure.txt"),error.toString());}catch(Exception ignored){}finished=true;server.halt(false);}

    private static final class Phase {
        final String name;
        final List<Double> work=new ArrayList<>(),intervals=new ArrayList<>(),cpu=new ArrayList<>(),clicks=new ArrayList<>();
        int beforeCoordinates,beforeFailures,beforeBusy,beforeSearching,beforeCooldown,coordinates,notFound,busy,searching,cooldowns,responseTicks,maxJobs,maxQueue,chunkLoads;
        Phase(String name){this.name=name;}
    }
    private static final class ProbePlayer extends ServerPlayer {
        int coordinates,notFound,busy,searching,cooldown;
        ProbePlayer(MinecraftServer server,String name){super(server,server.overworld(),new GameProfile(UUID.randomUUID(),name));connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),this);}
        private void count(Component c){String text=c.toString();if(text.contains("map_coordinates"))coordinates++;if(text.contains("map_not_found"))notFound++;if(text.contains("map_search_busy"))busy++;if(text.contains("map_searching"))searching++;if(text.contains("map_search_cooldown"))cooldown++;}
        @Override public void sendSystemMessage(Component c){count(c);}
        @Override public void displayClientMessage(Component c,boolean overlay){count(c);}
    }
}
