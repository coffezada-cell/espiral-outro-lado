package dev.espiral.arsenal.tests;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.AfogadoEntity;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.worldgen.VigiliaSwamp;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import java.nio.file.*;
import java.util.*;

/** Compares two real generated dimensions, then exercises both underwater monster variants. */
public final class VigiliaWaterServerProbe implements ModInitializer {
    private static final Path OUT=Path.of("/home/yuri/Documents/Codex/2026-08-25/car/outputs/testes-vigilia-agua/resultado.txt");
    private static final Map<String,String> NORMALIZE=Map.of(
            "espiral_arsenal:vigilia_log","minecraft:mangrove_log",
            "espiral_arsenal:vigilia_leaves","minecraft:mangrove_leaves",
            "espiral_arsenal:vigilia_roots","minecraft:mangrove_roots",
            "espiral_arsenal:muddy_vigilia_roots","minecraft:muddy_mangrove_roots",
            "espiral_arsenal:vigilia_propagule","minecraft:mangrove_propagule");
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server->{
            try {
                Files.createDirectories(OUT.getParent());Files.writeString(OUT,"");
                ServerLevel custom=server.getLevel(ResourceKey.create(Registries.DIMENSION,EspiralArsenal.id("qa_vigilia")));
                ServerLevel vanilla=server.getLevel(ResourceKey.create(Registries.DIMENSION,EspiralArsenal.id("qa_mangrove")));
                check(custom!=null&&vanilla!=null,"isolated generated dimensions");
                check(custom.getSeed()==vanilla.getSeed(),"identical worldgen seeds");
                // Include a ring of fully decorated neighboring chunks before sampling the middle.
                for(int x=-1;x<=4;x++)for(int z=-1;z<=4;z++) {custom.getChunk(x,z);vanilla.getChunk(x,z);}
                int different=0,columns=0,leaves=0,logs=0,roots=0,mud=0,water=0,propagules=0;
                int vanillaLeaves=0,vanillaLogs=0,vanillaWater=0;
                var cursor=new BlockPos.MutableBlockPos();
                for(int x=0;x<64;x++)for(int z=0;z<64;z++) {
                    if(x%4==0&&z%4==0) {
                        int a=custom.getChunkSource().getGenerator().getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,custom,custom.getChunkSource().randomState());
                        int b=vanilla.getChunkSource().getGenerator().getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,vanilla,vanilla.getChunkSource().randomState());
                        check(a==b,"base terrain height matches at "+x+","+z);columns++;
                    }
                    var a=custom.getChunk(x>>4,z>>4);var b=vanilla.getChunk(x>>4,z>>4);
                    for(int y=32;y<128;y++) {
                        cursor.set(x,y,z);var s=a.getBlockState(cursor);var t=b.getBlockState(cursor);
                        String id=BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
                        String other=BuiltInRegistries.BLOCK.getKey(t.getBlock()).toString();
                        if(!NORMALIZE.getOrDefault(id,id).equals(other)||!s.getValues().equals(t.getValues())) {
                            different++;
                        }
                        if(id.equals("espiral_arsenal:vigilia_leaves"))leaves++;
                        if(id.equals("espiral_arsenal:vigilia_log"))logs++;
                        if(id.contains("vigilia_roots"))roots++;
                        if(id.equals("minecraft:mud"))mud++;
                        if(id.equals("minecraft:water"))water++;
                        if(id.equals("espiral_arsenal:vigilia_propagule"))propagules++;
                        if(other.equals("minecraft:mangrove_leaves"))vanillaLeaves++;
                        if(other.equals("minecraft:mangrove_log"))vanillaLogs++;
                        if(other.equals("minecraft:water"))vanillaWater++;
                    }
                }
                check(leaves>0&&logs>0&&roots>0&&mud>0,"actual mangrove trees, roots and mud generated");
                log("Water after tree decoration: Vigilia="+water+", vanilla="+vanillaWater);
                // Removing the propagule decorator changes random draws for subsequent roots and trees.
                // Compare base terrain exactly (above), and decorated water volumes within 5%.
                check(vanillaWater>0&&Math.abs(water-vanillaWater)<=vanillaWater*.05,
                        "decorated swamp water coverage within 5% of vanilla");
                check(leaves>vanillaLeaves/2&&leaves<vanillaLeaves*2&&logs>vanillaLogs/2&&logs<vanillaLogs*2,"comparable mangrove canopy and trunk density");
                check(propagules==0,"no hanging saplings generated");
                log("PASS "+columns+" base terrain columns match vanilla; comparable water coverage; actual mud, roots, canopies, trunks without hanging saplings");
                log("Feature decoration varies on "+different+"/393216 sampled cells across the separately registered tree features");
                log("Generated leaves="+leaves+", logs="+logs+", roots="+roots+", mud="+mud+", water="+water+", hanging propagules="+propagules);

