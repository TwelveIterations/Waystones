package net.blay09.mods.waystones.network.message;

import net.blay09.mods.balm.Balm;
import net.blay09.mods.waystones.compat.shogi.ShogiClientIntegration;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

import static net.blay09.mods.waystones.Waystones.id;

public record ClientboundOpenWarpRequirementsEditorPacket(List<String> requirements) implements CustomPacketPayload {
    public static final Type<ClientboundOpenWarpRequirementsEditorPacket> TYPE = new Type<>(id("open_warp_requirements_editor"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ClientboundOpenWarpRequirementsEditorPacket> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.collection(ArrayList::new, ByteBufCodecs.STRING_UTF8), ClientboundOpenWarpRequirementsEditorPacket::requirements, ClientboundOpenWarpRequirementsEditorPacket::new);

    public static void handle(Player player, ClientboundOpenWarpRequirementsEditorPacket message) {
        if (Balm.platform().isModLoaded("shogi")) {
            ShogiClientIntegration.openRuleEditor(message.requirements());
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
