package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.system.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.GameRules;
import java.nio.file.*;
import java.util.*;

public final class SaturationTranscendServerProbe implements ModInitializer {
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            String result;
            try {
                var p=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),"SaturationQA"));
                p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p);
                var source=server.createCommandSourceStack();
                var dispatcher=server.getCommands().getDispatcher();
                var defaults=SaturationSettings.load(new CompoundTag());
                check(defaults.startTicks()==100&&defaults.interludeTicks()==25,"new-world defaults 100/25");
                var settings=SaturationSettings.get(server);
                settings.setStartTicks(defaults.startTicks());settings.setInterludeTicks(defaults.interludeTicks());
                var defaultFood=food(p,20,20);
                for(int tick=1;tick<=125;tick++){
                    defaultFood.tick(p);
                    check(p.getHealth()==(tick<100?10:tick<125?11:12),"default healing at tick "+tick);
                }
                for(String sub:List.of("start","interlude")){
                    var suggestions=dispatcher.getCompletionSuggestions(dispatcher.parse("saturation "+sub+" ",source)).get().getList();
                    check(suggestions.stream().anyMatch(s->s.getText().equals("10")),"vanilla Tab suggestion "+sub);
                }
                boolean denied=false;
                try {dispatcher.execute("saturation start 12",source.withPermission(0));}
                catch(com.mojang.brigadier.exceptions.CommandSyntaxException expected){denied=true;}
                check(denied,"commands require OP/cheats");
                check(dispatcher.execute("saturation start 12",source)==1,"start command");
                check(dispatcher.execute("saturation interlude 3",source)==1,"interlude command");
                check(settings.startTicks()==12&&settings.interludeTicks()==3,"independent parameters");
                var loaded=SaturationSettings.load(settings.save(new CompoundTag()));
                check(loaded.startTicks()==12&&loaded.interludeTicks()==3,"world configuration persistence");
                var food=food(p,20,20);
                for(int tick=1;tick<=18;tick++){
                    food.tick(p);
                    float expected=tick<12?10:tick<15?11:tick<18?12:13;
                    check(p.getHealth()==expected,"custom saturated timing at tick "+tick+" got "+p.getHealth());
                }
                // Save an active recovery cycle with two of the three interval ticks elapsed.
                food.tick(p);food.tick(p);
                var saved=new CompoundTag();food.addAdditionalSaveData(saved);
                var restored=new FoodData();restored.readAdditionalSaveData(saved);
                restored.tick(p);
                check(p.getHealth()==14,"recovery interval survives save/load");
                settings.setStartTicks(10);settings.setInterludeTicks(10);
                food=food(p,20,20);
                for(int tick=1;tick<=20;tick++){
                    food.tick(p);
                    check(p.getHealth()==(tick<10?10:tick<20?11:12),"vanilla timing "+tick);
                }
                settings.setStartTicks(0);settings.setInterludeTicks(0);
                food=food(p,20,20);food.tick(p);food.tick(p);
                check(p.getHealth()==12,"zero ticks heals once per game tick");
                food=food(p,18,0);
                for(int tick=1;tick<=80;tick++)food.tick(p);
                check(p.getHealth()==11,"ordinary hunger regeneration still 80 ticks");
                food=food(p,20,20);
                server.overworld().getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,server);
                for(int tick=0;tick<40;tick++)food.tick(p);
                check(p.getHealth()==10,"naturalRegeneration rule respected");
                server.overworld().getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(true,server);
                settings.setStartTicks(12);settings.setInterludeTicks(3);
                food=food(p,20,20);
                for(int tick=0;tick<12;tick++)food.tick(p);
                food.setFoodLevel(17);food.tick(p);
                food.setFoodLevel(20);food.setSaturation(20);p.setHealth(10);
                for(int tick=1;tick<=12;tick++){
                    food.tick(p);check(p.getHealth()==(tick<12?10:11),"new cycle uses start delay");
                }
                NexSystem.setNex(p,0);
                ((AttachmentTarget)p).setAttached(ModAttachments.COMPLETED_NPC_INTRODUCTIONS,List.of());
                var agatha=ModEntities.AGATHA.create(server.overworld());
                agatha.moveTo(p.getX(),p.getY(),p.getZ(),0,0);server.overworld().addFreshEntity(agatha);
                check(!NexSystem.canTranscend(p),"no purchase highlighted without points");
                check(agatha.select(p,3),"Agatha opens transcend UI before introduction with zero points");
                check(!NexSystem.choosePower(p,ParanormalPower.values()[0].id()),"zero points cannot buy power");
                check(!NexSystem.choosePermanentSkill(p,SkillDefinition.values()[0].id()),"zero points cannot buy skill");
                check(!NexSystem.chooseAffinity(p,ElementType.BLOOD.id()),"zero NEX cannot select affinity");
                int[] nex={0,24,25,34,35,49,50,59,60,74,75,89,90,99};
                int[] next={25,25,35,35,50,50,60,60,75,75,90,90,-1,-1};
                for(int i=0;i<nex.length;i++)check(TranscendProgress.nextPointNex(nex[i])==next[i],"next power threshold "+nex[i]);
                settings.setStartTicks(100);settings.setInterludeTicks(25);
                result="PASS defaults 100/25, actual healing at ticks 100 and 125, commands, OP permission, Tab 10, persisted settings, initial/recurring healing, vanilla timing, zero ticks, hunger regen, gamerule, cycle reset, zero-point Agatha before introduction, purchase/affinity restrictions and NEX milestones";
            }catch(Throwable error){error.printStackTrace();result="FAIL "+error;}
            try{Files.writeString(Path.of("result.txt"),result);}catch(Exception e){throw new RuntimeException(e);}
            System.out.println(result);server.halt(false);
        });
    }

    private static FoodData food(ServerPlayer player,int hunger,float saturation){
        player.setHealth(10);
        var food=new FoodData();food.setFoodLevel(hunger);food.setSaturation(saturation);
        return food;
    }
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
