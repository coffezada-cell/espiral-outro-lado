package dev.espiral.arsenal.client;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.OrderNpcEntity;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.menu.PlayerLinkedMenu;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import org.lwjgl.glfw.GLFW;
import java.nio.file.*;
import java.util.List;

/** Real client/integrated-server checks, muted and hidden before window creation by the QA mixin. */
public final class AaronClientProbe implements ClientModInitializer {
    private volatile boolean prepared;
    private int ticks,wait;
    private OrderNpcEntity aaron;
    private final Path out=Path.of("/home/yuri/Documents/Codex/2026-08-25/car/outputs/testes-aaron");
    public void onInitializeClient() {
        ClientLifecycleEvents.CLIENT_STARTED.register(c->{
            c.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0D);
            c.options.pauseOnLostFocus=false;c.options.guiScale().set(2);
            GLFW.glfwHideWindow(c.getWindow().getWindow());
            try{Files.createDirectories(out);}catch(Exception e){throw new RuntimeException(e);}
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{try{
            if(++wait>2400)throw new AssertionError("client test timeout");
            if(c.player==null||c.level==null||c.getSingleplayerServer()==null)return;
            if(c.screen instanceof net.minecraft.client.gui.screens.PauseScreen)c.setScreen(null);
            if(!prepared){
                if(ticks!=0)return;ticks=-1;
                var id=c.player.getUUID();var s=c.getSingleplayerServer();
                s.execute(()->{
                    var p=s.getPlayerList().getPlayer(id);var level=p.serverLevel();
                    p.setGameMode(GameType.CREATIVE);
                    level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);
                    level.setDayTime(6000);
                    for(int x=-6;x<=6;x++)for(int z=-6;z<=7;z++)level.setBlockAndUpdate(new BlockPos(x,139,z),Blocks.STONE.defaultBlockState());
                    for(var npc:level.getEntitiesOfClass(OrderNpcEntity.class,new net.minecraft.world.phys.AABB(-6,135,-6,6,145,7)))npc.discard();
                    p.teleportTo(level,.5,140,.5,0,0);
                    ((AttachmentTarget)p).setAttached(ModAttachments.COMPLETED_NPC_INTRODUCTIONS,List.of("aaron"));
                    p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(ModItems.AARON_OUTFIT));
                    var sniper=new ItemStack(ModItems.SNIPER);sniper.getOrCreateTag().putInt("EspiralLoadedAmmo",4);
                    p.setItemInHand(InteractionHand.MAIN_HAND,sniper);
                    aaron=ModEntities.AARON.create(level);aaron.moveTo(.5,140,3.5,180,0);level.addFreshEntity(aaron);
                    aaron.interact(p,InteractionHand.MAIN_HAND);
                    prepared=true;ticks=0;
                });return;
            }
            ticks++;
            if(ticks==30){
                check(c.screen instanceof NpcDialogueScreen,"Aaron dialogue layout");
                check(c.getItemRenderer().getModel(new ItemStack(ModItems.AARON_SPAWN_EGG),c.level,c.player,0)
                        !=c.getModelManager().getMissingModel(),"spawn egg model");
                shot(c,"aaron-menu.png");
                c.gameMode.handleInventoryButtonClick(c.player.containerMenu.containerId,0);
            }
            if(ticks==45){
                check(c.screen instanceof MerchantScreen,"skill shop screen");
                check(((net.minecraft.world.inventory.MerchantMenu)c.player.containerMenu).getOffers().size()==19,"nineteen client offers");
                shot(c,"aaron-loja.png");c.player.closeContainer();
                c.getSingleplayerServer().execute(()->aaron.select(c.getSingleplayerServer().getPlayerList().getPlayer(c.player.getUUID()),3));
            }
            if(ticks==65){
                check(c.player.containerMenu instanceof PlayerLinkedMenu,"Aaron training screen");shot(c,"aaron-habilidades.png");
                c.player.closeContainer();c.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                var playerId=c.player.getUUID();var server=c.getSingleplayerServer();
                server.execute(()->{
                    aaron.moveTo(5.5,140,4.5,180,0);
                    server.getPlayerList().getPlayer(playerId).setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                });
            }
            if(ticks==85){shot(c,"aaron-traje-frente.png");c.options.setCameraType(CameraType.THIRD_PERSON_BACK);}
            if(ticks==105){
                shot(c,"aaron-traje-costas.png");c.options.setCameraType(CameraType.FIRST_PERSON);
                var playerId=c.player.getUUID();var server=c.getSingleplayerServer();
                server.execute(()->{
                    var gun=new ItemStack(ModItems.SNIPER);gun.getOrCreateTag().putInt("EspiralLoadedAmmo",4);
                    server.getPlayerList().getPlayer(playerId).setItemInHand(InteractionHand.MAIN_HAND,gun);
                });
            }
            if(ticks==115){c.options.keyUse.setDown(true);c.gameMode.useItem(c.player,InteractionHand.MAIN_HAND);}
            if(ticks==135){
                check(EspiralArsenalClient.isAimingSniper(c),"standard sniper aim");shot(c,"aaron-sniper-mira.png");
                c.options.keyUse.setDown(false);c.gameMode.releaseUsingItem(c.player);
                Files.writeString(out.resolve("resultado.txt"),"PASS real client/integrated server: Aaron dialogue artwork, 19 skill offers, NPC loadout, outfit front/back and standard sniper scope; screenshots captured muted with hidden window.");
                System.out.println("AARON_CLIENT_PASS");c.stop();
            }
        }catch(Throwable e){e.printStackTrace();try{Files.writeString(out.resolve("resultado.txt"),"FAIL: "+e);}catch(Exception ignored){}c.stop();}});
    }
    private void shot(Minecraft c,String name)throws Exception{try(var image=Screenshot.takeScreenshot(c.getMainRenderTarget())){image.writeToFile(out.resolve(name));}}
    private void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
