package dev.espiral.arsenal.item;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.system.ElementalMapSearch;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.List;

public final class ElementalStructureMapItem extends Item {
    public static final String ELEMENT_TAG = "EspiralMapElement";
    public static final String TARGET_ID = "espiral_arsenal:destino";
    public static final String TARGET_CHUNK_X_TAG = "EspiralMapTargetChunkX";
    public static final String TARGET_CHUNK_Z_TAG = "EspiralMapTargetChunkZ";
    public static final String REQUESTED_STRUCTURE_TAG = "EspiralRequestedStructure";

    private final String element;
    private final TagKey<Structure> destinations;

    public ElementalStructureMapItem(String element) {
        super(new Item.Properties().stacksTo(1));
        this.element = element;
        this.destinations = TagKey.create(Registries.STRUCTURE, EspiralArsenal.id("mapa_" + element));
    }

    public static boolean isElement(String value) {
        return value.equals("conhecimento") || value.equals("energia")
                || value.equals("morte") || value.equals("sangue");
    }

    public String element() {
        return element;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack sealed = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(sealed);
        }
        if (serverLevel.dimension() != Level.OVERWORLD) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.map_overworld_only"), true);
            return InteractionResultHolder.fail(sealed);
        }
        if (ElementalMapSearch.showSavedCoordinates(serverPlayer, sealed))
            return InteractionResultHolder.consume(sealed);
        if (!ElementalMapSearch.begin(serverLevel, serverPlayer, hand, sealed, destinations))
            return InteractionResultHolder.fail(sealed);
        return InteractionResultHolder.consume(sealed);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        ElementalMapSearch.appendCoordinates(stack, lines);
        if (stack.hasTag()) {
            ResourceLocation requested = ResourceLocation.tryParse(stack.getTag().getString(REQUESTED_STRUCTURE_TAG));
            if (requested != null && requested.getNamespace().equals(EspiralArsenal.MOD_ID)
                    && requested.getPath().startsWith(element + "/")) {
                lines.add(Component.translatable("tooltip.espiral_arsenal.map_destination",
                        Component.translatable("structure." + requested.getNamespace() + "."
                                + requested.getPath().replace('/', '.'))));
            }
        }
        lines.add(Component.translatable("tooltip.espiral_arsenal.map_sealed"));
    }
}
