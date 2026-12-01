package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.item.AguiarItem;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.DamageSystem;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class AguiarProjectile extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Boolean> RESTING = SynchedEntityData.defineId(
            AguiarProjectile.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> RETURNING = SynchedEntityData.defineId(
            AguiarProjectile.class, EntityDataSerializers.BOOLEAN);
    private static final DustParticleOptions TRAIL = new DustParticleOptions(
            new Vector3f(0.78F, 0.08F, 0.10F), 0.58F);
    private boolean creativeThrow;
    private InteractionHand thrownHand = InteractionHand.MAIN_HAND;
    private UUID throwerId;
    private Vec3 restingPosition;
    private int restingTicks;
    private boolean returning;
    private final Set<UUID> returnHits = new HashSet<>();

    public AguiarProjectile(EntityType<? extends AguiarProjectile> type, Level level) {
        super(type, level);
    }

    public AguiarProjectile(EntityType<? extends AguiarProjectile> type, LivingEntity owner, Level level) {
        super(type, owner, level);
        throwerId = owner.getUUID();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(RESTING, false);
        entityData.define(RETURNING, false);
    }

    public void setCreativeThrow(boolean creativeThrow) {
        this.creativeThrow = creativeThrow;
    }

    public void setThrownHand(InteractionHand thrownHand) {
        this.thrownHand = thrownHand;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (throwerId != null) tag.putUUID("EspiralThrower", throwerId);
        tag.putBoolean("EspiralCreativeThrow", creativeThrow);
        tag.putBoolean("EspiralOffhandThrow", thrownHand == InteractionHand.OFF_HAND);
        tag.putBoolean("EspiralReturning", returning);
        tag.putBoolean("EspiralResting", entityData.get(RESTING));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("EspiralThrower")) throwerId = tag.getUUID("EspiralThrower");
        else if (tag.hasUUID("Owner")) throwerId = tag.getUUID("Owner");
        creativeThrow = tag.getBoolean("EspiralCreativeThrow");
        thrownHand = tag.getBoolean("EspiralOffhandThrow")
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        returning = tag.getBoolean("EspiralReturning");
        entityData.set(RETURNING, returning);
        if (tag.getBoolean("EspiralResting")) {
            entityData.set(RESTING, true);
            restingPosition = position();
            setNoGravity(true);
        }
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.AGUIAR;
    }

    @Override
    protected float getGravity() {
        return 0.035F;
    }

    @Override
    public void tick() {
        if (entityData.get(RETURNING)) {
            if (!level().isClientSide) tickReturn();
            else tickCount++;
            return;
        }
        if (entityData.get(RESTING)) {
            if (!level().isClientSide && ++restingTicks >= 6000) {
                if (creativeThrow) discard();
                else dropWeapon(position());
            }
            return;
        }
        super.tick();
        if (entityData.get(RESTING)) {
            setDeltaMovement(Vec3.ZERO);
            if (restingPosition != null) setPos(restingPosition);
            return;
        }
        if (level() instanceof ServerLevel serverLevel && tickCount > 2 && tickCount % 2 == 0) {
            serverLevel.sendParticles(TRAIL, getX(), getY() + 0.08D, getZ(), 1,
                    0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!level().isClientSide && hit.getEntity() instanceof LivingEntity target
                && getOwner() instanceof ServerPlayer player) {
            DamageSystem.withProjectileWeapon(getItem(),
                    () -> target.hurt(player.damageSources().playerAttack(player), AguiarItem.THROW_DAMAGE));
            AguiarItem.tryBleed(target, level().random.nextFloat());
            spawnImpact();
            if (isTethered()) {
                restAt(hit.getLocation());
            } else if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.LOYALTY, getItem()) > 0) {
                returnToOwner(hit.getLocation());
            } else {
                dropWeapon(hit.getLocation());
            }
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!level().isClientSide) {
            spawnImpact();
            Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
            Vec3 impact = hit.getLocation().add(normal.scale(0.05D));
            restAt(impact);
        }
    }

    @Override
    public void playerTouch(Player player) {
        if (level().isClientSide || !entityData.get(RESTING)
                || !(player instanceof ServerPlayer collector)
                || throwerId == null || !throwerId.equals(collector.getUUID())) return;
        if (creativeThrow) {
            discard();
            return;
        }
        ItemStack recovered = recoverableItem();
        recovered.setCount(1);
        if (!collector.getInventory().add(recovered)) return;
        collector.take(this, 1);
        level().playSound(null, blockPosition(), SoundEvents.ITEM_PICKUP,
                SoundSource.PLAYERS, 0.2F, 1.0F);
        discard();
    }

    private void spawnImpact() {
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(TRAIL, getX(), getY(), getZ(), 6,
                    0.12D, 0.12D, 0.12D, 0.018D);
            serverLevel.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 2,
                    0.08D, 0.08D, 0.08D, 0.04D);
        }
    }

    private void dropWeapon(Vec3 position) {
        if (creativeThrow) {
            restAt(position);
            return;
        }
        ItemStack droppedStack = recoverableItem();
        droppedStack.setCount(1);
        spawnOwnedDrop(droppedStack, position);
        discard();
    }

    private void returnToOwner(Vec3 position) {
        if (creativeThrow) {
            discard();
            return;
        }
        ItemStack returned = recoverableItem();
        returned.setCount(1);
        ServerPlayer player = resolveThrower();
        if (player != null && player.isAlive()
                && player.level() == level()) {
            if (player.getItemInHand(thrownHand).isEmpty()) {
                player.setItemInHand(thrownHand, returned);
            } else if (!player.getInventory().add(returned)) {
                spawnOwnedDrop(returned, player.position());
            }
            level().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RETURN,
                    SoundSource.PLAYERS, 0.8F, 1.1F);
        } else {
            spawnOwnedDrop(returned, position);
        }
        discard();
    }

    private boolean isTethered() {
        return getItem().is(ModItems.AGUIAR_COM_CORDA);
    }

    private ItemStack recoverableItem() {
        ItemStack stack = getItem().copy();
        if (stack.is(ModItems.AGUIAR_COM_CORDA)
                && stack.getDamageValue() >= AguiarItem.ROPE_DURABILITY)
            return AguiarItem.untetheredCopy(stack);
        return stack;
    }

    private void restAt(Vec3 position) {
        restingPosition = position;
        restingTicks = 0;
        setPos(position);
        setDeltaMovement(Vec3.ZERO);
        setNoGravity(true);
        entityData.set(RESTING, true);
    }

    public static boolean recallFor(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return false;
        boolean found = false;
        for (var entity : level.getAllEntities()) {
            if (entity instanceof AguiarProjectile axe && axe.isTethered()
                    && axe.throwerId != null && axe.throwerId.equals(player.getUUID())) {
                found = true;
                axe.startReturn();
            }
        }
        return found;
    }

    private void startReturn() {
        if (returning) return;
        returning = true;
        entityData.set(RETURNING, true);
        entityData.set(RESTING, false);
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        level().playSound(null, blockPosition(), SoundEvents.TRIDENT_RETURN,
                SoundSource.PLAYERS, 0.8F, 1.0F);
    }

    private ServerPlayer resolveThrower() {
        if (getOwner() instanceof ServerPlayer player) return player;
        if (throwerId != null && level() instanceof ServerLevel level) {
            return level.getServer().getPlayerList().getPlayer(throwerId);
        }
        return null;
    }

    private void tickReturn() {
        ServerPlayer player = resolveThrower();
        if (player == null || !player.isAlive() || player.level() != level()) {
            if (creativeThrow) discard();
            else dropWeapon(position());
            return;
        }
        tickCount++;
        Vec3 from = position();
        Vec3 target = player.getEyePosition().add(0.0D, -0.3D, 0.0D);
        Vec3 delta = target.subtract(from);
        if (delta.lengthSqr() <= 0.81D) {
            returnToOwner(from);
            return;
        }
        // Velocidade constante: quanto maior a distância, maior o tempo de retorno.
        Vec3 to = from.add(delta.normalize().scale(Math.min(0.7D, delta.length())));
        AABB travel = new AABB(from, to).inflate(0.5D);
        for (LivingEntity hit : level().getEntitiesOfClass(LivingEntity.class, travel,
                candidate -> candidate != player && candidate.isAlive())) {
            if (returnHits.contains(hit.getUUID())) continue;
            AABB hitBox = hit.getBoundingBox().inflate(0.3D);
            if (!hitBox.contains(from) && !hitBox.contains(to) && hitBox.clip(from, to).isEmpty()) continue;
            // O golpe de volta é independente do primeiro impacto, inclusive quando
            // o machado é puxado imediatamente após acertar o alvo na ida.
            hit.invulnerableTime = 0;
            DamageSystem.withProjectileWeapon(getItem(),
                    () -> hit.hurt(player.damageSources().playerAttack(player), AguiarItem.THROW_DAMAGE));
            AguiarItem.tryBleed(hit, level().random.nextFloat());
            returnHits.add(hit.getUUID());
        }
        setPos(to);
        if (level() instanceof ServerLevel level && tickCount % 2 == 0) {
            level.sendParticles(TRAIL, to.x, to.y + 0.08D, to.z, 1,
                    0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private void spawnOwnedDrop(ItemStack stack, Vec3 position) {
        ItemEntity dropped = new ItemEntity(level(), position.x, position.y, position.z, stack);
        UUID owner = throwerId != null ? throwerId
                : getOwner() != null ? getOwner().getUUID() : null;
        if (owner != null) {
            dropped.setTarget(owner);
            dropped.setThrower(owner);
        }
        dropped.setPickUpDelay(10);
        level().addFreshEntity(dropped);
    }
}
