package dev.espiral.arsenal.tests;

import com.mojang.authlib.GameProfile;
import dev.espiral.arsenal.registry.ModItems;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/** Run in an isolated dedicated server to exercise real mining and enchantment rules. */
public final class AguiarMiningServerProbe implements ModInitializer {
    @Override public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            String result;
            try {
                var player = new ServerPlayer(server, server.overworld(),
                        new GameProfile(UUID.randomUUID(), "AguiarMiningQA"));
                player.connection = new ServerGamePacketListenerImpl(server,
                        new Connection(PacketFlow.SERVERBOUND), player);
                player.setOnGround(true);
                for (var item : List.of(ModItems.AGUIAR, ModItems.AGUIAR_COM_CORDA)) {
                    ItemStack axe = new ItemStack(item);
                    ItemStack gold = new ItemStack(Items.GOLDEN_AXE);
                    for (var block : List.of(Blocks.OAK_LOG, Blocks.STRIPPED_OAK_LOG,
                            Blocks.MANGROVE_LOG, Blocks.OAK_PLANKS, Blocks.CHEST)) {
                        var state = block.defaultBlockState();
                        check(axe.getDestroySpeed(state) == gold.getDestroySpeed(state), "gold speed on " + block);
                    }
                    check(axe.getDestroySpeed(Blocks.STONE.defaultBlockState()) == 1, "no axe speed on stone");
                    check(Enchantments.BLOCK_EFFICIENCY.canEnchant(axe), "Efficiency accepted");
                    check(Enchantments.LOYALTY.canEnchant(axe), "Loyalty retained");
                    var available = EnchantmentHelper.getAvailableEnchantmentResults(30, axe, false);
                    check(available.stream().filter(e -> e.enchantment == Enchantments.BLOCK_EFFICIENCY).count() == 1,
                            "Efficiency offered once by enchanting table");
                    check(available.stream().anyMatch(e -> e.enchantment == Enchantments.LOYALTY), "Loyalty table option");
                    float previous = 0;
                    for (int level = 0; level <= 5; level++) {
                        axe = new ItemStack(item); gold = new ItemStack(Items.GOLDEN_AXE);
                        if (level > 0) {
                            axe.enchant(Enchantments.BLOCK_EFFICIENCY, level);
                            gold.enchant(Enchantments.BLOCK_EFFICIENCY, level);
                        }
                        player.setItemInHand(InteractionHand.MAIN_HAND, axe);
                        float speed = player.getDestroySpeed(Blocks.OAK_LOG.defaultBlockState());
                        player.setItemInHand(InteractionHand.MAIN_HAND, gold);
                        check(speed == player.getDestroySpeed(Blocks.OAK_LOG.defaultBlockState()),
                                "same effective mining speed as gold at Efficiency " + level);
                        check(speed > previous, "Efficiency increases real player mining speed at level " + level);
                        previous = speed;
                    }
                    var anvil = new AnvilMenu(1, player.getInventory(),
                            ContainerLevelAccess.create(server.overworld(), BlockPos.ZERO));
                    anvil.getSlot(0).set(new ItemStack(item));
                    anvil.getSlot(1).set(EnchantedBookItem.createForEnchantment(
                            new EnchantmentInstance(Enchantments.BLOCK_EFFICIENCY, 5)));
                    anvil.createResult();
                    check(EnchantmentHelper.getItemEnchantmentLevel(Enchantments.BLOCK_EFFICIENCY,
                            anvil.getSlot(2).getItem()) == 5, "Efficiency V book works in anvil");
                }
                check(!Enchantments.BLOCK_EFFICIENCY.canEnchant(new ItemStack(Items.DIAMOND_SWORD)),
                        "ordinary swords unchanged");
                result = "PASS both Mutilador variants: gold axe speed on wood, normal stone speed, Efficiency I-V increases player mining speed, enchantment table and Efficiency V book in anvil, Loyalty preserved, ordinary swords unchanged";
            } catch (Throwable error) {
                error.printStackTrace(); result = "FAIL " + error;
            }
            try { Files.writeString(Path.of("result.txt"), result); }
            catch (Exception error) { throw new RuntimeException(error); }
            System.out.println(result);
            server.halt(false);
        });
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
