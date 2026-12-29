package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.system.EffortManager;
import dev.espiral.arsenal.system.ElementType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Boss of the spider nest. The inner body navigates terrain; attacks reach its outer legs. */
public final class AracnasitaEntity extends ElementalMonsterEntity {
    private static final float[][] DAMAGE = {{17,22.5F,30},{18,23.5F,31},{19,24.5F,32},{16,21.5F,29}};
    private int ritualCooldown = 140;
    private int broodCooldown = 360;
    private final CompelledGaze compelledGaze = new CompelledGaze();
    private boolean halfHealthBrood;
    private boolean hurtboxSpawned;
    private int attackVariant, attackAnimationTicks, ritualAnimationTicks;

    public AracnasitaEntity(EntityType<? extends AracnasitaEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        addTag("espiral_vulneravel_energia");
    }

    @Override public ElementType element() { return ElementType.DEATH; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.WITHER && super.canBeAffected(effect);
    }
    @Override public void makeStuckInBlock(BlockState state, Vec3 slowdown) {
        if (state.is(Blocks.COBWEB) || state.is(ModBlocks.MUD_WEB)) return;
        super.makeStuckInBlock(state, slowdown);
    }
    public net.minecraft.world.phys.AABB damageBounds() {
        var size = ModEntities.ARACNASITA_HURTBOX.getDimensions();
        return new net.minecraft.world.phys.AABB(getX() - size.width / 2, getY(), getZ() - size.width / 2,
                getX() + size.width / 2, getY() + size.height, getZ() + size.width / 2);
    }

    public int attackVariant() { return attackVariant; }
    public int attackAnimationTicks() { return attackAnimationTicks; }
    public int ritualAnimationTicks() { return ritualAnimationTicks; }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 600)
                .add(Attributes.ARMOR, 16).add(Attributes.MOVEMENT_SPEED, .3)
                .add(Attributes.ATTACK_DAMAGE, 22.5).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, false));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public void tick() {
        super.tick();
        if (attackAnimationTicks > 0) attackAnimationTicks--;
        if (ritualAnimationTicks > 0) ritualAnimationTicks--;
        if (level().isClientSide || !isAlive()) return;
        if (broodCooldown > 0) broodCooldown--;
        if (!hurtboxSpawned && level() instanceof ServerLevel server) {
            AracnasitaHurtbox hurtbox = ModEntities.ARACNASITA_HURTBOX.create(server);
            if (hurtbox != null) {
                hurtbox.bind(this);
                server.addFreshEntity(hurtbox);
                hurtboxSpawned = true;
            }
        }
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(getTarget() == null ? .15 : .4);
        if (!halfHealthBrood && getHealth() <= 300) {
            halfHealthBrood = true;
            if (broodCooldown == 0) spawnBrood();
            ritualCooldown = 360;
        }
        compelledGaze.tick(this);
        if (!hasEffect(dev.espiral.arsenal.registry.ModEffects.BROKEN) && --ritualCooldown <= 0) {
            switch (random.nextInt(3)) {
                case 0 -> { castWeb(); ritualCooldown = 140; }
                case 1 -> { castGaze(); ritualCooldown = 280; }
                default -> {
                    if (broodCooldown == 0) {
                        spawnBrood();
                        ritualCooldown = 360;
                    } else {
                        castWeb();
                        ritualCooldown = 140;
                    }
                }
            }
        }
    }

    @Override public boolean doHurtTarget(Entity victim) {
        if (!(victim instanceof LivingEntity living) || !ElementalRelations.mayAttack(this, living)) return false;
        attackVariant = random.nextInt(4);
        attackAnimationTicks = 22;
        level().broadcastEntityEvent(this, (byte) (81 + attackVariant));
        int difficulty = switch (level().getDifficulty()) { case EASY -> 0; case HARD -> 2; default -> 1; };
        return living.hurt(damageSources().mobAttack(this),
                effectAdjustedMeleeDamage(DAMAGE[attackVariant][difficulty]));
    }

    private void castWeb() {
        LivingEntity target = getTarget();
        if (target == null || distanceToSqr(target) > 400 || !hasLineOfSight(target)) return;
        ritualAnimationTicks = 24;
        level().broadcastEntityEvent(this, (byte) 85);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 4), this);
        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0), this);
        if (level() instanceof ServerLevel server) {
            BlockPos center = target.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 1, 1))) {
                if (server.getBlockState(pos).isAir()) {
                    server.setBlock(pos, ModBlocks.MUD_WEB.defaultBlockState(), 3);
                    server.scheduleTick(pos, ModBlocks.MUD_WEB, 140);
                }
            }
        }
        float damage = switch (level().getDifficulty()) { case EASY -> 5; case HARD -> 15; default -> 10; };
        target.hurt(damageSources().mobAttack(this), damage);
        playSound(SoundEvents.SPIDER_AMBIENT, 1, .6F);
    }

    private void castGaze() {
        if (!(level() instanceof ServerLevel server)) return;
        ritualAnimationTicks = 24;
        level().broadcastEntityEvent(this, (byte) 85);
        int cost = switch (level().getDifficulty()) { case EASY -> 10; case HARD -> 15; default -> 12; };
        for (Player player : server.getEntitiesOfClass(Player.class, getBoundingBox().inflate(20),
                p -> p.isAlive() && !p.isSpectator() && hasLineOfSight(p))) {
            compelledGaze.apply(this, player);
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)
                EffortManager.consume(serverPlayer, cost);
        }
    }

    private void spawnBrood() {
        if (!(level() instanceof ServerLevel server)) return;
        broodCooldown = 360;
        ritualAnimationTicks = 24;
        level().broadcastEntityEvent(this, (byte) 85);
        int count = 3 + random.nextInt(5);
        for (int i = 0; i < count; i++) {
            var spider = ModEntities.DESOVADA_SPIDER.create(server);
            if (spider == null) continue;
            spider.addTag(DesovadaSpiderEntity.ARACNASITA_BROOD_TAG);
            BlockPos pos = blockPosition().offset(random.nextInt(5)-2, 0, random.nextInt(5)-2);
            if (!server.getBlockState(pos).isAir()) continue;
            spider.moveTo(pos.getX()+.5, pos.getY(), pos.getZ()+.5, random.nextFloat()*360, 0);
            server.addFreshEntity(spider);
        }
        playSound(SoundEvents.SPIDER_AMBIENT, 1.2F, .5F);
    }

    @Override protected void dropCustomDeathLoot(net.minecraft.world.damagesource.DamageSource source,
                                                int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        spawnAtLocation(dev.espiral.arsenal.registry.ModItems.ritualPaper(
                dev.espiral.arsenal.system.RitualDefinition.MUD_WEBS));
    }

    @Override public void handleEntityEvent(byte id) {
        if (id >= 81 && id <= 84) {
            attackVariant = id - 81;
            attackAnimationTicks = 22;
        } else if (id == 85) ritualAnimationTicks = 24;
        else super.handleEntityEvent(id);
    }

    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("EspiralHalfHealthBrood", halfHealthBrood);
        tag.putInt("EspiralRitualCooldown", ritualCooldown);
        tag.putInt("EspiralBroodCooldown", broodCooldown);
    }

    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        halfHealthBrood = tag.getBoolean("EspiralHalfHealthBrood");
        if (tag.contains("EspiralRitualCooldown")) ritualCooldown = tag.getInt("EspiralRitualCooldown");
        if (tag.contains("EspiralBroodCooldown")) broodCooldown = Math.max(0, tag.getInt("EspiralBroodCooldown"));
    }
}
