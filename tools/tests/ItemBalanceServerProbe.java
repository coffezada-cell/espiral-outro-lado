package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.item.BateBuchaItem;
import dev.espiral.arsenal.network.AmmoProjectileVisuals;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import java.nio.file.*;
import java.util.*;

/** Exercises real item consumption, furnace cooking, crafting and trigger pulls in Fabric. */
public final class ItemBalanceServerProbe implements ModInitializer {
    private static int volleys,projectiles;
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server->{
            String result;
            try { run(server);result="PASS: pacoca 8/4/3/2/1/0, exact five-minute reset, independent persistent players and NEX cap; real scrap furnace and eight-component recipe; Bate-bucha 1-12 powder, single-projectile packets, 7.5+2.5 damage, 100 durability, 9-12 overload damage/wear, cooldown/empty/offhand and saved-ammo handling."; }
            catch(Throwable error){error.printStackTrace();result="FAIL: "+error;}
            try { Files.writeString(Path.of("result.txt"),result); }catch(Exception error){throw new RuntimeException(error);}
            System.out.println(result);server.halt(false);
        });
    }
    static void run(MinecraftServer server)throws Exception {
        var p=player(server,"ItemBalanceQA");var level=p.serverLevel();level.addNewPlayer(p);
        ((AttachmentTarget)p).setAttached(ModAttachments.REWARDED_ADVANCEMENTS,
                server.getAdvancements().getAllAdvancements().stream().map(a->a.getId().toString()).toList());
        NexSystem.setNex(p,99);long start=level.getGameTime();
        for(int expected:new int[]{8,4,3,2,1,0,0,0}) food(p,expected);
        var q=player(server,"IndependentQA");food(q,8);
        var saved=p.saveWithoutId(new CompoundTag());var loaded=player(server,"ReloadedQA");loaded.load(saved);
        check(((AttachmentTarget)loaded).getAttachedOrCreate(ModAttachments.PACOCA_WINDOW_END)==start+6000,"persistent reset deadline");
        check(((AttachmentTarget)loaded).getAttachedOrCreate(ModAttachments.PACOCA_WINDOW_USES)==5,"persistent diminishing uses");
        time(server,start+5999);food(p,0);time(server,start+6000);food(p,8);food(p,4);
        check(((AttachmentTarget)p).getAttachedOrCreate(ModAttachments.PACOCA_WINDOW_END)==start+12000,"new window begins only after expiry");
        System.out.println("[ItemBalance] PASS actual food hook, all recovery steps, NEX 99, independent player, exact deadline and saved attachments");
        recipes(server,p);
        NexSystem.setNex(p,0);NexSystem.setClassForTesting(p,null);
        var spawnImmunity=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");spawnImmunity.setAccessible(true);spawnImmunity.setInt(p,0);
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);p.moveTo(.5,150,.5,0,0);
        var gun=(BateBuchaItem)ModItems.BATE_BUCHA;
        for(int powder=1;powder<=12;powder++) {
            p.getInventory().clearContent();p.getCooldowns().removeCooldown(gun);
            var stack=new ItemStack(gun);p.setItemInHand(InteractionHand.MAIN_HAND,stack);
            p.getInventory().add(new ItemStack(Items.GUNPOWDER,64));
            check(stack.getMaxDamage()==100&&!gun.shotgun(),"100 durability, single-bullet weapon");
            check(gun.beginReload(p,stack),"reload starts");
            tick(p,stack,32+powder*10,true);
            check(gun.powder(stack)==powder,"one powder per ten ticks");
            check(p.getInventory().countItem(Items.GUNPOWDER)==64-powder,"only server-consumed powder");
            gun.reloadInput(p,stack,false);tick(p,stack,40,false);
            check(gun.getLoadedAmmo(stack)==1&&gun.reloadStage(stack)==0,"completed ramming");
            float damage=7.5F+(powder-1)*2.5F;
            close(gun.shotDamage(stack,level.getGameTime(),false),damage,"HUD damage");
            close(gun.shotRange(stack),14+3*powder,"range still scales");
            var target=EntityType.COW.create(level);target.setNoAi(true);target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            target.setHealth(500);target.moveTo(.5,150.6,1.3,0,0);level.addFreshEntity(target);
            p.setHealth(500);p.invulnerableTime=0;int before=volleys;
            gun.fire(p,InteractionHand.MAIN_HAND,stack);
            float actual=500-target.getHealth();
            check(Math.abs(actual-damage)<.02||Math.abs(actual-damage*1.5F)<.02,"actual shot damage for "+powder+": "+actual);
            check(volleys==before+1&&projectiles==1,"exactly one visual projectile for "+powder+" powders");
            int wear=powder<=8?1:new int[]{4,16,32,100}[powder-9];
            float self=powder<=8?0:new int[]{2,4,8,16}[powder-9];
            close(p.getHealth(),500-self,"overload self-damage "+powder);
            if(powder==12)check(stack.isEmpty(),"12-powder shot breaks a full 100-durability gun");
            else check(stack.getDamageValue()==wear&&gun.powder(stack)==0&&gun.getLoadedAmmo(stack)==0,"shot wear and spent charge "+powder);
            int count=volleys;gun.fire(p,InteractionHand.MAIN_HAND,stack);
            check(volleys==count,"no extra shot on cooldown/empty gun");target.discard();
        }
        // The class power may preserve ammunition, but it must never skip wear or erase its powder.
        NexSystem.setClassForTesting(p,NexClass.ESPECIALISTA);NexSystem.setNex(p,99);
        var stack=new ItemStack(gun);stack.getOrCreateTag().putInt("EspiralBuchaPowder",8);stack.getOrCreateTag().putInt("EspiralLoadedAmmo",1);
        p.setItemInHand(InteractionHand.MAIN_HAND,stack);p.getCooldowns().removeCooldown(gun);
        long seed=0;while(net.minecraft.util.RandomSource.create(seed).nextFloat()>=.3F)seed++;
        p.getRandom().setSeed(seed);int before=volleys;
        gun.fire(p,InteractionHand.MAIN_HAND,stack);
        check(volleys==before+1&&gun.getLoadedAmmo(stack)==1&&gun.powder(stack)==8&&stack.getDamageValue()==1,"saved ammo preserves powder and still spends durability");
        p.getCooldowns().removeCooldown(gun);int wear=stack.getDamageValue();before=volleys;
        gun.fire(p,InteractionHand.OFF_HAND,stack);
        check(volleys==before&&stack.getDamageValue()==wear,"offhand attempt does not fire or consume durability");
        System.out.println("[ItemBalance] PASS all twelve real reloads, packet projectile counts, hit damage, self-damage, wear, break and ammo-saving edge case");
    }
    static void recipes(MinecraftServer server,ServerPlayer p)throws Exception {
        var level=p.serverLevel();var pos=new BlockPos(8,150,8);
        level.setBlock(pos,Blocks.FURNACE.defaultBlockState(),3);
        var furnace=(FurnaceBlockEntity)level.getBlockEntity(pos);furnace.clearContent();
        furnace.setItem(0,new ItemStack(ModItems.SCRAP,3));furnace.setItem(1,new ItemStack(Items.COAL));
        for(int i=0;i<600;i++)AbstractFurnaceBlockEntity.serverTick(level,pos,level.getBlockState(pos),furnace);
        check(furnace.getItem(0).isEmpty()&&furnace.getItem(2).is(ModItems.METAL_PLATE)&&furnace.getItem(2).getCount()==3,"real furnace smelts one scrap per plate");
        var menu=new AbstractContainerMenu(null,-1){public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player,int slot){return ItemStack.EMPTY;}public boolean stillValid(net.minecraft.world.entity.player.Player player){return true;}};
        var grid=new TransientCraftingContainer(menu,3,3);
        var recipe=(ShapedRecipe)server.getRecipeManager().byKey(EspiralArsenal.id("placa_de_sucata_amaldicoada")).orElseThrow();
        var components=recipe.getIngredients().get(0).getItems();check(components.length>=8,"all component elements accepted");
        for(int i=0;i<9;i++)grid.setItem(i,i==4?new ItemStack(ModItems.METAL_PLATE):components[i%components.length].copy());
        check(recipe.matches(grid,level)&&recipe.assemble(grid,level.registryAccess()).is(ModItems.CURSED_PLATE),"eight mixed components and central plate craft");
        grid.setItem(0,ItemStack.EMPTY);check(!recipe.matches(grid,level),"seven components rejected");
        grid.setItem(0,new ItemStack(Items.DIRT));check(!recipe.matches(grid,level),"non-component rejected");
        var anvil=new AnvilMenu(71,p.getInventory());anvil.getSlot(0).set(new ItemStack(ModItems.SCRAP));anvil.createResult();
        check(anvil.getSlot(2).getItem().isEmpty(),"old anvil plate conversion removed");
        System.out.println("[ItemBalance] PASS actual furnace tick, eight-component crafting and old anvil recipe removed");
    }
    static void food(ServerPlayer p,int expected) {
        EffortManager.set(p,20,500);new ItemStack(ModItems.PACOCA).finishUsingItem(p.level(),p);
        check(EffortManager.getCurrent(p)==20+expected,"pacoca recovery "+expected+", got "+(EffortManager.getCurrent(p)-20));
    }
    static ServerPlayer player(MinecraftServer server,String name) {
        var p=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),name));
        p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p){
            @Override public void send(Packet<?> packet){
                if(packet instanceof ClientboundCustomPayloadPacket payload&&payload.getIdentifier().equals(AmmoProjectileVisuals.CHANNEL)){
                    var data=new net.minecraft.network.FriendlyByteBuf(payload.getData().copy());try {data.readByte();data.readByte();projectiles=data.readVarInt();volleys++;}finally{data.release();}
                }
            }
        };p.setGameMode(GameType.SURVIVAL);
        ((AttachmentTarget)p).setAttached(ModAttachments.REWARDED_ADVANCEMENTS,
                server.getAdvancements().getAllAdvancements().stream().map(a->a.getId().toString()).toList());
        return p;
    }
    static void tick(ServerPlayer p,ItemStack stack,int ticks,boolean held) {
        var gun=(BateBuchaItem)stack.getItem();for(int i=0;i<ticks;i++){
            time(p.server,p.level().getGameTime()+1);if(held)gun.reloadInput(p,stack,true);
            gun.inventoryTick(stack,p.level(),p,p.getInventory().selected,true);
        }
    }
    static void time(MinecraftServer server,long time){server.getWorldData().overworldData().setGameTime(time);}
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void close(double actual,double expected,String message){check(Math.abs(actual-expected)<.02,message+": expected "+expected+", got "+actual);}
}
