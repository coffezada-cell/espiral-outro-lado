package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.block.MonitorBlock;
import dev.espiral.arsenal.block.RitualCatalystBlockEntity;
import dev.espiral.arsenal.registry.*;
import dev.espiral.arsenal.system.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import java.nio.file.*;
import java.util.*;

/** Exercises the actual server and mixins. This isolated test mod is excluded from release builds. */
public final class ArmorRitualServerProbe implements ModInitializer {
    private int ticks;
    private boolean ready;
    private BlockPos web;
    private final Path result = Path.of("result.txt");

    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            try {
                var level = server.overworld();
                var player = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "ArmorRitualQA"));
                player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player);
                player.moveTo(0.5, 140, 0.5, 0, 0);
                for (int x=-5;x<=6;x++) for (int z=-5;z<=10;z++)
                    level.setBlockAndUpdate(new BlockPos(x,139,z), Blocks.STONE.defaultBlockState());
                for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
                    Item item = switch(slot) {
                        case HEAD -> Items.IRON_HELMET; case CHEST -> Items.IRON_CHESTPLATE;
                        case LEGS -> Items.IRON_LEGGINGS; default -> Items.IRON_BOOTS;
                    };
                    var armor = new ItemStack(item);
                    var curses = new ListTag();
                    for (var curse : List.of(CurseType.INTELLECTUAL, CurseType.RUBRIC, CurseType.ARMOR_TIMELESS,
                            CurseType.UNHAUNTED_BLOOD)) curses.add(StringTag.valueOf(curse.id()));
                    armor.getOrCreateTag().put("EspiralCurses", curses);
                    player.setItemSlot(slot, armor);
                }
                for(var pos:BlockPos.betweenClosed(-5,140,-5,6,146,10))level.removeBlock(pos,false);
                int previous = player.totalExperience;
                player.giveExperiencePoints(100);
                check(player.totalExperience - previous == 200, "Intellectual actual XP mixin");
                check(Math.abs(ArmorCurseSystem.elementalMultiplier(player, ElementType.BLOOD)-.75)<.001,"25% blood resistance");
                check(Math.abs(ArmorCurseSystem.elementalMultiplier(player, ElementType.DEATH)-1.2)<.001,"20% oppressor vulnerability");
                var update = GameplayEvents.class.getDeclaredMethod("updateSystemBonuses", ServerPlayer.class);
                update.setAccessible(true);
                update.invoke(null, player);
                double armorValue = player.getAttributeValue(Attributes.ARMOR);
                var defense = player.getAttribute(Attributes.ARMOR).getModifier(
                        UUID.fromString("342cc5ad-ef05-42a3-a811-649269a41ff1"));
                check(defense != null && defense.getAmount() == 12, "four Rubric + Atemporal pieces give +12 armor");
                for (var armor : player.getArmorSlots()) armor.getOrCreateTag().remove("EspiralCurses");
                update.invoke(null, player);
                check(Math.abs(player.getAttributeValue(Attributes.ARMOR) - (armorValue - 12)) < .001,"armor bonus removed on unequip");
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ANTENA));
                player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                float baseline = RitualDamagePreview.bonus(player, RitualDefinition.DECAY);
                var symbolPos = new BlockPos(1,140,0);
                level.setBlockAndUpdate(symbolPos,ModBlocks.RITUAL_CATALYST_FLOORS.get(ElementType.DEATH).defaultBlockState());
                ((RitualCatalystBlockEntity)level.getBlockEntity(symbolPos)).initialize(level.getGameTime());
                check(Math.abs(RitualDamagePreview.bonus(player,RitualDefinition.DECAY)-baseline-5)<.001,"preview catalyst +5");
                check(!RitualCatalysts.enhanced(),"preview scope restored");
                level.removeBlock(symbolPos,false);
                check(RitualDefinition.MUD_WEBS.circle()==2 && RitualVersion.PADRAO.effortCost(RitualDefinition.MUD_WEBS)==4,"mud webs requirements");
                check(!RitualVersion.documented(RitualDefinition.MUD_WEBS),"mud webs only standard version");
                player.setYRot(0); player.setXRot(0);
                level.setBlockAndUpdate(new BlockPos(0,141,5),Blocks.STONE.defaultBlockState());
                check(RitualManager.castMudWebs(player),"casts mud web cube");
                int count=0;
                for(var pos:BlockPos.betweenClosed(-2,140,1,2,145,6)) {
                    if(level.getBlockState(pos).is(ModBlocks.MUD_WEB)) {count++;web=pos.immutable();}
                }
                check(count==26,"26 free cells filled, target stone preserved, got "+count);
                check(level.getBlockState(new BlockPos(0,141,5)).is(Blocks.STONE),"terrain preserved");
                var monitorPos = new BlockPos(4,140,0);
                var state=ModBlocks.MONITOR.defaultBlockState();
                player.setShiftKeyDown(true);
                for(int i=0;i<5;i++){
                    check(state.getLightEmission()==(i==0?0:4),"monitor light "+i);
                    level.setBlockAndUpdate(monitorPos,state);
                    ModBlocks.MONITOR.use(state,level,monitorPos,player,InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(monitorPos),Direction.UP,monitorPos,false));
                    state=level.getBlockState(monitorPos);
                }
                check(state.getValue(MonitorBlock.SCREEN)==0,"five monitor variants cycle");
                Set<Block> bodyVariants=new HashSet<>();
                for(int i=0;i<40;i++){
                    var pos=new BlockPos(6,140,0);
                    var initial=ModBlocks.CORPO_SANGUE_1.defaultBlockState();
                    level.setBlockAndUpdate(pos,initial);
                    ModBlocks.CORPO_SANGUE_1.setPlacedBy(level,pos,initial,player,new ItemStack(ModBlocks.CORPO_SANGUE_1));
                    var placed=level.getBlockState(pos);
                    bodyVariants.add(placed.getBlock());
                    var drops=Block.getDrops(placed,level,pos,null);
                    check(drops.size()==1&&drops.get(0).is(ModBlocks.CORPO_SANGUE_1.asItem()),"one canonical blood item drop");
                }
                check(bodyVariants.size()==2,"blood models vary by placement");
                System.out.println("ARMOR_RITUAL_MECHANICS_PASS");
                ready=true;
            } catch(Throwable error){error.printStackTrace();finish(server,"FAIL "+error);}
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if(!ready)return;
            if(++ticks==30)check(server.overworld().getBlockState(web).is(ModBlocks.MUD_WEB),"web persists before expiry");
            if(ticks==65){
                finish(server,server.overworld().getBlockState(web).isAir()?"PASS armor XP, armor attributes, elemental resistance, catalyst preview, 3x3x3 web volume with terrain preserved and 3s expiry, five monitors, body variants":"FAIL web expiry");
            }
        });
    }

    private void finish(net.minecraft.server.MinecraftServer server,String message){
        try{Files.writeString(result,message);}catch(Exception error){throw new RuntimeException(error);}
        System.out.println(message);server.halt(false);
    }
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
