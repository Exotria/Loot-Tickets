package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.network.FriendermanSendPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

@OnlyIn(Dist.CLIENT)
public class FriendermanBoxScreen extends AbstractContainerScreen<FriendermanBoxMenu> {

    public FriendermanBoxScreen(FriendermanBoxMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 184;
        this.inventoryLabelY = 91;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(
            Component.translatable("screen.loottickets.frienderman_box.send_home")
                .withStyle(ChatFormatting.LIGHT_PURPLE),
            btn -> PacketDistributor.sendToServer(new FriendermanSendPayload(this.menu.containerId))
        ).bounds(this.leftPos + 8, this.topPos + 15, 160, 17).build());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        // Obsidian-purple arcade courier frame
        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF211829);
        graphics.renderOutline(x, y, this.imageWidth, this.imageHeight, 0xFF8B58C8);
        graphics.fill(x + 4, y + 4, x + this.imageWidth - 4, y + this.imageHeight - 4, 0xFF2B2036);

        // Box slots (3x9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotBox(graphics, x + 7 + col * 18, y + 35 + row * 18);
            }
        }
        // Player inventory (3x9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotBox(graphics, x + 7 + col * 18, y + 101 + row * 18);
            }
        }
        // Hotbar (1x9)
        for (int col = 0; col < 9; col++) {
            drawSlotBox(graphics, x + 7 + col * 18, y + 159);
        }
    }

    private void drawSlotBox(GuiGraphics graphics, int sx, int sy) {
        graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF17111E);
        graphics.renderOutline(sx, sy, 18, 18, 0xFF5A4375);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, 8, 5, 0xFFEAD4FF, false);
        graphics.drawString(this.font, this.playerInventoryTitle, 8, this.inventoryLabelY, 0xFFC5B4D9, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }
}
