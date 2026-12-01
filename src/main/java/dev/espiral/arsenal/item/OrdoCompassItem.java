package dev.espiral.arsenal.item;

import dev.espiral.arsenal.worldgen.OrdoWorldLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Vanilla compass artwork/needle, with a server-selected target from the world's four Ordo sites. */
public final class OrdoCompassItem extends Item {
    public OrdoCompassItem() { super(new Properties().stacksTo(1)); }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (level instanceof ServerLevel server && holder instanceof Player
                && holder.tickCount % 20 == 0) updateTarget(stack, server, holder);
    }

    public static void updateTarget(ItemStack stack, ServerLevel level, Entity holder) {
        if (level.dimension() != Level.OVERWORLD) return;
        var target = OrdoWorldLayout.nearestSite(level, holder.position());
        if (target.isEmpty()) {
            if (stack.hasTag()) {
                stack.getTag().remove("LodestonePos");
                stack.getTag().remove("LodestoneDimension");
            }
            return;
        }
        BlockPos destination = target.get();
        var tag = stack.getOrCreateTag();
        if (!tag.contains("LodestonePos") || !NbtUtils.readBlockPos(tag.getCompound("LodestonePos")).equals(destination)
                || !tag.getString("LodestoneDimension").equals(Level.OVERWORLD.location().toString())) {
            tag.put("LodestonePos", NbtUtils.writeBlockPos(destination));
            tag.putString("LodestoneDimension", Level.OVERWORLD.location().toString());
            tag.putBoolean("LodestoneTracked", false);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.espiral_arsenal.bussola_da_ordem"));
        if (!stack.hasTag() || !stack.getTag().contains("LodestonePos"))
            lines.add(Component.translatable("tooltip.espiral_arsenal.bussola_da_ordem_no_target"));
    }
}