                server.setDifficulty(Difficulty.NORMAL,true);
                server.overworld().setDayTime(18000);custom.updateSkyBrightness();vanilla.updateSkyBrightness();
                var pos=new BlockPos(8,141,8);tank(custom,pos);tank(vanilla,pos);
                for(var type:List.of(ModEntities.AFOGADO,ModEntities.CRAWLING_AFOGADO)) {
                    check(SpawnPlacements.getPlacementType(type)==SpawnPlacements.Type.IN_WATER,"aquatic spawn placement");
                    check(custom.getBiome(pos).is(VigiliaSwamp.BIOME),"correct spawn biome");
                    check(custom.getBiome(pos).value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap().stream().anyMatch(e->e.type==type),"biome spawn list contains variant");
                    for (int time : new int[]{6000,18000}) {
                        server.overworld().setDayTime(time); custom.updateSkyBrightness();
                        var candidate = type.create(custom);
                        candidate.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
                        check(candidate.checkSpawnRules(custom,MobSpawnType.NATURAL),"instance rule at "+time);
                        boolean allowed = false;
                        for (int roll=0;roll<256;roll++) allowed |= SpawnPlacements.checkSpawnRules(type,custom,
                                MobSpawnType.NATURAL,pos,RandomSource.create(roll*974521L));
                        check(allowed,"underwater spawn allowed at "+time);
                    }
                    int accepted=0;
                    for(int i=0;i<1024;i++) {
                        if(SpawnPlacements.checkSpawnRules(type,custom,MobSpawnType.NATURAL,pos,RandomSource.create(634323L+i*974521L)))accepted++;
                        check(!SpawnPlacements.checkSpawnRules(type,vanilla,MobSpawnType.NATURAL,pos,RandomSource.create(i)),"no natural spawn outside Vigilia");
                        check(!SpawnPlacements.checkSpawnRules(type,custom,MobSpawnType.NATURAL,pos.above(8),RandomSource.create(i)),"no natural spawn on dry land");
                    }
                    check(accepted>0,"natural underwater spawn predicate accepts dark swamp water, sky="+custom.getSkyDarken());
                    var mob=type.create(custom);mob.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
                    check(mob.checkSpawnObstruction(custom),"underwater obstruction check allows water");
                    check(mob.isPersistenceRequired(),"manual/structure entities keep existing persistence");
                    mob.finalizeSpawn(custom,custom.getCurrentDifficultyAt(pos),MobSpawnType.NATURAL,null,null);
                    check(!mob.isPersistenceRequired()&&mob.removeWhenFarAway(16384),"natural mobs respect despawn and monster cap");
                    var saved=mob.saveWithoutId(new net.minecraft.nbt.CompoundTag());var loaded=type.create(custom);loaded.load(saved);
                    check(!loaded.isPersistenceRequired()&&loaded.removeWhenFarAway(16384),"natural persistence survives save/load");
                    mob.setNoAi(true);mob.setNoGravity(true);custom.addFreshEntity(mob);
                    float health=mob.getHealth();
                    for(int tick=0;tick<1800;tick++) {mob.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);mob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);mob.tick();}
                    check(mob.isEyeInFluid(net.minecraft.tags.FluidTags.WATER),"head actually submerged");
                    check(mob.isAlive()&&mob.getHealth()==health&&mob.getAirSupply()>0,"ninety simulated seconds underwater without damage");
                    check(!mob.hurt(custom.damageSources().drown(),20)&&mob.getHealth()==health,"explicit drowning damage rejected");
                    check(mob.hurt(custom.damageSources().generic(),2)&&mob.getHealth()<health,"ordinary damage still works");
                    mob.discard();
                    log("PASS "+BuiltInRegistries.ENTITY_TYPE.getKey(type)+" natural spawn accepted "+accepted+"/1024, water-only/Vigilia-only, despawn/NBT, 1800 submerged ticks, drowning immunity and normal damage");
                }
                server.setDifficulty(Difficulty.PEACEFUL,true);
                check(!SpawnPlacements.checkSpawnRules(ModEntities.AFOGADO,custom,MobSpawnType.NATURAL,pos,RandomSource.create(0)),"peaceful blocks spawning");
                log("PASS all checks");
            }catch(Throwable e){e.printStackTrace();try{log("FAIL "+e);}catch(Exception ignored){}}
            server.halt(false);
        });
    }
    private static void tank(ServerLevel level,BlockPos p) {
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)for(int y=-2;y<=4;y++)
            level.setBlock(p.offset(x,y,z),y==-2?Blocks.STONE.defaultBlockState():Blocks.WATER.defaultBlockState(),2);
    }
    private static void check(boolean ok,String text){if(!ok)throw new AssertionError(text);}
    private static void log(String text)throws Exception{Files.writeString(OUT,text+"\n",StandardOpenOption.APPEND);System.out.println("[VigiliaWater] "+text);}
}
