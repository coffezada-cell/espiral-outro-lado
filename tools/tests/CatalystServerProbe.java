package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.block.*;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.registry.*;
import dev.espiral.arsenal.system.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;

import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;

public final class CatalystServerProbe implements ModInitializer {
    private static final BlockPos ORIGIN = new BlockPos(0,140,0);

    @Override public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            String result;
            try {
                var level=server.overworld();
                var player=player(server,"CatalystProbe");
                for(int x=-4;x<=4;x++)for(int z=-4;z<=10;z++)
                    level.setBlockAndUpdate(new BlockPos(x,139,z),Blocks.STONE.defaultBlockState());
                checkRecipes(player);
                checkBrushes(player);
                checkLifetime(player);
                checkRituals(player);
                result="PASS: four recipes and four-use brushes; floor/wall placement; no symbol drops; "
                        +"40-second expiry and saved expiry; two-block radius; matching elements; "
                        +"damage +5, status duration +25%, weapon bonus +2, no stacking, delayed ritual snapshot, scope cleanup.";
            }catch(Throwable error){error.printStackTrace();result="FAIL: "+error;}
            try{Files.writeString(Path.of("result.txt"),result);}catch(Exception error){throw new RuntimeException(error);}
            System.out.println(result);
            server.halt(false);
        });
    }

    @SuppressWarnings("unchecked")
    private static ServerPlayer player(MinecraftServer server,String name)throws Exception{
        var level=server.overworld();
        var p=new ServerPlayer(server,level,new GameProfile(UUID.randomUUID(),name));
        p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p);
        p.moveTo(0.5,140,0.5,0,0);
        level.addNewPlayer(p);
        server.getPlayerList().getPlayers().add(p);
        var field=net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
        field.setAccessible(true);
        ((Map<UUID,ServerPlayer>)field.get(server.getPlayerList())).put(p.getUUID(),p);
        EffortManager.set(p,100,100);
        return p;
    }

    private static void checkRecipes(ServerPlayer p){
        var menu=new CraftingMenu(1,p.getInventory());
        for(var element:ModItems.RITUAL_BRUSHES.keySet()){
            var inventory=new TransientCraftingContainer(menu,3,3);
            var components=ModItems.RITUAL_COMPONENTS.stream().filter(i->i.element()==element).toList();
            for(int slot=0;slot<9;slot++)inventory.setItem(slot,new ItemStack(slot==4?Items.BRUSH:components.get(slot%components.size())));
            var recipe=p.level().getRecipeManager().getRecipeFor(RecipeType.CRAFTING,inventory,p.level()).orElseThrow();
            var brush=recipe.assemble(inventory,p.level().registryAccess());
            require(brush.is(ModItems.RITUAL_BRUSHES.get(element))&&brush.getMaxDamage()==4,"recipe "+element);
            inventory.setItem(0,new ItemStack(Items.DIRT));
            require(p.level().getRecipeManager().getRecipeFor(RecipeType.CRAFTING,inventory,p.level()).isEmpty(),"eight components required");
        }
    }

    private static void checkBrushes(ServerPlayer p){
        int i=0;
        for(var entry:ModItems.RITUAL_BRUSHES.entrySet()){
            var element=entry.getKey();
            var brush=new ItemStack(entry.getValue());
            p.setItemInHand(InteractionHand.MAIN_HAND,brush);
            for(int use=0;use<4;use++){
                var support=new BlockPos(20+i*5,139,3*use);
                boolean wall=use%2==1;
                p.serverLevel().setBlockAndUpdate(support,Blocks.STONE.defaultBlockState());
                Direction face=wall?Direction.NORTH:Direction.UP;
                p.serverLevel().removeBlock(support.relative(face),false);
                var result=entry.getValue().useOn(new UseOnContext(p,InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(support),face,support,false)));
                require(result.consumesAction(),"brush places "+element);
                var pos=support.relative(face);
                var expected=(wall?ModBlocks.RITUAL_CATALYST_WALLS:ModBlocks.RITUAL_CATALYST_FLOORS).get(element);
                var state=p.level().getBlockState(pos);
                require(state.is(expected),"matching symbol "+element);
                require(p.level().getBlockEntity(pos) instanceof RitualCatalystBlockEntity,"symbol lifetime state");
                require(Block.getDrops(state,p.serverLevel(),pos,p.level().getBlockEntity(pos)).isEmpty(),"no symbol loot");
                if(use<3)require(brush.getDamageValue()==use+1,"brush durability");
            }
            require(p.getMainHandItem().isEmpty(),"brush breaks after four uses");
            i++;
        }
    }

    private static RitualCatalystBlockEntity symbol(ServerPlayer p,ElementType element,BlockPos pos){
        p.serverLevel().setBlockAndUpdate(pos.below(),Blocks.STONE.defaultBlockState());
        p.serverLevel().removeBlock(pos,false);
        p.serverLevel().setBlockAndUpdate(pos,ModBlocks.RITUAL_CATALYST_FLOORS.get(element).defaultBlockState());
        var symbol=(RitualCatalystBlockEntity)p.level().getBlockEntity(pos);
        symbol.initialize(p.level().getGameTime());
        return symbol;
    }

    private static void checkLifetime(ServerPlayer p){
        var level=p.serverLevel();
        var pos=new BlockPos(-3,140,0);
        long now=level.getGameTime();
        var symbol=symbol(p,ElementType.BLOOD,pos);
        require(symbol.isActive(now+799)&&!symbol.isActive(now+800),"40-second lifetime");
        var loaded=new RitualCatalystBlockEntity(pos,level.getBlockState(pos));
        loaded.load(symbol.saveWithFullMetadata());
        loaded.initialize(now+1000);
        require(!loaded.isActive(now+1000),"loading cannot restart expiry");
        level.getServer().getWorldData().overworldData().setGameTime(now+800);
        RitualCatalystBlockEntity.tick(level,pos,level.getBlockState(pos),symbol);
        require(level.getBlockState(pos).isAir(),"expired symbol disappears");
    }

    private static void prepare(ServerPlayer p,RitualDefinition ritual){
        var data=(AttachmentTarget)p;
        data.setAttached(ModAttachments.ACTIVE_RITUALS,List.of(ritual.id()));
        data.setAttached(ModAttachments.LEARNED_RITUALS,List.of(ritual.id()));
        data.setAttached(ModAttachments.SELECTED_RITUAL,0);
        data.setAttached(ModAttachments.RITUAL_VERSIONS,List.of());
        data.setAttached(ModAttachments.NEX_V2_KILLS,682);
        p.getCooldowns().removeCooldown(ModItems.ritualPaper(ritual));
        var bag=ModItems.ritualComponentBag(ritual);
        if(bag!=null)p.getInventory().setItem(9,new ItemStack(bag));
        EffortManager.set(p,100,100);
        p.getRandom().setSeed(123);
    }

    private static Cow target(ServerPlayer p){
        var cow=EntityType.COW.create(p.level());
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        cow.setHealth(1000);cow.setNoAi(true);
        cow.moveTo(0.5,140.5,5.5,0,0);p.serverLevel().addFreshEntity(cow);
        return cow;
    }

    private static void checkRituals(ServerPlayer p)throws Exception{
        var level=p.serverLevel();
        p.moveTo(0.5,140,0.5,0,0);p.setYHeadRot(0);
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        Cow cow=target(p);
        prepare(p,RitualDefinition.LACERATE);RitualManager.castSelected(p);
        require(cow.getHealth()==994&&cow.getEffect(ModEffects.BLEEDING).getDuration()==80,"baseline lacerate");
        cow.removeAllEffects();cow.setHealth(1000);cow.invulnerableTime=0;
        symbol(p,ElementType.BLOOD,ORIGIN);
        prepare(p,RitualDefinition.LACERATE);RitualManager.castSelected(p);
        require(cow.getHealth()==989&&cow.getEffect(ModEffects.BLEEDING).getDuration()==100,"enhanced lacerate");
        cow.removeAllEffects();cow.setHealth(1000);cow.invulnerableTime=0;
        symbol(p,ElementType.BLOOD,ORIGIN.east());
        prepare(p,RitualDefinition.LACERATE);RitualManager.castSelected(p);
        require(cow.getHealth()==989&&cow.getEffect(ModEffects.BLEEDING).getDuration()==100,"identical symbols do not stack");
        cow.removeAllEffects();cow.setHealth(1000);cow.invulnerableTime=0;
        var center=Vec3.atCenterOf(ORIGIN);
        level.removeBlock(ORIGIN.east(),false);
        p.setPos(center.add(2,0,0));
        require(RitualCatalysts.isNearby(p,ElementType.BLOOD),"two-block radius includes boundary");
        p.setPos(center.add(2.001,0,0));
        require(!RitualCatalysts.isNearby(p,ElementType.BLOOD),"outside two blocks");
        p.setPos(0.5,140,0.5);
        level.removeBlock(ORIGIN,false);
        symbol(p,ElementType.DEATH,ORIGIN);
        prepare(p,RitualDefinition.LACERATE);RitualManager.castSelected(p);
        require(cow.getHealth()==994&&cow.getEffect(ModEffects.BLEEDING).getDuration()==80,"wrong element");
        cow.removeAllEffects();cow.discard();
        level.removeBlock(ORIGIN,false);
        symbol(p,ElementType.BLOOD,ORIGIN);
        prepare(p,RitualDefinition.BLOOD_ARMOR);RitualManager.castSelected(p);
        require(p.getEffect(ModEffects.BLOOD_ARMOR).getDuration()==500,"buff duration plus 25 percent");
        p.removeEffect(ModEffects.BLOOD_ARMOR);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.COMMON_SWORD));
        prepare(p,RitualDefinition.CURSE_WEAPON_BLOOD);RitualManager.castSelected(p);
        ItemStack weapon=p.getMainHandItem();
        long now=level.getGameTime();
        require(WeaponData.temporaryRitualBonus(weapon,now)==4,"weapon bonus plus two");
        require(WeaponData.temporaryRitualBonus(weapon,now+1499)==4
                &&WeaponData.temporaryRitualBonus(weapon,now+1500)==0,"weapon duration plus 25 percent");
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        level.removeBlock(ORIGIN,false);
        symbol(p,ElementType.DEATH,ORIGIN);
        cow=target(p);
        prepare(p,RitualDefinition.MUD_TENTACLES);RitualManager.castSelected(p);
        require(cow.hasEffect(ModEffects.PARALYZED)&&cow.getEffect(ModEffects.PARALYZED).getDuration()==100,
                "delayed ritual duration");
        level.removeBlock(ORIGIN,false);
        p.setPos(-3,140,0.5);
        level.getServer().getWorldData().overworldData().setGameTime(now+20);
        Method tick=RitualManager.class.getDeclaredMethod("tickTentacles",MinecraftServer.class);
        tick.setAccessible(true);tick.invoke(null,level.getServer());
        require(cow.getHealth()==992,"delayed damage retains catalyst after leaving symbol");
        require(!RitualCatalysts.enhanced(),"cast scope released");
        try(var outer=RitualCatalysts.use(true)){
            try(var inner=RitualCatalysts.use(false)){require(!RitualCatalysts.enhanced(),"nested scope");}
            require(RitualCatalysts.enhanced(),"outer scope restored");
        }
        require(!RitualCatalysts.enhanced(),"no context leak");
        cow.discard();
        var data=(AttachmentTarget)p;
        data.setAttached(ModAttachments.HATE_UNTIL_TICK,level.getGameTime()+40);
        try(var scope=RitualCatalysts.use(true)){RitualCatalysts.recordBuff(p,RitualDefinition.UNCONTROLLABLE_HATE);}
        require(RitualCatalysts.buffEnhanced(p,RitualDefinition.UNCONTROLLABLE_HATE),"active hatred catalyst");
        level.getServer().getWorldData().overworldData().setGameTime(level.getGameTime()+40);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.BESTIAL_DESCONTROLADA));
        require(!RitualCatalysts.buffEnhanced(p,RitualDefinition.UNCONTROLLABLE_HATE),"expired buff cannot transfer to Bestial");
    }

    private static void require(boolean condition,String message){
        if(!condition)throw new AssertionError(message);
    }
}
