package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import java.nio.file.*;
import java.util.*;

public final class FoodNexCurseServerProbe implements ModInitializer {
    public void onInitialize(){
        ServerLifecycleEvents.SERVER_STARTED.register(server->{
            String result;
            try{
                var player=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),"FoodNexQA"));
                player.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),player);
                // Isolate food recovery from PE granted by first-time vanilla advancements.
                ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget)player).setAttached(
                        dev.espiral.arsenal.data.ModAttachments.REWARDED_ADVANCEMENTS,
                        server.getAdvancements().getAllAdvancements().stream()
                                .map(advancement -> advancement.getId().toString()).toList());
                int[] nexValues={0,14,15,29,30,44,45,59,60,74,75,90,99};
                int[] expectedBonuses={0,0,1,1,2,2,3,3,4,4,5,5,5};
                for(int i=0;i<nexValues.length;i++){
                    NexSystem.setNex(player,nexValues[i]);
                    int bonus=expectedBonuses[i];
                    food(player,Items.BREAD,2+bonus);
                    ((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget)player).setAttached(
                            dev.espiral.arsenal.data.ModAttachments.PACOCA_WINDOW_END,-1L);
                    food(player,ModItems.PACOCA,8);
                    food(player,ModItems.COXINHA,6+bonus);
                    food(player,ModItems.DOLA_COLA,2+bonus);
                    food(player,Items.APPLE,bonus);
                    EffortManager.set(player,20,100);
                    new ItemStack(Items.ROTTEN_FLESH).finishUsingItem(player.level(),player);
                    check(EffortManager.getCurrent(player)==19,"harmful food at NEX "+nexValues[i]);
                }
                EffortManager.set(player,99,100);
                new ItemStack(ModItems.PACOCA).finishUsingItem(player.level(),player);
                check(EffortManager.getCurrent(player)==100,"PE capped at maximum");
                EffortManager.set(player,0,100);
                player.getFoodData().setFoodLevel(10);
                var pos=new BlockPos(0,140,0);
                player.serverLevel().setBlockAndUpdate(pos.below(),Blocks.STONE.defaultBlockState());
                player.serverLevel().setBlockAndUpdate(pos,Blocks.CAKE.defaultBlockState());
                var eat=CakeBlock.class.getDeclaredMethod("eat",LevelAccessor.class,BlockPos.class,BlockState.class,Player.class);
                eat.setAccessible(true);
                eat.invoke(null,player.level(),pos,Blocks.CAKE.defaultBlockState(),player);
                check(EffortManager.getCurrent(player)==7,"cake slice restores 2+5 once");
                for(CurseType curse:CurseType.values()){
                    var line=curse.tooltipName();
                    char glyph=(char)(0xE100+curse.element().ordinal());
                    check(line.getString().charAt(0)==glyph,"correct elemental glyph");
                    check(line.getSiblings().get(0).getStyle().getFont().getPath().equals("ritual_symbols"),"icon font");
                    check(line.getSiblings().get(2).getStyle().getFont().getPath().equals("default"),"curse name regular font");
                }
                var weapon=new ItemStack(ModItems.COMMON_SWORD);
                var permanent=new ListTag();permanent.add(StringTag.valueOf(CurseType.BLOODTHIRSTY.id()));
                var temporary=new ListTag();temporary.add(StringTag.valueOf(CurseType.PARALYZING.id()));
                weapon.getOrCreateTag().put("EspiralCurses",permanent);
                weapon.getOrCreateTag().put("EspiralTemporaryCurses",temporary);
                var tooltip=new ArrayList<net.minecraft.network.chat.Component>();
                WeaponData.appendTooltip(weapon,tooltip);
                check(tooltip.stream().noneMatch(line->line.getString().contains("☠")),"skulls removed");
                check(tooltip.stream().anyMatch(line->line.getString().startsWith("\uE100")),"permanent curse icon");
                check(tooltip.stream().anyMatch(line->line.getString().startsWith("\uE101")),"temporary curse icon");
                result="PASS 13 NEX boundaries, vanilla and mod food, soda, apple, harmful food, cake, PE maximum and permanent/temporary elemental curse glyphs";
            }catch(Throwable error){error.printStackTrace();result="FAIL "+error;}
            try{Files.writeString(Path.of("result.txt"),result);}catch(Exception e){throw new RuntimeException(e);}
            System.out.println(result);server.halt(false);
        });
    }
    private static void food(ServerPlayer player,Item food,int expected){
        EffortManager.set(player,0,100);
        new ItemStack(food).finishUsingItem(player.level(),player);
        check(EffortManager.getCurrent(player)==expected,"food "+food+" NEX "+NexSystem.nex(player)+" expected "+expected+" got "+EffortManager.getCurrent(player));
    }
    private static void check(boolean value,String label){if(!value)throw new AssertionError(label);}
}
