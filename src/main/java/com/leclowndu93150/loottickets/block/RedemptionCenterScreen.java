package com.leclowndu93150.loottickets.block;

import com.leclowndu93150.loottickets.LootTickets;
import com.leclowndu93150.loottickets.item.TicketBagItem;
import com.leclowndu93150.loottickets.network.RedemptionCenterActionPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@OnlyIn(Dist.CLIENT)
public class RedemptionCenterScreen extends AbstractContainerScreen<RedemptionCenterMenu> {

    private static final ResourceLocation CONTAINER_BACKGROUND =
        ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final ResourceLocation TICKET_SLOT_OVERLAY =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/gui/ticket_slot_overlay.png");
    private static final ResourceLocation BLOCKED_WARNING =
        ResourceLocation.fromNamespaceAndPath(LootTickets.MODID, "textures/gui/blocked_warning.png");

    private static final int WARNING_SIZE = 8;

    // Left extensible Bag Filter panel
    private static final int BAG_SCOPE_PANEL_WIDTH = 78;
    private static final int BAG_SCOPE_HEADER_H = 19;
    private static final int BAG_SCOPE_ROW_H = 14;
    private static final int BAG_SCOPE_BOTTOM_PAD = 5;

    public RedemptionCenterScreen(RedemptionCenterMenu menu, Inventory inventory, Component component) {
        super(menu, inventory, component);
        this.imageHeight = 114 + 3 * 18;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    private int getBagScopePanelLeft() {
        return this.leftPos - BAG_SCOPE_PANEL_WIDTH + 2;
    }

    private int getBagScopePanelTop() {
        return this.topPos;
    }

    private int getBagScopePanelHeight() {
        return BAG_SCOPE_HEADER_H
            + TicketBagItem.Category.redeemableCategories().size() * BAG_SCOPE_ROW_H
            + BAG_SCOPE_BOTTOM_PAD;
    }

    public List<Rect2i> getExtraGuiAreas() {
        return List.of(new Rect2i(
            getBagScopePanelLeft(),
            getBagScopePanelTop(),
            BAG_SCOPE_PANEL_WIDTH,
            getBagScopePanelHeight()
        ));
    }

    private boolean isHoveringWarning(int mouseX, int mouseY) {
        int warningX = this.leftPos + 8 + 16 - WARNING_SIZE;
        int warningY = this.topPos + 18;
        return mouseX >= warningX && mouseX < warningX + WARNING_SIZE
            && mouseY >= warningY && mouseY < warningY + WARNING_SIZE;
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x404040, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        if (menu.isBlocked() || menu.isBlacklisted()) {
            int warningX = this.leftPos + 8 + 16 - WARNING_SIZE;
            int warningY = this.topPos + 18;
            blitNoDepth(guiGraphics, BLOCKED_WARNING, warningX, warningY, WARNING_SIZE, WARNING_SIZE);
        }

        if (isHoveringWarning(mouseX, mouseY)) {
            if (menu.isBlacklisted()) {
                guiGraphics.renderTooltip(this.font, List.of(
                    Component.translatable("gui.loottickets.blacklisted.title").withStyle(ChatFormatting.RED),
                    Component.translatable("gui.loottickets.blacklisted.description").withStyle(ChatFormatting.GRAY)
                ), Optional.empty(), mouseX, mouseY);
            } else if (menu.isBlocked()) {
                guiGraphics.renderTooltip(this.font, List.of(
                    Component.translatable("gui.loottickets.blocked.title").withStyle(ChatFormatting.RED),
                    Component.translatable("gui.loottickets.blocked.description").withStyle(ChatFormatting.GRAY)
                ), Optional.empty(), mouseX, mouseY);
            } else {
                this.renderTooltip(guiGraphics, mouseX, mouseY);
            }
        } else if (!renderBagScopeTooltips(guiGraphics, mouseX, mouseY)) {
            this.renderTooltip(guiGraphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        renderBagScopePanel(guiGraphics, mouseX, mouseY);
        guiGraphics.blit(CONTAINER_BACKGROUND, this.leftPos, this.topPos, 0, 0, this.imageWidth, 3 * 18 + 17);
        guiGraphics.blit(CONTAINER_BACKGROUND, this.leftPos, this.topPos + 3 * 18 + 17, 0, 126, this.imageWidth, 96);

        // Render ticket slot overlay on slot 0
        guiGraphics.blit(TICKET_SLOT_OVERLAY, this.leftPos + 8, this.topPos + 18, 0, 0, 16, 16, 16, 16);
    }

    private void renderBagScopePanel(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int panelX = getBagScopePanelLeft();
        int panelY = getBagScopePanelTop();
        int panelH = getBagScopePanelHeight();

        drawVanillaPanel(guiGraphics, panelX, panelY, BAG_SCOPE_PANEL_WIDTH, panelH, true);

        guiGraphics.drawString(
            this.font,
            Component.translatable("gui.loottickets.redeem.bag_scope.title"),
            panelX + 6, panelY + 6,
            0x404040, false
        );
        guiGraphics.fill(panelX + 5, panelY + 16, panelX + BAG_SCOPE_PANEL_WIDTH - 5, panelY + 17, 0xFFA0A0A0);

        List<TicketBagItem.Category> categories = TicketBagItem.Category.redeemableCategories();
        for (int i = 0; i < categories.size(); i++) {
            TicketBagItem.Category category = categories.get(i);
            int rx = panelX + 5;
            int ry = panelY + BAG_SCOPE_HEADER_H + i * BAG_SCOPE_ROW_H;
            int rw = BAG_SCOPE_PANEL_WIDTH - 10;
            int rh = 12;

            boolean hovered = mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + rh;
            boolean checked = menu.isBagCategoryEnabled(category);

            if (hovered) {
                guiGraphics.fill(rx, ry, rx + rw, ry + rh, 0x33FFFFFF);
            }

            int bx = rx + 2;
            int by = ry + 1;
            int borderColor = hovered ? 0xFF141414 : 0xFF2B2B2B;
            int fillColor = checked ? 0xFF2B622B : 0xFF707070;

            guiGraphics.fill(bx, by, bx + 9, by + 9, borderColor);
            guiGraphics.fill(bx + 1, by + 1, bx + 8, by + 8, fillColor);
            if (checked) {
                guiGraphics.fill(bx + 2, by + 4, bx + 3, by + 6, 0xFF9BFF7A);
                guiGraphics.fill(bx + 3, by + 5, bx + 4, by + 7, 0xFF9BFF7A);
                guiGraphics.fill(bx + 4, by + 4, bx + 5, by + 6, 0xFF9BFF7A);
                guiGraphics.fill(bx + 5, by + 3, bx + 6, by + 5, 0xFF9BFF7A);
                guiGraphics.fill(bx + 6, by + 2, bx + 7, by + 4, 0xFF9BFF7A);
            }

            int textColor = checked ? 0x262626 : 0x6E6E6E;
            guiGraphics.drawString(
                this.font,
                Component.translatable(category.tabKey),
                bx + 12, ry + 2,
                textColor, false
            );
        }
    }

    private boolean renderBagScopeTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int panelX = getBagScopePanelLeft();
        int panelY = getBagScopePanelTop();
        List<TicketBagItem.Category> categories = TicketBagItem.Category.redeemableCategories();

        for (int i = 0; i < categories.size(); i++) {
            TicketBagItem.Category category = categories.get(i);
            int rx = panelX + 5;
            int ry = panelY + BAG_SCOPE_HEADER_H + i * BAG_SCOPE_ROW_H;
            int rw = BAG_SCOPE_PANEL_WIDTH - 10;
            int rh = 12;

            if (mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + rh) {
                boolean enabled = menu.isBagCategoryEnabled(category);
                ChatFormatting titleColor = switch (category) {
                    case CHESTS -> ChatFormatting.AQUA;
                    case MOBS -> ChatFormatting.GOLD;
                    case SPAWNERS -> ChatFormatting.LIGHT_PURPLE;
                };
                Component stateBadge = Component.translatable(
                    enabled ? "gui.loottickets.redeem.bag_scope.on" : "gui.loottickets.redeem.bag_scope.off"
                ).withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED);

                List<Component> lines = new ArrayList<>();
                lines.add(Component.translatable(category.fullKey).withStyle(titleColor)
                    .append(Component.literal(" ").withStyle(ChatFormatting.GRAY))
                    .append(stateBadge));
                lines.add(Component.translatable("gui.loottickets.redeem.bag_scope.desc").withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("gui.loottickets.redeem.bag_scope.toggle_hint")
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
                if (menu.getBagRedeemMask() == 0) {
                    lines.add(Component.translatable("gui.loottickets.redeem.bag_scope.paused")
                        .withStyle(ChatFormatting.YELLOW));
                }
                guiGraphics.renderTooltip(this.font, lines, Optional.empty(), mouseX, mouseY);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int panelX = getBagScopePanelLeft();
            int panelY = getBagScopePanelTop();
            List<TicketBagItem.Category> categories = TicketBagItem.Category.redeemableCategories();
            for (int i = 0; i < categories.size(); i++) {
                TicketBagItem.Category category = categories.get(i);
                int rx = panelX + 5;
                int ry = panelY + BAG_SCOPE_HEADER_H + i * BAG_SCOPE_ROW_H;
                int rw = BAG_SCOPE_PANEL_WIDTH - 10;
                int rh = 12;
                if (mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + rh) {
                    toggleBagCategory(category.pageIndex);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        int panelLeft = getBagScopePanelLeft();
        if (mouseX >= panelLeft && mouseX < guiLeft + 2
                && mouseY >= guiTop && mouseY < guiTop + getBagScopePanelHeight()) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, mouseButton);
    }

    private void toggleBagCategory(int categoryPageIndex) {
        menu.toggleBagRedeemCategory(categoryPageIndex);
        PacketDistributor.sendToServer(new RedemptionCenterActionPayload(
            menu.containerId, RedemptionCenterActionPayload.ACTION_TOGGLE_BAG_CATEGORY, categoryPageIndex
        ));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private void drawVanillaPanel(GuiGraphics guiGraphics, int x, int y, int width, int height, boolean drawBottomBorder) {
        guiGraphics.fill(x + 1, y, x + width - 1, y + 1, 0xFF000000);
        guiGraphics.fill(x, y + 1, x + 1, y + height - (drawBottomBorder ? 1 : 0), 0xFF000000);
        guiGraphics.fill(x + width - 1, y + 1, x + width, y + height - (drawBottomBorder ? 1 : 0), 0xFF000000);
        if (drawBottomBorder) {
            guiGraphics.fill(x + 1, y + height - 1, x + width - 1, y + height, 0xFF000000);
        }

        guiGraphics.fill(x + 1, y + 1, x + width - 1, y + height - (drawBottomBorder ? 1 : 0), 0xFFC6C6C6);
        guiGraphics.fill(x + 1, y + 1, x + width - 2, y + 3, 0xFFFFFFFF);
        guiGraphics.fill(x + 1, y + 1, x + 3, y + height - (drawBottomBorder ? 2 : 0), 0xFFFFFFFF);
        guiGraphics.fill(x + width - 3, y + 2, x + width - 1, y + height - (drawBottomBorder ? 1 : 0), 0xFF555555);
        if (drawBottomBorder) {
            guiGraphics.fill(x + 2, y + height - 3, x + width - 1, y + height - 1, 0xFF555555);
        }
    }

    private void blitNoDepth(GuiGraphics guiGraphics, ResourceLocation texture, int x, int y, int width, int height) {
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        Matrix4f matrix = guiGraphics.pose().last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.addVertex(matrix, x, y, 0).setUv(0, 0);
        buffer.addVertex(matrix, x, y + height, 0).setUv(0, 1);
        buffer.addVertex(matrix, x + width, y + height, 0).setUv(1, 1);
        buffer.addVertex(matrix, x + width, y, 0).setUv(1, 0);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.enableDepthTest();
    }
}
