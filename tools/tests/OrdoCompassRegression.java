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
        var confirmations = OrdoWorldLayout.class.getDeclaredField("confirmedSites");
        confirmations.setAccessible(true);
        CompoundTag saved = new CompoundTag();
        saved.putLong("OriginalSpawn", BlockPos.ZERO.asLong());
        saved.putLongArray("Sites", new long[] {new ChunkPos(40, 0).toLong(), new ChunkPos(-40, 0).toLong()});
        var layout = (OrdoWorldLayout) load.invoke(null, saved);
        BlockPos east = new BlockPos(648, 64, 8);
        if (!((java.util.Map<?, ?>) confirmations.get(layout)).isEmpty())
            throw new AssertionError("Planned sites must not become confirmed compass targets");
        var reloaded = load.invoke(null, layout.save(new CompoundTag()));
        if (!((java.util.Map<?, ?>) confirmations.get(reloaded)).isEmpty())
            throw new AssertionError("Saved plans require fresh physical verification after restart");
        if (!java.util.Arrays.equals(saved.getLongArray("Sites"), layout.save(new CompoundTag()).getLongArray("Sites")))
            throw new AssertionError("Generation sites must remain compatible with existing worlds");
        CompoundTag target = new CompoundTag();
        target.put("LodestonePos", NbtUtils.writeBlockPos(east));
        target.putString("LodestoneDimension", Level.OVERWORLD.location().toString());
        target.putBoolean("LodestoneTracked", false);
        var decoded = CompassItem.getLodestonePosition(target);
        if (decoded == null || !decoded.pos().equals(east) || decoded.dimension() != Level.OVERWORLD)
            throw new AssertionError("Target must be compatible with vanilla compass animation");
        System.out.println("PASS: planned sites are unconfirmed, old layouts preserved, fresh checks after restart and vanilla needle NBT");
    }
}
