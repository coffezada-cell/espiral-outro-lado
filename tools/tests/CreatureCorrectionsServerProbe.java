package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.*;
import dev.espiral.arsenal.registry.*;
import dev.espiral.arsenal.system.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.nio.file.*;
import java.util.UUID;

public final class CreatureCorrectionsServerProbe implements ModInitializer {
    @Override public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            String result;
            try {
                var level = server.overworld();
                var player = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "CreatureProbe"));
                player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player);
                var data = (AttachmentTarget) player;
                data.setAttached(ModAttachments.NEX_V2_KILLS, 682);
                BlockPos pos = new BlockPos(0, 70, 1);
                for (int x=-4;x<=4;x++) for(int z=-4;z<=5;z++)
                    level.setBlockAndUpdate(new BlockPos(x,69,z), Blocks.STONE.defaultBlockState());
                var selectorField = Mob.class.getDeclaredField("goalSelector");
                selectorField.setAccessible(true);
                int creatures=0;
                for (var type : BuiltInRegistries.ENTITY_TYPE) {
                    if (!BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("espiral_arsenal")) continue;
                    var entity=type.create(level);
                    if (!(entity instanceof Mob mob)) continue;
                    var goals=(GoalSelector)selectorField.get(mob);
                    var installed=goals.getAvailableGoals().stream().map(g->g.getGoal())
                            .filter(g->g instanceof AggressiveBreakDoorGoal).findFirst();
                    if(installed.isEmpty()) continue;
                    var doorGoal=installed.get();
                    creatures++;
                    for (var block : new net.minecraft.world.level.block.Block[]{Blocks.OAK_DOOR,Blocks.IRON_DOOR}) {
                        var state=block.defaultBlockState();
                        level.setBlockAndUpdate(pos,state.setValue(net.minecraft.world.level.block.DoorBlock.HALF,DoubleBlockHalf.LOWER));
                        level.setBlockAndUpdate(pos.above(),state.setValue(net.minecraft.world.level.block.DoorBlock.HALF,DoubleBlockHalf.UPPER));
                        mob.moveTo(0.5,70,0.65,0,0);
                        player.moveTo(0.5,70,3.5,0,0);
                        mob.setTarget(null);
                        doorGoal.tick();
                        require(level.getBlockState(pos).is(block),"idle creature leaves door intact "+type);
                        mob.setTarget(player);
                        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false,server);
                        doorGoal.tick();
                        require(level.getBlockState(pos).is(block),"mobGriefing=false respected "+type);
                        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true,server);
                        for (int attempt = 0; attempt < 197 && level.getBlockState(pos).is(block); attempt++) {
                            doorGoal.tick();
                            server.getWorldData().overworldData().setGameTime(level.getGameTime() + 20);
                        }
                        require(level.getBlockState(pos).isAir()&&level.getBlockState(pos.above()).isAir(),
                                "progressive attempts eventually remove both door halves "+type);
                        doorGoal.stop();
                        mob.setTarget(null);
                    }
                    mob.discard();
                }
                require(creatures>10,"door checks cover registered combat creatures");
                for (var type : java.util.List.of(ModEntities.AFOGADO,ModEntities.CRAWLING_AFOGADO)) {
                    var mob=type.create(level);
                    mob.moveTo(12,70,12,0,0);level.addFreshEntity(mob);
                    require(mob.hurt(level.damageSources().playerAttack(player),10000),"drowned receives lethal attack");
                    require(mob.isDeadOrDying(),"drowned dies");
                    require(level.getEntitiesOfClass(DeadSludgeSkeletonEntity.class,mob.getBoundingBox().inflate(3)).isEmpty(),
                            "no drowned remains are spawned");
                    var loot=level.getEntitiesOfClass(ItemEntity.class,mob.getBoundingBox().inflate(3));
                    require(loot.stream().noneMatch(i->i.getItem().is(ModItems.CHAVE_MORTE)),"no death key");
                    require(loot.stream().noneMatch(i->i.getItem().is(ModItems.RELATORIO_DE_MISSAO)),"no report");
                    loot.forEach(ItemEntity::discard);mob.discard();
                }
                require(data.getAttachedOrCreate(ModAttachments.AFOGADO_NEX_KILLS)==2,"normal deaths award capped NEX");
                for (int i=0;i<20;i++) NexSystem.recordParanormalKill(player,
                        (i%2==0?ModEntities.AFOGADO:ModEntities.CRAWLING_AFOGADO).create(level));
                require(data.getAttachedOrCreate(ModAttachments.AFOGADO_NEX_KILLS)==10,"shared ten-kill budget preserved");
                for (String id : java.util.List.of("afogado_morto", "afogado_rastejante_morto"))
                    require(!BuiltInRegistries.ENTITY_TYPE.containsKey(dev.espiral.arsenal.EspiralArsenal.id(id)), "removed type " + id);
                for(var type:java.util.List.of(ModEntities.SLUDGE_SKELETON,ModEntities.ROOTED)) {
                    var mob=type.create(level);mob.moveTo(20,70,20,0,0);level.addFreshEntity(mob);
                    mob.hurt(level.damageSources().playerAttack(player),10000);
                    var remains=level.getEntitiesOfClass(DeadSludgeSkeletonEntity.class,mob.getBoundingBox().inflate(2))
                            .stream().filter(e -> e.isAlive()).findFirst().orElseThrow();
                    var flint = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FLINT_AND_STEEL);
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, flint);
                    require(remains.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND).consumesAction()
                            && remains.isDeadOrDying() && flint.getDamageValue()==1, "flint finishes remains");
                    require(remains.getKillCredit()==player,"player credited with finishing remains");
                }
                checkSwimming(level);
                checkCombat(level, player);
                result="PASS: swimming (both variants), rapid shots, both spider hitboxes, flame fear, hypnosis, Existido conversion and Anarchic rituals; immediate oak/iron door breaking for "+creatures+" registered creatures; idle and mobGriefing guards; both drowned die without remains, direct drops, ten-kill NEX cap, removed corpse types; player-attributed flint finish.";
            } catch(Throwable e) {e.printStackTrace();result="FAIL: "+e;}
            System.out.println(result);
            try {Files.writeString(Path.of("result.txt"),result);}catch(Exception e){throw new RuntimeException(e);}
            server.halt(false);
        });
    }
    private static void checkSwimming(net.minecraft.server.level.ServerLevel level) {
        var base = new BlockPos(32, 80, 32);
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-3, -1, -3), base.offset(3, 7, 3)))
            level.setBlock(pos, pos.getY() < 80 ? Blocks.STONE.defaultBlockState() : Blocks.WATER.defaultBlockState(), 2);
        for (var type : java.util.List.of(ModEntities.AFOGADO, ModEntities.CRAWLING_AFOGADO)) {
            var swimmer = type.create(level);
            swimmer.moveTo(32.5, 80.1, 32.5, 0, 0);
            level.addFreshEntity(swimmer);
            swimmer.tick();
            require(swimmer.isSwimming(), "swimming on immersion " + type);
            double startY = swimmer.getY();
            for (int i = 0; i < 60 && swimmer.getY() < startY + 2; i++) {
                if (i % 5 == 0) require(swimmer.getNavigation().moveTo(32.5, 85, 32.5, 1), "underwater route");
                swimmer.tick();
            }
            require(swimmer.getY() > startY + 1, "swims upward " + type + " y=" + swimmer.getY());
            swimmer.moveTo(0.5, 70, 0.5, 0, 0);
            swimmer.tick();
            require(!swimmer.isSwimming() && swimmer.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation,
                    "land navigation restored");
            swimmer.discard();
        }
    }

    private static void checkCombat(net.minecraft.server.level.ServerLevel level, ServerPlayer player) throws Exception {
        var living = net.minecraft.world.entity.LivingEntity.class;
        var shot = dev.espiral.arsenal.combat.CombatHelper.class.getDeclaredMethod("hurtWithFirearm", ServerPlayer.class, living, float.class);
        shot.setAccessible(true);
        var cow = net.minecraft.world.entity.EntityType.COW.create(level);
        cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        cow.setHealth(1000);
        for (int i = 0; i < 3; i++) {
            float before = cow.getHealth();
            require((boolean)shot.invoke(null, player, cow, 3F) && cow.getHealth() < before && cow.invulnerableTime == 0,
                    "consecutive shots apply without an immunity window");
        }

        var spider = ModEntities.ARACNASITA.create(level);
        var shell = ModEntities.ARACNASITA_HURTBOX.create(level);
        require(spider.getBbWidth() == 1.5F && spider.getBbHeight() == 1.5F && shell.getBbWidth() == 3F
                && shell.getBbHeight() == 1.5F, "both hitboxes reduced");

        var flamePos = new BlockPos(1,70,1);
        var crawler = ModEntities.SHADOW_CRAWLER.create(level);
        crawler.moveTo(1.5,70,2.5,0,0);
        level.addFreshEntity(crawler);
        level.setBlockAndUpdate(flamePos,ModBlocks.PROTECTIVE_FLAME.defaultBlockState());
        crawler.setTarget(player);
        dev.espiral.arsenal.block.ProtectiveLightBehavior.tick(level.getBlockState(flamePos),level,flamePos);
        require(crawler.getTarget()==null && crawler.hasEffect(ModEffects.FRIGHTENED) && !crawler.doHurtTarget(player),
                "protective flame interrupts pursuit and attack");
        for (int x = -11; x <= 13; x++) for (int z = -11; z <= 14; z++)
            level.setBlock(new BlockPos(x, 69, z), Blocks.STONE.defaultBlockState(), 2);
        double startDistance = crawler.position().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(flamePos));
        crawler.getRandom().setSeed(1234);
        for (int tick = 0; tick < 35; tick++) { crawler.tickCount++; crawler.tick(); }
        require(crawler.position().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(flamePos)) > startDistance + 1,
                "crawler moves away from the flame: " + crawler.position() + " path=" + crawler.getNavigation().getPath() + " removed=" + crawler.isRemoved());
        crawler.discard();

        var damage = AnarchicEntity.class.getDeclaredMethod("damageWithRitual",living,float.class);
        damage.setAccessible(true);
        var start = AnarchicEntity.class.getDeclaredMethod("startRitual", RitualDefinition.class);
        var finish = AnarchicEntity.class.getDeclaredMethod("finishRitual");
        var windup = AnarchicEntity.class.getDeclaredField("ritualWindupTicks");
        var next = AnarchicEntity.class.getDeclaredField("nextRitualTick");
        start.setAccessible(true); finish.setAccessible(true); windup.setAccessible(true); next.setAccessible(true);
        for (var type : java.util.List.of(ModEntities.ANARCHIC,ModEntities.UNCONTROLLED_ANARCHIC)) {
            var mob = type.create(level);
            cow.invulnerableTime=0;
            float before=cow.getHealth();
            damage.invoke(mob,cow,20F);
            float expected=20F*(mob.isUncontrolled()?.68F:.56F)*.7F;
            require(Math.abs(before-cow.getHealth()-expected)<.001,"ritual damage factor");
            for (var ritual : java.util.List.of(RitualDefinition.DEFLAGRATION,RitualDefinition.SHOCKWAVE)) {
                start.invoke(mob,ritual);
                require(windup.getInt(mob)==20,"one-second ritual windup");
                finish.invoke(mob);
                require(next.getInt(mob)-mob.tickCount==(ritual==RitualDefinition.DEFLAGRATION?240:420),"ritual cooldown");
            }
        }

        player.moveTo(0.5,90,0.5,0,0);
        level.addNewPlayer(player);
        EffortManager.set(player,20,20);
        var boss=ModEntities.CARNICAL.create(level);
        boss.moveTo(0.5,90,6.5,0,0);
        var cast=CarnicalEntity.class.getDeclaredMethod("castRitual");
        cast.setAccessible(true);
        long seed=0;
        while(net.minecraft.util.RandomSource.create(seed).nextInt(6)!=4)seed++;
        boss.getRandom().setSeed(seed);
        cast.invoke(boss);
        var slow=player.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
        require(EffortManager.getCurrent(player)==14 && slow!=null && slow.getDuration()==40,"hypnosis drains 6 PE and lasts 40 ticks");

        var gazeField = CarnicalEntity.class.getDeclaredField("hypnosis");
        gazeField.setAccessible(true);
        var gaze = gazeField.get(boss);
        var gazeTick = gaze.getClass().getDeclaredMethod("tick", living);
        gazeTick.setAccessible(true);
        long startTime = level.getGameTime();
        var direction = boss.getEyePosition().subtract(player.getEyePosition()).normalize();
        try {
            for (int tick = 1; tick <= 40; tick++) {
                ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(startTime + tick);
                player.setYRot(180);
                gazeTick.invoke(gaze, boss);
                double facing = player.getLookAngle().dot(direction);
                require(tick < 40 ? facing > .99 : facing < 0, "forced gaze duration at tick " + tick);
            }
        } finally {
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(startTime);
        }
        require(EffortManager.getCurrent(player)==14,"the ritual charges PE once");

        var existido=ModEntities.EXISTIDO.create(level);
        existido.moveTo(0.5,90,3.5,0,0);
        var drain=ExistidoEntity.class.getDeclaredMethod("drainEffort",ServerPlayer.class,int.class);
        drain.setAccessible(true);
        drain.invoke(existido,player,4);
        require(!existido.isRemoved(),"no conversion before 5 PE");
        var loaded=ModEntities.EXISTIDO.create(level);
        loaded.load(existido.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
        drain.invoke(loaded,player,1);
        require(loaded.isRemoved() && !level.getEntitiesOfClass(ExistidoEntity.class,
                loaded.getBoundingBox().inflate(1),ExistidoEntity::isRemembered).isEmpty(),"conversion at 5 PE across save/load");
    }

    private static void require(boolean ok,String message) {if(!ok)throw new AssertionError(message);}
}
