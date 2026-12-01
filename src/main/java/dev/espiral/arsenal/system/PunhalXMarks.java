package dev.espiral.arsenal.system;

import dev.espiral.arsenal.registry.ModParticles;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.item.CasacoXItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

public final class PunhalXMarks {
    private static final int MAX_MARKS = 3;
    private static final int PLACEMENT_COOLDOWN_TICKS = 60;
    private static final int MAX_PLACEMENT_DISTANCE_SQUARED = 3 * 3;
    private static final int DURATION_TICKS = 800;
    private static final float DAMAGE = 20.0F;
    private static final List<Mark> MARKS = new ArrayList<>();

    private PunhalXMarks() {}

    public static void create(ServerPlayer player) {
        if (player.getCooldowns().isOnCooldown(ModItems.PUNHAL_X)) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.punhal_x_cooldown"), true);
            return;
        }
        if (MARKS.stream().filter(mark -> mark.owner().equals(player.getUUID())).count() >= MAX_MARKS) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.punhal_x_limit"), true);
            return;
        }
        HitResult hit = player.pick(8.0D, 0.0F, false);
        BlockPos center = hit instanceof BlockHitResult blockHit
                ? blockHit.getBlockPos().above() : player.blockPosition();
        BlockPos origin = player.blockPosition();
        int dx = center.getX() - origin.getX();
        int dy = center.getY() - origin.getY();
        int dz = center.getZ() - origin.getZ();
        if (dx * dx + dy * dy + dz * dz > MAX_PLACEMENT_DISTANCE_SQUARED) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.punhal_x_out_of_range"), true);
            return;
        }
        if (!EffortManager.consume(player, 4)) return;
        long expiresAt = player.level().getGameTime() + DURATION_TICKS;
        MARKS.add(new Mark(player.getUUID(), player.level().dimension(), center, expiresAt));
        player.getCooldowns().addCooldown(ModItems.PUNHAL_X, PLACEMENT_COOLDOWN_TICKS);
        player.serverLevel().playSound(null, center, SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 0.8F, 0.6F);
    }

    public static void tick(MinecraftServer server) {
        Iterator<Mark> iterator = MARKS.iterator();
        while (iterator.hasNext()) {
            Mark mark = iterator.next();
            ServerLevel level = server.getLevel(mark.dimension());
            if (level == null || level.getGameTime() >= mark.expiresAt()) {
                iterator.remove();
                continue;
            }
            if (level.getGameTime() % 8L == 0L) {
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        level.sendParticles(ModParticles.X_MARK,
                                mark.center().getX() + x + 0.5D,
                                mark.center().getY() + 0.35D,
                                mark.center().getZ() + z + 0.5D,
                                1, 0.0D, 0.0D, 0.0D, 0.0D);
                    }
                }
            }
            BlockPos center = mark.center();
            AABB area = new AABB(center.getX() - 1.0D, center.getY(), center.getZ() - 1.0D,
                    center.getX() + 2.0D, center.getY() + 2.0D, center.getZ() + 2.0D);
            List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, area,
                    entity -> entity.isAlive() && !entity.getUUID().equals(mark.owner()));
            if (targets.isEmpty()) continue;
            ServerPlayer owner = server.getPlayerList().getPlayer(mark.owner());
            LivingEntity target = targets.get(0);
            if (owner != null) {
                DamageSource source = CasacoXItem.isActive(owner.getItemBySlot(EquipmentSlot.CHEST))
                        ? new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                                .getHolderOrThrow(DamageTypes.MAGIC), owner)
                        : owner.damageSources().playerAttack(owner);
                DamageSystem.withoutAdjustments(() -> target.hurt(source, DAMAGE));
            } else {
                DamageSystem.withoutAdjustments(() -> target.hurt(level.damageSources().magic(), DAMAGE));
            }
            level.sendParticles(ModParticles.X_MARK, target.getX(), target.getY() + 0.7D,
                    target.getZ(), 12, 0.4D, 0.4D, 0.4D, 0.0D);
            level.playSound(null, center, SoundEvents.PLAYER_ATTACK_CRIT,
                    SoundSource.PLAYERS, 1.0F, 0.7F);
            iterator.remove();
        }
    }

    public static void clear() {
        MARKS.clear();
    }

    private record Mark(UUID owner, net.minecraft.resources.ResourceKey<Level> dimension,
                        BlockPos center, long expiresAt) {}
}
