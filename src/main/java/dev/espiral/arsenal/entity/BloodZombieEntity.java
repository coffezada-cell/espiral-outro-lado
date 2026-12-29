package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.registry.ModSounds;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.DamageSystem;
import dev.espiral.arsenal.system.ModDeathMessages;
import dev.espiral.arsenal.system.RitualDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.GameEventTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ThornsEnchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.level.gameevent.EntityPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;

public class BloodZombieEntity extends ElementalMonsterEntity {
    private static final int LISTEN_RADIUS = 16;
    private static final int PLAYER_HEARING_TIMEOUT = 120;
    private static final double GUNSHOT_HEARING_RADIUS = 24.0D;
    private static final int SNIFF_DURATION = 40;
    private static final String HEALTH_BOOSTED_TAG = "EspiralBloodZombieHealthBoosted";
    private static final String SPINY_HEALTH_BOOSTED_TAG = "EspiralSpinyZombieHealthBoosted";
    private static final float[][] BLOOD_DAMAGE = {
            {8.5F, 15.0F, 21.5F},
            {9.0F, 15.0F, 20.5F},
            {11.0F, 18.5F, 26.0F}
    };
    private static final float[][] SPINY_DAMAGE = {
            {10.5F, 17.0F, 23.5F},
            {11.5F, 17.0F, 22.5F},
            {14.0F, 22.5F, 30.0F}
    };
    private static final float[][] BESTIAL_DAMAGE = {
            {15.5F, 22.0F, 28.5F},
            {17.5F, 22.0F, 27.5F},
            {20.0F, 27.5F, 35.0F}
    };

    private final DynamicGameEventListener<GameEventListener> vibrationListener =
            new DynamicGameEventListener<>(new HearingListener());
    private Vec3 investigation;
    private int investigationTicks;
    private int nextSniffTick;
    private int sniffTicks;
    private int attackAnimationTicks;
    private int attackVariant;
    private int hurtDepth;
    private int lastHeardPlayerTick;

