package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.registry.ModEntities;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Death-element sludge variant; shares sludge combat but dies without leaving revivable remains. */
public final class AfogadoEntity extends SludgeSkeletonEntity {
    private static final EntityDataAccessor<Integer> TEXTURE =
            SynchedEntityData.defineId(AfogadoEntity.class, EntityDataSerializers.INT);
    public static final TagKey<Item> PROTECTIVE_TORCHES =
            TagKey.create(Registries.ITEM, EspiralArsenal.id("tochas_de_protecao"));
    private static final double TORCH_RADIUS = 3.0D;

    public AfogadoEntity(EntityType<? extends AfogadoEntity> type, Level level) {
        super(type, level);
        if (!level.isClientSide) setTextureVariant(random.nextInt(2));
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(TEXTURE, 0);
    }

    public static AttributeSupplier.Builder createAttributes(boolean crawling) {
        return createSludgeAttributes()
                .add(Attributes.MAX_HEALTH, crawling ? 50.0D : 40.0D)
                .add(Attributes.ARMOR, crawling ? 14.0D : 8.0D);
    }

    public boolean isCrawling() { return getType() == ModEntities.CRAWLING_AFOGADO; }
    public int textureVariant() { return entityData.get(TEXTURE); }
    public int attackAnimationDuration() { return meleeAnimationDuration(); }
    public void setTextureVariant(int value) { entityData.set(TEXTURE, Mth.clamp(value, 0, 1)); }
    @Override protected boolean mayRun() { return !isCrawling(); }
    @Override protected int meleeVariants() { return isCrawling() ? 2 : 3; }
    @Override protected int meleeAnimationDuration() { return isCrawling() ? 15 : 25; }

    public static boolean holdsProtectiveTorch(LivingEntity living) {
        return living instanceof Player player && player.isAlive() && !player.isSpectator()
                && (player.getMainHandItem().is(PROTECTIVE_TORCHES)
                || player.getOffhandItem().is(PROTECTIVE_TORCHES));
    }

    @Override protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(0, new AvoidEntityGoal<>(this, Player.class, (float) TORCH_RADIUS,
                1.0D, 1.0D, AfogadoEntity::holdsProtectiveTorch) {
            @Override public boolean canContinueToUse() {
                return toAvoid != null && holdsProtectiveTorch(toAvoid) && super.canContinueToUse();
            }
        });
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive() || tickCount % 10 != 0) return;
        boolean protectedPlayerNearby = !level().getEntitiesOfClass(Player.class,
                getBoundingBox().inflate(TORCH_RADIUS), player -> holdsProtectiveTorch(player)
                        && distanceToSqr(player) <= TORCH_RADIUS * TORCH_RADIUS).isEmpty();
        if (protectedPlayerNearby) {
            addEffect(new MobEffectInstance(ModEffects.FRIGHTENED, 30, 0));
            setTarget(null);
        }
    }

    @Override public void setTarget(@Nullable LivingEntity target) {
        if (target != null && holdsProtectiveTorch(target)
                && distanceToSqr(target) <= TORCH_RADIUS * TORCH_RADIUS) target = null;
        super.setTarget(target);
    }

    @Override public boolean doHurtTarget(Entity target) {
        return !hasEffect(ModEffects.FRIGHTENED) && super.doHurtTarget(target);
    }

    @Override protected boolean leavesRemains() { return false; }

    @Override protected void dropCustomDeathLoot(net.minecraft.world.damagesource.DamageSource source,
                                                 int looting, boolean killedByPlayer) {
        super.dropCustomDeathLoot(source, looting, killedByPlayer);
        dev.espiral.arsenal.system.SludgeDeathLoot.drop(this, false, looting);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("AfogadoTexture", textureVariant());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("AfogadoTexture")) setTextureVariant(tag.getInt("AfogadoTexture"));
    }
}
