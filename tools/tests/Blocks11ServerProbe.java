package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.block.VanChairBlockEntity;
import dev.espiral.arsenal.entity.VanChairSeatEntity;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.system.MembraneBlockSources;
import dev.espiral.arsenal.system.MembraneManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class Blocks11ServerProbe implements ModInitializer {
    @Override public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            String result;
            try {
                ServerLevel level = server.overworld();
                ServerPlayer player = player(level, "Blocks11");
                ServerPlayer second = player(level, "Blocks11Two");
                checkMembrane(level, player, second);
                checkBench(level, player, second);
                result = "PASS: seven variants, 0.15 weight, 6/7 and 33/34 thresholds, two-player deduplication, "
                        + "removal, loaded-chunk reindex, unload cleanup, no chunk generation on update; "
                        + "bench seating, occupancy, container persistence, rotation and drops.";
            } catch (Throwable error) {
                error.printStackTrace();
                result = "FAIL: " + error;
            }
            try { Files.writeString(Path.of("result.txt"), result); }
            catch (Exception error) { throw new RuntimeException(error); }
            System.out.println(result);
            server.halt(false);
        });
    }

    private static ServerPlayer player(ServerLevel level, String name) {
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), name));
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player);
        player.moveTo(0.5,140,0.5,0,0);
        level.addNewPlayer(player);
        return player;
    }

    private static void update(ServerLevel level) throws Exception {
        Method update = MembraneManager.class.getDeclaredMethod("updateLevel",ServerLevel.class);
        update.setAccessible(true);
        update.invoke(null,level);
    }

    private static void checkMembrane(ServerLevel level, ServerPlayer player, ServerPlayer second) throws Exception {
        List<BlockPos> positions = new ArrayList<>();
        for(int i=0;i<34;i++) positions.add(new BlockPos(i%6,140,i/6));
        update(level);
        require(MembraneManager.stageAt(level,player.position()) == 0,"initial membrane");
        for(int i=0;i<34;i++) {
            level.setBlockAndUpdate(positions.get(i),ModBlocks.MEMBRANE_THINNERS.get(i%7).defaultBlockState());
            update(level);
            int expected = i<6 ? 0 : i<33 ? 1 : 2;
            require(MembraneManager.stageAt(level,player.position())==expected,
                    "weight and multiplayer dedup at count "+(i+1));
        }
        require(level.players().contains(player)&&level.players().contains(second),"two players participate");
        int chunksBefore=level.getChunkSource().getLoadedChunksCount();
        update(level);
        require(chunksBefore==level.getChunkSource().getLoadedChunksCount(),"membrane update must not load chunks");
        var chunk=level.getChunkAt(positions.get(0));
        Method unload=MembraneBlockSources.class.getDeclaredMethod("unloadChunk",ServerLevel.class,LevelChunk.class);
        Method load=MembraneBlockSources.class.getDeclaredMethod("loadChunk",ServerLevel.class,LevelChunk.class);
        unload.setAccessible(true);load.setAccessible(true);
        unload.invoke(null,level,chunk);
        update(level);
        require(MembraneManager.stageAt(level,player.position())==0,"unloaded sources removed");
        load.invoke(null,level,chunk);
        load.invoke(null,level,chunk);
        update(level);
        require(MembraneManager.stageAt(level,player.position())==2,"loaded chunks reindexed without duplicates");
        for(int i=0;i<positions.size();i++) {
            var pos=positions.get(i);
            var state=level.getBlockState(pos);
            if(i<7) {
                var drops=Block.getDrops(state,level,pos,null);
                require(drops.stream().anyMatch(stack->stack.is(state.getBlock().asItem())),"remains drop themselves");
                require(!state.getShape(level,pos).isEmpty(),"collision exists");
                var rotated=state.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
                require(rotated.getValue(HorizontalDirectionalBlock.FACING)==Direction.EAST,"rotation");
            }
            level.removeBlock(pos,false);
        }
        update(level);
        require(MembraneManager.stageAt(level,player.position())==0,"removing all blocks restores membrane");
    }

    private static void checkBench(ServerLevel level,ServerPlayer player,ServerPlayer second) {
        BlockPos pos=new BlockPos(0,140,10);
        level.setBlockAndUpdate(pos.below(),Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos,ModBlocks.CAFES_PIZZERIA_BENCH.defaultBlockState());
        var state=level.getBlockState(pos);
        require(level.getBlockEntity(pos) instanceof VanChairBlockEntity,"new bench block entity valid");
        var bench=(VanChairBlockEntity)level.getBlockEntity(pos);
        bench.setItem(0,new ItemStack(Items.DIAMOND,3));
        var saved=bench.saveWithFullMetadata();
        var restored=new VanChairBlockEntity(pos,state);
        restored.load(saved);
        require(restored.getItem(0).getCount()==3,"bench inventory NBT");
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        state.use(level,player,InteractionHand.MAIN_HAND,hit);
        require(player.getVehicle() instanceof VanChairSeatEntity,"new bench seats player");
        var seat=(VanChairSeatEntity)player.getVehicle();
        seat.tick();
        require(!seat.isRemoved(),"seat recognizes new bench");
        state.use(level,second,InteractionHand.MAIN_HAND,hit);
        require(second.getVehicle()==null,"one passenger per bench");
        require(level.getEntitiesOfClass(VanChairSeatEntity.class,new net.minecraft.world.phys.AABB(pos).inflate(1)).size()==1,
                "one seat entity");
        player.stopRiding();
        player.setShiftKeyDown(true);
        state.use(level,player,InteractionHand.MAIN_HAND,hit);
        require(player.containerMenu.getSlot(0).getItem().getCount()==3,"sneaking opens bench storage");
        player.closeContainer();
        player.setShiftKeyDown(false);
        level.setBlockAndUpdate(pos,state.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90));
        require(((VanChairBlockEntity)level.getBlockEntity(pos)).getItem(0).getCount()==3,"rotation keeps inventory");
        var drops=Block.getDrops(state,level,pos,bench);
        require(drops.stream().anyMatch(stack->stack.is(ModBlocks.CAFES_PIZZERIA_BENCH.asItem())),"bench loot");
        level.removeBlock(pos,false);
        seat.tick();
        require(seat.isRemoved(),"removed bench cleans up seat");
    }

    private static void require(boolean condition,String message) {
        if(!condition)throw new AssertionError(message);
    }
}
