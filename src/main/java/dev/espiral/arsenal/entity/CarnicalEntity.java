package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.combat.CarnicalCombatGeometry;
import dev.espiral.arsenal.combat.ContinuousGazeTracker;
import dev.espiral.arsenal.system.EffortManager;
import dev.espiral.arsenal.item.FirearmController;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.ElementType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;

/** The death-element boss supplied for the Carniçal mission. */
public final class CarnicalEntity extends ElementalMonsterEntity {
    private static final double MAX_HEALTH = 2000.0D;
    private static final String HEALTH_SCALED_TAG = "EspiralHealthScaled";
    private static final float[][] ATTACK_DAMAGE = {{10.5F, 17.0F, 23.5F}, {11.5F, 17.0F, 22.5F}};
    private final CompelledGaze hypnosis = new CompelledGaze();
    private final Map<UUID, Integer> trappedPlayers = new HashMap<>();
    private BlockPos ritualSlate;
    private int slateContactTicks;
    private boolean hordeSummoned;
    private int ritualCooldown = 360;
    private int ritualAnimationTicks;
    private int attackAnimationTicks;
    private int attackVariant;
    private int attackPauseTicks;
    private CarnicalHeadHurtbox headHurtbox;
    private boolean receivingHeadHit;
    private final ContinuousGazeTracker gaze = new ContinuousGazeTracker(2 * 20, 20);

