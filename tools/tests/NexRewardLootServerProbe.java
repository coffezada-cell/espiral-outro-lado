package dev.espiral.arsenal.system;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.block.RewardChestBlock;
import dev.espiral.arsenal.block.RewardChestBlockEntity;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.registry.ModItems;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;
import java.util.*;

/** Dedicated-server checks for category odds, actual chest openings and normal loot tables. */
public final class NexRewardLootServerProbe implements ModInitializer {
    private static final Path OUT=Path.of("/home/yuri/Documents/Codex/2026-08-25/car/outputs/testes-nex-hud-loot/servidor.txt");
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            try {
                Files.createDirectories(OUT.getParent());Files.writeString(OUT,"");
                for(int nex:new int[]{0,15,30,60,99}) {
                    var random=RandomSource.create(1024+nex);int weapons=0;int[] counts=new int[3];int trials=200_000;
                    for(int i=0;i<trials;i++)counts[RewardChestLoot.rollCategory(random,nex)]++;
                    weapons=counts[1];double observed=(double)weapons/trials;
                    check(Math.abs(observed-nex/300.0)<.004,"weapon-category odds NEX "+nex);
                    check(Math.abs(counts[0]-counts[2])/(double)trials<.008,"remaining categories stay balanced");
                    log("PASS NEX "+nex+" weapon-category observed="+observed+" expected="+nex/300.0);
                }
                check(RewardChestLoot.weaponCategoryChance(-1)==0&&RewardChestLoot.weaponCategoryChance(Integer.MAX_VALUE)==.33,"NEX bounds");
                for(var element:ElementType.values()) {
                    if(element==ElementType.FEAR)continue;
                    var random=RandomSource.create(4523);
                    for(int nex:new int[]{0,30,99})for(int i=0;i<100;i++) {
                        var rewards=RewardChestLoot.roll(random,element,nex);
                        check(rewards.size()==3&&rewards.stream().noneMatch(ItemStack::isEmpty),"three valid rewards "+element);
                        if(nex==0)check(rewards.stream().noneMatch(WeaponData::isWeapon),"zero NEX cannot roll a weapon");
                    }
                }
                log("PASS three valid rewards for every element, no weapons at NEX zero");
                var level=server.overworld();level.getChunk(0,0);
                var player=new ServerPlayer(server,level,new GameProfile(UUID.randomUUID(),"NexChestProbe"));
                player.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),player);
                player.moveTo(8,140,8,0,0);
                var pos=new BlockPos(8,140,8);
                var block=(RewardChestBlock)ModBlocks.REWARD_CHEST_ENERGY;
                int highWeapons=0;
                for(int nex:new int[]{0,99}) {
                    NexSystem.setNex(player,nex);
                    for(int i=0;i<128;i++) {
                        level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_CLIENTS);
                        var key=new ItemStack(ModItems.CHAVE_ENERGIA);
                        key.getOrCreateTag().putInt("Nex",99); // An item/client hint cannot override player progression.
                        player.setItemInHand(InteractionHand.MAIN_HAND,key);
                        block.use(level.getBlockState(pos),level,pos,player,InteractionHand.MAIN_HAND,
                                new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
                        check(key.isEmpty(),"survival key consumed once");
                        var rewards=((RewardChestBlockEntity)level.getBlockEntity(pos)).takeRewards();
                        check(rewards.size()==3,"actual opening generated three rewards");
                        long weapons=rewards.stream().filter(WeaponData::isWeapon).count();
                        if(nex==0)check(weapons==0,"actual opening reads server-side NEX zero");
                        else highWeapons+=weapons;
                    }
                }
                check(highWeapons>0,"high-NEX actual chest openings can produce weapons");
                log("PASS 256 real reward-chest openings use server NEX and consume exactly one key");

                var params=new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN,Vec3.atCenterOf(pos)).create(LootContextParamSets.CHEST);
                int checked=0;
                for(var element:ElementType.values()) {
                    if(element==ElementType.FEAR)continue;
                    for(int tier=1;tier<=3;tier++) {
                        var table=server.getLootData().getLootTable(EspiralArsenal.id("chests/"+element.id()+"_nivel_"+tier));
                        check(table!=LootTable.EMPTY,"normal table loaded");
                        var counts=new HashMap<String,Integer>();
                        var components=ModItems.RITUAL_COMPONENTS.stream().filter(c->c.element()==element).toList();
                        var seeds=RandomSource.create(74321L+tier*1234L);
                        for(int i=0;i<2048;i++) {
                            // Adjacent LegacyRandomSource seeds are correlated; sample independent seeds.
                            var loot=table.getRandomItems(params,seeds.nextLong());
                            for(var c:components)if(loot.stream().anyMatch(s->s.is(c)))
                                counts.merge(BuiltInRegistries.ITEM.getKey(c).toString(),1,Integer::sum);
                        }
                        for(var c:components) {
                            var id=BuiltInRegistries.ITEM.getKey(c).toString();
                            double observed=counts.getOrDefault(id,0)/2048.0;
                            check(observed>.10&&observed<.20,"15% component gate "+id+" observed="+observed);
                            checked++;
                        }
                    }
                }
                check(checked==36,"all 36 component entries tested");
                log("PASS real normal-chest loot generation, all 36 components near 15%, all twelve tables valid");
                log("PASS all loot checks");
            } catch(Throwable error) {error.printStackTrace();try{log("FAIL "+error);}catch(Exception ignored){}}
            server.halt(false);
        });
    }
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void log(String text)throws Exception {Files.writeString(OUT,text+"\n",StandardOpenOption.APPEND);System.out.println("[NexLoot] "+text);}
}
