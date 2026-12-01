package dev.espiral.arsenal.item;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.system.ElementalMapSearch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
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
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Sealed map to the mission structure assigned by Veríssimo. */
public final class MissionMapItem extends Item {
    private final String mission;
    private final TagKey<Structure> destinations;

    public MissionMapItem(String mission, Properties properties) {
        super(properties);
        this.mission = mission;
        this.destinations = TagKey.create(Registries.STRUCTURE,
                EspiralArsenal.id("mapa_missao_" + mission));
    }

    @Override public void appendHoverText(ItemStack stack, @Nullable Level level,
                                          List<Component> tooltip, TooltipFlag flag) {
        ElementalMapSearch.appendCoordinates(stack, tooltip);
        tooltip.add(Component.translatable("tooltip.espiral_arsenal.map_sealed")
                .withStyle(ChatFormatting.GRAY));
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack sealed = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer))
            return InteractionResultHolder.success(sealed);
        if (serverLevel.dimension() != Level.OVERWORLD) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.map_overworld_only"), true);
            return InteractionResultHolder.fail(sealed);
        }
        if (ElementalMapSearch.showSavedCoordinates(serverPlayer, sealed))
            return InteractionResultHolder.consume(sealed);
        return ElementalMapSearch.begin(serverLevel, serverPlayer, hand, sealed, destinations)
                ? InteractionResultHolder.consume(sealed) : InteractionResultHolder.fail(sealed);
    }
}