    public BloodZombieEntity(EntityType<? extends BloodZombieEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        addTag("espiral_vulneravel_morte");
        nextSniffTick = 600 + random.nextInt(601);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    public boolean isSpiny() {
        return getType() == ModEntities.SPINY_BLOOD_ZOMBIE;
    }

    private boolean usesBloodZombieSounds() {
        return getType() == ModEntities.BLOOD_ZOMBIE || isSpiny();
    }

    public boolean isBestial() {
        return getType() == ModEntities.BESTIAL_BLOOD_ZOMBIE;
    }

    @Override public ElementType element() { return ElementType.BLOOD; }

    public static AttributeSupplier.Builder createBloodAttributes() {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 99.0D)
                .add(Attributes.ARMOR, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.15D)
                .add(Attributes.ATTACK_DAMAGE, 10.5D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!isSpiny() && !isBestial()) tag.putBoolean(HEALTH_BOOSTED_TAG, true);
        if (isSpiny()) tag.putBoolean(SPINY_HEALTH_BOOSTED_TAG, true);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (isBestial() || this instanceof CorruptedVillager) return;
        if (isSpiny()) {
            if (!tag.getBoolean(SPINY_HEALTH_BOOSTED_TAG)) {
                var health = getAttribute(Attributes.MAX_HEALTH);
                if (health != null && health.getBaseValue() < 133.0D) {
                    float previous = getHealth();
                    float oldMaximum = (float) health.getBaseValue();
                    health.setBaseValue(133.0D);
                    setHealth(Math.min(133.0F, previous * 133.0F / Math.max(1.0F, oldMaximum)));
                }
            }
            return;
        }
        if (tag.getBoolean(HEALTH_BOOSTED_TAG)) return;
        var health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            float previous = getHealth();
            health.setBaseValue(99.0D);
            setHealth(Math.min(99.0F, previous * 1.5F));
        }
    }

    public static AttributeSupplier.Builder createSpinyAttributes() {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 133.0D)
                .add(Attributes.ARMOR, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.15D)
                .add(Attributes.ATTACK_DAMAGE, 13.6D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    public static AttributeSupplier.Builder createBestialAttributes() {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 166.0D)
                .add(Attributes.ARMOR, 12.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
                .add(Attributes.ATTACK_DAMAGE, 27.5D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new MeleeAttackGoal(this,
                isBestial() ? 1.444D : isSpiny() ? 2.2D : 2.0D, true));
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0D) {
            @Override public boolean canUse() {
                return sniffTicks == 0 && investigationTicks == 0 && getTarget() == null && super.canUse();
            }
        });
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override public boolean canUse() {
                return (getLastHurtByMob() == null
                        || ElementalRelations.mayAttack(BloodZombieEntity.this, getLastHurtByMob()))
                        && super.canUse();
            }
        });
        targetSelector.addGoal(2, ElementalRelations.enemyGoal(this));
    }

    @Override
    public void updateDynamicGameEventListener(BiConsumer<DynamicGameEventListener<?>, ServerLevel> consumer) {
        if (level() instanceof ServerLevel serverLevel) consumer.accept(vibrationListener, serverLevel);
    }

    public static void alertToGunshot(ServerPlayer shooter) {
        ServerLevel level = shooter.serverLevel();
        for (BloodZombieEntity zombie : level.getEntitiesOfClass(BloodZombieEntity.class,
                shooter.getBoundingBox().inflate(GUNSHOT_HEARING_RADIUS),
                zombie -> zombie.isAlive() && zombie.distanceToSqr(shooter)
                        <= GUNSHOT_HEARING_RADIUS * GUNSHOT_HEARING_RADIUS)) {
            if (ElementalRelations.mayAttack(zombie, shooter)) {
                zombie.setTarget(shooter);
                zombie.lastHeardPlayerTick = zombie.tickCount;
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (attackAnimationTicks > 0) attackAnimationTicks--;
        if (level().isClientSide) {
            if (sniffTicks > 0) sniffTicks = isAggressive() ? 0 : sniffTicks - 1;
            return;
        }
        LivingEntity target = getTarget();
        if (target instanceof Player && tickCount - lastHeardPlayerTick >= PLAYER_HEARING_TIMEOUT) {
            setTarget(null);
            getNavigation().stop();
            target = null;
        }
        if (target != null && (!ElementalRelations.mayAttack(this, target) || !target.isAlive()
                || distanceToSqr(target) > 32.0D * 32.0D)) {
            setTarget(null);
            target = null;
        }
        if (target == null) {
            Player touching = level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.05D),
                    player -> player.isAlive() && !player.isSpectator() && !player.isCreative())
                    .stream().findFirst().orElse(null);
            if (touching != null) {
                setTarget(touching);
                lastHeardPlayerTick = tickCount;
                target = touching;
            }
        }
        setAggressive(target != null);
        if (target != null) {
            sniffTicks = 0;
            investigation = null;
            investigationTicks = 0;
            return;
        }
        if (tickCount >= nextSniffTick && sniffTicks == 0) {
            sniffTicks = SNIFF_DURATION;
            nextSniffTick = tickCount + 600 + random.nextInt(601);
            getNavigation().stop();
            level().broadcastEntityEvent(this, (byte) 68);
        }
        if (sniffTicks > 0) {
            sniffTicks--;
            getNavigation().stop();
            Player smelled = level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(2.5D),
                            player -> player.isAlive() && !player.isSpectator() && !player.isCreative()
                                    && distanceToSqr(player) <= 2.5D * 2.5D)
                    .stream().findFirst().orElse(null);
            if (smelled != null) {
                setTarget(smelled);
                lastHeardPlayerTick = tickCount;
                sniffTicks = 0;
            }
        } else if (investigationTicks > 0 && investigation != null) {
            investigationTicks--;
            if (tickCount % 20 == 0 && distanceToSqr(investigation) > 2.0D) {
                getNavigation().moveTo(investigation.x, investigation.y, investigation.z, 1.0D);
            }
            if (investigationTicks == 0 || distanceToSqr(investigation) <= 2.0D) {
                investigation = null;
                investigationTicks = 0;
            }
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (target instanceof LivingEntity living && !ElementalRelations.mayAttack(this, living)) return false;
        float roll = random.nextFloat();
        float first = isBestial() ? 1.0F / 3.0F : isSpiny() ? 0.32F : 0.38F;
        float second = isBestial() ? 2.0F / 3.0F : isSpiny() ? 0.64F : 0.76F;
        attackVariant = roll < first ? 0 : roll < second ? 1 : 2;
        level().broadcastEntityEvent(this, (byte) (65 + attackVariant));
        playSound(usesBloodZombieSounds() ? ModSounds.BLOOD_ZOMBIE_ATTACK : ModSounds.BLOOD_VARIANT_ATTACK,
                1.0F, isBestial() ? 0.7F : 1.0F);
        float[][] values = isBestial() ? BESTIAL_DAMAGE : isSpiny() ? SPINY_DAMAGE : BLOOD_DAMAGE;
        int difficulty = switch (level().getDifficulty()) {
            case EASY -> 0;
            case NORMAL -> 1;
            case HARD -> 2;
            case PEACEFUL -> -1;
        };
        if (difficulty < 0) return false;
        float damageMultiplier = isBestial() ? 1.0F : isSpiny() ? 1.04F : 0.91F;
        return target.hurt(damageSources().mobAttack(this),
                scaledCreatureDamage(effectAdjustedMeleeDamage(values[attackVariant][difficulty] * damageMultiplier)));
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        int depth = hurtDepth++;
        try {
            if (getTarget() == null && !isAggressive()
                    && source.getEntity() instanceof LivingEntity
                    && !DamageSystem.isCurrentRitualAttack()) amount *= 2.0F;
            boolean damaged = super.hurt(source, amount);
            if (damaged && !level().isClientSide && source.getEntity() instanceof Player) {
                lastHeardPlayerTick = tickCount;
            }
            if (depth == 0 && damaged && isSpiny() && !level().isClientSide
                    && source.getEntity() instanceof LivingEntity attacker && attacker != this
                    && source.getDirectEntity() == attacker
                    && !source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)
                    && !ModDeathMessages.isFirearm(source)
                    && !DamageSystem.isCurrentRitualAttack()
                    && !DamageSystem.isCurrentProjectileHit()) {
                attacker.hurt(damageSources().thorns(this), ThornsEnchantment.getDamage(1, random));
            }
            return damaged;
        } finally {
            hurtDepth--;
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id >= 65 && id <= 67) {
            attackVariant = id - 65;
            attackAnimationTicks = isBestial() ? (attackVariant == 2 ? 24 : 16) : 17;
            return;
        }
        if (id == 68) {
            sniffTicks = SNIFF_DURATION;
            return;
        }
        super.handleEntityEvent(id);
    }

    public int attackVariant() { return attackVariant; }
    public int attackAnimationTicks() { return attackAnimationTicks; }
    public int sniffTicks() { return sniffTicks; }

    @Override public int getAmbientSoundInterval() { return 320; }
    @Override protected SoundEvent getAmbientSound() {
        return usesBloodZombieSounds() ? ModSounds.BLOOD_ZOMBIE_AMBIENT : ModSounds.BLOOD_VARIANT_AMBIENT;
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) {
        return usesBloodZombieSounds() ? ModSounds.BLOOD_ZOMBIE_HURT : SoundEvents.ZOMBIE_HURT;
    }
    @Override protected SoundEvent getDeathSound() {
        return usesBloodZombieSounds() ? ModSounds.BLOOD_ZOMBIE_DEATH : SoundEvents.ZOMBIE_DEATH;
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean killedByPlayer) {
        super.dropCustomDeathLoot(source, looting, killedByPlayer);
        spawnAtLocation(ModItems.CHAVE_SANGUE);
        spawnAtLocation(ModItems.RELATORIO_DE_MISSAO);
        int level = Mth.clamp(looting, 0, 3);
        float[] componentChance = {0.80F, 0.90F, 0.95F, 1.0F};
        int[] componentMin = {1, 2, 3, 5};
        int[] componentMax = {4, 4, 5, 7};
        if (random.nextFloat() < Math.min(1.0F,
                componentChance[level] * (isBestial() ? 2.0F : 1.0F))) {
            var components = ModItems.RITUAL_COMPONENTS.stream()
                    .filter(item -> item.element() == ElementType.BLOOD).toList();
            int count = componentMin[level] + random.nextInt(componentMax[level] - componentMin[level] + 1);
            spawnAtLocation(new ItemStack(components.get(random.nextInt(components.size())), count));
        }
        float[] ritualChance = isSpiny() || isBestial()
                ? new float[]{0.02F, 0.06F, 0.12F, 0.24F}
                : new float[]{0.01F, 0.04F, 0.08F, 0.16F};
        if (random.nextFloat() < Math.min(1.0F,
                ritualChance[level] * (isBestial() ? 2.0F : 1.0F))) {
            List<RitualDefinition> rituals = isSpiny() || isBestial()
                    ? Arrays.stream(RitualDefinition.values())
                            .filter(ritual -> ritual.element() == ElementType.BLOOD).toList()
                    : List.of(RitualDefinition.PURGATORY, RitualDefinition.BLOOD_LANCE,
                            RitualDefinition.VOMIT_PLAGUE);
            spawnAtLocation(new ItemStack(ModItems.ritualPaper(rituals.get(random.nextInt(rituals.size())))));
        }
        float[] flaskChance = isSpiny() || isBestial()
                ? new float[]{0.01F, 0.04F, 0.08F, 0.16F}
                : new float[]{0.01F, 0.02F, 0.04F, 0.08F};
        if (random.nextFloat() < Math.min(1.0F,
                flaskChance[level] * (isBestial() ? 2.0F : 1.0F))) {
            int count = (isSpiny() || isBestial()) && level == 3 ? 1 + random.nextInt(2) : 1;
            spawnAtLocation(new ItemStack(ModItems.elementalFlask(ElementType.BLOOD), count));
        }
    }

    private final class HearingListener implements GameEventListener {
        private final PositionSource source = new EntityPositionSource(BloodZombieEntity.this, getEyeHeight());

        @Override public PositionSource getListenerSource() { return source; }
        @Override public int getListenerRadius() { return LISTEN_RADIUS; }
        @Override public DeliveryMode getDeliveryMode() { return DeliveryMode.BY_DISTANCE; }

        @Override
        public boolean handleGameEvent(ServerLevel level, GameEvent event, GameEvent.Context context, Vec3 position) {
            if (!isAlive() || !event.is(GameEventTags.VIBRATIONS)) return false;
            Entity cause = context.sourceEntity();
            if (cause instanceof Projectile projectile) cause = projectile.getOwner();
            if (cause == BloodZombieEntity.this
                    || cause instanceof LivingEntity living
                    && !ElementalRelations.mayAttack(BloodZombieEntity.this, living)) return false;
            if (cause != null && cause.isSteppingCarefully()
                    && event.is(GameEventTags.IGNORE_VIBRATIONS_SNEAKING)) return false;
            if (cause instanceof LivingEntity living && living.isAlive()
                    && !(living instanceof Player player && (player.isSpectator() || player.isCreative()))) {
                if (getTarget() != null && getTarget() != living) return false;
                setTarget(living);
                if (living instanceof Player) lastHeardPlayerTick = tickCount;
                return true;
            }
            if (getTarget() != null) return false;
            investigation = position;
            investigationTicks = 100;
            getNavigation().moveTo(position.x, position.y, position.z, 1.0D);
            return true;
        }
    }
}
