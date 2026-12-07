package net.blay09.mods.waystones.compat.shogi;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.blay09.mods.balm.Balm;
import net.blay09.mods.waystones.config.WaystonesRules;
import net.blay09.mods.waystones.network.message.ClientboundOpenWarpRequirementsEditorPacket;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.ReloadCommand;

import java.io.IOException;

public class ShogiCommands {
    public static LiteralArgumentBuilder<CommandSourceStack> create() {
        return Commands.literal("shogi")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("enable").executes(context -> {
                    try {
                        WaystonesRules.enableCustomWarpRequirements();
                        ReloadCommand.reloadPacks(context.getSource().getServer().getPackRepository().getSelectedIds(), context.getSource());
                        context.getSource().sendSuccess(() -> Component.translatable("commands.waystones.shogi.enable"), false);
                        return 1;
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                }))
                .then(Commands.literal("disable").executes(context -> {
                    try {
                        WaystonesRules.disableCustomWarpRequirements();
                        ReloadCommand.reloadPacks(context.getSource().getServer().getPackRepository().getSelectedIds(), context.getSource());
                        context.getSource().sendSuccess(() -> Component.translatable("commands.waystones.shogi.disable"), false);
                        return 1;
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                }))
                .then(Commands.literal("edit").executes(context -> {
                    final var player = context.getSource().getPlayerOrException();
                    try {
                        final var requirements = WaystonesRules.loadRawCustomWarpRequirements();
                        Balm.networking().sendTo(player, new ClientboundOpenWarpRequirementsEditorPacket(requirements));
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                    return 1;
                }));
    }
}
