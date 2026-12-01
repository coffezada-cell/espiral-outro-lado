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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.nio.file.*;
import java.util.UUID;

public final class CreatureCorrectionsServerProbe implements ModInitializer {
    @Override public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            String result;
            try {
                var level = server.overworld();
                var player = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "CreatureProbe"));
                player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player);
                var data = (AttachmentTarget) player;
                data.setAttached(ModAttachments.NEX_V2_KILLS, 682);
                BlockPos pos = new BlockPos(0, 70, 1);
                for (int x=-4;x<=4;x++) for(int z=-4;z<=5;z++)
                    level.setBlockAndUpdate(new BlockPos(x,69,z), Blocks.STONE.defaultBlockState());
                var selectorField = Mob.class.getDeclaredField("goalSelector");
                selectorField.setAccessible(true);
                int creatures=0;
                for (var type : BuiltInRegistries.ENTITY_TYPE) {
                    if (!BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("espiral_arsenal")) continue;
                    var entity=type.create(level);
                    if (!(entity instanceof Mob mob)) continue;
                    var goals=(GoalSelector)selectorField.get(mob);
                    var installed=goals.getAvailableGoals().stream().map(g->g.getGoal())
                            .filter(g->g instanceof AggressiveBreakDoorGoal).findFirst();
                    if(installed.isEmpty()) continue;
                    var doorGoal=installed.get();
                    creatures++;
                    for (var block : new net.minecraft.world.level.block.Block[]{Blocks.OAK_DOOR,Blocks.IRON_DOOR}) {
                        var state=block.defaultBlockState();
                        level.setBlockAndUpdate(pos,state.setValue(net.minecraft.world.level.block.DoorBlock.HALF,DoubleBlockHalf.LOWER));
                        level.setBlockAndUpdate(pos.above(),state.setValue(net.minecraft.world.level.block.DoorBlock.HALF,DoubleBlockHalf.UPPER));
                        mob.moveTo(0.5,70,0.65,0,0);
                        player.moveTo(0.5,70,3.5,0,0);
                        mob.setTarget(null);
                        require(!doorGoal.canUse(),"idle creature leaves door intact "+type);
                        mob.setTarget(player);
                        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false,server);
                        require(!doorGoal.canUse(),"mobGriefing=false respected "+type);
                        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true,server);
                        require(doorGoal.canUse(),"aggro creature detects obstructing door "+type);
                        doorGoal.start();
                        require(level.getBlockState(pos).isAir()&&level.getBlockState(pos.above()).isAir(),
                                "both door halves removed immediately "+type);
                        doorGoal.stop();
                        mob.setTarget(null);
                    }
                    mob.discard();
                }
                require(creatures>10,"door checks cover registered combat creatures");
                for (var type : java.util.List.of(ModEntities.AFOGADO,ModEntities.CRAWLING_AFOGADO)) {
                    var mob=type.create(level);
                    mob.moveTo(12,70,12,0,0);level.addFreshEntity(mob);
                    require(mob.hurt(level.damageSources().playerAttack(player),10000),"drowned receives lethal attack");
                    require(mob.isDeadOrDying(),"drowned dies");
                    require(level.getEntitiesOfClass(DeadSludgeSkeletonEntity.class,mob.getBoundingBox().inflate(3)).isEmpty(),
                            "no drowned remains are spawned");
                    var loot=level.getEntitiesOfClass(ItemEntity.class,mob.getBoundingBox().inflate(3));
                    require(loot.stream().anyMatch(i->i.getItem().is(ModItems.CHAVE_MORTE)),"death key drops directly");
                    require(loot.stream().anyMatch(i->i.getItem().is(ModItems.RELATORIO_DE_MISSAO)),"report drops directly");
                    loot.forEach(ItemEntity::discard);mob.discard();
                }
                require(data.getAttachedOrCreate(ModAttachments.AFOGADO_NEX_KILLS)==2,"normal deaths award capped NEX");
                for (int i=0;i<20;i++) NexSystem.recordParanormalKill(player,
                        (i%2==0?ModEntities.AFOGADO:ModEntities.CRAWLING_AFOGADO).create(level));
                require(data.getAttachedOrCreate(ModAttachments.AFOGADO_NEX_KILLS)==10,"shared ten-kill budget preserved");
                for (var type:java.util.List.of(ModEntities.DEAD_AFOGADO,ModEntities.DEAD_CRAWLING_AFOGADO)) {
                    var remains=type.create(level);level.addFreshEntity(remains);remains.tick();
                    require(remains.isRemoved(),"legacy drowned remains retired on first tick");
                }
                for(var type:java.util.List.of(ModEntities.SLUDGE_SKELETON,ModEntities.ROOTED)) {
                    var mob=type.create(level);mob.moveTo(20,70,20,0,0);level.addFreshEntity(mob);
                    mob.hurt(level.damageSources().playerAttack(player),10000);
                    require(!level.getEntitiesOfClass(DeadSludgeSkeletonEntity.class,mob.getBoundingBox().inflate(2)).isEmpty(),
                            "skeleton/rooted still leave remains");
                }
                result="PASS: immediate oak/iron door breaking for "+creatures+" registered creatures; idle and mobGriefing guards; both drowned die without remains, direct drops, ten-kill NEX cap, old corpse cleanup; skeleton/rooted revival preserved.";
            } catch(Throwable e) {e.printStackTrace();result="FAIL: "+e;}
            System.out.println(result);
            try {Files.writeString(Path.of("result.txt"),result);}catch(Exception e){throw new RuntimeException(e);}
            server.halt(false);
        });
    }
    private static void require(boolean ok,String message) {if(!ok)throw new AssertionError(message);}
}
