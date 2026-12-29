package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.menu.UpgradeBenchMenu;
import dev.espiral.arsenal.registry.ModBlocks;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;
import java.util.*;

public final class Benches13ServerProbe implements ModInitializer {
 public void onInitialize() {
  ServerLifecycleEvents.SERVER_STARTED.register(server -> {
   String result;
   try {
    var level=server.overworld(); var pos=new BlockPos(0,150,0);level.getChunkAt(pos);
    var player=new ServerPlayer(server,level,new GameProfile(UUID.randomUUID(),"Benches13QA"));
    player.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),player);
    player.moveTo(.5,150,2.5);
    for(var bench:List.of(ModBlocks.MODIFICATION_BENCH,ModBlocks.MELEE_MODIFICATION_BENCH)) {
     var context=new BlockPlaceContext(player,InteractionHand.MAIN_HAND,new ItemStack(bench),
       new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos.below(),false));
     var placed=bench.getStateForPlacement(context);
     check(placed.is(bench),"placement keeps bench type");
     for(var facing:Direction.Plane.HORIZONTAL) {
     var state=placed.setValue(HorizontalDirectionalBlock.FACING,facing);
     level.setBlock(pos,state,3);
     check(state.rotate(Rotation.CLOCKWISE_90).is(bench),"rotation keeps bench type");
     var saved=net.minecraft.nbt.NbtUtils.writeBlockState(state);
     var loaded=net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(net.minecraft.core.registries.Registries.BLOCK),saved);
     check(loaded==state,"saved facing and bench type");
     var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.NORTH,pos,false);
     state.use(level,player,InteractionHand.MAIN_HAND,hit);
     check(player.containerMenu instanceof UpgradeBenchMenu,"modification menu opens");
     player.closeContainer();
     var drops=net.minecraft.world.level.block.Block.getDrops(state,level,pos,null,player,
       net.minecraft.world.item.Items.IRON_PICKAXE.getDefaultInstance());
     check(drops.stream().mapToInt(ItemStack::getCount).sum()==1&&drops.get(0).is(bench.asItem()),"one original bench item drop");
     }
    }
    var cursed=ModBlocks.CURSE_BENCH.defaultBlockState();level.setBlock(pos,cursed,3);
    cursed.use(level,player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.NORTH,pos,false));
    check(player.containerMenu instanceof UpgradeBenchMenu,"curse menu opens");player.closeContainer();
    var cup=ModBlocks.CUP.defaultBlockState();level.setBlock(pos,cup,3);
    check(cup.getShape(level,pos).bounds().getYsize()==6/16D,"cup selection shape");
    var drops=net.minecraft.world.level.block.Block.getDrops(cup,level,pos,null,player,ItemStack.EMPTY);
    check(drops.size()==1&&drops.get(0).is(ModBlocks.CUP.asItem())&&drops.get(0).getCount()==1,"single cup drop");
    result="PASS: both modification benches, four facings, rotation and save persistence, matching bench drops and working modification/curse menus; cup registration, shape and single drop.";
   }catch(Throwable error){error.printStackTrace();result="FAIL: "+error;}
   try{Files.writeString(Path.of("result.txt"),result);}catch(Exception error){throw new RuntimeException(error);}
   System.out.println(result);server.halt(false);
  });
 }
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
