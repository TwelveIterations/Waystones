package net.blay09.mods.waystones.client.gui.screen;

import net.blay09.mods.balm.Balm;
import net.blay09.mods.waystones.network.message.ServerboundInventoryButtonPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;

public class InventoryButtonReturnConfirmScreen extends ConfirmScreen {

    private final Component waystoneName;

    public InventoryButtonReturnConfirmScreen(String targetWaystone) {
        this(Component.literal(targetWaystone));
    }

    public InventoryButtonReturnConfirmScreen(Component targetName) {
        super(result -> {
            if (result) {
                Balm.networking().sendToServer(ServerboundInventoryButtonPacket.INSTANCE);
            }
            Minecraft.getInstance().gui.setScreen(null);
        }, Component.translatable("gui.waystones.inventory.confirm_return"), Component.empty());

        this.waystoneName = Component.translatable("gui.waystones.inventory.confirm_return_bound_to", targetName).withStyle(ChatFormatting.GRAY);
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    protected void init() {
        layout.defaultCellSetting().alignHorizontallyCenter();
        layout.addChild(new StringWidget(waystoneName, font));
        super.init();
    }

}
