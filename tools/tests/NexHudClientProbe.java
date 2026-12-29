package dev.espiral.arsenal.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.NexSystem;
import dev.espiral.arsenal.system.SkillDefinition;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import org.lwjgl.glfw.GLFW;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Real isolated client checks, using only in-game input state and an invisible muted window. */
public final class NexHudClientProbe implements ClientModInitializer {
    private final Path out=Path.of("/home/yuri/Documents/Codex/2026-08-25/car/outputs/testes-nex-hud-loot/cliente");
    private int stage,ticks;private long start=System.nanoTime();
    private CompletableFuture<Void> action;private KeyMapping nexKey,hudKey;private String report="";
    public void onInitializeClient() {
        ClientLifecycleEvents.CLIENT_STARTED.register(c->{
            c.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0D);
            c.options.pauseOnLostFocus=false;GLFW.glfwHideWindow(c.getWindow().getWindow());
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(stage==99)return;
            try {
                if(System.nanoTime()-start>240_000_000_000L)throw new AssertionError("timeout stage "+stage+" screen "+c.screen);
                if(c.player==null||c.level==null||c.getOverlay()!=null)return;
                if(++ticks<(stage==4?230:15))return;ticks=0;
                if(action!=null){if(!action.isDone())return;action.join();action=null;}
                step(c);
            }catch(Throwable e){e.printStackTrace();finish(c,"FAIL "+e+"\n"+report);}
        });
    }
    private void step(Minecraft c)throws Exception {
        switch(stage) {
            case 0 -> {
                Files.createDirectories(out);c.setScreen(null);c.options.guiScale().set(2);c.resizeDisplay();
                nexKey=find(c,"key.espiral_arsenal.toggle_nex_hud");hudKey=find(c,"key.espiral_arsenal.toggle_weapon_hud");
                check(nexKey.isUnbound()&&hudKey.isUnbound(),"new keys default unassigned");
                check(!state().pinned(),"always-visible NEX defaults off");
                var server=c.getSingleplayerServer();var id=c.player.getUUID();
                action=CompletableFuture.runAsync(()->{
                    var p=server.getPlayerList().getPlayer(id);var l=p.serverLevel();
                    l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
                    for(int x=-4;x<5;x++)for(int z=-4;z<5;z++)l.setBlockAndUpdate(new BlockPos(x,139,z),Blocks.STONE.defaultBlockState());
                    p.setGameMode(GameType.SURVIVAL);p.teleportTo(l,.5,140,.5,0,0);p.getInventory().clearContent();
                    p.getInventory().setItem(0,new ItemStack(ModItems.RIFLE));p.inventoryMenu.broadcastFullState();
                    NexSystem.setNex(p,60);p.giveExperienceLevels(5);l.setDayTime(6000);
                },server::execute);stage++;
            }
            case 1 -> {
                c.setScreen(new KeyBindsScreen(null,c.options));
                for(var child:c.screen.children())if(child instanceof AbstractSelectionList<?> list)list.setScrollAmount(99999);
                stage++;
            }
            case 2 -> {
                shot(c,"01-atalhos-sem-tecla.png");
                check(!Component.translatable(nexKey.getName()).getString().equals(nexKey.getName()),"key label localized");
                report+="PASS ambos os atalhos registrados nos controles, traduzidos e sem tecla inicial.\n";
                nexKey.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_F9));
                hudKey.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_F10));KeyMapping.resetMapping();
                c.setScreen(null);press(nexKey);stage++;
            }
            case 3 -> {
                check(state().pinned()&&ClientNexHud.isVisible(c),"assigned shortcut enables fixed NEX, pinned="+state().pinned()+" screen="+c.screen+" alive="+c.player.isAlive());
                shot(c,"02-nex-fixo-60.png");
                var server=c.getSingleplayerServer();var id=c.player.getUUID();
                action=CompletableFuture.runAsync(()->NexSystem.setNex(server.getPlayerList().getPlayer(id),61),server::execute);
                stage++;
            }
            case 4 -> {
                check(state().pinned()&&ClientNexHud.isVisible(c)&&state().nex()==61,"fixed display survives eleven seconds and server NEX update");
                shot(c,"03-nex-fixo-atualizado.png");press(nexKey);stage++;
            }
            case 5 -> {
                check(!state().pinned()&&!ClientNexHud.isVisible(c),"second press restores XP");
                shot(c,"04-xp-restaurado.png");press(hudKey);stage++;
            }
            case 6 -> {
                check(weaponMode()==2,"weapon HUD shortcut hides the HUD");shot(c,"05-hud-arma-oculto.png");press(hudKey);stage++;
            }
            case 7 -> {
                check(weaponMode()==0,"weapon HUD shortcut shows the HUD");shot(c,"06-hud-arma-visivel.png");
                report+="PASS teclas atribuídas alternam NEX/XP e ocultam/restauram o HUD da arma. NEX permaneceu visível mais de 10 s e acompanhou atualização do servidor.\n";
                ClientSkillState.update(Arrays.stream(SkillDefinition.values()).limit(4).map(SkillDefinition::id).toList(),4);
                c.setScreen(new InventoryScreen(c.player));
                if(((InventoryScreen)c.screen).getRecipeBookComponent().isVisible())recipeClick(c);
                stage++;
            }
            case 8 -> {check(!((InventoryScreen)c.screen).getRecipeBookComponent().isVisible(),"recipe book closed");shot(c,"07-habilidades-livro-fechado.png");recipeClick(c);stage++;}
            case 9 -> {check(((InventoryScreen)c.screen).getRecipeBookComponent().isVisible(),"real recipe button opens book");shot(c,"08-livro-aberto-sem-sobreposicao.png");recipeClick(c);stage++;}
            case 10 -> {
                shot(c,"09-habilidades-retornam.png");c.getWindow().setWindowed(960,720);c.options.guiScale().set(3);c.resizeDisplay();stage++;
            }
            case 11 -> {if(!((InventoryScreen)c.screen).getRecipeBookComponent().isVisible())recipeClick(c);stage++;}
            case 12 -> {
                shot(c,"10-livro-aberto-janela-estreita.png");
                report+="PASS abertura/fechamento real do livro de receitas e capturas nas escalas 2 e 3, incluindo janela estreita.\n";
                nexKey.setKey(InputConstants.UNKNOWN);hudKey.setKey(InputConstants.UNKNOWN);KeyMapping.resetMapping();
                finish(c,report);
            }
        }
    }
    private static KeyMapping find(Minecraft c,String name){return Arrays.stream(c.options.keyMappings).filter(k->k.getName().equals(name)).findFirst().orElseThrow(()->new AssertionError("missing registered key "+name));}
    private static void press(KeyMapping key){KeyMapping.click(KeyBindingHelper.getBoundKeyOf(key));}
    private static NexHudState state()throws Exception {var f=ClientNexHud.class.getDeclaredField("STATE");f.setAccessible(true);return (NexHudState)f.get(null);}
    private static int weaponMode()throws Exception {var f=EspiralArsenalClient.class.getDeclaredField("weaponHudMode");f.setAccessible(true);return f.getInt(null);}
    private static void recipeClick(Minecraft c){
        var button=c.screen.children().stream().filter(ImageButton.class::isInstance).map(ImageButton.class::cast).findFirst().orElseThrow();
        check(c.screen.mouseClicked(button.getX()+button.getWidth()/2.0,button.getY()+button.getHeight()/2.0,0),"recipe button clicked");
    }
    private void shot(Minecraft c,String name)throws Exception {try(var image=Screenshot.takeScreenshot(c.getMainRenderTarget())){image.writeToFile(out.resolve(name));}}
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private void finish(Minecraft c,String result){try{Files.createDirectories(out);Files.writeString(out.resolve("resultado.txt"),result);}catch(Exception e){e.printStackTrace();}stage=99;c.stop();}
}
