package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.item.CommonFirearmItem;
import dev.espiral.arsenal.item.FirearmController;
import dev.espiral.arsenal.item.WeaponAbility;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.DamageSystem;
import dev.espiral.arsenal.system.ModDeathMessages;
import dev.espiral.arsenal.system.EffortManager;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.GameplayEvents;
import dev.espiral.arsenal.system.WeaponData;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

public final class WeaponAbilityServerProbe implements ModInitializer {
    @Override public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            String result;
            try {
                var player = new ServerPlayer(server, server.overworld(), new GameProfile(UUID.randomUUID(), "ArsenalProbe"));
                player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player);
                player.moveTo(0.5, 140, 0.5, 0, 0);
                player.setYHeadRot(0);
                checkMelee(player);
                checkFirearms(player);
                checkSniperCriticalAndArcabuz(player);
                result = "PASS: melee costs, caps, duration and damage, sword armor, spear first hit, offhand, pistol reload, revolver, rifle, sniper critical probability, seven-pellet shotgun and Arcabuz ranges.";
            } catch (Throwable failure) {
                failure.printStackTrace();
                result = "FAIL: " + failure;
            }
            try { Files.writeString(Path.of("result.txt"), result); }
            catch (Exception error) { throw new RuntimeException(error); }
            System.out.println(result);
            server.halt(false);
        });
    }

    private static ItemStack equip(ServerPlayer player, Item item) {
        ItemStack stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack;
    }

    private static Cow target(ServerPlayer player) {
        Cow cow = EntityType.COW.create(player.level());
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        cow.setHealth(200);
        cow.moveTo(player.getX(), player.getY() + 0.6, player.getZ() + 1.6, 0, 0);
        player.serverLevel().addFreshEntity(cow);
        return cow;
    }

    private static void checkMelee(ServerPlayer player) throws Exception {
        long now = player.level().getGameTime();
        record Case(Item item, int cost, int stacks, int damage, double speed, int ticks) {}
        for (var test : List.of(new Case(ModItems.COMMON_AXE,1,4,12,0,0),
                new Case(ModItems.MACHADO_DE_SANGUE,1,4,12,0,0), new Case(ModItems.MACHADO_DEMONIO,2,8,32,0,0),
                new Case(ModItems.MACE,2,4,4,0.4,100), new Case(ModItems.MACHADO,3,1,0,0.4,120),
                new Case(ModItems.DAGGER,3,1,2,0,120), new Case(ModItems.SLEDGEHAMMER,5,1,10,0,60))) {
            ItemStack stack = equip(player, test.item);
            EffortManager.set(player, 100, 100);
            for (int i = 0; i <= test.stacks; i++) WeaponAbility.activate(player);
            require(EffortManager.getCurrent(player) == 100 - test.cost * test.stacks, "activation and cap " + test.item);
            require(WeaponAbility.damageBonus(stack,now) == test.damage, "damage " + test.item);
            require(Math.abs(WeaponAbility.attackSpeedBonus(stack,now) - test.speed) < 0.001, "speed " + test.item);
            if (test.ticks > 0) {
                require(WeaponAbility.damageBonus(stack,now+test.ticks) == 0 &&
                        WeaponAbility.attackSpeedBonus(stack,now+test.ticks) == 0, "expiry " + test.item);
            } else {
                Cow cow = target(player);
                player.attack(cow);
                require(200 - cow.getHealth() >= test.damage, "primary attack applied " + test.item);
                require(WeaponAbility.damageBonus(stack,now) == 0, "charge consumed " + test.item);
                cow.discard();
            }
        }
        equip(player, ModItems.KATANA_XENO);
        WeaponAbility.activate(player);
        var speed = player.getEffect(MobEffects.MOVEMENT_SPEED);
        require(speed != null && speed.getAmplifier() == 1 && speed.getDuration() == 240,"katana speed II");
        var update = GameplayEvents.class.getDeclaredMethod("updateWeaponBonuses",ServerPlayer.class);
        update.setAccessible(true);
        equip(player, ModItems.COMMON_SWORD);
        update.invoke(null,player);
        require(player.getArmorValue() == 1,"sword armor equipped");
        equip(player, ModItems.SPEAR);
        update.invoke(null,player);
        require(player.getArmorValue() == 0,"sword armor removed");
        Cow cow = target(player);
        for (int i = 0; i < 2; i++) {
            float health = cow.getHealth();
            cow.invulnerableTime = 0;
            player.getRandom().setSeed(123);
            WeaponAbility.meleeHit(player,cow,player.damageSources().playerAttack(player),8);
            require(Math.abs(health - cow.getHealth() - (i == 0 ? 13 : 8)) < 0.01,"spear first contact " + i);
        }
        cow.discard();
        var hammer = equip(player, ModItems.SLEDGEHAMMER);
        EffortManager.set(player,1,100);
        WeaponAbility.activate(player);
        require(WeaponAbility.damageBonus(hammer,now) == 0 && EffortManager.getCurrent(player) == 1,"insufficient PE");
    }

    private static void checkFirearms(ServerPlayer player) {
        long now = player.level().getGameTime();
        EffortManager.set(player,100,100);
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));
        for (Item gun : List.of(ModItems.PISTOL,ModItems.REVOLVER,ModItems.PISTOLA_DARA,ModItems.SNIPER,
                ModItems.KEMI,ModItems.SHOTGUN,ModItems.RIFLE,ModItems.ASSAULT_RIFLE,ModItems.ARCABUZ,
                ModItems.DOZE_ALHEIA,ModItems.DOZE_SANGUE,ModItems.DOZE_BORIS)) {
            equip(player,gun);
            boolean pistol = gun == ModItems.PISTOL || gun == ModItems.REVOLVER || gun == ModItems.PISTOLA_DARA;
            require(FirearmController.hidesOffhand(player) != pistol, "offhand visibility " + gun);
            gun.use(player.level(),player,InteractionHand.MAIN_HAND);
            require(FirearmController.isAiming(player) == pistol, "aiming " + gun);
            player.stopUsingItem();
            player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(gun));
            gun.use(player.level(),player,InteractionHand.OFF_HAND);
            require(!player.isUsingItem(),"offhand gun rejected " + gun);
        }
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));
        ItemStack pistol = equip(player,ModItems.PISTOL);
        CommonFirearmItem gun = (CommonFirearmItem)pistol.getItem();
        WeaponAbility.activate(player);
        require(!gun.beginReload(player,pistol) && gun.reloadDuration(pistol)==20,"failed reload keeps ability");
        player.getInventory().add(new ItemStack(ModItems.SHORT_AMMO,12));
        require(gun.beginReload(player,pistol) && pistol.getTag().getLong("EspiralReloadUntil")==now+20,"quick reload");
        for (int tick=1; tick<=20; tick++) {
            player.server.getWorldData().overworldData().setGameTime(now+tick);
            gun.inventoryTick(pistol,player.level(),player,0,true);
            require(gun.getLoadedAmmo(pistol)==(tick<20?0:12),"pistol reload tick " + tick);
        }
        require(gun.reloadDuration(pistol)==40,"next reload back to normal");
        ItemStack revolver = equip(player,ModItems.REVOLVER);
        revolver.getOrCreateTag().putInt("EspiralLoadedAmmo",3);
        WeaponAbility.activate(player);
        CommonFirearmItem revolverItem = (CommonFirearmItem)revolver.getItem();
        require(revolverItem.baseShotDamage(revolver,now+20)==28 &&
                revolverItem.baseShotDamage(revolver,now+100)==12,"double shot expires");
        Cow cow = target(player);
        fire(player,revolver);
        require(revolverItem.getLoadedAmmo(revolver)==1 && revolverItem.baseShotDamage(revolver,now+20)==12,"last round");
        checkDamage(cow,200,28);
        float health = cow.getHealth();
        cow.invulnerableTime=0;
        fire(player,revolver);
        checkDamage(cow,health,12);
        for (Item item : List.of(ModItems.RIFLE,ModItems.SNIPER)) {
            ItemStack stack = equip(player,item);
            for (int i=0;i<4;i++) WeaponAbility.activate(player);
            fire(player,stack);
            require(item == ModItems.RIFLE ? WeaponAbility.damageBonus(stack,now)==12 :
                    WeaponAbility.SNIPER.stacks(stack,now)==1,"empty trigger preserves charge");
            stack.getOrCreateTag().putInt("EspiralLoadedAmmo",1);
            health = cow.getHealth();
            cow.invulnerableTime=0;
            fire(player,stack);
            checkDamage(cow,health,item == ModItems.RIFLE ? 25 : 30);
            require(WeaponAbility.damageBonus(stack,now)==0 && WeaponAbility.SNIPER.stacks(stack,now)==0,"shot consumes charge");
        }
        ItemStack shotgun = equip(player,ModItems.SHOTGUN);
        // Point-blank all seven trajectories intersect the same living target.
        cow.moveTo(player.getX(),player.getY()+0.6,player.getZ()+0.8,0,0);
        WeaponData.applyTemporaryRitualElement(shotgun,ElementType.BLOOD,now+400);
        float bonus = WeaponData.temporaryRitualBonus(shotgun,now+20);
        require(bonus > 0,"shotgun ritual bonus present");
        shotgun.getOrCreateTag().putInt("EspiralLoadedAmmo",1);
        cow.invulnerableTime=0;
        health=cow.getHealth();
        fire(player,shotgun);
        float damage = health-cow.getHealth();
        require(Math.abs(damage-(17.5+bonus))<0.01 || Math.abs(damage-(26.25+bonus))<0.01,
                "seven pellets and ritual bonus once, damage="+damage);
        require(player.getOffhandItem().is(Items.SHIELD),"hip fire preserves offhand");
        cow.discard();
    }

    private static void checkSniperCriticalAndArcabuz(ServerPlayer player) {
        Cow cow = target(player);
        var sniper = equip(player, ModItems.SNIPER);
        var ordinary = sniper.copy();
        WeaponAbility.activate(player);
        var seeds = new java.util.Random(6);
        var source = ModDeathMessages.firearm(player);
        for (int i = 0; i < 128; i++) {
            long seed = seeds.nextLong();
            float roll = new java.util.Random(seed).nextFloat();
            for (ItemStack stack : List.of(ordinary, sniper)) {
                player.getRandom().setSeed(seed);
                float chance = stack == sniper ? 0.20F : 0.05F;
                DamageSystem.withWeapon(stack, () -> {
                    float damage = DamageSystem.adjust(cow, source, 30);
                    DamageSystem.finishHit(cow, source, false);
                    require(damage == (roll < chance ? 45 : 30), "sniper critical threshold " + chance);
                    return true;
                });
            }
        }

        var arcabuz = equip(player, ModItems.ARCABUZ);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.getRandom().setSeed(12);
        for (int distance : new int[]{5, 10, 14, 16}) {
            for (boolean aim : new boolean[]{false, true}) {
                player.server.getWorldData().overworldData().setGameTime(player.level().getGameTime()+1);
                player.getCooldowns().removeCooldown(ModItems.ARCABUZ);
                cow.moveTo(player.getX(),player.getY()+0.6,player.getZ()+distance,0,0);
                cow.setHealth(200);
                cow.invulnerableTime=0;
                if (aim) arcabuz.getItem().use(player.level(),player,InteractionHand.MAIN_HAND);
                FirearmController.fireMainHand(player);
                player.stopUsingItem();
                require((cow.getHealth()<200) == (distance <= (aim ? 15 : 7)),
                        "Arcabuz distance " + distance + " aiming=" + aim);
            }
        }
        cow.discard();
    }

    private static void fire(ServerPlayer player, ItemStack stack) {
        player.getCooldowns().removeCooldown(stack.getItem());
        ((CommonFirearmItem)stack.getItem()).fire(player,InteractionHand.MAIN_HAND,stack);
    }

    private static void checkDamage(Cow cow, float before, float base) {
        float damage = before-cow.getHealth();
        require(Math.abs(damage-base)<0.01 || Math.abs(damage-base*1.5)<0.01,"expected "+base+" before crit, got "+damage);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
