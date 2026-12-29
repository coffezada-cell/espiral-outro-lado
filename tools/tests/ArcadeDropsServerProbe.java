package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.block.ArcadeBlock;
import dev.espiral.arsenal.registry.ModBlocks;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.*;
import java.nio.file.*;
import java.util.*;

/** Exercises real BlockItem placement and ServerPlayerGameMode breaking, not just loot-table calls. */
public final class ArcadeDropsServerProbe implements ModInitializer {
    private static final BlockPos POS=new BlockPos(8,140,8);
    private static final AABB AREA=new AABB(0,130,0,20,155,20);
    private static final Path OUT=Path.of("/home/yuri/Documents/Codex/2026-08-25/car/outputs/testes-arcades-drops/resultado.txt");
    private static int cases;
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server->{
            try {
                Files.createDirectories(OUT.getParent());Files.writeString(OUT,"");
                var level=server.overworld();level.getChunk(0,0);
                var p=new ServerPlayer(server,level,new GameProfile(UUID.randomUUID(),"ArcadeProbe"));
                p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p);
                p.moveTo(4,140,8,0,0);level.setBlock(POS.below(),Blocks.STONE.defaultBlockState(),3);
                for(var block:List.of(ModBlocks.ARCADE_LEGUMES_VS_ESQUELETOS,ModBlocks.ARCADE_TETRIS,
                        ModBlocks.ARCADE_JAMES_BONES,ModBlocks.ARCADE_SOCOS_FURIOSOS)) {
                    var arcade=(ArcadeBlock)block;
                    place(level,p,arcade);
                    check(!level.getBlockState(POS).getValue(ArcadeBlock.LIT), "placed arcade starts off");
                    for (var half : List.of(POS, POS.above())) {
                        var clicked = level.getBlockState(half);
                        arcade.use(clicked, level, half, p, InteractionHand.MAIN_HAND,
                                new net.minecraft.world.phys.BlockHitResult(
                                        net.minecraft.world.phys.Vec3.atCenterOf(half), Direction.NORTH, half, false));
                        boolean on = half.equals(POS);
                        check(level.getBlockState(POS).getValue(ArcadeBlock.LIT) == on
                                && level.getBlockState(POS.above()).getValue(ArcadeBlock.LIT) == on,
                                "either half switches both screens together");
                    }
                    cleanup(level);
                    for(boolean upper:new boolean[]{false,true})for(int tool=0;tool<3;tool++) {
                        place(level,p,arcade);p.setGameMode(GameType.SURVIVAL);
                        if (tool == 1) arcade.use(level.getBlockState(POS), level, POS, p,
                                InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(POS), Direction.NORTH, POS, false));
                        var pick=new ItemStack(Items.DIAMOND_PICKAXE);
                        if(tool==1)pick.enchant(Enchantments.BLOCK_FORTUNE,3);
                        if(tool==2)pick.enchant(Enchantments.SILK_TOUCH,1);
                        p.setItemInHand(InteractionHand.MAIN_HAND,pick);
                        check(p.gameMode.destroyBlock(upper?POS.above():POS),"survival break accepted");
                        assertGone(level);expect(level,arcade,1,"survival half="+(upper?"upper":"lower")+" tool="+tool);
                    }
                    for(boolean upper:new boolean[]{false,true}) {
                        place(level,p,arcade);p.setGameMode(GameType.CREATIVE);
                        p.gameMode.destroyBlock(upper?POS.above():POS);
                        assertGone(level);expect(level,arcade,0,"creative half="+(upper?"upper":"lower"));
                    }
                    for(boolean upper:new boolean[]{false,true}) {
                        place(level,p,arcade);
                        level.destroyBlock(upper?POS.above():POS,true);
                        assertGone(level);expect(level,arcade,1,"environmental break half="+(upper?"upper":"lower"));
                    }
                    for(boolean upper:new boolean[]{false,true}) {
                        place(level,p,arcade);
                        // Bulk structure replacement suppresses shape updates while replacing both cells.
                        // SUPPRESS_DROPS alone intentionally does not suppress a neighbor's vanilla loot.
                        int flags=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
                        level.setBlock(upper?POS.above():POS,Blocks.AIR.defaultBlockState(),flags);
                        level.setBlock(upper?POS:POS.above(),Blocks.AIR.defaultBlockState(),flags);
                        assertGone(level);expect(level,arcade,0,"bulk removal without drops, upper first="+upper);
                    }
                    cleanup(level);p.setGameMode(GameType.SURVIVAL);
                    level.setBlock(POS,arcade.defaultBlockState(),3);
                    level.setBlock(POS.above(),Blocks.STONE.defaultBlockState(),3);
                    arcade.tick(level.getBlockState(POS),level,POS,level.random);
                    check(level.getBlockState(POS).is(arcade),"legacy arcade survives an occupied block above");
                    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_PICKAXE));
                    p.gameMode.destroyBlock(POS);expect(level,arcade,1,"legacy single-block arcade");
                    check(level.getBlockState(POS.above()).is(Blocks.STONE),"unrelated upper block preserved");
                    cleanup(level);level.setBlock(POS,arcade.defaultBlockState(),3);
                    arcade.tick(level.getBlockState(POS),level,POS,level.random);
                    check(level.getBlockState(POS).getValue(ArcadeBlock.ASSEMBLED),"legacy upgrade assembled");
                    p.gameMode.destroyBlock(POS.above());assertGone(level);expect(level,arcade,1,"upgraded legacy arcade upper break");
                    log("PASS "+net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block)+" survival/creative, both halves, normal/Fortune III/Silk Touch, environment, suppressed drops, legacy and upgrade");
                }
                log("PASS all "+cases+" drop-count checks");
            }catch(Throwable e){e.printStackTrace();try{log("FAIL "+e);}catch(Exception ignored){}}
            server.halt(false);
        });
    }
    private static void place(ServerLevel level,ServerPlayer p,ArcadeBlock arcade) {
        cleanup(level);p.setGameMode(GameType.SURVIVAL);
        var stack=new ItemStack(arcade.asItem());p.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var hit=new BlockHitResult(Vec3.atCenterOf(POS.below()).add(0,.5,0),Direction.UP,POS.below(),false);
        check(((BlockItem)stack.getItem()).place(new BlockPlaceContext(p,InteractionHand.MAIN_HAND,stack,hit)).consumesAction(),"actual item placement");
        check(stack.isEmpty(),"one item consumed on placement");
        check(level.getBlockState(POS).is(arcade)&&level.getBlockState(POS.above()).is(arcade),"both arcade halves placed");
        check(level.getBlockState(POS.above()).getValue(ArcadeBlock.HALF)==DoubleBlockHalf.UPPER,"correct upper half");
    }
    private static void cleanup(ServerLevel level) {
        level.setBlock(POS,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL|Block.UPDATE_SUPPRESS_DROPS);
        level.setBlock(POS.above(),Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL|Block.UPDATE_SUPPRESS_DROPS);
        level.getEntitiesOfClass(ItemEntity.class,AREA).forEach(ItemEntity::discard);
    }
    private static void assertGone(ServerLevel level){check(level.isEmptyBlock(POS)&&level.isEmptyBlock(POS.above()),"both halves removed");}
    private static void expect(ServerLevel level,ArcadeBlock arcade,int expected,String label) {
        int count=level.getEntitiesOfClass(ItemEntity.class,AREA).stream().filter(e->e.isAlive()&&e.getItem().is(arcade.asItem())).mapToInt(e->e.getItem().getCount()).sum();
        check(count==expected,label+" expected="+expected+" actual="+count);cases++;
    }
    private static void check(boolean ok,String text){if(!ok)throw new AssertionError(text);}
    private static void log(String text)throws Exception{Files.writeString(OUT,text+"\n",StandardOpenOption.APPEND);System.out.println("[ArcadeDrops] "+text);}
}
