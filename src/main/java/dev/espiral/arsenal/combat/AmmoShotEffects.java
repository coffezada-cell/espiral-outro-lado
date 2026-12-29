package dev.espiral.arsenal.combat;

import dev.espiral.arsenal.item.AmmoModification;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.system.DamageSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Per-trigger scope prevents an ammo effect leaking into another player, melee hit or ritual. */
public final class AmmoShotEffects implements AutoCloseable {
    private static final ThreadLocal<AmmoShotEffects> CURRENT = new ThreadLocal<>();
    private final AmmoShotEffects previous;
    private final AmmoModification modifier;
    private boolean burst;

    public AmmoShotEffects(AmmoModification modifier) {
        previous = CURRENT.get();
        this.modifier = modifier;
        CURRENT.set(this);
    }

    public static boolean is(AmmoModification modifier) { return CURRENT.get() != null && CURRENT.get().modifier == modifier; }

    public static void hit(LivingEntity target) {
        if (is(AmmoModification.INCENDIARY)) target.setSecondsOnFire(5);
        if (is(AmmoModification.PIERCING) || is(AmmoModification.BLOOD))
            target.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 60));
    }

    public static void impactEvent(ServerPlayer player, Vec3 position, boolean block) {
        if (CURRENT.get() != null) CURRENT.get().impact(player, position, block);
    }

    private void impact(ServerPlayer player, Vec3 position, boolean block) {
        var level = player.serverLevel();
        if (block && is(AmmoModification.INCENDIARY)) {
            BlockPos pos = BlockPos.containing(position.add(player.getViewVector(1).scale(-0.02)));
            var fire = BaseFireBlock.getState(level, pos);
            if (level.isEmptyBlock(pos) && fire.canSurvive(level, pos)) level.setBlockAndUpdate(pos, fire);
        }
        if (burst || !(is(AmmoModification.EXPLOSIVE) || is(AmmoModification.SIGNAL))) return;
        burst = true;
        boolean signal = is(AmmoModification.SIGNAL);
        level.sendParticles(ParticleTypes.EXPLOSION, position.x, position.y, position.z, 1, 0, 0, 0, 0);
        level.playSound(null, BlockPos.containing(position), signal ? SoundEvents.FIREWORK_ROCKET_BLAST
                : SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, .7F, 1.2F);
        if (signal) redFirework(player, position);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(position, 3, 3, 3), LivingEntity::isAlive)) {
            int cooldown = target.invulnerableTime;
            target.invulnerableTime = 0;
            boolean hit = DamageSystem.withoutAdjustments(() -> target.hurt(player.damageSources().playerAttack(player), 4));
            if (hit && signal) target.setSecondsOnFire(5);
            target.invulnerableTime = cooldown;
        }
    }

    /** Vanilla red firework visuals, without creating an additional damaging server explosion. */
    private static void redFirework(ServerPlayer player, Vec3 position) {
        var item = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FIREWORK_ROCKET);
        var explosion = new net.minecraft.nbt.CompoundTag();
        explosion.putByte("Type", (byte) 1);
        explosion.putIntArray("Colors", new int[]{0xFF2020});
        explosion.putBoolean("Trail", true);
        var explosions = new net.minecraft.nbt.ListTag();
        explosions.add(explosion);
        item.getOrCreateTagElement("Fireworks").put("Explosions", explosions);
        var rocket = new net.minecraft.world.entity.projectile.FireworkRocketEntity(player.level(),
                position.x, position.y, position.z, item);
        var spawn = new net.minecraft.network.protocol.game.ClientboundAddEntityPacket(rocket);
        var data = new net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket(
                rocket.getId(), rocket.getEntityData().getNonDefaultValues());
        var explode = new net.minecraft.network.protocol.game.ClientboundEntityEventPacket(rocket, (byte) 17);
        var remove = new net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket(rocket.getId());
        for (var viewer : player.serverLevel().players()) {
            if (viewer.position().distanceToSqr(position) > 96 * 96) continue;
            viewer.connection.send(spawn);
            viewer.connection.send(data);
            viewer.connection.send(explode);
            viewer.connection.send(remove);
        }
    }

    @Override public void close() {
        if (previous == null) CURRENT.remove(); else CURRENT.set(previous);
    }
}
