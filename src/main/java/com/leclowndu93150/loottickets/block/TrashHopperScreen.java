package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.network.TrashHopperActionPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;

@OnlyIn(Dist.CLIENT)
public class TrashHopperScreen extends AbstractContainerScreen<TrashHopperMenu> {

    private static final ResourceLocation CONTAINER_BACKGROUND =
        ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");

    private static final int CLEAR_BTN_X_OFFSET = 132;
    private static final int CLEAR_BTN_Y_OFFSET = 42;
    private static final int CLEAR_BTN_W = 36;
    private static final int CLEAR_BTN_H = 12;

    public TrashHopperScreen(TrashHopperMenu menu, Inventory inventory, Component component) {
        super(menu, inventory, component);
        this.imageWidth = 176;
        this.imageHeight = 188;
        this.titleLabelY = 6;
        this.inventoryLabelY = 95;
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x404040, false);
        guiGraphics.drawString(
            this.font,
            Component.translatable("gui.loottickets.trash_hopper.filter_title"),
            8, 44,
            0x8A2222, false
        );
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        // Draw subtle red void marker in the top-right corner of populated ghost filter slots
        RenderSystem.disableDepthTest();
        for (int i = TrashHopperMenu.FILTER_START; i < TrashHopperMenu.FILTER_END; i++) {
            Slot slot = this.menu.slots.get(i);
            if (slot.hasItem()) {
                int sx = this.leftPos + slot.x;
                int sy = this.topPos + slot.y;
                guiGraphics.fill(sx, sy, sx + 16, sy + 16, 0x22CC2222);
                guiGraphics.drawString(this.font, "x", sx + 11, sy - 1, 0xFFFF5555, true);
            }
        }
        RenderSystem.enableDepthTest();

        // Clear button tooltip
        int btnX = this.leftPos + CLEAR_BTN_X_OFFSET;
        int btnY = this.topPos + CLEAR_BTN_Y_OFFSET;
        if (mouseX >= btnX && mouseX < btnX + CLEAR_BTN_W && mouseY >= btnY && mouseY < btnY + CLEAR_BTN_H) {
            guiGraphics.renderTooltip(
                this.font,
                Component.translatable("gui.loottickets.trash_hopper.clear.tooltip"),
                mouseX, mouseY
            );
            return;
        }

        // Empty ghost filter slot tooltip
        if (this.hoveredSlot instanceof TrashHopperMenu.GhostFilterSlot && !this.hoveredSlot.hasItem()) {
            guiGraphics.renderTooltip(
                this.font,
                List.of(
                    Component.translatable("gui.loottickets.trash_hopper.filter_title").withStyle(ChatFormatting.RED),
                    Component.translatable("gui.loottickets.trash_hopper.filter_hint").withStyle(ChatFormatting.GRAY),
                    Component.translatable("gui.loottickets.trash_hopper.stack_badge").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)
                ),
                Optional.empty(),
                mouseX, mouseY
            );
            return;
        }

        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        // Player inventory panel
        guiGraphics.blit(CONTAINER_BACKGROUND, this.leftPos, this.topPos + 92, 0, 126, this.imageWidth, 96);

        // Top hopper & filter panel
        int topHeight = 95;
        drawVanillaPanel(guiGraphics, this.leftPos, this.topPos, this.imageWidth, topHeight);
        guiGraphics.fill(this.leftPos + 3, this.topPos + topHeight - 3, this.leftPos + this.imageWidth - 3, this.topPos + topHeight + 2, 0xFFC6C6C6);

        // 5 real hopper buffer slots
        for (int i = 0; i < TrashHopperBlockEntity.BUFFER_SIZE; i++) {
            drawSlotBox(
                guiGraphics,
                this.leftPos + TrashHopperMenu.BUFFER_SLOT_X + i * 18 - 1,
                this.topPos + TrashHopperMenu.BUFFER_SLOT_Y - 1,
                0xFF8B8B8B
            );
        }

        // Divider line
        guiGraphics.fill(this.leftPos + 7, this.topPos + 40, this.leftPos + this.imageWidth - 7, this.topPos + 41, 0xFFA0A0A0);

        // Clear button
        int btnX = this.leftPos + CLEAR_BTN_X_OFFSET;
        int btnY = this.topPos + CLEAR_BTN_Y_OFFSET;
        boolean hovered = mouseX >= btnX && mouseX < btnX + CLEAR_BTN_W && mouseY >= btnY && mouseY < btnY + CLEAR_BTN_H;
        guiGraphics.fill(btnX, btnY, btnX + CLEAR_BTN_W, btnY + CLEAR_BTN_H, 0xFF373737);
        guiGraphics.fill(btnX + 1, btnY + 1, btnX + CLEAR_BTN_W - 1, btnY + CLEAR_BTN_H - 1, hovered ? 0xFFA85555 : 0xFF8B4444);
        Component clearLabel = Component.translatable("gui.loottickets.trash_hopper.clear");
        guiGraphics.drawString(
            this.font, clearLabel,
            btnX + (CLEAR_BTN_W - this.font.width(clearLabel)) / 2, btnY + 2,
            0xFFFFFF, true
        );

        // 18 ghost filter slots (2x9) with subtle reddish tint
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotBox(
                    guiGraphics,
                    this.leftPos + TrashHopperMenu.FILTER_SLOT_X + col * 18 - 1,
                    this.topPos + TrashHopperMenu.FILTER_SLOT_Y + row * 18 - 1,
                    0xFF7D6B6B
                );
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int btnX = this.leftPos + CLEAR_BTN_X_OFFSET;
            int btnY = this.topPos + CLEAR_BTN_Y_OFFSET;
            if (mouseX >= btnX && mouseX < btnX + CLEAR_BTN_W && mouseY >= btnY && mouseY < btnY + CLEAR_BTN_H) {
                this.menu.clearFilter();
                PacketDistributor.sendToServer(
                    new TrashHopperActionPayload(this.menu.containerId, TrashHopperActionPayload.ACTION_CLEAR_FILTER)
                );
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void drawVanillaPanel(GuiGraphics guiGraphics, int x, int y, int width, int height) {
        guiGraphics.fill(x + 1, y, x + width - 1, y + 1, 0xFF000000);
        guiGraphics.fill(x, y + 1, x + 1, y + height, 0xFF000000);
        guiGraphics.fill(x + width - 1, y + 1, x + width, y + height, 0xFF000000);
        guiGraphics.fill(x + 1, y + 1, x + width - 1, y + height, 0xFFC6C6C6);
        guiGraphics.fill(x + 1, y + 1, x + width - 2, y + 3, 0xFFFFFFFF);
        guiGraphics.fill(x + 1, y + 1, x + 3, y + height, 0xFFFFFFFF);
        guiGraphics.fill(x + width - 3, y + 2, x + width - 1, y + height, 0xFF555555);
    }

    private void drawSlotBox(GuiGraphics guiGraphics, int x, int y, int fillColor) {
        guiGraphics.fill(x, y, x + 18, y + 18, fillColor);
        guiGraphics.fill(x, y, x + 17, y + 1, 0xFF373737);
        guiGraphics.fill(x, y, x + 1, y + 17, 0xFF373737);
        guiGraphics.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF);
        guiGraphics.fill(x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF);
    }
}
