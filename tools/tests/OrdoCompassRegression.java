import dev.espiral.arsenal.worldgen.OrdoWorldLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.CompassItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.Optional;

public final class OrdoCompassRegression {
    public static void main(String[] args) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var load = OrdoWorldLayout.class.getDeclaredMethod("load", CompoundTag.class);
        load.setAccessible(true);
        var nearest = OrdoWorldLayout.class.getDeclaredMethod("nearestSite", Vec3.class);
        nearest.setAccessible(true);
        CompoundTag saved = new CompoundTag();
        saved.putLong("OriginalSpawn", BlockPos.ZERO.asLong());
        saved.putLongArray("Sites", new long[] {new ChunkPos(40, 0).toLong(), new ChunkPos(-40, 0).toLong()});
        var layout = (OrdoWorldLayout) load.invoke(null, saved);
        BlockPos east = new BlockPos(648, 64, 8);
        BlockPos west = new BlockPos(-632, 64, 8);
        expect(east, nearest.invoke(layout, new Vec3(500, 200, 0)));
        expect(west, nearest.invoke(layout, new Vec3(-500, -64, 0)));
        var reloaded = load.invoke(null, layout.save(new CompoundTag()));
        expect(west, nearest.invoke(reloaded, new Vec3(-500, 300, 0)));
        CompoundTag empty = new CompoundTag();
        if (!((Optional<?>) nearest.invoke(load.invoke(null, empty), Vec3.ZERO)).isEmpty())
            throw new AssertionError("No sites must produce no target");
        CompoundTag target = new CompoundTag();
        target.put("LodestonePos", NbtUtils.writeBlockPos(east));
        target.putString("LodestoneDimension", Level.OVERWORLD.location().toString());
        target.putBoolean("LodestoneTracked", false);
        var decoded = CompassItem.getLodestonePosition(target);
        if (decoded == null || !decoded.pos().equals(east) || decoded.dimension() != Level.OVERWORLD)
            throw new AssertionError("Target must be compatible with vanilla compass animation");
        System.out.println("PASS: nearest base, target changes, saved layout, no-site world and vanilla needle NBT");
    }
    private static void expect(BlockPos expected, Object actual) {
        if (!Optional.of(expected).equals(actual)) throw new AssertionError(expected + " != " + actual);
    }
}
