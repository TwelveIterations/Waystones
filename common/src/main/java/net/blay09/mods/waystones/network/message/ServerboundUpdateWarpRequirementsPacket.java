package net.blay09.mods.waystones.network.message;

import net.blay09.mods.balm.Balm;
import net.blay09.mods.waystones.Waystones;
import net.blay09.mods.waystones.config.WaystonesRules;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.commands.ReloadCommand;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static net.blay09.mods.waystones.Waystones.id;

public record ServerboundUpdateWarpRequirementsPacket(List<String> requirements) implements CustomPacketPayload {
    public static final Type<ServerboundUpdateWarpRequirementsPacket> TYPE = new Type<>(id("update_warp_requirements"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ServerboundUpdateWarpRequirementsPacket> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.collection(ArrayList::new, ByteBufCodecs.STRING_UTF8), ServerboundUpdateWarpRequirementsPacket::requirements, ServerboundUpdateWarpRequirementsPacket::new);

    public static void handle(ServerPlayer player, ServerboundUpdateWarpRequirementsPacket message) {
        if (!Balm.platform().isModLoaded("shogi") || !Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS).test(player.createCommandSourceStack())) {
            return;
        }

        try {
            for (final var requirement : message.requirements()) {
                final var result = WaystonesRules.validate(player.registryAccess(), requirement);
                if (result.error().isPresent()) {
                    player.sendSystemMessage(Component.translatable("gui.waystones.shogi_rules.save.invalid_rule", result.error().get().message()));
                    return;
                }
            }
            WaystonesRules.overwriteCustomWarpRequirements(message.requirements());
            final var source = player.createCommandSourceStack();
            ReloadCommand.reloadPacks(source.getServer().getPackRepository().getSelectedIds(), source);
        } catch (IllegalArgumentException | IllegalStateException e) {
            player.sendSystemMessage(Component.translatable("gui.waystones.shogi_rules.save.failed", e.getMessage()));
        } catch (IOException e) {
            Waystones.logger.error("Failed to save warp requirement rules", e);
            throw new RuntimeException(e);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
