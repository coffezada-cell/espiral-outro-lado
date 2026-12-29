package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.system.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.effect.*;
import java.nio.file.*;
import java.util.*;

/** Isolated dedicated-server regression for the two independent Escapar da Morte effects. */
public final class EscapeDeathServerProbe implements ModInitializer {
    private static final Path OUT=Path.of("/home/yuri/Documents/Codex/2026-08-25/car/outputs/testes-escapar-da-morte/resultado.txt");
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server->{
            try {
                Files.createDirectories(OUT.getParent());Files.writeString(OUT,"");
                var p=player(server,"EscapeProbe");var data=(AttachmentTarget)p;
                p.setHealth(3);time(server,1000);ParanormalPowers.tick(p);
                check(!p.hasEffect(MobEffects.REGENERATION),"power must be owned");
                data.setAttached(ModAttachments.PARANORMAL_POWERS,List.of(ParanormalPower.ESCAPE_DEATH.id()));
                p.setHealth(4);ParanormalPowers.tick(p);
                check(!p.hasEffect(MobEffects.REGENERATION),"not above three health");
                p.setHealth(3);ParanormalPowers.tick(p);
                check(p.getEffect(MobEffects.REGENERATION).getAmplifier()==3,"Regeneration IV, not V");
                check(p.getEffect(MobEffects.REGENERATION).getDuration()==60,"existing three-second duration");
                check(data.getAttachedOrCreate(ModAttachments.ESCAPE_DEATH_REGEN_COOLDOWN)==4600L,"exact 3600-tick regeneration interval");
                check(data.getAttachedOrCreate(ModAttachments.ESCAPE_DEATH_COOLDOWN)==-1L,"passive regeneration does not consume affinity protection");
                time(server,1020);ParanormalPowers.tick(p);
                check(p.getEffect(MobEffects.REGENERATION).getDuration()==60,"no periodic refresh");
                p.removeAllEffects();time(server,4599);ParanormalPowers.tick(p);
                check(!p.hasEffect(MobEffects.REGENERATION),"blocked one tick before cooldown");
                time(server,4600);ParanormalPowers.tick(p);
                check(p.getEffect(MobEffects.REGENERATION).getAmplifier()==3,"rearms exactly at three minutes");
                check(data.getAttachedOrCreate(ModAttachments.ESCAPE_DEATH_REGEN_COOLDOWN)==8200L,"next deadline reserved once");
                log("PASS owned power, <=3 PV trigger, Regeneration IV, original duration, no refresh, blocked before 3600 ticks, exact reactivation");

                var saved=p.saveWithoutId(new CompoundTag());var reloaded=player(server,"ReloadedEscape");reloaded.load(saved);reloaded.removeAllEffects();
                time(server,8199);ParanormalPowers.tick(reloaded);
                check(!reloaded.hasEffect(MobEffects.REGENERATION),"cooldown persists in player NBT");
                var other=player(server,"OtherEscape");
                ((AttachmentTarget)other).setAttached(ModAttachments.PARANORMAL_POWERS,List.of(ParanormalPower.ESCAPE_DEATH.id()));
                other.setHealth(3);ParanormalPowers.tick(other);
                check(other.getEffect(MobEffects.REGENERATION).getAmplifier()==3,"individual player timers");
                log("PASS regeneration timer survives save/load and is per-player");

                var strong=player(server,"StrongerRegen");var strongData=(AttachmentTarget)strong;
                strongData.setAttached(ModAttachments.PARANORMAL_POWERS,List.of(ParanormalPower.ESCAPE_DEATH.id()));
                strong.setHealth(3);strong.addEffect(new MobEffectInstance(MobEffects.REGENERATION,200,4));
                ParanormalPowers.tick(strong);
                check(strong.getEffect(MobEffects.REGENERATION).getAmplifier()==4,"stronger external regeneration preserved");
                check(strongData.getAttachedOrCreate(ModAttachments.ESCAPE_DEATH_REGEN_COOLDOWN)==-1L,"no cooldown spent without applying recovery");
                log("PASS stronger regeneration remains intact and does not consume the recovery trigger");

                time(server,10_000);p.removeAllEffects();p.setHealth(3);
                data.setAttached(ModAttachments.NEX_V2_AFFINITY,ElementType.DEATH.id());
                ParanormalPowers.tick(p); // Trigger the passive immediately before lethal damage.
                check(data.getAttachedOrCreate(ModAttachments.ESCAPE_DEATH_REGEN_COOLDOWN)==13_600L,"passive activated before affinity check");
                boolean allowed=ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(p,p.damageSources().generic(),100);
                check(!allowed&&p.getHealth()==1,"affinity still prevents lethal damage during passive cooldown");
                check(p.getEffect(MobEffects.REGENERATION).getAmplifier()==3,"affinity recovery also uses regeneration IV");
                check(data.getAttachedOrCreate(ModAttachments.ESCAPE_DEATH_COOLDOWN)==22_000L,"ten-minute affinity protection preserved");
                time(server,13_600);p.removeAllEffects();p.setHealth(3);ParanormalPowers.tick(p);
                check(p.hasEffect(MobEffects.REGENERATION),"passive reactivates while ten-minute protection still on cooldown");
                check(ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(p,p.damageSources().generic(),100),"death protection not rearmed at three minutes");
                time(server,21_999);
                check(ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(p,p.damageSources().generic(),100),"death protection blocked before ten minutes");
                time(server,22_000);
                check(!ServerLivingEntityEvents.ALLOW_DEATH.invoker().allowDeath(p,p.damageSources().generic(),100),"death protection reactivates at ten minutes");
                log("PASS affinity remains independent, prevents death during passive cooldown, and still requires exactly ten minutes");
                log("PASS all checks");
            }catch(Throwable e){e.printStackTrace();try{log("FAIL "+e);}catch(Exception ignored){}}
            server.halt(false);
        });
    }
    private static ServerPlayer player(MinecraftServer server,String name) {
        var p=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.randomUUID(),name));
        p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p);p.tickCount=20;return p;
    }
    private static void time(MinecraftServer server,long now){server.getWorldData().overworldData().setGameTime(now);}
    private static void check(boolean ok,String text){if(!ok)throw new AssertionError(text);}
    private static void log(String text)throws Exception{Files.writeString(OUT,text+"\n",StandardOpenOption.APPEND);System.out.println("[EscapeDeath] "+text);}
}
