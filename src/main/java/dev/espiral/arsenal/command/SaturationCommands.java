package dev.espiral.arsenal.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.espiral.arsenal.system.SaturationSettings;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public final class SaturationCommands {
    private SaturationCommands() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                dispatcher.register(Commands.literal("saturation")
                        .requires(source -> source.hasPermission(2))
                        .then(timing("start", true)).then(timing("interlude", false))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> timing(String name, boolean start) {
        return Commands.literal(name)
                .executes(context -> {
                    var settings = SaturationSettings.get(context.getSource().getServer());
                    int value = start ? settings.startTicks() : settings.interludeTicks();
                    context.getSource().sendSuccess(() -> Component.translatable(
                            "command.espiral_arsenal.saturation_" + name, value), false);
                    return value;
                })
                .then(Commands.argument("ticks", IntegerArgumentType.integer(0))
                        .suggests((context, builder) -> builder.suggest(SaturationSettings.VANILLA_TICKS,
                                Component.translatable("command.espiral_arsenal.saturation_vanilla")).buildFuture())
                        .executes(context -> {
                            int ticks = IntegerArgumentType.getInteger(context, "ticks");
                            var settings = SaturationSettings.get(context.getSource().getServer());
                            if (start) settings.setStartTicks(ticks);
                            else settings.setInterludeTicks(ticks);
                            context.getSource().sendSuccess(() -> Component.translatable(
                                    "command.espiral_arsenal.saturation_" + name, ticks), true);
                            return 1;
                        }));
    }
}