    public CarnicalEntity(EntityType<? extends CarnicalEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    @Override public ElementType element() { return ElementType.DEATH; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    public boolean enraged() { return getHealth() <= getMaxHealth() * 0.5F; }
    public int ritualAnimationTicks() { return ritualAnimationTicks; }
    public int attackAnimationTicks() { return attackAnimationTicks; }
    public int attackVariant() { return attackVariant; }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 12.0D).add(Attributes.MOVEMENT_SPEED, 0.15D)
                .add(Attributes.ATTACK_DAMAGE, 17.0D).add(Attributes.FOLLOW_RANGE, 32.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0D, false) {
            @Override public boolean canUse() { return enraged() && attackPauseTicks == 0 && super.canUse(); }
            @Override public boolean canContinueToUse() { return enraged() && attackPauseTicks == 0 && super.canContinueToUse(); }
        });
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 18.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public void tick() {
        super.tick();
        if (ritualAnimationTicks > 0) ritualAnimationTicks--;
        if (attackAnimationTicks > 0) attackAnimationTicks--;
        if (level().isClientSide || !isAlive()) return;
        hypnosis.tick(this);
        drainEffortForStaringPlayers();
        if (headHurtbox == null || headHurtbox.isRemoved()) {
            CarnicalHeadHurtbox candidate = ModEntities.CARNICAL_HEAD.create(level());
            if (candidate != null) {
                candidate.bind(this);
                if (level().addFreshEntity(candidate)) headHurtbox = candidate;
            }
        } else headHurtbox.bind(this);
        if (attackPauseTicks > 0) {
            attackPauseTicks--;
            getNavigation().stop();
        }
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(enraged() ? 0.33D : 0.15D);
        if (!enraged()) {
            setTarget(null);
            seekRitualSlate();
            // He retaliates against anyone who comes close even before the second phase.
            if (attackPauseTicks == 0 && tickCount % 20 == 0) {
                for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(1.5D))) {
                    if (!player.isSpectator() && distanceToSqr(player) <= 2.25D) {
                        doHurtTarget(player);
                        break;
                    }
                }
            }
        }
        if (ritualCooldown-- <= 0) {
            ritualCooldown = 360;
            castRitual();
        }
        trappedPlayers.entrySet().removeIf(entry -> {
            Player player = level().getPlayerByUUID(entry.getKey());
            if (player == null || !player.isAlive() || entry.getValue() <= 0) return true;
            player.setDeltaMovement(0.0D, player.getDeltaMovement().y, 0.0D);
            player.hurtMarked = true;
            if (entry.getValue() % 20 == 0) player.hurt(damageSources().mobAttack(this), 3.0F);
            entry.setValue(entry.getValue() - 1);
            return false;
        });
    }

    private void seekRitualSlate() {
        if (hordeSummoned) return;
        if (ritualSlate == null || tickCount % 80 == 0) {
            BlockPos origin = blockPosition();
            double nearest = Double.MAX_VALUE;
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-16, -5, -16), origin.offset(16, 5, 16))) {
                if (!level().getBlockState(pos).is(Blocks.REINFORCED_DEEPSLATE)) continue;
                double distance = pos.distSqr(origin);
                if (distance < nearest) { nearest = distance; ritualSlate = pos.immutable(); }
            }
        }
        if (ritualSlate == null) return;
        if (distanceToSqr(Vec3.atCenterOf(ritualSlate)) > 3.0D) {
            slateContactTicks = 0;
            if (tickCount % 20 == 0) getNavigation().moveTo(ritualSlate.getX() + 0.5D,
                    ritualSlate.getY() + 1.0D, ritualSlate.getZ() + 0.5D, 1.0D);
        } else {
            getNavigation().stop();
            if (++slateContactTicks >= 100) summonHorde();
        }
    }

    private void drainEffortForStaringPlayers() {
        Set<UUID> staring = new HashSet<>();
        AABB visibleBody = getBoundingBox().minmax(firearmHeadBounds());
        for (ServerPlayer player : ((ServerLevel) level()).getEntitiesOfClass(ServerPlayer.class,
                visibleBody.inflate(14.0D), candidate -> candidate.isAlive()
                        && !candidate.isCreative() && !candidate.isSpectator() && !hypnosis.affects(candidate)
                        && distanceToSqr(candidate) <= 14.0D * 14.0D)) {
            Vec3 eyes = player.getEyePosition();
            var intersection = visibleBody.clip(eyes, eyes.add(player.getLookAngle().scale(14.0D)));
            if (intersection.isEmpty() || level().clip(new ClipContext(eyes, intersection.get(),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS)
                continue;
            staring.add(player.getUUID());
            if (gaze.observe(player.getUUID()) && EffortManager.getCurrent(player) > 0)
                EffortManager.set(player, EffortManager.getCurrent(player) - 1, EffortManager.getMax(player));
        }
        gaze.retainViewers(staring);
    }

    private void summonHorde() {
        if (!(level() instanceof ServerLevel server)) return;
        hordeSummoned = true;
        getNavigation().stop();
        server.broadcastEntityEvent(this, (byte) 82);
        playSound(SoundEvents.SOUL_ESCAPE, 1.2F, 0.7F);
        int count = 4 + random.nextInt(4);
        for (int index = 0; index < count; index++) {
            SludgeSkeletonEntity skeleton = ModEntities.SLUDGE_SKELETON.create(server);
            if (skeleton == null) continue;
            double angle = 2.0D * Math.PI * index / count;
            BlockPos spawn = BlockPos.containing(getX() + Math.cos(angle) * 3.0D,
                    getY(), getZ() + Math.sin(angle) * 3.0D);
            if (!server.getBlockState(spawn).isAir() || !server.getBlockState(spawn.above()).isAir()) continue;
            skeleton.moveTo(spawn.getX() + 0.5D, spawn.getY(), spawn.getZ() + 0.5D,
                    random.nextFloat() * 360.0F, 0.0F);
            server.addFreshEntity(skeleton);
        }
    }

    private void castRitual() {
        if (hasEffect(dev.espiral.arsenal.registry.ModEffects.BROKEN)) return;
        if (!(level() instanceof ServerLevel server)) return;
        var players = server.getEntitiesOfClass(Player.class, getBoundingBox().inflate(18.0D),
                player -> player.isAlive() && !player.isSpectator());
        if (players.isEmpty()) return;
        server.broadcastEntityEvent(this, (byte) 82);
        playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 1.0F, 0.8F);
        switch (random.nextInt(6)) {
            case 0 -> players.forEach(player -> {
                ((AttachmentTarget) player).setAttached(ModAttachments.CARNICAL_DEVANEIO_UNTIL,
                        server.getGameTime() + 200L);
                Player nearest = server.getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(6.0D),
                        other -> other != player && other.isAlive() && !other.isSpectator())
                        .stream().min((a, b) -> Double.compare(player.distanceToSqr(a), player.distanceToSqr(b)))
                        .orElse(null);
                if (nearest != null) player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                        nearest.getEyePosition());
                else player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                        player.position().add(0.0D, 20.0D, 0.0D));
                player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200, 0));
            });
            case 1 -> players.forEach(player -> {
                trappedPlayers.put(player.getUUID(), 200);
                MudTentacleEntity tentacle = ModEntities.MUD_TENTACLE.create(server);
                if (tentacle != null) { tentacle.bind(player, 200); server.addFreshEntity(tentacle); }
            });
            case 2 -> {
                for (DeadSludgeSkeletonEntity remains : server.getEntitiesOfClass(DeadSludgeSkeletonEntity.class,
                        getBoundingBox().inflate(18.0D))) remains.accelerateRevival();
                for (SludgeSkeletonEntity skeleton : server.getEntitiesOfClass(SludgeSkeletonEntity.class,
                        getBoundingBox().inflate(18.0D))) skeleton.heal(15.0F);
            }
            case 3 -> players.forEach(player -> player.addEffect(
                    new MobEffectInstance(ModEffects.FRIGHTENED, 120, 0)));
            case 4 -> players.forEach(player -> {
                if (!(player instanceof ServerPlayer victim) || victim.isCreative() || !hasLineOfSight(victim)) return;
                hypnosis.apply(this, victim);
                EffortManager.set(victim, EffortManager.getCurrent(victim) - 6, EffortManager.getMax(victim));
            });
            default -> players.forEach(player -> player.addEffect(
                    new MobEffectInstance(MobEffects.BLINDNESS, 200, 0)));
        }
    }

    @Override public boolean doHurtTarget(Entity target) {
        if (attackPauseTicks > 0 || !(target instanceof LivingEntity living)) return false;
        attackVariant = random.nextInt(2);
        int difficulty = switch (level().getDifficulty()) {
            case EASY -> 0;
            case HARD -> 2;
            default -> 1;
        };
        boolean hit = living.hurt(damageSources().mobAttack(this),
                effectAdjustedMeleeDamage(ATTACK_DAMAGE[attackVariant][difficulty]));
        if (hit) {
            attackPauseTicks = 20 + random.nextInt(21);
            level().broadcastEntityEvent(this, (byte) (83 + attackVariant));
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        }
        return hit;
    }

    @Override public void handleEntityEvent(byte id) {
        if (id == 82) { ritualAnimationTicks = 45; return; }
        if (id == 83 || id == 84) { attackVariant = id - 83; attackAnimationTicks = 20; return; }
        super.handleEntityEvent(id);
    }

    public AABB firearmHeadBounds() {
        return CarnicalCombatGeometry.headBounds(getBoundingBox());
    }

    @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        return dimensions.height + CarnicalCombatGeometry.HEAD_HEIGHT * 0.5F;
    }

    public boolean hurtHead(DamageSource source, float amount) {
        boolean previous = receivingHeadHit;
        receivingHeadHit = true;
        try { return hurt(source, amount); }
        finally { receivingHeadHit = previous; }
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (dev.espiral.arsenal.system.ModDeathMessages.isFirearm(source) && !receivingHeadHit) return false;
        return super.hurt(source, amount);
    }

    @Override protected void dropCustomDeathLoot(DamageSource source, int looting, boolean killedByPlayer) {
        super.dropCustomDeathLoot(source, looting, killedByPlayer);
        spawnAtLocation(ModBlocks.GHOUL_SKULL);
        spawnAtLocation(new ItemStack(ModItems.elementalFlask(ElementType.DEATH),
                Math.max(1, Math.min(3, looting == 1 ? 1 + random.nextInt(2) : looting))));
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean(HEALTH_SCALED_TAG, true);
        tag.putBoolean("HordeSummoned", hordeSummoned);
        tag.putInt("RitualCooldown", ritualCooldown);
        tag.putInt("SlateContactTicks", slateContactTicks);
        if (ritualSlate != null) tag.putLong("RitualSlate", ritualSlate.asLong());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        removeTag("espiral_vulneravel_energia");
        // Preserve the health percentage of bosses saved with the previous 250, 500 or 2000 HP values.
        double oldMax = tag.getBoolean(HEALTH_SCALED_TAG)
                ? getAttribute(Attributes.MAX_HEALTH).getBaseValue() : 250.0D;
        float oldHealth = getHealth();
        double scaledMax = MAX_HEALTH * dev.espiral.arsenal.system.StructureMobScaling.damageMultiplier(this);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(scaledMax);
        if (oldMax > 0.0D) setHealth((float) Math.min(scaledMax, oldHealth * scaledMax / oldMax));
        hordeSummoned = tag.getBoolean("HordeSummoned");
        ritualCooldown = Math.max(0, tag.getInt("RitualCooldown"));
        slateContactTicks = Math.max(0, tag.getInt("SlateContactTicks"));
        if (tag.contains("RitualSlate")) ritualSlate = BlockPos.of(tag.getLong("RitualSlate"));
    }

    public static void registerDeathWatcher() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var player : server.getPlayerList().getPlayers()) {
                if (((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.CARNICAL_DEVANEIO_UNTIL)
                        <= player.level().getGameTime() || !FirearmController.isAiming(player)) continue;
                Player nearest = player.level().getEntitiesOfClass(Player.class,
                        player.getBoundingBox().inflate(6.0D),
                        other -> other != player && other.isAlive() && !other.isSpectator())
                        .stream().min((a, b) -> Double.compare(player.distanceToSqr(a), player.distanceToSqr(b)))
                        .orElse(null);
                player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                        nearest != null ? nearest.getEyePosition()
                                : player.position().add(0.0D, 20.0D, 0.0D));
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
            if (!(dead instanceof Player) || !(dead.level() instanceof ServerLevel server)) return;
            for (CarnicalEntity carnical : server.getEntitiesOfClass(CarnicalEntity.class,
                    new AABB(dead.blockPosition()).inflate(10.0D), CarnicalEntity::isAlive)) {
                DeadSludgeSkeletonEntity remains = ModEntities.DEAD_SLUDGE_SKELETON.create(server);
                if (remains != null) {
                    remains.moveTo(dead.getX(), dead.getY(), dead.getZ(), 0.0F, 0.0F);
                    server.addFreshEntity(remains);
                }
                break;
            }
        });
    }
}
