package dev.espiral.arsenal.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.espiral.arsenal.system.EffortManager;
import dev.espiral.arsenal.system.ModificationType;
import dev.espiral.arsenal.system.CurseType;
import dev.espiral.arsenal.system.ProgressionManager;
import dev.espiral.arsenal.system.RitualManager;
import dev.espiral.arsenal.system.NexSystem;
import dev.espiral.arsenal.system.NexClass;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.RitualVersion;
import dev.espiral.arsenal.system.WeaponData;
import dev.espiral.arsenal.system.MissionProgress;
import dev.espiral.arsenal.system.SamuelQuests;
import dev.espiral.arsenal.system.StructureRespawnSettings;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class ModCommands {
    private ModCommands() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                Commands.literal("espiral")
                        .requires(source -> source.hasPermission(2))
                        .then(respawnCommands())
                        .then(Commands.literal("nex")
                                .then(Commands.literal("set")
                                        .then(Commands.argument("percentual", IntegerArgumentType.integer(0, 99))
                                                .executes(context -> setNex(
                                                        context.getSource().getPlayerOrException(),
                                                        IntegerArgumentType.getInteger(context, "percentual"))))))
                        .then(Commands.literal("classe")
                                .then(Commands.literal("reset").executes(context -> setClass(
                                        context.getSource().getPlayerOrException(), null)))
                                .then(Commands.literal("especialista").executes(context -> setClass(
                                        context.getSource().getPlayerOrException(), NexClass.ESPECIALISTA)))
                                .then(Commands.literal("combatente").executes(context -> setClass(
                                        context.getSource().getPlayerOrException(), NexClass.COMBATENTE)))
                                .then(Commands.literal("ocultista").executes(context -> setClass(
                                        context.getSource().getPlayerOrException(), NexClass.OCULTISTA))))
                        .then(Commands.literal("poder")
                                .then(Commands.literal("reset").executes(context -> {
                                    NexSystem.resetPowers(context.getSource().getPlayerOrException());
                                    return 1;
                                })))
                        .then(affinityCommands())
                        .then(Commands.literal("pe")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.literal("fill").executes(context -> fillEffort(
                                        context.getSource().getPlayerOrException())))
                                .then(Commands.literal("set")
                                        .then(Commands.argument("maximo", IntegerArgumentType.integer(2, 999))
                                                .executes(context -> setEffort(context.getSource().getPlayerOrException(),
                                                        IntegerArgumentType.getInteger(context, "maximo"))))))
                        .then(statusCommands())
                        .then(Commands.literal("rituais").requires(source -> source.hasPermission(2))
                                .then(Commands.literal("get").executes(context -> setRitualSlots(
                                        context.getSource().getPlayerOrException(), 8))))
                        .then(skillSlotCommands("habilidade"))
                        .then(Commands.literal("missão")
                                .then(Commands.literal("samuel")
                                        .then(Commands.literal("reset").executes(context -> resetSamuel(
                                                context.getSource().getPlayerOrException())))
                                        .then(Commands.literal("get").executes(context -> getSamuel(
                                                context.getSource().getPlayerOrException()))))
                                .then(Commands.literal("verissimo")
                                        .then(Commands.literal("reset").executes(context -> resetVerissimo(
                                                context.getSource().getPlayerOrException())))
                                        .then(Commands.literal("get").executes(context -> getVerissimo(
                                                context.getSource().getPlayerOrException())))))
                        .then(Commands.literal("biblioteca").requires(source -> source.hasPermission(2))
                                .then(Commands.literal("reset").executes(context -> resetLibrary(
                                        context.getSource().getPlayerOrException())))
                                .then(Commands.literal("get").executes(context -> getLibrary(
                                        context.getSource().getPlayerOrException())))
                                .then(Commands.literal("padrao").executes(context -> getLibrary(
                                        context.getSource().getPlayerOrException(), RitualVersion.PADRAO)))
                                .then(Commands.literal("discente").executes(context -> getLibrary(
                                        context.getSource().getPlayerOrException(), RitualVersion.DISCENTE)))
                                .then(Commands.literal("verdadeiro").executes(context -> getLibrary(
                                        context.getSource().getPlayerOrException(), RitualVersion.VERDADEIRO))))
                        .then(itemCommands())
        ));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> respawnCommands() {
        return Commands.literal("respawn")
                .executes(context -> respawnStatus(context.getSource()))
                .then(Commands.literal("time")
                        .then(Commands.argument("minutos", IntegerArgumentType.integer(1))
                                .executes(context -> {
                                    var source = context.getSource();
                                    int minutes = IntegerArgumentType.getInteger(context, "minutos");
                                    StructureRespawnSettings.setIntervalMinutes(source.getServer(), minutes);
                                    source.sendSuccess(() -> Component.literal("Intervalo de respawn das estruturas definido para "
                                            + minutes + " minuto(s)."), true);
                                    return 1;
                                })))
                .then(Commands.literal("on").executes(context -> setRespawn(context.getSource(), true)))
                .then(Commands.literal("off").executes(context -> setRespawn(context.getSource(), false)));
    }

    private static int respawnStatus(CommandSourceStack source) {
        boolean enabled = StructureRespawnSettings.enabled(source.getServer());
        int minutes = StructureRespawnSettings.intervalMinutes(source.getServer());
        source.sendSuccess(() -> Component.literal("Respawn das estruturas " + (enabled ? "ativado" : "desativado")
                + ". Intervalo de " + minutes + " minuto(s)."), false);
        return 1;
    }

    private static int setRespawn(CommandSourceStack source, boolean enabled) {
        StructureRespawnSettings.setEnabled(source.getServer(), enabled);
        source.sendSuccess(() -> Component.literal("Respawn das estruturas "
                + (enabled ? "ativado." : "desativado.")), true);
        return 1;
    }

    private static int fillEffort(ServerPlayer player) {
        EffortManager.set(player, EffortManager.getMax(player), EffortManager.getMax(player));
        return EffortManager.getCurrent(player);
    }

    private static int resetSamuel(ServerPlayer player) {
        SamuelQuests.reset(player);
        player.sendSystemMessage(Component.literal("Missões do Samuel reiniciadas."));
        return 1;
    }

    private static int getSamuel(ServerPlayer player) {
        SamuelQuests.completeAll(player);
        player.sendSystemMessage(Component.literal("Missões do Samuel concluídas para teste."));
        return 1;
    }

    private static int resetVerissimo(ServerPlayer player) {
        MissionProgress.reset(player);
        player.sendSystemMessage(Component.literal("Missões do Veríssimo reiniciadas."));
        return 1;
    }

    private static int getVerissimo(ServerPlayer player) {
        MissionProgress.completeAll(player);
        player.sendSystemMessage(Component.literal("Missões do Veríssimo concluídas para teste."));
        return 1;
    }

    private static int setNex(ServerPlayer player, int percent) {
        NexSystem.setNex(player, percent);
        player.sendSystemMessage(Component.translatable("command.espiral_arsenal.nex_set", percent));
        return percent;
    }

    private static int setClass(ServerPlayer player, NexClass chosen) {
        NexSystem.setClassForTesting(player, chosen);
        player.sendSystemMessage(Component.translatable(chosen == null
                ? "command.espiral_arsenal.class_reset" : "command.espiral_arsenal.class_set",
                chosen == null ? "" : Component.translatable("class.espiral_arsenal." + chosen.id())));
        return 1;
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> affinityCommands() {
        var command = Commands.literal("afinidade")
                .then(Commands.literal("reset").executes(context -> setAffinity(
                        context.getSource().getPlayerOrException(), null)));
        for (ElementType element : ElementType.values()) {
            if (element == ElementType.FEAR) continue;
            command.then(Commands.literal(element.id()).executes(context -> setAffinity(
                    context.getSource().getPlayerOrException(), element)));
        }
        return command;
    }

    private static int setAffinity(ServerPlayer player, ElementType element) {
        NexSystem.setAffinityForTesting(player, element);
        player.sendSystemMessage(element == null
                ? Component.translatable("command.espiral_arsenal.affinity_reset")
                : Component.translatable("command.espiral_arsenal.affinity_set",
                        Component.translatable(element.translationKey())));
        return 1;
    }

    private static int setEffort(ServerPlayer player, int maximum) {
        EffortManager.set(player, maximum, maximum);
        EffortManager.auditCompletedAdvancements(player);
        return maximum;
    }

    private static int status(ServerPlayer player) {
        player.sendSystemMessage(ProgressionManager.status(player));
        return 1;
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> statusCommands() {
        return Commands.literal("status")
                .then(Commands.literal("status").executes(context -> status(
                        context.getSource().getPlayerOrException())))
                .then(Commands.literal("set").requires(source -> source.hasPermission(2))
                        .then(Commands.literal("pe")
                                .then(Commands.argument("atual", IntegerArgumentType.integer(0, 999))
                                        .then(Commands.argument("maximo", IntegerArgumentType.integer(2, 999))
                                                .executes(context -> setStatusEffort(
                                                        context.getSource().getPlayerOrException(),
                                                        IntegerArgumentType.getInteger(context, "atual"),
                                                        IntegerArgumentType.getInteger(context, "maximo"))))))
                        .then(Commands.literal("habilidades")
                                .then(Commands.argument("slots", IntegerArgumentType.integer(2, 6))
                                        .executes(context -> setSkillSlots(
                                                context.getSource().getPlayerOrException(),
                                                IntegerArgumentType.getInteger(context, "slots")))))
                        .then(Commands.literal("rituais")
                                .then(Commands.argument("slots", IntegerArgumentType.integer(2, 8))
                                        .executes(context -> setRitualSlots(
                                                context.getSource().getPlayerOrException(),
                                                IntegerArgumentType.getInteger(context, "slots"))))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> skillSlotCommands(String name) {
        return Commands.literal(name).requires(source -> source.hasPermission(2))
                .then(Commands.literal("reset").executes(context -> setSkillSlots(
                        context.getSource().getPlayerOrException(), 2)))
                .then(Commands.literal("get").executes(context -> setSkillSlots(
                        context.getSource().getPlayerOrException(), 6)));
    }

    private static int setStatusEffort(ServerPlayer player, int current, int maximum) {
        EffortManager.set(player, current, maximum);
        return status(player);
    }

    private static int setSkillSlots(ServerPlayer player, int slots) {
        ProgressionManager.setSkillSlots(player, slots);
        return status(player);
    }

    private static int setRitualSlots(ServerPlayer player, int slots) {
        ProgressionManager.setRitualSlots(player, slots);
        return status(player);
    }

    private static int resetLibrary(ServerPlayer player) {
        RitualManager.resetLibrary(player);
        player.sendSystemMessage(Component.translatable("command.espiral_arsenal.library_reset"));
        return 1;
    }

    private static int getLibrary(ServerPlayer player) {
        return getLibrary(player, RitualVersion.PADRAO);
    }

    private static int getLibrary(ServerPlayer player, RitualVersion version) {
        int count = RitualManager.learnAll(player, version);
        player.sendSystemMessage(Component.translatable("command.espiral_arsenal.library_get", count));
        return 1;
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> itemCommands() {
        var root = Commands.literal("item");
        var modify = Commands.literal("modificar");
        var removeModification = Commands.literal("remover_modificacao");
        for (ModificationType type : ModificationType.values()) {
            modify.then(Commands.literal(type.id()).executes(context -> modify(
                    context.getSource().getPlayerOrException(), type, false)));
            if (type == ModificationType.SAW_BARREL) continue;
            removeModification.then(Commands.literal(type.id()).executes(context -> modify(
                    context.getSource().getPlayerOrException(), type, true)));
        }
        var curse = Commands.literal("amaldicoar");
        var removeCurse = Commands.literal("remover_maldicao");
        for (CurseType type : CurseType.values()) {
            curse.then(Commands.literal(type.id()).executes(context -> curse(
                    context.getSource().getPlayerOrException(), type, false)));
            removeCurse.then(Commands.literal(type.id()).executes(context -> curse(
                    context.getSource().getPlayerOrException(), type, true)));
        }
        return root.then(modify).then(removeModification).then(curse).then(removeCurse)
                .then(Commands.literal("status").executes(context -> itemStatus(
                        context.getSource().getPlayerOrException())));
    }

    private static int modify(ServerPlayer player, ModificationType type, boolean remove) {
        ItemStack stack = player.getMainHandItem();
        return (remove ? WeaponData.removeModification(player, stack, type)
                : WeaponData.applyModification(player, player.getInventory(), player.getInventory().selected, type)) ? 1 : 0;
    }

    private static int curse(ServerPlayer player, CurseType type, boolean remove) {
        ItemStack stack = player.getMainHandItem();
        return (remove ? WeaponData.removeCurse(player, stack, type)
                : WeaponData.applyCurse(player, stack, type)) ? 1 : 0;
    }

    private static int itemStatus(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!WeaponData.isWeapon(stack)
                && !(stack.getItem() instanceof net.minecraft.world.item.ArmorItem)) return 0;
        var element = WeaponData.isWeapon(stack) ? WeaponData.element(stack) : null;
        Component modifications = ComponentUtils.formatList(WeaponData.modifications(stack),
                type -> Component.translatable(type.translationKey()));
        Component curses = ComponentUtils.formatList(WeaponData.curses(stack),
                type -> Component.translatable(type.translationKey()));
        player.sendSystemMessage(Component.translatable("command.espiral_arsenal.item_status",
                WeaponData.category(stack), element == null
                        ? Component.translatable("hud.espiral_arsenal.damage_normal")
                        : Component.translatable(element.translationKey()),
                modifications, curses));
        return 1;
    }

}
