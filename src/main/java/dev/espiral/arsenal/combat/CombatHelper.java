package dev.espiral.arsenal.combat;

import net.minecraft.world.entity.Mob;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.DamageSystem;
import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.entity.CarnicalEntity;
import dev.espiral.arsenal.entity.AracnasitaEntity;
import dev.espiral.arsenal.entity.AracnasitaHurtbox;
import dev.espiral.arsenal.entity.BloodZombieEntity;
import dev.espiral.arsenal.network.AmmoProjectileVisuals;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import dev.espiral.arsenal.system.ModDeathMessages;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.function.Consumer;

public final class CombatHelper {
    private static final double TRACER_START_DISTANCE = 1.55D;

    private CombatHelper() {
    }

    public static AimResult aim(ServerPlayer player, double range) {
        return aim(player, range, player.getViewVector(1.0F));
    }

    private static AimResult aim(ServerPlayer player, double range, Vec3 direction) {
        Level level = player.level();
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(direction.normalize().scale(range));

        BlockHitResult blockHit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        if (blockHit.getType() != HitResult.Type.MISS) {
            end = blockHit.getLocation();
        }

        AABB searchBox = player.getBoundingBox().expandTowards(end.subtract(start)).inflate(1.0D);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(level, player, start, end, searchBox,
                entity -> (entity instanceof LivingEntity || entity instanceof AracnasitaHurtbox)
                        && entity.isAlive() && entity.isPickable() && entity != player);

        if (entityHit != null) {
            Entity target = entityHit.getEntity();
            if (target instanceof AracnasitaHurtbox hurtbox) target = hurtbox.owner();
            return new AimResult(target, entityHit.getLocation());
        }
        return new AimResult(null, end);
    }

    public static boolean hit(ServerPlayer player, double range, float damage, ItemStack weapon) {
        DamageSystem.onWeaponAttack(player, weapon);
        AimResult result = aim(player, range);
        if (result.entity() == null) {
            return false;
        }
        return DamageSystem.withWeapon(weapon,
                () -> result.entity().hurt(player.damageSources().playerAttack(player), damage));
    }

    private static AimResult firearmAim(ServerPlayer player, double range, Vec3 direction) {
        Vec3 start = player.getEyePosition();
        ShotRay ray = clippedRay(player.serverLevel(), player, start, direction, range);
        AABB search = new AABB(start, ray.end()).inflate(0.3D)
                .inflate(0.0D, CarnicalCombatGeometry.HEAD_HEIGHT, 0.0D);
        LivingEntity nearest = null;
        Vec3 impact = ray.end();
        double distance = Double.MAX_VALUE;
        for (LivingEntity target : combatTargets(player.level(), player, search)) {
            Optional<Vec3> hit = firearmImpact(target, start, ray.end(), 0.3D);
            if (hit.isPresent() && start.distanceToSqr(hit.get()) < distance) {
                nearest = target;
                impact = hit.get();
                distance = start.distanceToSqr(impact);
            }
        }
        return new AimResult(nearest, impact);
    }

    public static boolean bulletShot(ServerPlayer player, double range, float damage,
                                     DustParticleOptions particle, ItemStack weapon, boolean aiming) {
        return bulletShot(player, range, damage, particle, weapon, aiming, target -> {});
    }

