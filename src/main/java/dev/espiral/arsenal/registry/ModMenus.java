package dev.espiral.arsenal.registry;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.menu.RitualLibraryMenu;
import dev.espiral.arsenal.menu.UpgradeBenchMenu;
import dev.espiral.arsenal.menu.PlayerLinkedMenu;
import dev.espiral.arsenal.menu.NpcDialogueMenu;
import dev.espiral.arsenal.entity.OrderNpcKind;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.MenuType;

public final class ModMenus {
    public static final MenuType<NpcDialogueMenu> NPC_DIALOGUE = Registry.register(
            BuiltInRegistries.MENU, EspiralArsenal.id("npc_dialogue"),
            new ExtendedScreenHandlerType<>((id, inventory, buffer) ->
                    new NpcDialogueMenu(id, inventory, buffer.readVarInt(),
                            buffer.readEnum(OrderNpcKind.class), buffer.readBoolean(), buffer.readBoolean(),
                            buffer.readBoolean(), buffer.readBoolean())));

    public static final MenuType<RitualLibraryMenu> RITUAL_LIBRARY = Registry.register(
            BuiltInRegistries.MENU,
            EspiralArsenal.id("ritual_library"),
            new ExtendedScreenHandlerType<>((syncId, inventory, buffer) ->
                    new RitualLibraryMenu(syncId, inventory, null,
                            inventory.player.level(), buffer.readBlockPos())));

    public static final MenuType<PlayerLinkedMenu> SKILL_LOADOUT = Registry.register(
            BuiltInRegistries.MENU,
            EspiralArsenal.id("skill_loadout"),
            new ExtendedScreenHandlerType<>((syncId, inventory, buffer) ->
                    new PlayerLinkedMenu(syncId, inventory, buffer.readBlockPos(), buffer.readVarInt())));

    public static final MenuType<UpgradeBenchMenu> MODIFICATION_BENCH = Registry.register(
            BuiltInRegistries.MENU,
            EspiralArsenal.id("modification_bench"),
            new ExtendedScreenHandlerType<>((syncId, inventory, buffer) ->
                    new UpgradeBenchMenu(syncId, inventory, UpgradeBenchMenu.Kind.MODIFICATION,
                            inventory.player.level(), buffer.readBlockPos())));

    public static final MenuType<UpgradeBenchMenu> MELEE_MODIFICATION_BENCH = Registry.register(
            BuiltInRegistries.MENU,
            EspiralArsenal.id("melee_modification_bench"),
            new ExtendedScreenHandlerType<>((syncId, inventory, buffer) ->
                    new UpgradeBenchMenu(syncId, inventory, UpgradeBenchMenu.Kind.MELEE_MODIFICATION,
                            inventory.player.level(), buffer.readBlockPos())));

    public static final MenuType<UpgradeBenchMenu> CURSE_BENCH = Registry.register(
            BuiltInRegistries.MENU,
            EspiralArsenal.id("curse_bench"),
            new ExtendedScreenHandlerType<>((syncId, inventory, buffer) ->
                    new UpgradeBenchMenu(syncId, inventory, UpgradeBenchMenu.Kind.CURSE,
                            inventory.player.level(), buffer.readBlockPos())));

    private ModMenus() {
    }

    public static void register() {
    }
}
