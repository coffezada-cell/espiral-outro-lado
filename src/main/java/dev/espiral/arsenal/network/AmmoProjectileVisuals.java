package dev.espiral.arsenal.network;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.item.CommonFirearmItem;
import dev.espiral.arsenal.item.FirearmController;
import dev.espiral.arsenal.registry.ModItems;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** One cosmetic packet per volley; existing server hitscan remains responsible for every hit. */
public final class AmmoProjectileVisuals {
    public static final ResourceLocation CHANNEL = EspiralArsenal.id("ammo_projectiles");
    public static final int FORMAT = 2;
    public static final int MAX_PROJECTILES = 32;
    public static final double MAX_RANGE = 1024.0D;
    private static final double VIEW_DISTANCE_SQUARED = 96.0D * 96.0D;

    private AmmoProjectileVisuals() {}

    /** Visual sizes/speeds only: none of these values affects weapon damage or ammunition. */
    public enum Style {
        HANDGUN(0.85D, 0.32D, 0.20D, 145.0D, 0.50F),
        RIFLE(1.0D, 0.42D, 0.13D, 175.0D, 0.50F),
        SNIPER(1.05D, 0.32D, 0.18D, 240.0D, 0.52F),
        SHOTGUN(1.0D, 0.31D, 0.18D, 120.0D, 0.30F),
        FLARE(0.85D, 0.32D, 0.20D, 50.0D, 0.50F),
        POWDER(1.0D, 0.42D, 0.13D, 175.0D, 0.50F),
        SUBMACHINE_GUN(RIFLE);

        final double forward, side, drop;
        public final double speed;
        public final float scale;

        Style(Style base) {
            this(base.forward, base.side, base.drop, base.speed, base.scale);
        }

        Style(double forward, double side, double drop, double speed, float scale) {
            this.forward = forward;
            this.side = side;
            this.drop = drop;
            this.speed = speed;
            this.scale = scale;
        }

        public static Style forWeapon(ItemStack weapon) {
            if (!(weapon.getItem() instanceof CommonFirearmItem gun)) return RIFLE;
            if (weapon.is(ModItems.SIGNAL_FLARE)) return FLARE;
            if (gun.ammoType() == dev.espiral.arsenal.item.CommonAmmoType.POWDER) return POWDER;
            if (gun.shotgun()) return SHOTGUN;
            if (weapon.is(ModItems.UZI)) return SUBMACHINE_GUN;
            if (weapon.is(ModItems.PISTOL) || weapon.is(ModItems.REVOLVER)
                    || weapon.is(ModItems.PISTOL_1911) || weapon.is(ModItems.PISTOLA_DARA)) return HANDGUN;
            return gun.range() >= 100.0D ? SNIPER : RIFLE;
        }
    }

    public record Shot(Vec3 start, Vec3 end) {}
    /** The short muzzle segment rejoins the original, already collision-tested server ray. */
    public record Path(Vec3 start, Vec3 join, Vec3 end) {}

    public static boolean usesModel(ItemStack weapon) {
        return weapon.getItem() instanceof CommonFirearmItem;
    }

    public static void send(ServerPlayer shooter, List<Shot> shots) {
        if (!usesModel(shooter.getMainHandItem()) || shots.isEmpty()
                || shots.size() > MAX_PROJECTILES) return;
        Style style = Style.forWeapon(shooter.getMainHandItem());
        List<Path> paths = paths(shooter, shots, style);
        for (ServerPlayer viewer : shooter.serverLevel().players()) {
            if (viewer != shooter && shots.stream().noneMatch(shot ->
                    distanceToPathSquared(viewer.getEyePosition(), shot) <= VIEW_DISTANCE_SQUARED)) continue;
            var packet = PacketByteBufs.create();
            packet.writeByte(FORMAT);
            packet.writeByte(style.ordinal());
            packet.writeVarInt(paths.size());
            writePoint(packet, paths.get(0).start);
            for (Path path : paths) {
                writePoint(packet, path.join);
                writePoint(packet, path.end);
            }
            ServerPlayNetworking.send(viewer, CHANNEL, packet);
        }
    }

    static List<Path> paths(ServerPlayer shooter, List<Shot> shots, Style style) {
        Vec3 eye = shots.get(0).start;
        Vec3 forward = shooter.getViewVector(1.0F).normalize();
        double yaw = Math.toRadians(shooter.getYRot());
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = right.cross(forward).normalize();
        double hand = shooter.getMainArm() == HumanoidArm.RIGHT ? 1.0D : -1.0D;
        double aim = FirearmController.isAiming(shooter) ? 0.4D : 1.0D;
        Vec3 offset = forward.scale(style.forward)
                .add(right.scale(style.side * hand * aim)).add(up.scale(-style.drop * aim));
        double closest = shots.stream().mapToDouble(shot -> eye.distanceTo(shot.end)).min().orElse(0);
        offset = offset.scale(Math.min(1.0D, closest * 0.4D / Math.max(0.001D, offset.length())));
        Vec3 muzzle = clipShortSegment(shooter, eye, eye.add(offset));
        List<Path> paths = new ArrayList<>(shots.size());
        for (Shot shot : shots) {
            Vec3 ray = shot.end.subtract(shot.start);
            double length = ray.length();
            Vec3 join = length <= 2.5D ? shot.end : shot.start.add(ray.scale(2.5D / length));
            Vec3 clipped = clipShortSegment(shooter, muzzle, join);
            // A nearby doorway/wall can block the barrel even when the eye ray is unobstructed.
            if (clipped.distanceToSqr(join) > 1.0E-6D) paths.add(new Path(muzzle, clipped, clipped));
            else paths.add(new Path(muzzle, join, shot.end));
        }
        return List.copyOf(paths);
    }

    private static Vec3 clipShortSegment(ServerPlayer shooter, Vec3 start, Vec3 end) {
        var level = shooter.serverLevel();
        // These checks cover only the first few blocks. They must never generate a chunk.
        int minX = Math.min(BlockPos.containing(start).getX(), BlockPos.containing(end).getX()) >> 4;
        int maxX = Math.max(BlockPos.containing(start).getX(), BlockPos.containing(end).getX()) >> 4;
        int minZ = Math.min(BlockPos.containing(start).getZ(), BlockPos.containing(end).getZ()) >> 4;
        int maxZ = Math.max(BlockPos.containing(start).getZ(), BlockPos.containing(end).getZ()) >> 4;
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
            if (!level.hasChunk(x, z)) return start;
        }
        var hit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, shooter));
        if (hit.getType() == HitResult.Type.MISS) return end;
        Vec3 delta = hit.getLocation().subtract(start);
        return delta.lengthSqr() < 0.0004D ? start
                : hit.getLocation().subtract(delta.normalize().scale(0.01D));
    }

    private static void writePoint(net.minecraft.network.FriendlyByteBuf packet, Vec3 point) {
        packet.writeDouble(point.x);
        packet.writeDouble(point.y);
        packet.writeDouble(point.z);
    }

    static double distanceToPathSquared(Vec3 point, Shot shot) {
        Vec3 path = shot.end.subtract(shot.start);
        double lengthSquared = path.lengthSqr();
        double fraction = lengthSquared < 1.0E-8D ? 0.0D
                : Math.max(0.0D, Math.min(1.0D, point.subtract(shot.start).dot(path) / lengthSquared));
        return point.distanceToSqr(shot.start.add(path.scale(fraction)));
    }
}