    public static boolean bulletShot(ServerPlayer player, double range, float damage,
                                     DustParticleOptions particle, ItemStack weapon, boolean aiming,
                                     Consumer<LivingEntity> successfulHit) {
        DamageSystem.onWeaponAttack(player, weapon);
        Vec3 direction = firearmDirection(player, aiming, 3.5D);
        BloodZombieEntity.alertToGunshot(player);
        AimResult result = firearmAim(player, range, direction);
        boolean hit = result.entity() != null
                && (!(result.entity() instanceof CarnicalEntity carnical)
                    || carnical.firearmHeadBounds().inflate(0.00001D).contains(result.location()))
                && DamageSystem.withWeapon(weapon,
                () -> hurtWithFirearm(player, (LivingEntity) result.entity(), damage));

        ServerLevel level = player.serverLevel();
        Vec3 start = player.getEyePosition().add(player.getViewVector(1.0F).scale(0.45D));
        Vec3 path = result.location().subtract(start);
        double distance = path.length();
        if (AmmoProjectileVisuals.usesModel(weapon)) {
            AmmoProjectileVisuals.send(player, List.of(
                    new AmmoProjectileVisuals.Shot(player.getEyePosition(), result.location())));
        } else if (distance > 0.001D) {
            Vec3 tracerDirection = path.scale(1.0D / distance);
            int particles = Math.min(64, Math.max(2, (int) Math.ceil(distance / 1.35D)));
            for (int index = 1; index <= particles; index++) {
                Vec3 point = start.add(tracerDirection.scale(distance * index / particles));
                level.sendParticles(particle, point.x, point.y, point.z,
                        1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
        dev.espiral.arsenal.block.Gasoline.shot(player,result.location());
        AmmoShotEffects.impactEvent(player, result.location(), result.entity() == null);
        if (hit) {
            successfulHit.accept((LivingEntity) result.entity());
            level.sendParticles(ParticleTypes.CRIT, result.location().x, result.location().y,
                    result.location().z, 4, 0.12D, 0.12D, 0.12D, 0.02D);
        }
        return hit;
    }

    public static int chargedSweep(ServerPlayer player, double range, float damage, ItemStack weapon) {
        DamageSystem.onWeaponAttack(player, weapon);
        AimResult result = aim(player, range);
        if (!(result.entity() instanceof LivingEntity primary)) return 0;

        int hits = DamageSystem.withWeapon(weapon,
                () -> primary.hurt(player.damageSources().playerAttack(player), damage)) ? 1 : 0;
        float sweepDamage = Math.max(1.0F, damage * 0.60F);
        AABB sweepArea = primary.getBoundingBox().inflate(2.0D, 0.75D, 2.0D);
        List<LivingEntity> nearby = player.level().getEntitiesOfClass(LivingEntity.class, sweepArea,
                target -> target != player && target != primary && target.isAlive() && target.isPickable()
                        && !player.isAlliedTo(target)
                        && (!(target instanceof ArmorStand stand) || !stand.isMarker())
                        && player.hasLineOfSight(target));
        for (LivingEntity target : nearby) {
            if (DamageSystem.withWeapon(weapon,
                    () -> target.hurt(player.damageSources().playerAttack(player), sweepDamage))) {
                target.knockback(0.35D,
                        Math.sin(Math.toRadians(player.getYRot())),
                        -Math.cos(Math.toRadians(player.getYRot())));
                hits++;
            }
        }

        Vec3 effect = primary.position().add(0.0D, primary.getBbHeight() * 0.55D, 0.0D);
        player.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK,
                effect.x, effect.y, effect.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        return hits;
    }

    public static int piercingAreaShot(ServerPlayer player, double range, float damage,
                                       double hitRadius, double muzzleRadius,
                                       DustParticleOptions particle, ItemStack weapon, boolean aiming) {
        return areaShot(player, range, damage, hitRadius, muzzleRadius, particle, weapon, true, aiming);
    }

    public static int stoppingAreaShot(ServerPlayer player, double range, float damage,
                                       double hitRadius, double muzzleRadius,
                                       DustParticleOptions particle, ItemStack weapon, boolean aiming) {
        return areaShot(player, range, damage, hitRadius, muzzleRadius, particle, weapon, false, aiming);
    }

    private static int areaShot(ServerPlayer player, double range, float damage,
                                double hitRadius, double muzzleRadius,
                                DustParticleOptions particle, ItemStack weapon, boolean piercing,
                                boolean aiming) {
        DamageSystem.onWeaponAttack(player, weapon);
        ServerLevel level = player.serverLevel();
        Vec3 start = player.getEyePosition();
        BloodZombieEntity.alertToGunshot(player);
        Vec3 direction = firearmDirection(player, aiming, 4.0D);
        List<ShotRay> rays = piercingRays(level, player, start, direction, range, hitRadius);

        AABB area = new AABB(start, start.add(direction.scale(range))).inflate(hitRadius + 0.5D)
                .inflate(0.0D, CarnicalCombatGeometry.HEAD_HEIGHT, 0.0D);
        List<LivingEntity> targets = combatTargets(level, player, area);
        List<LivingEntity> hitTargets;
        if (piercing) {
            hitTargets = new ArrayList<>();
            for (LivingEntity target : targets) {
                if (intersectsDamageRay(target, rays, 0.13D)) hitTargets.add(target);
            }
        } else {
            StoppedShot stopped = stopAtFirstTargets(rays, targets, 0.13D);
            rays = stopped.rays();
            hitTargets = List.copyOf(stopped.hits().keySet());
        }
        for (ShotRay ray : rays) dev.espiral.arsenal.block.Gasoline.shot(player,ray.end());
        int hits = 0;
        for (LivingEntity target : hitTargets) {
            if (!firearmHitsHead(target, rays)) continue;
            if (DamageSystem.withWeapon(weapon,
                    () -> hurtWithFirearm(player, target, damage))) {
                hits++;
                spawnEntityImpact(level, target, particle, muzzleRadius);
            }
        }

        spawnPiercingShotParticles(level, start, direction, muzzleRadius, particle, rays);
        return hits;
    }

    public static int coneShot(ServerPlayer player, double range, float damage, double halfAngleDegrees,
                               double muzzleRadius, DustParticleOptions particle, ItemStack weapon,
                               boolean aiming) {
        int pellets = weapon.getItem() instanceof dev.espiral.arsenal.item.CommonFirearmItem firearm
                && firearm.shotgun() ? firearm.pelletCount(weapon, aiming) : 0;
        return coneShot(player, range, damage, halfAngleDegrees, muzzleRadius, particle, weapon, aiming, pellets);
    }

    public static int coneShot(ServerPlayer player, double range, float damage, double halfAngleDegrees,
                               double muzzleRadius, DustParticleOptions particle, ItemStack weapon,
                               boolean aiming, int pelletCount) {
        DamageSystem.onWeaponAttack(player, weapon);
        BloodZombieEntity.alertToGunshot(player);
        ServerLevel level = player.serverLevel();
        Vec3 start = player.getEyePosition();
        Vec3 direction = firearmDirection(player, aiming, 4.5D);
        boolean pellets = pelletCount > 0;
        List<ShotRay> rays = coneRays(level, player, start, direction, range, halfAngleDegrees, pelletCount);
        AABB area = player.getBoundingBox().inflate(range)
                .inflate(0.0D, CarnicalCombatGeometry.HEAD_HEIGHT, 0.0D);
        List<LivingEntity> targets = combatTargets(level, player, area);
        StoppedShot stopped = stopAtFirstTargets(rays, targets, 0.18D);
        rays = stopped.rays();

        int hits = 0;
        for (var impact : stopped.hits().entrySet()) {
            LivingEntity target = impact.getKey();
            // Resolve the volley once per target so i-frames cannot swallow pellets or repeat bonuses.
            float totalDamage = damage * (pellets ? impact.getValue() : 1);
            if (DamageSystem.withWeapon(weapon,
                    () -> hurtWithFirearm(player, target, totalDamage))) {
                hits++;
                spawnEntityImpact(level, target, particle, muzzleRadius);
            }
        }

        for (ShotRay ray : rays) dev.espiral.arsenal.block.Gasoline.shot(player,ray.end());
        for (ShotRay ray : rays) AmmoShotEffects.impactEvent(player, ray.end(), ray.hitBlock());
        if (AmmoProjectileVisuals.usesModel(weapon)) {
            AmmoProjectileVisuals.send(player, rays.stream()
                    .map(ray -> new AmmoProjectileVisuals.Shot(ray.start(), ray.end())).toList());
            spawnMuzzle(level, start, direction, muzzleRadius, particle);
            for (ShotRay ray : rays) {
                if (ray.hitBlock()) spawnBlockImpact(level, ray.end(), particle, muzzleRadius * 0.72D, 3);
            }
        } else {
            spawnConeParticles(level, start, direction, muzzleRadius, particle, rays);
        }
        return hits;
    }

    private static List<ShotRay> piercingRays(ServerLevel level, ServerPlayer player, Vec3 start, Vec3 direction,
                                              double range, double width) {
        double[][] pattern = width > 0.9D
                ? new double[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1},
                {0.7, 0.7}, {-0.7, 0.7}, {0.7, -0.7}, {-0.7, -0.7}}
                : width > 0.6D
                ? new double[][]{{0, 0}, {0.72, 0}, {-0.72, 0}, {0, 0.72}, {0, -0.72}}
                : new double[][]{{0, 0}, {0.62, 0}, {-0.62, 0}};
        Vec3[] axes = perpendicularAxes(direction);
        List<ShotRay> rays = new ArrayList<>();
        for (double[] offset : pattern) {
            Vec3 rayDirection = direction
                    .add(axes[0].scale(offset[0] * width / range))
                    .add(axes[1].scale(offset[1] * width / range)).normalize();
            rays.add(clippedRay(level, player, start, rayDirection, range));
        }
        return rays;
    }

    private static List<ShotRay> coneRays(ServerLevel level, ServerPlayer player, Vec3 start, Vec3 direction,
                                          double range, double halfAngleDegrees, int pelletCount) {
        Vec3[] axes = perpendicularAxes(direction);
        double spread = Math.tan(Math.toRadians(halfAngleDegrees));
        if (pelletCount > 0) {
            List<ShotRay> rays = new ArrayList<>(pelletCount);
            rays.add(clippedRay(level, player, start, direction, range));
            double phase = player.getRandom().nextDouble() * Math.PI * 2;
            for (int i = 0; i < pelletCount - 1; i++) {
                // Keep the normal shotgun pattern for every shell count: center plus outer ring.
                double angle = phase + i * (2.0D * Math.PI / (pelletCount - 1));
                if (dev.espiral.arsenal.system.WeaponData.has(player.getMainHandItem(),
                        dev.espiral.arsenal.system.ModificationType.DUCKBILL)) {
                    double offset = (i / 2 + 1) * 2.0 / pelletCount * (i % 2 == 0 ? 1 : -1);
                    rays.add(clippedRay(level, player, start, direction.add(axes[0].scale(spread * offset)).normalize(), range));
                    continue;
                }
                Vec3 ray = direction.add(axes[0].scale(spread * Math.cos(angle)))
                        .add(axes[1].scale(spread * Math.sin(angle))).normalize();
                rays.add(clippedRay(level, player, start, ray, range));
            }
            return rays;
        }
        spread *= 0.72D;
        double[][] pattern = {{0, 0}, {0.62, 0}, {-0.62, 0}, {0, 0.48}, {0, -0.48}};
        List<ShotRay> rays = new ArrayList<>();
        for (double[] offset : pattern) {
            Vec3 rayDirection = direction.add(axes[0].scale(offset[0] * spread))
                    .add(axes[1].scale(offset[1] * spread)).normalize();
            rays.add(clippedRay(level, player, start, rayDirection, range));
        }
        return rays;
    }

    private static Vec3[] perpendicularAxes(Vec3 direction) {
        Vec3 worldUp = Math.abs(direction.y) > 0.96D ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = direction.cross(worldUp).normalize();
        return new Vec3[]{right, right.cross(direction).normalize()};
    }

    private static Vec3 firearmDirection(ServerPlayer player, boolean aiming, double hipSpreadDegrees) {
        Vec3 forward = player.getViewVector(1.0F).normalize();
        double multiplier = ((AttachmentTarget) player).getAttachedOrCreate(ModAttachments.CARNICAL_DEVANEIO_UNTIL)
                > player.level().getGameTime() ? 3.0D : 1.0D;
        double maxAngle = Math.toRadians((aiming ? 0.18D : hipSpreadDegrees) * multiplier);
        double radius = Math.sqrt(player.getRandom().nextDouble()) * Math.tan(maxAngle);
        double angle = player.getRandom().nextDouble() * Math.PI * 2.0D;
        Vec3[] axes = perpendicularAxes(forward);
        return forward.add(axes[0].scale(Math.cos(angle) * radius))
                .add(axes[1].scale(Math.sin(angle) * radius)).normalize();
    }

    private static boolean hurtWithFirearm(ServerPlayer player, LivingEntity target, float damage) {
        if (AmmoShotEffects.is(dev.espiral.arsenal.item.AmmoModification.BLANK)) return false;
        if (AmmoShotEffects.is(dev.espiral.arsenal.item.AmmoModification.RUBBER)) damage = Math.max(0, damage - 3);
        int previousCooldown = target.invulnerableTime;
        boolean mob = target instanceof Mob;
        if (mob) target.invulnerableTime = 0;
        boolean hit = target instanceof CarnicalEntity boss
                ? boss.hurtHead(ModDeathMessages.firearm(player), damage)
                : target.hurt(ModDeathMessages.firearm(player), damage);
        if (hit) AmmoShotEffects.hit(target);
        if (mob) target.invulnerableTime = hit ? 0 : previousCooldown;
        return hit;
    }

    private static boolean firearmHitsHead(LivingEntity target, List<ShotRay> rays) {
        if (!(target instanceof CarnicalEntity carnical)) return true;
        for (ShotRay ray : rays) {
            if (CarnicalCombatGeometry.clip(carnical.getBoundingBox(), ray.start(), ray.end())
                    .filter(CarnicalCombatGeometry.Hit::head).isPresent()) return true;
        }
        return false;
    }

    private static ShotRay clippedRay(ServerLevel level, ServerPlayer player, Vec3 start,
                                      Vec3 direction, double range) {
        Vec3 intendedEnd = start.add(direction.scale(range));
        BlockHitResult hit = level.clip(new ClipContext(start, intendedEnd, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        return new ShotRay(start, hit.getType() == HitResult.Type.MISS ? intendedEnd : hit.getLocation(),
                direction, hit.getType() != HitResult.Type.MISS);
    }

    private static boolean intersectsDamageRay(LivingEntity target, List<ShotRay> rays, double tolerance) {
        for (ShotRay ray : rays) {
            if (firearmImpact(target, ray.start(), ray.end(), tolerance).isPresent()) return true;
        }
        return false;
    }

    private static List<LivingEntity> combatTargets(Level level, Entity attacker, AABB area) {
        List<LivingEntity> targets = new ArrayList<>();
        for (Entity entity : level.getEntities(attacker, area,
                candidate -> candidate.isAlive() && candidate.isPickable()
                        && (candidate instanceof LivingEntity || candidate instanceof AracnasitaHurtbox))) {
            LivingEntity target = entity instanceof AracnasitaHurtbox hurtbox ? hurtbox.owner() : (LivingEntity) entity;
            if (target != null && target != attacker && !targets.contains(target)) targets.add(target);
        }
        return targets;
    }

    private static Optional<Vec3> firearmImpact(LivingEntity target, Vec3 start, Vec3 end, double tolerance) {
        if (target instanceof CarnicalEntity)
            return CarnicalCombatGeometry.clip(target.getBoundingBox(), start, end)
                    .map(CarnicalCombatGeometry.Hit::position);
        AABB bounds = (target instanceof AracnasitaEntity boss ? boss.damageBounds() : target.getBoundingBox())
                .inflate(tolerance);
        return bounds.contains(start) ? Optional.of(start) : bounds.clip(start, end);
    }

    private static StoppedShot stopAtFirstTargets(List<ShotRay> rays, List<LivingEntity> targets,
                                                  double tolerance) {
        List<ShotRay> stoppedRays = new ArrayList<>(rays.size());
        Map<LivingEntity, Integer> hits = new LinkedHashMap<>();
        for (ShotRay ray : rays) {
            LivingEntity nearestTarget = null;
            Vec3 nearestImpact = null;
            double nearestDistance = Double.MAX_VALUE;
            for (LivingEntity target : targets) {
                Vec3 impact = firearmImpact(target, ray.start(), ray.end(), tolerance).orElse(null);
                if (impact == null) continue;
                double distance = ray.start().distanceToSqr(impact);
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearestTarget = target;
                    nearestImpact = impact;
                }
            }
            if (nearestTarget == null) {
                stoppedRays.add(ray);
            } else {
                if (!(nearestTarget instanceof CarnicalEntity boss)
                        || boss.firearmHeadBounds().inflate(0.00001D).contains(nearestImpact)) {
                    hits.merge(nearestTarget, 1, Integer::sum);
                }
                stoppedRays.add(new ShotRay(ray.start(), nearestImpact, ray.direction(), false));
            }
        }
        return new StoppedShot(List.copyOf(stoppedRays), hits);
    }

    private static void spawnPiercingShotParticles(ServerLevel level, Vec3 start, Vec3 direction,
                                                   double visualWidth, DustParticleOptions particle,
                                                   List<ShotRay> rays) {
        spawnMuzzle(level, start, direction, visualWidth, particle);
        for (int index = 0; index < rays.size(); index++) {
            ShotRay ray = rays.get(index);
            spawnTracer(level, ray.start(), ray.end(), particle, index == 0 ? 0.52D : 0.72D, index == 0);
            if (ray.hitBlock()) spawnBlockImpact(level, ray.end(), particle, visualWidth, index == 0 ? 5 : 2);
        }
    }

    private static void spawnConeParticles(ServerLevel level, Vec3 start, Vec3 direction,
                                           double visualWidth, DustParticleOptions particle,
                                           List<ShotRay> rays) {
        spawnMuzzle(level, start, direction, visualWidth, particle);
        for (int index = 0; index < rays.size(); index++) {
            ShotRay ray = rays.get(index);
            spawnTracer(level, ray.start(), ray.end(), particle, index == 0 ? 0.65D : 0.82D, index == 0);
            if (ray.hitBlock()) spawnBlockImpact(level, ray.end(), particle, visualWidth * 0.72D, 3);
        }
    }

    private static void spawnMuzzle(ServerLevel level, Vec3 start, Vec3 direction, double visualWidth,
                                    DustParticleOptions particle) {
        Vec3 muzzle = start.add(direction.scale(1.18D)).add(0.0D, -0.10D, 0.0D);
        double spread = Math.max(0.012D, visualWidth * 0.22D);
        level.sendParticles(particle, muzzle.x, muzzle.y, muzzle.z, 5,
                spread, spread * 0.65D, spread, 0.008D);
        level.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 1,
                0.012D, 0.012D, 0.012D, 0.006D);
    }

    private static void spawnTracer(ServerLevel level, Vec3 start, Vec3 end, DustParticleOptions particle,
                                    double spacing, boolean accents) {
        Vec3 beam = end.subtract(start);
        double length = beam.length();
        if (length <= TRACER_START_DISTANCE) {
            return;
        }
        Vec3 direction = beam.normalize();
        int index = 0;
        for (double distance = TRACER_START_DISTANCE; distance < length; distance += spacing) {
            Vec3 point = start.add(direction.scale(distance));
            level.sendParticles(particle, point.x, point.y, point.z, 1,
                    0.0D, 0.0D, 0.0D, 0.0D);
            if (accents && index++ % 5 == 3) {
                level.sendParticles(ParticleTypes.CRIT, point.x, point.y, point.z, 1,
                        0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
    }

    private static void spawnEntityImpact(ServerLevel level, LivingEntity target, DustParticleOptions particle,
                                          double visualWidth) {
        Vec3 impact = target.getBoundingBox().getCenter();
        double spread = Math.max(0.08D, visualWidth * 0.55D);
        level.sendParticles(particle, impact.x, impact.y, impact.z, 6,
                spread, spread, spread, 0.018D);
        level.sendParticles(ParticleTypes.CRIT, impact.x, impact.y, impact.z, 3,
                spread * 0.65D, spread * 0.65D, spread * 0.65D, 0.06D);
    }

    private static void spawnBlockImpact(ServerLevel level, Vec3 impact, DustParticleOptions particle,
                                         double visualWidth, int count) {
        double spread = Math.max(0.035D, visualWidth * 0.38D);
        level.sendParticles(particle, impact.x, impact.y, impact.z, count,
                spread, spread, spread, 0.012D);
        level.sendParticles(ParticleTypes.SMOKE, impact.x, impact.y, impact.z, 1,
                spread * 0.4D, spread * 0.4D, spread * 0.4D, 0.004D);
    }

    public static ItemStack copyAs(ItemStack original, net.minecraft.world.item.Item newItem) {
        ItemStack replacement = new ItemStack(newItem, original.getCount());
        if (original.hasTag()) {
            replacement.setTag(original.getTag().copy());
        }
        if (!original.is(newItem)) dev.espiral.arsenal.item.WeaponAbility.clearCharge(replacement);
        if (original.hasCustomHoverName()) {
            replacement.setHoverName(original.getHoverName());
        }
        return replacement;
    }

    public record AimResult(Entity entity, Vec3 location) {
    }

    private record ShotRay(Vec3 start, Vec3 end, Vec3 direction, boolean hitBlock) {}
    private record StoppedShot(List<ShotRay> rays, Map<LivingEntity, Integer> hits) {}
}
